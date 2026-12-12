package com.example.raspisanie

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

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

    private fun lessonsIn(p: LinearLayout, data: Sched.Data, d: Int) {
        data.lessons(d).forEachIndexed { i, l ->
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

        btn(box, "✏️ Изменить расписание и звонки") {
            startActivityForResult(Intent(this, EditorActivity::class.java), 3)
        }
        btn(box, "Фото для фона виджета") { pick(1) }
        btn(box, "Сбросить фон виджета") {
            File(filesDir, "bg.png").delete()
            ScheduleWidget().refresh(this)
        }        btn(box, "🎨 Цвета виджета") {
            startActivity(Intent(this, ThemeActivity::class.java))
        }
        btn(box, "Фото для фона приложения") { pick(2) }
        btn(box, "Анимированный фон (убрать фото)") {
            File(filesDir, "app_bg.jpg").delete()
            recreate()
        }
        tv(box, " ", 8f, false)

        val data = Sched.load(this)

        val nd = Sched.nextSchoolDay(data, Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
        if (nd == null) {
            val c0 = card(box)
            tv(c0, "Расписание пусто. Нажми «Изменить расписание и звонки».", 16f, false)
        } else {
            val head = if (nd.second == 1) "Завтра" else "Ближайший учебный день"
            val c1 = card(box)
            tv(c1, "$head — ${Sched.dayNames[nd.first]}", 20f, true, Color.rgb(255, 214, 120))
            lessonsIn(c1, data, nd.first)
        }

        tv(box, "Расписание на неделю", 22f, true)
        tv(box, " ", 6f, false)
        for (dd in Sched.dayOrder) {
            if (!data.isSchool(dd)) continue
            val c = card(box)
            tv(c, Sched.dayNames[dd] ?: "", 18f, true, Color.rgb(255, 214, 120))
            lessonsIn(c, data, dd)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 3) {
            if (resultCode == RESULT_OK) recreate()
            return
        }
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
