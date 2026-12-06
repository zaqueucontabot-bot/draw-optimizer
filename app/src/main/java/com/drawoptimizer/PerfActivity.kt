package com.drawoptimizer

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Painel de desempenho ao vivo: gráficos que sobem e descem em
 * tempo real (estilo gráfico de ações), 1 amostra por segundo,
 * só enquanto a tela está visível. Inclui FPS (Choreographer) e
 * temperatura da bateria em tempo real. Dados 100% reais.
 */
class PerfActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var cpuChart: PerfChartView
    private lateinit var ramChart: PerfChartView
    private lateinit var battChart: PerfChartView
    private lateinit var tempChart: PerfChartView
    private lateinit var cpuValue: TextView
    private lateinit var ramValue: TextView
    private lateinit var battValue: TextView
    private lateinit var tempValue: TextView
    private lateinit var fpsValue: TextView
    private lateinit var battTempValue: TextView

    private var running = false
    private var frames = 0
    private var fps = 0
    private var lastFpsTime = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            frames++
            val now = System.currentTimeMillis()
            if (lastFpsTime == 0L) lastFpsTime = now
            if (now - lastFpsTime >= 1000) {
                fps = (frames * 1000 / (now - lastFpsTime)).toInt()
                frames = 0
                lastFpsTime = now
                fpsValue.text = getString(R.string.perf_fps_value, fps)
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            val s = PerfMonitor.sample(this@PerfActivity)
            if (s.cpuPct >= 0) {
                cpuChart.push(s.cpuPct)
                cpuValue.text = getString(R.string.perf_pct_value, s.cpuPct.toInt())
            }
            if (s.ramPct >= 0) {
                ramChart.push(s.ramPct)
                ramValue.text = getString(R.string.perf_pct_value, s.ramPct.toInt())
            }
            if (s.battPct >= 0) {
                battChart.push(s.battPct.toFloat())
                battValue.text = getString(R.string.perf_pct_value, s.battPct)
            }
            val temp = if (s.deviceTempC >= 0) s.deviceTempC else s.battTempC
            if (temp >= 0) {
                tempChart.push(temp)
                tempValue.text = getString(R.string.perf_temp_value, temp)
            }
            battTempValue.text = if (s.battTempC >= 0) {
                getString(R.string.batt_temp, s.battTempC)
            } else {
                getString(R.string.batt_temp_unknown)
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perf)
        cpuChart = findViewById(R.id.chart_cpu)
        ramChart = findViewById(R.id.chart_ram)
        battChart = findViewById(R.id.chart_batt)
        tempChart = findViewById(R.id.chart_temp)
        tempChart.maxValue = 60f
        cpuValue = findViewById(R.id.value_cpu)
        ramValue = findViewById(R.id.value_ram)
        battValue = findViewById(R.id.value_batt)
        tempValue = findViewById(R.id.value_temp)
        fpsValue = findViewById(R.id.value_fps)
        battTempValue = findViewById(R.id.value_batt_temp)
        // Amostra inicial para o gráfico não começar vazio.
        val first = PerfMonitor.sample(this)
        if (first.cpuPct >= 0) cpuChart.push(first.cpuPct)
        if (first.ramPct >= 0) ramChart.push(first.ramPct)

        findViewById<android.widget.LinearLayout>(R.id.perf_root).post {
            AnimHelper.enterStagger(findViewById(R.id.perf_root))
        }
    }

    override fun onResume() {
        super.onResume()
        running = true
        lastFpsTime = 0L
        frames = 0
        Choreographer.getInstance().postFrameCallback(frameCallback)
        handler.post(ticker)
    }

    override fun onPause() {
        running = false
        handler.removeCallbacks(ticker)
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onPause()
    }
}
