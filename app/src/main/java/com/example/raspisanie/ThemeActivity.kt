package com.example.raspisanie

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

// Выбор цветов виджета
class ThemeActivity : Activity() {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rgb(hex: String): Int = Color.parseColor(hex)

    private val accents = intArrayOf(
        rgb("#5BD66B"), rgb("#D9F36B"), rgb("#4DA3FF"), rgb("#A78BFA"), rgb("#FF5C8A"),
        rgb("#FF9F43"), rgb("#FFD54A"), rgb("#2EE6D6"), rgb("#FF5252"), rgb("#FFFFFF")
    )
    private val backgrounds = intArrayOf(
        rgb("#15171B"), rgb("#000000"), rgb("#0E1726"), rgb("#1B1030"), rgb("#2A0F18"),
        rgb("#10201A"), rgb("#2B2B2B"), rgb("#3A3F47"), rgb("#1F2A44"), rgb("#FFFFFF")
    )
    private val cards = intArrayOf(
        rgb("#202328"), rgb("#111418"), rgb("#1B2433"), rgb("#2A1B45"), rgb("#3A1C26"),
        rgb("#18332B"), rgb("#3A3A3A"), rgb("#4A505A"), rgb("#2E3B5E"), rgb("#EDEDED")
    )

    private lateinit var box: LinearLayout

    private fun label(s: String, size: Float, bold: Boolean, color: Int = Color.WHITE) {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, dp(8), 0, dp(4))
        box.addView(t)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = Color.rgb(11, 11, 26)
        window.navigationBarColor = Color.rgb(11, 11, 26)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.rgb(11, 11, 26))
        box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(16), dp(24), dp(16), dp(32))
        scroll.addView(box, ViewGroup.LayoutParams(MP, WC))
        setContentView(scroll)

        label("Цвета виджета", 26f, true)
        label("Нажми на цвет или впиши свой в формате #RRGGBB. Применяется сразу.", 13f, false, Color.argb(200, 255, 255, 255))

        section("Акцент (надписи и таймеры)", "accent", accents)
        section("Фон виджета", "bg", backgrounds)
        section("Карточки", "card", cards)

        val reset = Button(this)
        reset.text = "Сбросить цвета"
        reset.isAllCaps = false
        reset.setTextColor(Color.WHITE)
        reset.setOnClickListener {
            Theme.reset(this)
            ScheduleWidget().refresh(this)
            Toast.makeText(this, "Цвета сброшены", Toast.LENGTH_SHORT).show()
        }
        box.addView(reset, LinearLayout.LayoutParams(MP, WC))
    }

    private fun section(title: String, key: String, colors: IntArray) {
        label(title, 18f, true, Color.rgb(255, 214, 120))

        val hs = HorizontalScrollView(this)
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (col in colors) {
            val v = View(this)
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(col)
            g.setStroke(dp(2), Color.argb(120, 255, 255, 255))
            v.background = g
            v.setOnClickListener { apply(key, col) }
            val lp = LinearLayout.LayoutParams(dp(44), dp(44))
            lp.setMargins(0, dp(4), dp(10), dp(4))
            row.addView(v, lp)
        }
        hs.addView(row)
        box.addView(hs, LinearLayout.LayoutParams(MP, WC))

        val line = LinearLayout(this)
        line.orientation = LinearLayout.HORIZONTAL
        val et = EditText(this)
        et.hint = "#RRGGBB"
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.argb(120, 255, 255, 255))
        et.setSingleLine(true)
        line.addView(et, LinearLayout.LayoutParams(0, WC, 1f))
        val ok = Button(this)
        ok.text = "ОК"
        ok.isAllCaps = false
        ok.setOnClickListener {
            try {
                var s = et.text.toString().trim()
                if (!s.startsWith("#")) s = "#$s"
                apply(key, Color.parseColor(s))
            } catch (e: Exception) {
                Toast.makeText(this, "Неверный цвет. Пример: #FF8800", Toast.LENGTH_SHORT).show()
            }
        }
        line.addView(ok, LinearLayout.LayoutParams(WC, WC))
        box.addView(line, LinearLayout.LayoutParams(MP, WC))
    }

    private fun apply(key: String, color: Int) {
        Theme.set(this, key, color)
        ScheduleWidget().refresh(this)
        Toast.makeText(this, "Применено", Toast.LENGTH_SHORT).show()
    }
}
