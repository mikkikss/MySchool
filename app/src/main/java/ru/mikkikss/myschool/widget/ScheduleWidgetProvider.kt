package ru.mikkikss.myschool.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import ru.mikkikss.myschool.MainActivity
import ru.mikkikss.myschool.R
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.LocalStore
import ru.mikkikss.myschool.data.PhotoScheduleParser
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

data class WidgetLessonRow(
    val number: Int,
    val startTime: String,
    val endTime: String,
    val subject: String,
    val room: String,
    val meta: String,
    val isLive: Boolean,
    val isPhotoSource: Boolean,
)

data class WidgetDayState(
    val date: LocalDate,
    val isTomorrow: Boolean,
    val isPhotoSource: Boolean,
    val rows: List<WidgetLessonRow>,
)

object WidgetScheduleResolver {
    fun resolve(context: Context): WidgetDayState {
        val store = LocalStore(context)
        val session = store.getSession()
        val snap = session?.let { store.loadSnapshot(it.regionId) }
        val customMap = store.loadCustomSchedules()

        val today = DateUtils.today()
        val todayState = buildForDate(today, isTomorrow = false, customMap = customMap, snap = snap)

        // If today's lessons are already over or empty, automatically preview tomorrow!
        val now = LocalTime.now()
        val lastEnd = todayState.rows.mapNotNull { runCatching { LocalTime.parse(it.endTime.padStart(5, '0')) }.getOrNull() }.maxOrNull()
        val todayFinished = todayState.rows.isEmpty() || (lastEnd != null && now.isAfter(lastEnd.plusMinutes(10)))
        if (todayFinished) {
            val tomorrow = today.plusDays(1)
            val tomState = buildForDate(tomorrow, isTomorrow = true, customMap = customMap, snap = snap)
            if (tomState.rows.isNotEmpty()) return tomState
        }
        return todayState
    }

    private fun buildForDate(
        date: LocalDate,
        isTomorrow: Boolean,
        customMap: Map<String, ru.mikkikss.myschool.data.CustomDaySchedule>,
        snap: ru.mikkikss.myschool.data.AppSnapshot?,
    ): WidgetDayState {
        val dateIso = DateUtils.formatIso(date)
        val now = LocalTime.now()
        val diaryDay = snap?.weekEvents.orEmpty()
            .filter { it.startAt.startsWith(dateIso) }
            .sortedBy { it.startAt }

        val custom = customMap[dateIso]
        if (custom != null && custom.lessons.isNotEmpty()) {
            val rows = custom.lessons.map { l ->
                val matched = PhotoScheduleParser.matchDiaryEvent(l, diaryDay)
                val hw = matched?.homework?.descriptions?.firstOrNull { it.isNotBlank() }
                val live = !isTomorrow && isTimeInRange(now, l.startTime, l.endTime)
                WidgetLessonRow(
                    number = l.number,
                    startTime = l.startTime,
                    endTime = l.endTime,
                    subject = l.subject,
                    room = l.room,
                    meta = hw ?: "${l.number} урок",
                    isLive = live,
                    isPhotoSource = true,
                )
            }
            return WidgetDayState(date = date, isTomorrow = isTomorrow, isPhotoSource = true, rows = rows)
        }

        val rows = diaryDay.mapIndexed { idx, ev ->
            val st = DateUtils.timeFromIso(ev.startAt)
            val en = DateUtils.timeFromIso(ev.finishAt)
            val hw = ev.homework?.descriptions?.firstOrNull { it.isNotBlank() }
            val live = !isTomorrow && isTimeInRange(now, st, en)
            WidgetLessonRow(
                number = idx + 1,
                startTime = st,
                endTime = en,
                subject = ev.subjectName ?: ev.title.orEmpty(),
                room = ev.roomNumber.orEmpty(),
                meta = hw ?: "${idx + 1} урок",
                isLive = live,
                isPhotoSource = false,
            )
        }
        return WidgetDayState(date = date, isTomorrow = isTomorrow, isPhotoSource = false, rows = rows)
    }

    private fun isTimeInRange(now: LocalTime, start: String, end: String): Boolean {
        val s = runCatching { LocalTime.parse(start.padStart(5, '0')) }.getOrNull() ?: return false
        val e = runCatching { LocalTime.parse(end.padStart(5, '0')) }.getOrNull() ?: return false
        return !now.isBefore(s) && !now.isAfter(e)
    }

    fun buildSubtitle(state: WidgetDayState): String {
        if (state.rows.isEmpty()) return "Уроков нет"
        if (state.isTomorrow) return "Завтра • ${state.rows.size} ур."

        val now = LocalTime.now()
        val live = state.rows.firstOrNull { it.isLive }
        if (live != null) {
            val roomLabel = PhotoScheduleParser.formatRoomLabel(live.room)
            val roomPart = if (roomLabel.isNotBlank()) " • $roomLabel" else ""
            return "Сейчас: ${live.subject}$roomPart"
        }

        val upcoming = state.rows.firstOrNull { row ->
            val st = runCatching { LocalTime.parse(row.startTime.padStart(5, '0')) }.getOrNull()
            st != null && st.isAfter(now)
        }
        if (upcoming != null) {
            val st = LocalTime.parse(upcoming.startTime.padStart(5, '0'))
            val mins = ChronoUnit.MINUTES.between(now, st).toInt()
            return if (mins in 1..120) "Через $mins мин: ${upcoming.subject}"
            else "Далее в ${upcoming.startTime}: ${upcoming.subject}"
        }
        return "Сегодня • ${state.rows.size} ур."
    }
}

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateOneWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "ru.mikkikss.myschool.widget.ACTION_REFRESH"

        fun refreshAll(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val mgr = AppWidgetManager.getInstance(appContext)
                val comp = ComponentName(appContext, ScheduleWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(comp)
                if (ids.isEmpty()) return
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_lessons_list)
                for (id in ids) {
                    updateOneWidget(appContext, mgr, id)
                }
            }
        }

        private fun updateOneWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val state = WidgetScheduleResolver.resolve(context)
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            val dayTitle = buildString {
                if (state.isTomorrow) append("Завтра • ")
                append(DateUtils.shortDay(state.date))
                append(", ")
                append(DateUtils.weekday(state.date).replaceFirstChar { it.uppercase() })
            }
            views.setTextViewText(R.id.widget_title, dayTitle)
            views.setTextViewText(R.id.widget_subtitle, WidgetScheduleResolver.buildSubtitle(state))
            views.setTextViewText(R.id.widget_source_badge, if (state.isPhotoSource) "По фото" else "Дневник")

            // Open app when tapping header or any list item
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                widgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_header, openPi)
            views.setPendingIntentTemplate(R.id.widget_lessons_list, openPi)

            // Refresh button
            val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                widgetId + 1000,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPi)

            // Bind RemoteViewsService for scrollable lesson list
            val svcIntent = Intent(context, ScheduleWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widget_lessons_list, svcIntent)
            views.setEmptyView(R.id.widget_lessons_list, R.id.widget_empty)

            mgr.updateAppWidget(widgetId, views)
        }
    }
}
