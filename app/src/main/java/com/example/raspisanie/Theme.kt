package com.example.raspisanie

import android.content.Context
import android.graphics.Color

// Цвета виджета: акцент, фон, карточки
object Theme {
    private const val PREF = "theme"

    val defAccent = Color.rgb(91, 214, 107)
    val defBg = Color.rgb(21, 23, 27)
    val defCard = Color.rgb(32, 35, 40)

    private fun sp(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun accent(c: Context): Int = sp(c).getInt("accent", defAccent)
    fun bg(c: Context): Int = sp(c).getInt("bg", defBg)
    fun card(c: Context): Int = sp(c).getInt("card", defCard)

    fun set(c: Context, key: String, value: Int) {
        sp(c).edit().putInt(key, value).apply()
    }

    fun reset(c: Context) {
        sp(c).edit().clear().apply()
    }
}
