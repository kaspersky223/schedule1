package com.example.raspisanie

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

object Sched {
    class Item(val subject: String, val start: Int, val end: Int)

    // Звонки, 1 смена (минуты от полуночи)
    val monBells = listOf(
        480 to 500, 505 to 545, 555 to 595, 600 to 640,
        650 to 690, 695 to 735, 740 to 780
    )
    val otherBells = listOf(
        480 to 520, 525 to 565, 575 to 615, 620 to 660,
        670 to 710, 715 to 755, 760 to 800
    )

    // Расписание 9 Д по дням
    val schedule = mapOf(
        Calendar.MONDAY to listOf("Классный час", "Труд", "Физкультура", "История Казахстана", "Алгебра", "Русская литература", "Информатика"),
        Calendar.TUESDAY to listOf("Геометрия", "Английский язык", "Қазақ тілі", "Всемирная история", "Биология", "Русский язык", "Химия"),
        Calendar.WEDNESDAY to listOf("Физика", "География", "Английский язык", "Русская литература", "Алгебра", "Қазақ тілі", "Основы права"),
        Calendar.THURSDAY to listOf("Геометрия", "История Казахстана", "Химия", "Қазақ тілі", "Русский язык", "Физкультура", "Биология"),
        Calendar.FRIDAY to listOf("География", "Физика", "Физкультура", "Русская литература", "Английский язык", "Қазақ тілі", "Алгебра")
    )

    val dayNames = mapOf(
        Calendar.MONDAY to "Понедельник", Calendar.TUESDAY to "Вторник", Calendar.WEDNESDAY to "Среда",
        Calendar.THURSDAY to "Четверг", Calendar.FRIDAY to "Пятница"
    )

    fun isSchool(d: Int) = schedule.containsKey(d)

    fun lessons(d: Int): List<Item> {
        val bells = if (d == Calendar.MONDAY) monBells else otherBells
        return schedule[d]!!.mapIndexed { i, s -> Item(s, bells[i].first, bells[i].second) }
    }

    fun fmt(m: Int) = "%d:%02d".format(m / 60, m % 60)
}

class MainActivity : Activity() {

    private fun tv(box: LinearLayout, text: String, size: Float, bold: Boolean) {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, if (bold) 28 else 6, 0, 0)
        box.addView(t)
    }

    private fun day(box: LinearLayout, d: Int) {
        Sched.lessons(d).forEachIndexed { i, l ->
            tv(box, "${i + 1}. ${Sched.fmt(l.start)}–${Sched.fmt(l.end)}  ${l.subject}", 16f, false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(48, 64, 48, 64)
        scroll.addView(box)
        setContentView(scroll)

        tv(box, "Расписание 9 Д", 24f, true)
        tv(box, "Виджет: долгое нажатие на главном экране → Виджеты → Расписание", 13f, false)

        val pick = Button(this)
        pick.text = "Выбрать фото для фона виджета"
        pick.setOnClickListener {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*")
            startActivityForResult(i, 1)
        }
        val reset = Button(this)
        reset.text = "Сбросить фон"
        reset.setOnClickListener {
            File(filesDir, "bg.png").delete()
            ScheduleWidget().refresh(this)
        }
        box.addView(pick)
        box.addView(reset)

        // Завтра (или ближайший учебный день)
        var d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        var add = 0
        do { d = d % 7 + 1; add++ } while (!Sched.isSchool(d))
        val head = if (add == 1) "Завтра" else "Ближайший учебный день"
        tv(box, "$head — ${Sched.dayNames[d]}", 20f, true)
        day(box, d)

        // Неделя
        tv(box, "Расписание на неделю", 20f, true)
        val days = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        for (dd in days) {
            tv(box, Sched.dayNames[dd] ?: "", 18f, true)
            day(box, dd)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode == 1 && resultCode == RESULT_OK) {
            try {
                saveBg(uri)
                ScheduleWidget().refresh(this)
            } catch (e: Exception) {
                Toast.makeText(this, "Не удалось загрузить фото", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveBg(uri: Uri) {
        val w = 560
        val h = 240
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (o.outWidth / s > 1200) s *= 2
        val o2 = BitmapFactory.Options()
        o2.inSampleSize = s
        val src = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o2) }
            ?: throw Exception("decode")

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = Matrix()
        m.postScale(scale, scale)
        m.postTranslate((w - src.width * scale) / 2, (h - src.height * scale) / 2)
        val path = Path()
        path.addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 40f, 40f, Path.Direction.CW)
        cv.clipPath(path)
        cv.drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG))
        cv.drawColor(0x66000000)
        FileOutputStream(File(filesDir, "bg.png")).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

class ScheduleWidget : AppWidgetProvider() {

    private fun build(c: Context): RemoteViews {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_WEEK)
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        var list: List<Sched.Item> = emptyList()
        var idx = -1
        var label = ""
        if (Sched.isSchool(day)) {
            list = Sched.lessons(day)
            idx = list.indexOfFirst { it.end > now }
            if (idx >= 0) label = if (list[idx].start <= now) "Идёт сейчас" else "Сегодня"
        }
        if (idx < 0) {
            var d = day
            var add = 0
            do { d = d % 7 + 1; add++ } while (!Sched.isSchool(d))
            list = Sched.lessons(d)
            idx = 0
            label = if (add == 1) "Завтра" else Sched.dayNames[d] ?: ""
        }

        val next = list[idx]
        val rv = RemoteViews(c.packageName, R.layout.widget)
        rv.setTextViewText(R.id.title, next.subject)
        rv.setTextViewText(R.id.time, "${Sched.fmt(next.start)} – ${Sched.fmt(next.end)}")
        rv.setTextViewText(R.id.label, label)
        val rest = list.drop(idx + 1).take(3)
        val ids = intArrayOf(R.id.l1, R.id.l2, R.id.l3)
        for (i in 0..2) {
            val it = rest.getOrNull(i)
            rv.setTextViewText(ids[i], if (it != null) "${it.subject}  ${Sched.fmt(it.start)}" else "")
        }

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
        return rv
    }

    fun refresh(c: Context) {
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
