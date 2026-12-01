package com.example.raspisanie

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val t = TextView(this)
        t.text = "Расписание 9 Д\n\nДобавь виджет: долгое нажатие на главном экране → Виджеты → Расписание."
        t.textSize = 18f
        t.setPadding(48, 96, 48, 48)
        setContentView(t)
    }
}

class ScheduleWidget : AppWidgetProvider() {

    private class Item(val subject: String, val start: Int, val end: Int)

    // Звонки, 1 смена (минуты от полуночи)
    private val monBells = listOf(
        480 to 500, 505 to 545, 555 to 595, 600 to 640,
        650 to 690, 695 to 735, 740 to 780
    )
    private val otherBells = listOf(
        480 to 520, 525 to 565, 575 to 615, 620 to 660,
        670 to 710, 715 to 755, 760 to 800
    )

    // Расписание 9 Д по дням
    private val schedule = mapOf(
        Calendar.MONDAY to listOf("Классный час", "Труд", "Физкультура", "История Казахстана", "Алгебра", "Русская литература", "Информатика"),
        Calendar.TUESDAY to listOf("Геометрия", "Английский язык", "Қазақ тілі", "Всемирная история", "Биология", "Русский язык", "Химия"),
        Calendar.WEDNESDAY to listOf("Физика", "География", "Английский язык", "Русская литература", "Алгебра", "Қазақ тілі", "Основы права"),
        Calendar.THURSDAY to listOf("Геометрия", "История Казахстана", "Химия", "Қазақ тілі", "Русский язык", "Физкультура", "Биология"),
        Calendar.FRIDAY to listOf("География", "Физика", "Физкультура", "Русская литература", "Английский язык", "Қазақ тілі", "Алгебра")
    )

    private val dayNames = mapOf(
        Calendar.MONDAY to "Понедельник", Calendar.TUESDAY to "Вторник", Calendar.WEDNESDAY to "Среда",
        Calendar.THURSDAY to "Четверг", Calendar.FRIDAY to "Пятница"
    )

    private fun isSchool(d: Int) = schedule.containsKey(d)

    private fun lessons(d: Int): List<Item> {
        val bells = if (d == Calendar.MONDAY) monBells else otherBells
        return schedule[d]!!.mapIndexed { i, s -> Item(s, bells[i].first, bells[i].second) }
    }

    private fun fmt(m: Int) = "%d:%02d".format(m / 60, m % 60)

    private fun build(c: Context): RemoteViews {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        var list: List<Item> = emptyList()
        var idx = -1
        var label = ""
        if (isSchool(day)) {
            list = lessons(day)
            idx = list.indexOfFirst { it.end > now }
            if (idx >= 0) label = if (list[idx].start <= now) "Идёт сейчас" else "Сегодня"
        }
        if (idx < 0) {
            var d = day
            var add = 0
            do { d = d % 7 + 1; add++ } while (!isSchool(d))
            list = lessons(d)
            idx = 0
            label = if (add == 1) "Завтра" else dayNames[d] ?: ""
        }

        val next = list[idx]
        val rv = RemoteViews(c.packageName, R.layout.widget)
        rv.setTextViewText(R.id.title, next.subject)
        rv.setTextViewText(R.id.time, "${fmt(next.start)} – ${fmt(next.end)}")
        rv.setTextViewText(R.id.label, label)
        val rest = list.drop(idx + 1).take(3)
        val ids = intArrayOf(R.id.l1, R.id.l2, R.id.l3)
        for (i in 0..2) {
            val it = rest.getOrNull(i)
            rv.setTextViewText(ids[i], if (it != null) "${it.subject}  ${fmt(it.start)}" else "")
        }
        return rv
    }

    private fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val ids = m.getAppWidgetIds(ComponentName(c, ScheduleWidget::class.java))
        if (ids.isEmpty()) return
        for (id in ids) m.updateAppWidget(id, build(c))
        val i = Intent(c, ScheduleWidget::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        val pi = PendingIntent.getBroadcast(
            c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .set(AlarmManager.RTC, System.currentTimeMillis() + 60_000, pi)
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)
    override fun onEnabled(c: Context) = refresh(c)
}
