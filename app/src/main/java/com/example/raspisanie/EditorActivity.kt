package com.example.raspisanie

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class EditorActivity : Activity() {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT
    private val gold = Color.rgb(255, 214, 120)

    private lateinit var data: Sched.Data
    private lateinit var scroll: ScrollView
    private lateinit var box: LinearLayout

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(c: Int, r: Float): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(c)
        g.cornerRadius = r
        return g
    }

    private fun text(p: LinearLayout, s: String, size: Float, bold: Boolean, color: Int = Color.WHITE) {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, dp(4), 0, dp(4))
        p.addView(t)
    }

    private fun card(): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(16), dp(12), dp(16), dp(14))
        l.background = rounded(Color.argb(60, 255, 255, 255), dp(20).toFloat())
        val lp = LinearLayout.LayoutParams(MP, WC)
        lp.setMargins(0, 0, 0, dp(14))
        box.addView(l, lp)
        return l
    }

    private fun smallBtn(label: String, w: Int = WC, action: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.setTextColor(Color.WHITE)
        b.background = rounded(Color.argb(70, 255, 255, 255), dp(16).toFloat())
        b.setPadding(dp(10), 0, dp(10), 0)
        b.minimumWidth = 0
        b.minWidth = 0
        b.minimumHeight = dp(40)
        b.minHeight = dp(40)
        b.setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(w, WC)
        lp.setMargins(dp(4), dp(2), dp(4), dp(2))
        b.layoutParams = lp
        return b
    }

    private fun bigBtn(p: LinearLayout, label: String, action: () -> Unit) {
        val b = smallBtn(label, MP, action)
        b.minimumHeight = dp(48)
        b.minHeight = dp(48)
        p.addView(b)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = Color.rgb(11, 11, 26)
        window.navigationBarColor = Color.rgb(11, 11, 26)

        data = Sched.load(this)

        scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.rgb(11, 11, 26))
        scroll.isFillViewport = true
        box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(16), dp(24), dp(16), dp(32))
        scroll.addView(box, ViewGroup.LayoutParams(MP, WC))
        setContentView(scroll)

        render()
    }

    private fun render() {
        val y = scroll.scrollY
        box.removeAllViews()

        text(box, "Редактор расписания", 26f, true)
        text(box, "Сначала звонки, ниже — уроки по дням. Изменения применяются после «Сохранить».", 13f, false, Color.argb(200, 255, 255, 255))

        text(box, "Звонки", 22f, true)
        bellsCard("Понедельник", data.monBells)
        bellsCard("Вторник – Суббота", data.otherBells)

        text(box, "Уроки", 22f, true)
        for (d in Sched.dayOrder) lessonsCard(d)

        bigBtn(box, "Сохранить") { save() }
        bigBtn(box, "Сбросить всё к стандартному") {
            AlertDialog.Builder(this)
                .setMessage("Вернуть исходные звонки и уроки? Твои изменения пропадут.")
                .setPositiveButton("Сбросить") { _, _ ->
                    Sched.reset(this)
                    data = Sched.load(this)
                    ScheduleWidget().refresh(this)
                    setResult(RESULT_OK)
                    render()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
        bigBtn(box, "Назад без сохранения") { finish() }

        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun bellsCard(title: String, bells: MutableList<IntArray>) {
        val c = card()
        text(c, title, 18f, true, gold)
        bells.forEachIndexed { i, b ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL

            val n = TextView(this)
            n.text = "${i + 1}."
            n.setTextColor(Color.WHITE)
            n.textSize = 16f
            n.minWidth = dp(28)
            row.addView(n)

            row.addView(smallBtn(Sched.fmt(b[0])) { pickTime(b, 0) })
            val dash = TextView(this)
            dash.text = "–"
            dash.setTextColor(Color.WHITE)
            row.addView(dash)
            row.addView(smallBtn(Sched.fmt(b[1])) { pickTime(b, 1) })

            row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            row.addView(smallBtn("✕") {
                bells.removeAt(i)
                render()
            })
            c.addView(row, LinearLayout.LayoutParams(MP, WC))
        }
        c.addView(smallBtn("+ Добавить звонок", MP) {
            val st = if (bells.isEmpty()) 480 else bells.last()[1] + 5
            bells.add(intArrayOf(minOf(st, 23 * 60), minOf(st + 40, 23 * 60 + 59)))
            render()
        })
    }

    private fun pickTime(b: IntArray, which: Int) {
        val cur = b[which]
        TimePickerDialog(this, { _, h, m ->
            b[which] = h * 60 + m
            render()
        }, cur / 60, cur % 60, true).show()
    }

    private fun lessonsCard(d: Int) {
        val subj = data.days.getOrPut(d) { ArrayList() }
        val times = data.lessons(d)
        val c = card()
        text(c, Sched.dayNames[d] ?: "", 18f, true, gold)
        if (subj.isEmpty()) {
            text(c, "Нет уроков — день выходной", 13f, false, Color.argb(200, 255, 255, 255))
        }
        subj.forEachIndexed { i, name ->
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL

            val n = TextView(this)
            val t = times[i]
            n.text = "${i + 1}.\n${Sched.fmt(t.start)}"
            n.setTextColor(Color.argb(200, 255, 255, 255))
            n.textSize = 12f
            n.minWidth = dp(44)
            row.addView(n)

            val et = EditText(this)
            et.setText(name.name)
            et.setTextColor(Color.WHITE)
            et.setHintTextColor(Color.argb(120, 255, 255, 255))
            et.hint = "Название урока"
            et.textSize = 16f
            et.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            et.setSingleLine(true)
            et.addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    if (i < subj.size) subj[i].name = s?.toString() ?: ""
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            row.addView(et, LinearLayout.LayoutParams(0, WC, 1f))

            row.addView(smallBtn("✕") {
                subj.removeAt(i)
                render()
            })
            c.addView(row, LinearLayout.LayoutParams(MP, WC))
        }
        c.addView(smallBtn("+ Добавить урок", MP) {
            subj.add(Sched.L(""))
            render()
        })
    }

    private fun validate(): String? {
        val groups = listOf("Понедельник" to data.monBells, "Вторник – Суббота" to data.otherBells)
        for ((name, bells) in groups) {
            bells.forEachIndexed { i, b ->
                if (b[1] <= b[0]) return "Звонки ($name), урок ${i + 1}: конец должен быть позже начала"
                if (i > 0 && b[0] < bells[i - 1][1]) return "Звонки ($name): урок ${i + 1} начинается раньше конца предыдущего"
            }
        }
        for (d in Sched.dayOrder) {
            val subj = data.days[d] ?: continue
            subj.forEachIndexed { i, s ->
                if (s.name.trim().isEmpty()) return "${Sched.dayNames[d]}: пустое название у урока ${i + 1}"
            }
        }
        return null
    }

    private fun save() {
        val err = validate()
        if (err != null) {
            Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            return
        }
        for (d in Sched.dayOrder) {
            val subj = data.days[d] ?: continue
            for (l in subj) {
                l.name = l.name.trim()
            }
        }
        Sched.save(this, data)
        ScheduleWidget().refresh(this)
        Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show()
        setResult(RESULT_OK)
        finish()
    }
}
