package com.example.raspisanie

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.io.File
import java.util.Calendar

class ScheduleWidget : AppWidgetProvider() {

    private var nextAt = 0L

    private fun applyBg(c: Context, rv: RemoteViews) {
        val f = File(c.filesDir, "bg.png")
        val bmp = if (f.exists()) BitmapFactory.decodeFile(f.path) else null
        if (bmp != null) {
            rv.setImageViewBitmap(R.id.bgimg, bmp)
            rv.setViewVisibility(R.id.bgimg, View.VISIBLE)
            rv.setViewVisibility(R.id.bggrad, View.GONE)
        } else {
            rv.setViewVisibility(R.id.bgimg, View.GONE)
            rv.setViewVisibility(R.id.bggrad, View.VISIBLE)
        }
    }

    private fun build(c: Context): RemoteViews {
        val data = Sched.load(c)
        val cal = Calendar.getInstance()
        val nowMs = System.currentTimeMillis()
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val z = Calendar.getInstance()
        z.set(Calendar.HOUR_OF_DAY, 0)
        z.set(Calendar.MINUTE, 0)
        z.set(Calendar.SECOND, 0)
        z.set(Calendar.MILLISECOND, 0)
        val dayStart = z.timeInMillis

        var list: List<Sched.Item> = emptyList()
        var idx = -1
        var head = "СЛЕДУЮЩИЙ УРОК"
        var label = ""
        var target = -1
        var fmtText = ""

        if (data.isSchool(day)) {
            list = data.lessons(day)
            val cur = list.indexOfFirst { now >= it.start && now < it.end }
            if (cur >= 0) {
                idx = cur
                head = "СЕЙЧАС УРОК"
                target = list[cur].end
                fmtText = "Закончится через %s"
            } else {
                val nx = list.indexOfFirst { it.start > now }
                if (nx >= 0) {
                    idx = nx
                    target = list[nx].start
                    if (nx > 0) {
                        head = "СЕЙЧАС ПЕРЕМЕНА"
                        fmtText = "Урок начнётся через %s"
                    } else {
                        head = "СЛЕДУЮЩИЙ УРОК"
                        fmtText = "Начнётся через %s"
                    }
                }
            }
        }

        if (idx < 0) {
            val nd = Sched.nextSchoolDay(data, day)
            if (nd == null) {
                val rv = RemoteViews(c.packageName, R.layout.widget)
                rv.setTextViewText(R.id.head, "РАСПИСАНИЕ ПУСТО")
                rv.setTextViewText(R.id.title, "Добавь уроки в приложении")
                rv.setTextViewText(R.id.time, "")
                rv.setTextViewText(R.id.label, "")
                rv.setViewVisibility(R.id.label, View.GONE)
                rv.setViewVisibility(R.id.chrono, View.GONE)
                rv.setTextViewText(R.id.rest, "")
                applyBg(c, rv)
                nextAt = nowMs + 30 * 60000L
                return rv
            }
            list = data.lessons(nd.first)
            idx = 0
            head = "СЛЕДУЮЩИЙ УРОК"
            label = if (nd.second == 1) "Завтра" else Sched.dayNames[nd.first] ?: ""
        }

        val next = list[idx]
        val rv = RemoteViews(c.packageName, R.layout.widget)
        rv.setTextViewText(R.id.head, head)
        rv.setTextViewText(R.id.title, next.subject)
        rv.setTextViewText(R.id.time, "${Sched.fmt(next.start)} – ${Sched.fmt(next.end)}")

        if (target >= 0) {
            val boundary = dayStart + target * 60000L
            val remain = boundary - nowMs
            rv.setChronometerCountDown(R.id.chrono, true)
            rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + remain, fmtText, true)
            rv.setViewVisibility(R.id.chrono, View.VISIBLE)
            rv.setViewVisibility(R.id.label, View.GONE)
            nextAt = boundary + 300
        } else {
            rv.setTextViewText(R.id.label, label)
            rv.setViewVisibility(R.id.label, View.VISIBLE)
            rv.setViewVisibility(R.id.chrono, View.GONE)
            nextAt = nowMs + 30 * 60000L
        }

        val rest = list.drop(idx + 1)
        rv.setTextViewText(R.id.rest, rest.joinToString("\n") { "${it.subject}  ${Sched.fmt(it.start)}" })

        applyBg(c, rv)
        return rv
    }

    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val ids = m.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java))
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(c, ScheduleWidget::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        val pi = PendingIntent.getBroadcast(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (ids.isEmpty()) {
            am.cancel(pi)
            return
        }
        for (id in ids) m.updateAppWidget(id, build(c))
        schedule(am, maxOf(nextAt, System.currentTimeMillis() + 1000), pi)
    }

    private fun schedule(am: AlarmManager, at: Long, pi: PendingIntent) {
        val exact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED -> refresh(c)
            else -> super.onReceive(c, i)
        }
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)
    override fun onEnabled(c: Context) = refresh(c)
    override fun onDisabled(c: Context) {
        val i = Intent(c, ScheduleWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        val pi = PendingIntent.getBroadcast(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi)
    }
}
