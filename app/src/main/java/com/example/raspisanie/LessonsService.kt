package com.example.raspisanie

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import android.widget.RemoteViewsService

// Прокручиваемый список уроков внутри виджета
class LessonsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    private class Factory(val c: Context) : RemoteViewsFactory {
        private var st: DayState? = null
        private var accent = Theme.defAccent

        override fun onCreate() {}

        override fun onDataSetChanged() {
            st = DayState.compute(Sched.load(c))
            accent = Theme.accent(c)
        }

        override fun onDestroy() {}

        override fun getCount(): Int = st?.list?.size ?: 0

        override fun getViewAt(i: Int): RemoteViews {
            val rv = RemoteViews(c.packageName, R.layout.item_lesson)
            val s = st ?: return rv
            if (i >= s.list.size) return rv
            val l = s.list[i]
            val on = !s.afterToday && i == (if (s.cur >= 0) s.cur else s.nextIdx)
            val dim = Color.argb(120, 255, 255, 255)

            rv.setTextViewText(R.id.iname, l.subject)
            rv.setTextViewText(R.id.itime, "${Sched.fmt(l.start)}–${Sched.fmt(l.end)}")
            rv.setTextColor(R.id.iname, if (on) Color.WHITE else Color.argb(190, 255, 255, 255))
            rv.setTextColor(R.id.itime, if (on) accent else dim)
            rv.setInt(R.id.ibar, "setBackgroundColor", if (on) accent else Color.argb(70, 255, 255, 255))
            val tag = if (!on) "" else if (s.cur >= 0) "сейчас" else "дальше"
            rv.setTextViewText(R.id.istate, tag)
            rv.setTextColor(R.id.istate, accent)
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = true
    }
}
