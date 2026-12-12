package com.example.raspisanie

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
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

    private val ROW = intArrayOf(R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6, R.id.row7)
    private val NUM = intArrayOf(R.id.n0, R.id.n1, R.id.n2, R.id.n3, R.id.n4, R.id.n5, R.id.n6, R.id.n7)
    private val NAME = intArrayOf(R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5, R.id.s6, R.id.s7)
    private val TIME = intArrayOf(R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5, R.id.t6, R.id.t7)

    private val months = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    private fun plural(n: Int): String {
        val m10 = n % 10
        val m100 = n % 100
        val w = if (m100 in 11..14) "уроков" else if (m10 == 1) "урок" else if (m10 in 2..4) "урока" else "уроков"
        return "$n $w"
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

        val rv = RemoteViews(c.packageName, R.layout.widget)
        applyBg(c, rv)

        var list: List<Sched.Item> = emptyList()
        var cur = -1
        var nextIdx = -1
        var afterToday = false
        var title = "Сегодня"
        val shownDate = Calendar.getInstance()

        if (data.isSchool(day)) {
            list = data.lessons(day)
            cur = list.indexOfFirst { now >= it.start && now < it.end }
            nextIdx = list.indexOfFirst { it.start > now }
        }

        if (list.isEmpty() || (cur < 0 && nextIdx < 0)) {
            val nd = Sched.nextSchoolDay(data, day)
            if (nd == null) {
                rv.setTextViewText(R.id.daytitle, "Сегодня")
                rv.setTextViewText(R.id.date, "${shownDate.get(Calendar.DAY_OF_MONTH)} ${months[shownDate.get(Calendar.MONTH)]}")
                rv.setViewVisibility(R.id.chrono, View.GONE)
                rv.setViewVisibility(R.id.status, View.VISIBLE)
                rv.setTextViewText(R.id.status, "РАСПИСАНИЕ ПУСТО")
                rv.setTextViewText(R.id.head, "")
                rv.setTextViewText(R.id.subject, "Добавь уроки в приложении")
                rv.setProgressBar(R.id.progress, 100, 0, false)
                rv.setTextViewText(R.id.count, "")
                for (r in ROW) rv.setViewVisibility(r, View.GONE)
                nextAt = nowMs + 30 * 60000L
                return rv
            }
            afterToday = true
            list = data.lessons(nd.first)
            title = if (nd.second == 1) "Завтра" else (Sched.dayNames[nd.first] ?: "")
            shownDate.add(Calendar.DAY_OF_MONTH, nd.second)
            cur = -1
            nextIdx = 0
        }

        rv.setTextViewText(R.id.daytitle, title)
        rv.setTextViewText(R.id.date, "${shownDate.get(Calendar.DAY_OF_MONTH)} ${months[shownDate.get(Calendar.MONTH)]}")

        val focus: Sched.Item
        var hl = -1
        var progress = 0
        var target = -1
        var fmtText = ""
        var head = ""
        var statusText = ""

        if (cur >= 0) {
            focus = list[cur]
            hl = cur
            head = "СЕЙЧАС"
            target = focus.end
            fmtText = "ОСТАЛОСЬ %s"
            progress = ((now - focus.start) * 100) / maxOf(1, focus.end - focus.start)
        } else if (!afterToday) {
            focus = list[nextIdx]
            hl = nextIdx
            target = focus.start
            if (nextIdx > 0) {
                head = "ПЕРЕМЕНА · ДАЛЬШЕ"
                fmtText = "ДО УРОКА %s"
                val prevEnd = list[nextIdx - 1].end
                progress = ((now - prevEnd) * 100) / maxOf(1, focus.start - prevEnd)
            } else {
                head = "ПЕРВЫЙ УРОК"
                fmtText = "ДО НАЧАЛА %s"
            }
        } else {
            focus = list[0]
            head = "ПЕРВЫЙ УРОК"
            statusText = if (data.isSchool(day)) "УРОКИ ЗАКОНЧИЛИСЬ" else "СЕГОДНЯ ВЫХОДНОЙ"
        }

        rv.setTextViewText(R.id.head, head)
        rv.setTextViewText(R.id.subject, focus.subject)
        rv.setProgressBar(R.id.progress, 100, progress.coerceIn(0, 100), false)
        rv.setTextViewText(R.id.count, plural(list.size))

        if (target >= 0) {
            val boundary = dayStart + target * 60000L
            val remain = boundary - nowMs
            rv.setChronometerCountDown(R.id.chrono, true)
            rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + remain, fmtText, true)
            rv.setViewVisibility(R.id.chrono, View.VISIBLE)
            rv.setViewVisibility(R.id.status, View.GONE)
            nextAt = minOf(boundary + 300, nowMs + 5 * 60000L)
        } else {
            rv.setTextViewText(R.id.status, statusText)
            rv.setViewVisibility(R.id.status, View.VISIBLE)
            rv.setViewVisibility(R.id.chrono, View.GONE)
            nextAt = nowMs + 30 * 60000L
        }

        val dim = Color.argb(110, 255, 255, 255)
        val lime = Color.rgb(217, 243, 107)
        for (i in ROW.indices) {
            if (i < list.size) {
                val l = list[i]
                val on = i == hl
                rv.setViewVisibility(ROW[i], View.VISIBLE)
                rv.setTextViewText(NUM[i], "%02d".format(i + 1))
                rv.setTextViewText(NAME[i], l.subject)
                rv.setTextViewText(TIME[i], Sched.fmt(l.start))
                rv.setTextColor(NUM[i], if (on) Color.WHITE else dim)
                rv.setTextColor(NAME[i], if (on) Color.WHITE else dim)
                rv.setTextColor(TIME[i], if (on) lime else dim)
                rv.setInt(ROW[i], "setBackgroundResource", if (on) R.drawable.row_hl else 0)
            } else {
                rv.setViewVisibility(ROW[i], View.GONE)
            }
        }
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
