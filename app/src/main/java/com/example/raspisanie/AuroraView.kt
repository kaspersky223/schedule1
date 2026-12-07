package com.example.raspisanie

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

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
