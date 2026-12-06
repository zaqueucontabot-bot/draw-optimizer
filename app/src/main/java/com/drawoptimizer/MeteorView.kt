package com.drawoptimizer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * Fundo animado: meteoros/estrelas cadentes a cair em diagonal.
 *
 * Subtil de propósito: pouca opacidade, traços finos, por trás dos
 * cartões — nunca tapa texto nem botões. Leve para a bateria: ~30 fps,
 * só anima enquanto a View está visível (onAttachedToWindow) e para
 * quando sai do ecrã. Desliga-se nas definições (prefs "meteor_bg").
 */
class MeteorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private data class Meteor(
        var x: Float,
        var y: Float,
        var len: Float,
        var speed: Float,
    )

    private val random = Random(System.currentTimeMillis())
    private val meteors = mutableListOf<Meteor>()
    private val streakPaint = Paint().apply {
        color = Color.parseColor("#FFFFFF")
        alpha = 55
        strokeWidth = 2.5f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }
    private val headPaint = Paint().apply {
        color = Color.parseColor("#FFFFFF")
        alpha = 90
        isAntiAlias = true
    }

    private var running = false
    private val frame = object : Runnable {
        override fun run() {
            if (!running) return
            update()
            invalidate()
            postDelayed(this, 33)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!isEnabled(context)) {
            visibility = View.GONE
            return
        }
        visibility = View.VISIBLE
        if (width > 0 && height > 0 && meteors.isEmpty()) seed()
        running = true
        post(frame)
    }

    override fun onDetachedFromWindow() {
        running = false
        removeCallbacks(frame)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) seed()
    }

    private fun seed() {
        if (meteors.isNotEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        repeat(10) {
            meteors.add(
                Meteor(
                    x = random.nextFloat() * (w + 200f),
                    y = random.nextFloat() * h,
                    len = 50f + random.nextFloat() * 90f,
                    speed = 3f + random.nextFloat() * 5f,
                ),
            )
        }
    }

    private fun update() {
        val w = width.toFloat()
        val h = height.toFloat()
        for (m in meteors) {
            m.x += m.speed * 0.55f
            m.y += m.speed
            if (m.y - m.len > h || m.x - m.len > w) {
                m.x = random.nextFloat() * w
                m.y = -m.len - random.nextFloat() * 200f
                m.len = 50f + random.nextFloat() * 90f
                m.speed = 3f + random.nextFloat() * 5f
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (m in meteors) {
            val tailX = m.x - m.len * 0.55f
            val tailY = m.y - m.len
            canvas.drawLine(tailX, tailY, m.x, m.y, streakPaint)
            canvas.drawCircle(m.x, m.y, 3f, headPaint)
        }
    }

    companion object {
        private const val PREFS = "draw_optimizer_prefs"
        private const val KEY_METEOR = "meteor_bg"

        /** Fundo animado ligado por defeito; desliga-se nas definições. */
        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_METEOR, true)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_METEOR, enabled).apply()
        }
    }
}
