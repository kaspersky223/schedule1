package com.example.raspisanie

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object Sched {
    // Урок в списке: название и кабинет
    class L(var name: String, var cab: String = "")

    class Item(val subject: String, val cab: String, val start: Int, val end: Int)

    class Data(
        val monBells: MutableList<IntArray>,
        val otherBells: MutableList<IntArray>,
        val days: MutableMap<Int, MutableList<L>>
    ) {
        fun bells(d: Int): MutableList<IntArray> =
            if (d == Calendar.MONDAY) monBells else otherBells

        fun isSchool(d: Int): Boolean = !days[d].isNullOrEmpty()

        fun lessons(d: Int): List<Item> {
            val subj = days[d] ?: return emptyList()
            val b = bells(d)
            val out = ArrayList<Item>()
            var prevEnd = 480 - 5
            for (i in subj.indices) {
                val st: Int
                val en: Int
                if (i < b.size) {
                    st = b[i][0]
                    en = b[i][1]
                } else {
                    st = prevEnd + 5
                    en = st + 40
                }
                out.add(Item(subj[i].name, subj[i].cab, st, en))
                prevEnd = en
            }
            return out
        }
    }

    val dayOrder = listOf(
        Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
        Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY
    )

    val dayNames = mapOf(
        Calendar.MONDAY to "Понедельник", Calendar.TUESDAY to "Вторник", Calendar.WEDNESDAY to "Среда",
        Calendar.THURSDAY to "Четверг", Calendar.FRIDAY to "Пятница", Calendar.SATURDAY to "Суббота"
    )

    fun fmt(m: Int) = "%d:%02d".format(m / 60, m % 60)

    fun nextSchoolDay(data: Data, from: Int): Pair<Int, Int>? {
        for (add in 1..7) {
            val d = (from - 1 + add) % 7 + 1
            if (data.isSchool(d)) return Pair(d, add)
        }
        return null
    }

    fun defaults(): Data {
        fun b(vararg p: Pair<Int, Int>): MutableList<IntArray> =
            p.map { intArrayOf(it.first, it.second) }.toMutableList()

        fun ls(vararg n: String): MutableList<L> = n.map { L(it) }.toMutableList()

        val days = HashMap<Int, MutableList<L>>()
        days[Calendar.MONDAY] = ls("Классный час", "Труд", "Физкультура", "История Казахстана", "Алгебра", "Русская литература", "Информатика")
        days[Calendar.TUESDAY] = ls("Геометрия", "Английский язык", "Қазақ тілі", "Всемирная история", "Биология", "Русский язык", "Химия")
        days[Calendar.WEDNESDAY] = ls("Физика", "География", "Английский язык", "Русская литература", "Алгебра", "Қазақ тілі", "Основы права")
        days[Calendar.THURSDAY] = ls("Геометрия", "История Казахстана", "Химия", "Қазақ тілі", "Русский язык", "Физкультура", "Биология")
        days[Calendar.FRIDAY] = ls("География", "Физика", "Физкультура", "Русская литература", "Английский язык", "Қазақ тілі", "Алгебра")

        return Data(
            b(480 to 500, 505 to 545, 555 to 595, 600 to 640, 650 to 690, 695 to 735, 740 to 780),
            b(480 to 520, 525 to 565, 575 to 615, 620 to 660, 670 to 710, 715 to 755, 760 to 800),
            days
        )
    }

    private const val PREF = "sched"
    private const val KEY = "data"

    fun load(c: Context): Data {
        val s = c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return defaults()
        return try {
            parse(s)
        } catch (e: Exception) {
            defaults()
        }
    }

    fun save(c: Context, d: Data) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, toJson(d)).apply()
    }

    fun reset(c: Context) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(KEY).apply()
    }

    private fun parse(s: String): Data {
        val o = JSONObject(s)
        fun bells(a: JSONArray): MutableList<IntArray> {
            val l = ArrayList<IntArray>()
            for (i in 0 until a.length()) {
                val p = a.getJSONArray(i)
                l.add(intArrayOf(p.getInt(0), p.getInt(1)))
            }
            return l
        }
        val days = HashMap<Int, MutableList<L>>()
        val dj = o.getJSONObject("days")
        for (k in dj.keys()) {
            val a = dj.getJSONArray(k)
            val l = ArrayList<L>()
            for (i in 0 until a.length()) {
                val e = a.get(i)
                if (e is JSONObject) l.add(L(e.optString("n", ""), e.optString("c", "")))
                else l.add(L(e.toString(), ""))
            }
            days[k.toInt()] = l
        }
        return Data(bells(o.getJSONArray("monBells")), bells(o.getJSONArray("otherBells")), days)
    }

    private fun toJson(d: Data): String {
        fun b(l: List<IntArray>): JSONArray {
            val a = JSONArray()
            for (p in l) a.put(JSONArray().put(p[0]).put(p[1]))
            return a
        }
        val o = JSONObject()
        o.put("monBells", b(d.monBells))
        o.put("otherBells", b(d.otherBells))
        val dj = JSONObject()
        for ((k, v) in d.days) {
            val a = JSONArray()
            for (s in v) a.put(JSONObject().put("n", s.name).put("c", s.cab))
            dj.put(k.toString(), a)
        }
        o.put("days", dj)
        return o.toString()
    }
}
