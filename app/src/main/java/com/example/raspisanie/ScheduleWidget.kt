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
    private val p = Paint(Paint.AN
