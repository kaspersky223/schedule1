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
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.io.File
import java.util.Calendar

class ScheduleWidget : AppWidgetProvider() {

    private var nextAt = 0L

    private val days = arrayOf(
        "", "Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота"
    )
    private val months = arrayOf(
        "янв.", "февр.", "марта", "апр.", "мая", "июня",
        "июля", "авг.", "сент.", "окт.", "нояб.", "дек."
    )

    private fun applyBg(c: Context, rv: RemoteViews, bg: Int) {
        val f = File(c.filesDir, "bg.png")
        val bmp = if (f.exists()) BitmapFactory.decodeFile(f.path) else null
        if (bmp != null) {
            rv.setImageViewBitmap(R.id.bgimg, bmp)
            rv.setViewVisibility(R.id.bgimg, View.VISIBLE)
            rv.setViewVisibility(R.id.bggrad, View.GONE)
        } else {
            rv.setViewVisibility(R.id.bgimg, View.GONE)
            rv.setViewVisibility(R.id.bggrad, View.VISIBLE)
            rv.setInt(R.id.bggrad, "setColorFilter", bg)
        }
    }

    private fun build(c: Context, id: Int): RemoteViews {
        val data = Sched.load(c)
        val ds = DayState.compute(data)
        val accent = Theme.accent(c)
        val bg = Theme.bg(c)
        val card = Theme.card(c)

        val nowMs = System.currentTimeMillis()
        val z = Calendar.getInstance()
        z.set(Calendar.HOUR_OF_DAY, 0)
        z.set(Calendar.MINUTE, 0)
        z.set(Calendar.SECOND, 0)
        z.set(Calendar.MILLISECOND, 0)
        val dayStart = z.timeInMillis

        val rv = RemoteViews(c.packageName, R.layout.widget)
        applyBg(c, rv, bg)
        rv.setInt(R.id.cardtop, "setColorFilter", card)
        rv.setInt(R.id.cardl, "setColorFilter", card)
        rv.setInt(R.id.cardr, "setColorFilter", card)
        for (t in intArrayOf(R.id.status, R.id.lhead, R.id.rhead, R.id.blabel)) rv.setTextColor(t, accent)

        // Шапка: день недели и дата
        val d = ds.date
        rv.setTextViewText(R.id.date, "${days[ds.dow]} · ${d.get(Calendar.DAY_OF_MONTH)} ${months[d.get(Calendar.MONTH)]}")

        // Прокручиваемый список уроков
        val si = Intent(c, LessonsService::class.java)
        si.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        si.data = Uri.parse(si.toUri(Intent.URI_INTENT_SCHEME))
        rv.setRemoteAdapter(R.id.list, si)

        val list = ds.list
        var status: String
        var subject: String
        var blabel: String
        var dur = "—"
        var target = -1

        if (ds.noSchool) {
            status = "РАСПИСАНИЕ ПУСТО"
            subject = "Добавь уроки в приложении"
            blabel = "ПЕРЕМЕН НЕТ"
        } else if (ds.cur >= 0) {
            val cur = list[ds.cur]
            status = "ИДЁТ СЕЙЧАС"
            subject = cur.subject
            target = cur.end
            if (ds.cur + 1 < list.size) {
                blabel = "ДО ПЕРЕМЕНЫ"
                dur = "%02d:00".format(maxOf(0, list[ds.cur + 1].start - cur.end))
            } else {
                blabel = "ДО КОНЦА УРОКОВ"
            }
        } else if (!ds.afterToday) {
            val next = list[ds.nextIdx]
            target = next.start
            blabel = "ДО УРОКА"
            if (ds.nextIdx > 0) {
                status = "ИДЁТ ПЕРЕМЕНА"
                subject = "Дальше: ${next.subject}"
                dur = "%02d:00".format(maxOf(0, next.start - list[ds.nextIdx - 1].end))
            } else {
                status = "ДО НАЧАЛА УРОКОВ"
                subject = next.subject
            }
        } else {
            status = if (ds.todayHadSchool) "УРОКИ ЗАКОНЧИЛИСЬ" else "СЕГОДНЯ ВЫХОДНОЙ"
            val dn = if (ds.addDays == 1) "Завтра" else days[ds.dow]
            subject = "$dn: ${list[0].subject}"
            blabel = "ПЕРЕМЕН НЕТ"
        }

        rv.setTextViewText(R.id.status, status)
        rv.setTextViewText(R.id.subject, subject)
        rv.setTextViewText(R.id.blabel, blabel)
        rv.setTextViewText(R.id.dur, dur)

        if (target >= 0) {
            // Живые таймеры мм:сс (идут сами, без обновлений)
            val boundary = dayStart + target * 60000L
            val base = SystemClock.elapsedRealtime() + (boundary - nowMs)
            for (cid in intArrayOf(R.id.chrono, R.id.chrono2)) {
                rv.setChronometerCountDown(cid, true)
                rv.setChronometer(cid, base, "%s", true)
                rv.setViewVisibility(cid, View.VISIBLE)
            }
            rv.setViewVisibility(R.id.more, View.VISIBLE)
            // Обновить виджет сразу после границы урока/перемены
            nextAt = boundary + 300
        } else {
            rv.setViewVisibility(R.id.chrono, View.GONE)
            rv.setViewVisibility(R.id.chrono2, View.GONE)
            rv.setViewVisibility(R.id.more, View.GONE)
            nextAt = nowMs + 30 * 60000L
        }

        // Прокрутить список к текущему уроку
        val focus = if (ds.cur >= 0) ds.cur else maxOf(ds.nextIdx, 0)
        rv.setScrollPosition(R.id.list, maxOf(0, focus - 1))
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
        for (id in ids) m.updateAppWidget(id, build(c, id))
        m.notifyAppWidgetViewDataChanged(ids, R.id.list)
        schedule(am, maxOf(nextAt, System.currentTimeMillis() + 1000), pi)
    }

    // Точный будильник, который будит устройство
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
