package com.example.raspisanie

import java.util.Calendar

/**
 * Что показывать на виджете прямо сейчас.
 * list — уроки показываемого дня, cur — номер идущего урока (или -1),
 * nextIdx — ближайший урок, afterToday — сегодня уже всё (показываем следующий учебный день).
 */
class DayState(
    val list: List<Sched.Item>,
    val cur: Int,
    val nextIdx: Int,
    val afterToday: Boolean,
    val todayHadSchool: Boolean,
    val addDays: Int,
    val dow: Int,
    val date: Calendar,
    val noSchool: Boolean
) {
    companion object {
        fun compute(data: Sched.Data): DayState {
            val cal = Calendar.getInstance()
            val day = cal.get(Calendar.DAY_OF_WEEK)
            val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

            var list: List<Sched.Item> = emptyList()
            var cur = -1
            var nextIdx = -1
            val school = data.isSchool(day)
            if (school) {
                list = data.lessons(day)
                cur = list.indexOfFirst { now >= it.start && now < it.end }
                nextIdx = list.indexOfFirst { it.start > now }
            }

            if (list.isEmpty() || (cur < 0 && nextIdx < 0)) {
                val nd = Sched.nextSchoolDay(data, day)
                if (nd == null) {
                    return DayState(emptyList(), -1, -1, true, school, 0, day, cal, true)
                }
                val d2 = Calendar.getInstance()
                d2.add(Calendar.DAY_OF_MONTH, nd.second)
                return DayState(data.lessons(nd.first), -1, 0, true, school, nd.second, nd.first, d2, false)
            }
            return DayState(list, cur, nextIdx, false, school, 0, day, cal, false)
        }
    }
}
