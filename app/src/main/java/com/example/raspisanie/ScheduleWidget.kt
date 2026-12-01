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
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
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

// Анимированный фон: плавающие неоновые пятна
class AuroraView(c: Context) : View(c) {
    private val p = Paint().apply { isAntiAlias = true }
    private val cols = intArrayOf(
        Color.rgb(255, 77, 141), Color.rgb(124, 77, 255),
        Color.rgb(0, 229, 255), Color.rgb(255, 179, 0)
    )
    private val t0 = System.currentTimeMillis()

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        cv.drawColor(Color.rgb(11, 11, 26))
        val t = (System.currentTimeMillis() - t0) / 1000f
        for (i in cols.indices) {
            val a = t * (0.15f + 0.07f * i) + i * 1.7f
            val x = w * (0.5f + 0.45f * Math.cos(a.toDouble()).toFloat())
            val y = h * (0.5f + 0.45f * Math.sin((a * 1.3f).toDouble()).toFloat())
            val r = maxOf(w, h) * 0.55f
            val c = cols[i] and 0xFFFFFF
            p.shader = RadialGradient(x, y, r, (0x99 shl 24) or c, c, Shader.TileMode.CLAMP)
            cv.drawCircle(x, y, r, p)
        }
        postInvalidateOnAnimation()
    }
}

