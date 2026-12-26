package ru.mikkikss.myschool.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import ru.mikkikss.myschool.BuildConfig
import ru.mikkikss.myschool.MainActivity
import ru.mikkikss.myschool.R
import ru.mikkikss.myschool.data.DateUtils
import ru.mikkikss.myschool.data.DemoData
import ru.mikkikss.myschool.data.LocalStore
import ru.mikkikss.myschool.data.PhotoScheduleParser
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class LessonTiming { PASSED, LIVE, NEXT, UPCOMING }

data class WidgetLessonRow(
    val number: Int,
    val startTime: String,
    val endTime: String,
    val subject: String,
    val room: String,
    val timing: LessonTiming,
    val isControlWork: Boolean = false,
)

data class WidgetDayState(
    val date: LocalDate,
    val isTomorrow: Boolean,
    val rows: List<WidgetLessonRow>,
    val activeScrollIndex: Int,
    val leftStatus: String,
    val rightStatus: String,
    val isLiveNow: Boolean,
    val nextTickMillis: Long?,
)

object WidgetScheduleResolver {
    private val RU_LOCALE = Locale.forLanguageTag("ru-RU")

    /**
     * Capitalizes subject names and makes overly verbose official diary names readable
     * inside a compact 4x2 home screen widget without breaking short/normal names.
     */
    fun formatWidgetSubject(raw: String): String {
        val expanded = PhotoScheduleParser.expandAbbreviation(raw)
            .replace(Regex("\\s+"), " ")
            .trim()
        if (expanded.isBlank()) return ""
        val l = expanded.lowercase(RU_LOCALE)
        val concise = when {
            l.contains("английск") -> "Английский"
            l.contains("немецк") -> "Немецкий"
            l.contains("французск") -> "Французский"
            l.contains("испанск") -> "Испанский"
            l.contains("китайск") -> "Китайский"
            l.contains("государственный") && l.contains("татар") -> "Татарский"
            l.contains("родной") && l.contains("татар") -> "Родной (тат.)"
            l.contains("родная") && l.contains("литерат") -> "Родн. литер."
            l.contains("основы безопасности") -> "ОБЗР"
            l.contains("вероятность и статистик") -> "Вероятность"
            l.contains("физическая культура") -> "Физкультура"
            l.startsWith("труд (") || l == "технология" -> "Труд"
            l.contains("изобразительное искусств") -> "ИЗО"
            l.contains("разговоры о важном") -> "Разг. о важном"
            l.contains("финансовая грамотност") -> "Фин. грамотн."
            l.contains("индивидуальный проект") -> "Инд. проект"
            l.contains("пробный огэ") -> expanded.replace(Regex("(?iu)пробный\\s+"), "")
            l.contains("пробный егэ") -> expanded.replace(Regex("(?iu)пробный\\s+"), "")
            l.startsWith("иностранный язык") -> "Иностр. язык"
            l.contains("ин.яз / информат") -> "Ин.яз / Инф."
            else -> expanded
        }
        return concise.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(RU_LOCALE) else ch.toString()
        }
    }

    fun resolve(context: Context): WidgetDayState {
        val store = LocalStore(context)
        val session = store.getSession()
        val snap = when {
            session == null -> null
            session.isDemo -> DemoData.buildSnapshot(session.region)
            else -> store.loadSnapshot(session.regionId)
        }
        val customMap = store.loadCustomSchedules()

        val today = DateUtils.today()
        val todayState = buildForDate(today, isTomorrow = false, customMap = customMap, snap = snap)

        val now = LocalTime.now()
        val lastEnd = todayState.rows.mapNotNull { parseTime(it.endTime) }.maxOrNull()
        val todayFinished = todayState.rows.isEmpty() || (lastEnd != null && now.isAfter(lastEnd.plusMinutes(5)))
        if (todayFinished) {
            val tomorrow = today.plusDays(1)
            val tomState = buildForDate(tomorrow, isTomorrow = true, customMap = customMap, snap = snap)
            if (tomState.rows.isNotEmpty()) return tomState

            // On weekends (e.g. Saturday/Sunday) when today & tomorrow have no lessons, preview next school day
            if (todayState.rows.isEmpty()) {
                for (ahead in 2L..3L) {
                    val futureDate = today.plusDays(ahead)
                    val futureState = buildForDate(futureDate, isTomorrow = true, customMap = customMap, snap = snap)
                    if (futureState.rows.isNotEmpty()) return futureState
                }
            }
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
        val allSnapEvents = snap?.weekEvents.orEmpty() + snap?.upcomingEvents.orEmpty()
        val diaryDay = allSnapEvents
            .filter { it.startAt.startsWith(dateIso) }
            .distinctBy { "${it.id}_${it.startAt}" }
            .sortedBy { it.startAt }

        data class RawRow(
            val num: Int,
            val st: String,
            val en: String,
            val subj: String,
            val room: String,
            val isControl: Boolean,
        )

        val rawRows = run {
            val custom = customMap[dateIso]
            if (custom != null && custom.lessons.isNotEmpty()) {
                val matched = PhotoScheduleParser.matchDayLessons(custom.lessons, diaryDay)
                custom.lessons.mapIndexed { idx, l ->
                    RawRow(
                        num = l.number,
                        st = l.startTime,
                        en = l.endTime,
                        subj = formatWidgetSubject(l.subject),
                        room = PhotoScheduleParser.normalizeRoom(l.room),
                        isControl = matched.getOrNull(idx)?.controlWorkLabels?.isNotEmpty() == true,
                    )
                }
            } else {
                diaryDay.mapIndexed { idx, ev ->
                    RawRow(
                        num = idx + 1,
                        st = DateUtils.timeFromIso(ev.startAt),
                        en = DateUtils.timeFromIso(ev.finishAt),
                        subj = formatWidgetSubject(ev.subjectName ?: ev.title.orEmpty()),
                        room = PhotoScheduleParser.normalizeRoom(ev.roomNumber),
                        isControl = ev.controlWorkLabels.isNotEmpty(),
                    )
                }
            }
        }

        if (rawRows.isEmpty()) {
            val dayLabel = "${DateUtils.shortDay(date)}, ${DateUtils.weekday(date)}"
            return WidgetDayState(
                date = date,
                isTomorrow = isTomorrow,
                rows = emptyList(),
                activeScrollIndex = 0,
                leftStatus = dayLabel,
                rightStatus = "",
                isLiveNow = false,
                nextTickMillis = null,
            )
        }

        // Determine LIVE and NEXT indices
        var liveIdx = -1
        var nextIdx = -1
        if (!isTomorrow) {
            rawRows.forEachIndexed { idx, r ->
                val s = parseTime(r.st)
                val e = parseTime(r.en)
                if (s != null && e != null) {
                    if (!now.isBefore(s) && !now.isAfter(e)) {
                        liveIdx = idx
                    } else if (now.isBefore(s) && nextIdx == -1) {
                        nextIdx = idx
                    }
                }
            }
            if (liveIdx >= 0 && liveIdx + 1 < rawRows.size) {
                nextIdx = liveIdx + 1
            }
        } else {
            nextIdx = 0
        }

        val rows = rawRows.mapIndexed { idx, r ->
            val timing = when {
                isTomorrow -> if (idx == 0) LessonTiming.NEXT else LessonTiming.UPCOMING
                idx == liveIdx -> LessonTiming.LIVE
                idx == nextIdx -> LessonTiming.NEXT
                else -> {
                    val e = parseTime(r.en)
                    if (e != null && now.isAfter(e)) LessonTiming.PASSED else LessonTiming.UPCOMING
                }
            }
            WidgetLessonRow(
                number = r.num,
                startTime = r.st,
                endTime = r.en,
                subject = r.subj,
                room = r.room,
                timing = timing,
                isControlWork = r.isControl,
            )
        }

        val scrollIdx = when {
            liveIdx >= 0 -> liveIdx
            nextIdx >= 0 -> nextIdx
            else -> 0
        }

        val (leftText, rightText) = buildStatusPair(date, isTomorrow, rows, liveIdx, nextIdx, now)
        val nextTick = computeNextTickMillis(date, isTomorrow, rows, liveIdx, nextIdx)

        return WidgetDayState(
            date = date,
            isTomorrow = isTomorrow,
            rows = rows,
            activeScrollIndex = scrollIdx,
            leftStatus = leftText,
            rightStatus = rightText,
            isLiveNow = liveIdx >= 0,
            nextTickMillis = nextTick,
        )
    }

    private fun buildStatusPair(
        date: LocalDate,
        isTomorrow: Boolean,
        rows: List<WidgetLessonRow>,
        liveIdx: Int,
        nextIdx: Int,
        now: LocalTime,
    ): Pair<String, String> {
        if (isTomorrow) {
            val wd = DateUtils.weekday(date).replaceFirstChar { it.titlecase(RU_LOCALE) }
            val dayPrefix = if (DateUtils.daysBetweenToday(date) == 1) "Завтра, $wd" else "${DateUtils.shortDay(date)}, $wd"
            val firstTime = rows.firstOrNull()?.startTime?.takeIf { it.isNotBlank() }
            val right = buildString {
                append("${rows.size} ур.")
                if (firstTime != null) append(" • с $firstTime")
            }
            return dayPrefix to right
        }

        if (liveIdx >= 0) {
            val cur = rows[liveIdx]
            val end = parseTime(cur.endTime)
            val leftMins = end?.let { ChronoUnit.MINUTES.between(now, it).toInt().coerceAtLeast(1) }
            val leftStr = buildString {
                append("Сейчас: ${cur.subject}")
                if (leftMins != null) append(" • ${leftMins}м")
            }
            val rightStr = if (nextIdx in rows.indices) {
                "Далее: ${rows[nextIdx].subject}"
            } else {
                "Последний"
            }
            return leftStr to rightStr
        }

        if (nextIdx >= 0) {
            val nxt = rows[nextIdx]
            val st = parseTime(nxt.startTime)
            val mins = st?.let { ChronoUnit.MINUTES.between(now, it).toInt() }
            val leftStr = when {
                mins != null && mins in 1..90 -> "Через ${mins}м: ${nxt.subject}"
                nxt.startTime.isNotBlank() -> "В ${nxt.startTime}: ${nxt.subject}"
                else -> "Далее: ${nxt.subject}"
            }
            val after = rows.getOrNull(nextIdx + 1)
            val rightStr = if (after != null) "Затем: ${after.subject}" else "${rows.size} ур."
            return leftStr to rightStr
        }

        return DateUtils.shortDay(date) to "${rows.size} ур."
    }

    private fun computeNextTickMillis(
        date: LocalDate,
        isTomorrow: Boolean,
        rows: List<WidgetLessonRow>,
        liveIdx: Int,
        nextIdx: Int,
    ): Long? {
        val nowMs = System.currentTimeMillis()
        if (isTomorrow) {
            // Wake once at 07:00 tomorrow morning so the widget switches cleanly from "Завтра" to "Сегодня"
            val morningMs = LocalDateTime.of(date, LocalTime.of(7, 0))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            return morningMs.takeIf { it > nowMs + 60_000L }
        }
        val targetTime = when {
            liveIdx >= 0 -> parseTime(rows[liveIdx].endTime)?.plusMinutes(1)
            nextIdx >= 0 -> parseTime(rows[nextIdx].startTime)
            else -> null
        } ?: return null

        val targetMillis = LocalDateTime.of(date, targetTime)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val minTick = nowMs + 60_000L
        val maxTick = nowMs + 5 * 60_000L
        return targetMillis.coerceIn(minTick, maxTick)
    }

    private fun parseTime(raw: String): LocalTime? =
        runCatching { LocalTime.parse(raw.trim().padStart(5, '0')) }.getOrNull()
}

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateOneWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        @Suppress("DEPRECATION")
        appWidgetManager.notifyAppWidgetViewDataChanged(intArrayOf(appWidgetId), R.id.widget_lessons_list)
        updateOneWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "${BuildConfig.APPLICATION_ID}.widget.ACTION_REFRESH"
        const val EXTRA_WIDTH_DP = "width_dp"

        fun refreshAll(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val mgr = AppWidgetManager.getInstance(appContext)
                val comp = ComponentName(appContext, ScheduleWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(comp)
                if (ids.isEmpty()) return
                @Suppress("DEPRECATION")
                mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_lessons_list)
                for (id in ids) {
                    updateOneWidget(appContext, mgr, id)
                }
            }
        }

        private fun updateOneWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val state = WidgetScheduleResolver.resolve(context)
            val opts = mgr.getAppWidgetOptions(widgetId)
            val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val effectiveWidthDp = if (isLandscape) {
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
            } else {
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280)
            }
            val effectiveHeightDp = if (isLandscape) {
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
            } else {
                opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 140)
            }
            val isNarrow = effectiveWidthDp in 1..225
            val isVeryShort = effectiveHeightDp in 1..95

            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            // Responsive padding for landscape / tight 4x2 / tall 4x4
            val density = context.resources.displayMetrics.density
            val padH = ((if (isNarrow) 7 else 9) * density).toInt()
            val padV = ((if (isVeryShort) 5 else 8) * density).toInt()
            views.setViewPadding(R.id.widget_root, padH, padV, padH, padV)

            views.setTextViewText(R.id.widget_now_text, state.leftStatus)
            views.setTextColor(
                R.id.widget_now_text,
                android.graphics.Color.parseColor(if (state.isLiveNow) "#94B6FF" else "#7DD3C8"),
            )

            if (state.rightStatus.isNotBlank() && !isNarrow) {
                views.setViewVisibility(R.id.widget_next_text, View.VISIBLE)
                views.setTextViewText(R.id.widget_next_text, state.rightStatus)
            } else {
                views.setViewVisibility(R.id.widget_next_text, View.GONE)
            }

            // Open app directly when tapping anywhere on the widget
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context,
                widgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_status_bar, openPi)
            views.setOnClickPendingIntent(R.id.widget_empty, openPi)
            views.setPendingIntentTemplate(R.id.widget_lessons_list, openPi)

            // Bucket width so orientation/resize changes refresh the RemoteViewsFactory cleanly
            val widthBucket = when {
                isNarrow -> 200
                effectiveWidthDp >= 390 -> 400
                else -> 300
            }
            val svcIntent = Intent(context, ScheduleWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(EXTRA_WIDTH_DP, effectiveWidthDp)
                data = Uri.parse("myschool://widget/$widgetId/$widthBucket")
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.widget_lessons_list, svcIntent)
            views.setEmptyView(R.id.widget_lessons_list, R.id.widget_empty)
            views.setScrollPosition(R.id.widget_lessons_list, state.activeScrollIndex)

            mgr.updateAppWidget(widgetId, views)

            // Schedule lightweight next-bell update so "Сейчас / Далее" stays accurate
            state.nextTickMillis?.let { tickAt ->
                scheduleAutoTick(context, tickAt)
            }
        }

        private fun scheduleAutoTick(context: Context, triggerAtMillis: Long) {
            runCatching {
                val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
                val i = Intent(context, ScheduleWidgetProvider::class.java).apply { action = ACTION_REFRESH }
                val pi = PendingIntent.getBroadcast(
                    context,
                    7741,
                    i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarm.set(AlarmManager.RTC, triggerAtMillis, pi)
            }
        }
    }
}
