package com.drawoptimizer

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Resolução / DPI do ecrã via Shizuku (`wm size` / `wm density`).
 * Valores predefinidos e personalizados; restaurar repõe o padrão.
 * Os valores originais são guardados na primeira alteração, para reverter.
 */
class ResolutionActivity : AppCompatActivity() {

    private lateinit var currentView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_resolution)
        currentView = findViewById(R.id.res_current)

        val presets = listOf(
            R.id.btn_res_720 to Pair("720x1280", "320"),
            R.id.btn_res_1080 to Pair("1080x1920", "420"),
            R.id.btn_res_1080w to Pair("1080x2400", "420"),
            R.id.btn_res_1440 to Pair("1440x2560", "560"),
        )
        for ((viewId, size) in presets) {
            findViewById<Button>(viewId).also { AnimHelper.attachPress(it) }.setOnClickListener { applyResolution(size.first, size.second) }
        }
        findViewById<Button>(R.id.btn_res_custom).also { AnimHelper.attachPress(it) }.setOnClickListener {
            val size = findViewById<EditText>(R.id.input_res_size).text.toString().trim()
            val density = findViewById<EditText>(R.id.input_res_density).text.toString().trim()
            if (size.matches(Regex("""\d+x\d+""")) && density.matches(Regex("""\d+"""))) {
                applyResolution(size, density)
            } else {
                Toast.makeText(this, "1080x2400 / 420", Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<Button>(R.id.btn_res_restore).also { AnimHelper.attachPress(it) }.setOnClickListener { restoreDefault() }

        refreshCurrent()
    }

    private fun currentSizeAndDensity(): Pair<String, String> {
        val sizeOut = ShizukuShell.run("wm size").output
        val densityOut = ShizukuShell.run("wm density").output
        val size = Regex("""(\d+x\d+)""").find(sizeOut)?.groupValues?.getOrNull(1) ?: "?"
        val density = Regex("""(\d+)""").find(densityOut)?.groupValues?.getOrNull(1) ?: "?"
        return size to density
    }

    private fun refreshCurrent() {
        Thread {
            val (size, density) = currentSizeAndDensity()
            runOnUiThread { currentView.text = getString(R.string.res_current, size, density) }
        }.start()
    }

    private fun saveOriginalIfNeeded() {
        val prefs = getSharedPreferences("draw_optimizer_prefs", MODE_PRIVATE)
        if (!prefs.contains("orig_size")) {
            val (size, density) = currentSizeAndDensity()
            prefs.edit().putString("orig_size", size).putString("orig_density", density).apply()
        }
    }

    private fun applyResolution(size: String, density: String) {
        Thread {
            saveOriginalIfNeeded()
            val r1 = ShizukuShell.run("wm size $size")
            val r2 = ShizukuShell.run("wm density $density")
            runOnUiThread {
                val verdict = if (r1.ok && r2.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, "$verdict — ${getString(R.string.res_applied)}", Toast.LENGTH_LONG).show()
                refreshCurrent()
            }
        }.start()
    }

    private fun restoreDefault() {
        Thread {
            val r1 = ShizukuShell.run("wm size reset")
            val r2 = ShizukuShell.run("wm density reset")
            runOnUiThread {
                val verdict = if (r1.ok && r2.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, verdict, Toast.LENGTH_LONG).show()
                refreshCurrent()
            }
        }.start()
    }
}