class MainActivity : Activity() {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun rounded(c: Int, r: Float): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c)
        g.cornerRadius = r
        return g
    }

    private fun tv(p: LinearLayout, text: String, size: Float, bold: Boolean, color: Int = Color.WHITE) {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, if (bold) 8 else 6, 0, 0)
        p.addView(t)
    }

    private fun card(box: LinearLayout): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(40, 28, 40, 32)
        l.background = rounded(Color.argb(60, 255, 255, 255), 48f)
        val lp = LinearLayout.LayoutParams(MP, WC)
        lp.setMargins(0, 0, 0, 32)
        box.addView(l, lp)
        return l
    }

    private fun btn(box: LinearLayout, text: String, action: () -> Unit) {
        val b = Button(this)
        b.text = text
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.background = rounded(Color.argb(70, 255, 255, 255), 48f)
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(MP, WC)
        lp.setMargins(0, 0, 0, 16)
        box.addView(b, lp)
    }

    private fun lessonsIn(p: LinearLayout, d: Int) {
        Sched.lessons(d).forEachIndexed { i, l ->
            tv(p, "${i + 1}. ${Sched.fmt(l.start)}–${Sched.fmt(l.end)}  ${l.subject}", 16f, false, Color.argb(235, 255, 255, 255))
        }
    }

    private fun pick(code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        startActivityForResult(i, code)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = Color.rgb(11, 11, 26)
        window.navigationBarColor = Color.rgb(11, 11, 26)

        val root = FrameLayout(this)
        val bgFile = File(filesDir, "app_bg.jpg")
        val photo = if (bgFile.exists()) BitmapFactory.decodeFile(bgFile.path) else null
        if (photo != null) {
            val iv = ImageView(this)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.setImageBitmap(photo)
            root.addView(iv, FrameLayout.LayoutParams(MP, MP))
            val dim = View(this)
            dim.setBackgroundColor(Color.argb(150, 0, 0, 0))
            root.addView(dim, FrameLayout.LayoutParams(MP, MP))
        } else {
            root.addView(AuroraView(this), FrameLayout.LayoutParams(MP, MP))
        }

        val scroll = ScrollView(this)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(40, 48, 40, 64)
        scroll.addView(box)
        root.addView(scroll, FrameLayout.LayoutParams(MP, MP))
        setContentView(root)

        tv(box, "Расписание 9 Д", 30f, true)
        tv(box, "Виджет: долгое нажатие на главном экране → Виджеты → Расписание", 13f, false, Color.argb(200, 255, 255, 255))
        tv(box, " ", 8f, false)

        btn(box, "Фото для фона виджета") { pick(1) }
        btn(box, "Сбросить фон виджета") {
            File(filesDir, "bg.png").delete()
            ScheduleWidget().refresh(this)
        }
        btn(box, "Фото для фона приложения") { pick(2) }
        btn(box, "Анимированный фон (убрать фото)") {
            File(filesDir, "app_bg.jpg").delete()
            recreate()
        }
        tv(box, " ", 8f, false)

        // Завтра (или ближайший учебный день)
        var d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        var add = 0
        do { d = d % 7 + 1; add++ } while (!Sched.isSchool(d))
        val head = if (add == 1) "Завтра" else "Ближайший учебный день"
        val c1 = card(box)
        tv(c1, "$head — ${Sched.dayNames[d]}", 20f, true, Color.rgb(255, 214, 120))
        lessonsIn(c1, d)

        tv(box, "Расписание на неделю", 22f, true)
        tv(box, " ", 6f, false)
        val days = listOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        for (dd in days) {
            val c = card(box)
            tv(c, Sched.dayNames[dd] ?: "", 18f, true, Color.rgb(255, 214, 120))
            lessonsIn(c, dd)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        try {
            if (requestCode == 1) {
                val bmp = crop(uri, 560, 240, true)
                FileOutputStream(File(filesDir, "bg.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                ScheduleWidget().refresh(this)
            } else if (requestCode == 2) {
                val bmp = crop(uri, 1080, 2160, false)
                FileOutputStream(File(filesDir, "app_bg.jpg")).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                recreate()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Не удалось загрузить фото", Toast.LENGTH_LONG).show()
        }
    }

    // Обрезка фото по центру под нужный размер (для виджета: скругление и затемнение)
    private fun crop(uri: Uri, w: Int, h: Int, widget: Boolean): Bitmap {
        val o = BitmapFactory.Options()
        o.inJustDecodeBounds = true
        contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (o.outWidth / s > 2000) s *= 2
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
        if (widget) {
            val path = Path()
            path.addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 40f, 40f, Path.Direction.CW)
            cv.clipPath(path)
        }
        val paint = Paint()
        paint.isAntiAlias = true
        cv.drawBitmap(src, m, paint)
        if (widget) cv.drawColor(Color.argb(102, 0, 0, 0))
        return out
    }
}

class ScheduleWidget : AppWidgetProvider() {

    private var nextAt = 0L

    private fun build(c: Context): RemoteViews {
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

        if (Sched.isSchool(day)) {
            list = Sched.lessons(day)
            val cur = list.indexOfFirst { now >= it.start && now < it.end }
            if (cur >= 0) {
                // Идёт урок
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
                        // Перемена
                        head = "СЕЙЧАС ПЕРЕМЕНА"
                        fmtText = "Урок начнётся через %s"
                    } else {
                        // До первого урока
                        head = "СЛЕДУЮЩИЙ УРОК"
                        fmtText = "Начнётся через %s"
                    }
                }
            }
        }

        if (idx < 0) {
            // Уроки закончились или выходной: показываем ближайший учебный день
            var d = day
            var add = 0
            do { d = d % 7 + 1; add++ } while (!Sched.isSchool(d))
            list = Sched.lessons(d)
            idx = 0
            head = "СЛЕДУЮЩИЙ УРОК"
            label = if (add == 1) "Завтра" else Sched.dayNames[d] ?: ""
        }

        val next = list[idx]
        val rv = RemoteViews(c.packageName, R.layout.widget)
        rv.setTextViewText(R.id.head, head)
        rv.setTextViewText(R.id.title, next.subject)
        rv.setTextViewText(R.id.time, "${Sched.fmt(next.start)} – ${Sched.fmt(next.end)}")

        if (target >= 0) {
            // Живой таймер обратного отсчёта (идёт сам, без обновлений)
            val boundary = dayStart + target * 60000L
            val remain = boundary - nowMs
            rv.setChronometerCountDown(R.id.chrono, true)
            rv.setChronometer(R.id.chrono, SystemClock.elapsedRealtime() + remain, fmtText, true)
            rv.setViewVisibility(R.id.chrono, View.VISIBLE)
            rv.setViewVisibility(R.id.label, View.GONE)
            nextAt = boundary + 1000
        } else {
            rv.setTextViewText(R.id.label, label)
            rv.setViewVisibility(R.id.label, View.VISIBLE)
            rv.setViewVisibility(R.id.chrono, View.GONE)
            nextAt = nowMs + 30 * 60000L
        }

        // Все оставшиеся уроки
        val rest = list.drop(idx + 1)
        rv.setTextViewText(R.id.rest, rest.joinToString("\n") { "${it.subject}  ${Sched.fmt(it.start)}" })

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
        val at = maxOf(nextAt, System.currentTimeMillis() + 2000)
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)
    override fun onEnabled(c: Context) = refresh(c)
}
