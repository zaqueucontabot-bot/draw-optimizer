package com.drawoptimizer

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Toque: tirar o atraso do toque e melhorar a precisão do ponteiro.
 * - Velocidade do ponteiro (`settings system pointer_speed`, -7 a 7)
 * - Atraso de toque longo (`settings secure long_press_timeout`, ms)
 * - Animações de janela (`settings global *_animation_scale`)
 * Os valores originais são guardados na primeira alteração; "Reverter tudo"
 * repõe-nos. Tudo reversível.
 */
class TouchActivity : AppCompatActivity() {

    private val prefsName = "draw_optimizer_prefs"

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_touch)

        val speedLabel = findViewById<TextView>(R.id.touch_speed_label)
        val speedBar = findViewById<SeekBar>(R.id.touch_speed_bar)
        speedBar.max = 14
        Thread {
            val current = ShizukuShell.settingsGet("system", "pointer_speed")?.toIntOrNull() ?: 0
            runOnUiThread {
                speedBar.progress = current + 7
                speedLabel.text = getString(R.string.touch_speed, current)
            }
        }.start()
        speedBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                speedLabel.text = getString(R.string.touch_speed, progress - 7)
            }

            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {
                applySetting("system", "pointer_speed", (bar?.progress ?: 7) - 7)
            }
        })

        findViewById<Button>(R.id.btn_longpress_250).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applySetting("secure", "long_press_timeout", 250)
        }
        findViewById<Button>(R.id.btn_longpress_400).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applySetting("secure", "long_press_timeout", 400)
        }
        findViewById<Button>(R.id.btn_longpress_custom).also { AnimHelper.attachPress(it) }.setOnClickListener {
            val v = findViewById<EditText>(R.id.input_longpress).text.toString().trim().toIntOrNull()
            if (v != null && v in 100..1000) applySetting("secure", "long_press_timeout", v)
        }

        findViewById<Button>(R.id.btn_anim_off).also { AnimHelper.attachPress(it) }.setOnClickListener { setAnimations("0") }
        findViewById<Button>(R.id.btn_anim_on).also { AnimHelper.attachPress(it) }.setOnClickListener { setAnimations("1") }
        findViewById<Button>(R.id.btn_touch_revert).also { AnimHelper.attachPress(it) }.setOnClickListener { revertAll() }
    }

    private fun saveOriginal(namespace: String, key: String) {
        val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        val prefKey = "orig_${namespace}_$key"
        if (!prefs.contains(prefKey)) {
            val current = ShizukuShell.settingsGet(namespace, key)
            prefs.edit().putString(prefKey, current ?: "").apply()
        }
    }

    private fun applySetting(namespace: String, key: String, value: Int) {
        Thread {
            saveOriginal(namespace, key)
            val r = ShizukuShell.settingsPut(namespace, key, value.toString())
            runOnUiThread {
                val verdict = if (r.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, "$verdict — ${getString(R.string.touch_applied)}", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun setAnimations(scale: String) {
        Thread {
            for (key in listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")) {
                saveOriginal("global", key)
                ShizukuShell.settingsPut("global", key, scale)
            }
            runOnUiThread {
                Toast.makeText(this, getString(R.string.touch_applied), Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun revertAll() {
        Thread {
            val prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
            val keys = listOf(
                "system" to "pointer_speed",
                "secure" to "long_press_timeout",
                "global" to "window_animation_scale",
                "global" to "transition_animation_scale",
                "global" to "animator_duration_scale",
            )
            for ((ns, key) in keys) {
                val orig = prefs.getString("orig_${ns}_$key", null)
                if (!orig.isNullOrEmpty()) ShizukuShell.settingsPut(ns, key, orig)
            }
            runOnUiThread {
                Toast.makeText(this, getString(R.string.verdict_applied), Toast.LENGTH_LONG).show()
                recreate()
            }
        }.start()
    }
}
