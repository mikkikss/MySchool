package ru.mikkikss.myschool.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ru.mikkikss.myschool.R

class ScheduleWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widthDp = intent.getIntExtra(ScheduleWidgetProvider.EXTRA_WIDTH_DP, 280)
        return ScheduleWidgetFactory(applicationContext, widthDp)
    }
}

private class ScheduleWidgetFactory(
    private val context: Context,
    private val widthDp: Int,
) : RemoteViewsService.RemoteViewsFactory {

    private val compactWidth: Boolean = widthDp in 1..225
    private val wideLayout: Boolean = widthDp >= 390
    private var items: List<WidgetLessonRow> = emptyList()

    override fun onCreate() {
        items = WidgetScheduleResolver.resolve(context).rows
    }

    override fun onDataSetChanged() {
        items = WidgetScheduleResolver.resolve(context).rows
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_lesson_item)
        val row = items.getOrNull(position) ?: return views

        val timeText = when {
            compactWidth -> row.startTime.ifBlank { "${row.number}" }
            row.startTime.isNotBlank() && row.endTime.isNotBlank() -> "${row.startTime}–${row.endTime}"
            row.startTime.isNotBlank() -> row.startTime
            else -> "${row.number} ур."
        }
        views.setTextViewText(R.id.widget_item_time, timeText)
        views.setTextViewText(R.id.widget_item_subject, row.subject)

        // Only show inline "Сейчас"/"Далее" pill on genuinely wide layouts with short room numbers,
        // so normal 4x2 widgets never squeeze the subject name to "а..."
        val canShowInlineTag = wideLayout && row.room.length <= 5

        when (row.timing) {
            LessonTiming.LIVE -> {
                views.setInt(R.id.widget_item_root, "setBackgroundResource", R.drawable.widget_item_bg_live)
                views.setInt(R.id.widget_item_bar, "setBackgroundColor", Color.parseColor("#5C85FF"))
                views.setTextColor(R.id.widget_item_time, Color.parseColor("#A8C4FF"))
                views.setTextColor(R.id.widget_item_subject, Color.parseColor("#FFFFFF"))
                when {
                    row.isControlWork -> {
                        views.setViewVisibility(R.id.widget_item_tag, View.VISIBLE)
                        views.setInt(R.id.widget_item_tag, "setBackgroundResource", R.drawable.widget_pill_next)
                        views.setTextViewText(R.id.widget_item_tag, "КР")
                        views.setTextColor(R.id.widget_item_tag, Color.parseColor("#FCD34D"))
                    }
                    canShowInlineTag -> {
                        views.setViewVisibility(R.id.widget_item_tag, View.VISIBLE)
                        views.setInt(R.id.widget_item_tag, "setBackgroundResource", R.drawable.widget_pill_blue)
                        views.setTextViewText(R.id.widget_item_tag, "Сейчас")
                        views.setTextColor(R.id.widget_item_tag, Color.parseColor("#B5CEFF"))
                    }
                    else -> views.setViewVisibility(R.id.widget_item_tag, View.GONE)
                }
            }
            LessonTiming.NEXT -> {
                views.setInt(R.id.widget_item_root, "setBackgroundResource", R.drawable.widget_item_bg_next)
                views.setInt(R.id.widget_item_bar, "setBackgroundColor", Color.parseColor("#38B2AC"))
                views.setTextColor(R.id.widget_item_time, Color.parseColor("#81E6D9"))
                views.setTextColor(R.id.widget_item_subject, Color.parseColor("#F4F6FB"))
                when {
                    row.isControlWork -> {
                        views.setViewVisibility(R.id.widget_item_tag, View.VISIBLE)
                        views.setInt(R.id.widget_item_tag, "setBackgroundResource", R.drawable.widget_pill_next)
                        views.setTextViewText(R.id.widget_item_tag, "КР")
                        views.setTextColor(R.id.widget_item_tag, Color.parseColor("#FCD34D"))
                    }
                    canShowInlineTag -> {
                        views.setViewVisibility(R.id.widget_item_tag, View.VISIBLE)
                        views.setInt(R.id.widget_item_tag, "setBackgroundResource", R.drawable.widget_pill_next)
                        views.setTextViewText(R.id.widget_item_tag, "Далее")
                        views.setTextColor(R.id.widget_item_tag, Color.parseColor("#81E6D9"))
                    }
                    else -> views.setViewVisibility(R.id.widget_item_tag, View.GONE)
                }
            }
            LessonTiming.PASSED -> {
                views.setInt(R.id.widget_item_root, "setBackgroundResource", R.drawable.widget_item_bg)
                views.setInt(R.id.widget_item_bar, "setBackgroundColor", Color.parseColor("#343A4A"))
                views.setTextColor(R.id.widget_item_time, Color.parseColor("#61697D"))
                views.setTextColor(R.id.widget_item_subject, Color.parseColor("#7A8296"))
                views.setViewVisibility(R.id.widget_item_tag, View.GONE)
            }
            LessonTiming.UPCOMING -> {
                views.setInt(R.id.widget_item_root, "setBackgroundResource", R.drawable.widget_item_bg)
                views.setInt(R.id.widget_item_bar, "setBackgroundColor", Color.parseColor(if (row.isControlWork) "#F5A623" else "#4F5870"))
                views.setTextColor(R.id.widget_item_time, Color.parseColor("#9AA3B8"))
                views.setTextColor(R.id.widget_item_subject, Color.parseColor("#EAEFF9"))
                if (row.isControlWork) {
                    views.setViewVisibility(R.id.widget_item_tag, View.VISIBLE)
                    views.setInt(R.id.widget_item_tag, "setBackgroundResource", R.drawable.widget_pill_next)
                    views.setTextViewText(R.id.widget_item_tag, "КР")
                    views.setTextColor(R.id.widget_item_tag, Color.parseColor("#FCD34D"))
                } else {
                    views.setViewVisibility(R.id.widget_item_tag, View.GONE)
                }
            }
        }

        if (row.room.isNotBlank()) {
            views.setViewVisibility(R.id.widget_item_room, View.VISIBLE)
            views.setTextViewText(R.id.widget_item_room, row.room)
            views.setTextColor(
                R.id.widget_item_room,
                Color.parseColor(if (row.timing == LessonTiming.PASSED) "#788094" else "#DCE2F2"),
            )
        } else {
            views.setViewVisibility(R.id.widget_item_room, View.GONE)
        }

        views.setOnClickFillInIntent(R.id.widget_item_root, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}
