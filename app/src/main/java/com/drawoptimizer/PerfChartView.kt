package com.drawoptimizer

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View

/**
 * Gráfico ao vivo estilo gráfico de ações: linha que sobe e desce
 * com área preenchida em degradê, últimas 60 amostras.
 * Sem dependências novas — só Canvas. Leve: redesenha só quando
 * há uma amostra nova (push()).
 */
class PerfChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var lineColor: Int = Color.parseColor("#FFFFFF")
        set(value) {
            field = value
            linePaint.color = value
            dotPaint.color = value
            invalidate()
        }

    /** Valor máximo da escala (100 para %, 60 para °C, etc.). */
    var maxValue: Float = 100f

    private val samples = ArrayDeque<Float>()
    private val maxSamples = 60

    private val linePaint = Paint().apply {
        color = lineColor
        strokeWidth = 3f
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint().apply {
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    private val gridPaint = Paint().apply {
        color = Color.parseColor("#33FFFFFF")
        strokeWidth = 1f
        isAntiAlias = true
    }
    private val dotPaint = Paint().apply {
        color = lineColor
        isAntiAlias = true
    }

    /** Adiciona uma amostra (ignora valores negativos = indisponível). */
    fun push(value: Float) {
        if (value < 0) return
        samples.addLast(value)
        while (samples.size > maxSamples) samples.removeFirst()
        invalidate()
    }

    fun clear() {
        samples.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        // Grelha: 3 linhas horizontais.
        val padTop = 8f
        val padBottom = 8f
        val chartH = h - padTop - padBottom
        for (i in 1..3) {
            val y = padTop + chartH * i / 4f
            canvas.drawLine(0f, y, w, y, gridPaint)
        }
        if (samples.size < 2) return

        val stepX = w / (maxSamples - 1)
        val startX = w - stepX * (samples.size - 1)
        val linePath = Path()
        val fillPath = Path()
        var first = true
        var lastX = 0f
        var lastY = 0f
        samples.forEachIndexed { index, value ->
            val x = startX + index * stepX
            val norm = (value / maxValue).coerceIn(0f, 1f)
            val y = padTop + chartH * (1f - norm)
            if (first) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
                first = false
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        fillPath.lineTo(lastX, h)
        fillPath.close()
        fillPaint.shader = LinearGradient(
            0f, padTop, 0f, h,
            Color.argb(110, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor)),
            Color.argb(0, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor)),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)
        canvas.drawCircle(lastX, lastY, 5f, dotPaint)
    }
}
