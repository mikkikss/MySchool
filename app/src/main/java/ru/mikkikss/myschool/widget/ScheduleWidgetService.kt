package ru.mikkikss.myschool.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import ru.mikkikss.myschool.R

class ScheduleWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ScheduleWidgetFactory(applicationContext)
}

private class ScheduleWidgetFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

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

        views.setTextViewText(R.id.widget_item_start, row.startTime.ifBlank { "${row.number}" })
        views.setTextViewText(R.id.widget_item_end, row.endTime)
        views.setTextViewText(R.id.widget_item_subject, row.subject)
        views.setTextViewText(R.id.widget_item_meta, row.meta)

        if (row.room.isNotBlank()) {
            views.setViewVisibility(R.id.widget_item_room, View.VISIBLE)
            views.setTextViewText(R.id.widget_item_room, row.room)
        } else {
            views.setViewVisibility(R.id.widget_item_room, View.GONE)
        }

        val barColor = when {
            row.isLive -> Color.parseColor("#5C85FF")
            row.isPhotoSource -> Color.parseColor("#40C057")
            else -> Color.parseColor("#4A5164")
        }
        views.setInt(R.id.widget_item_bar, "setBackgroundColor", barColor)

        views.setOnClickFillInIntent(R.id.widget_item_root, Intent())
        return views
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = position.toLong()
    override fun hasStableIds(): Boolean = true
}
