package com.drawoptimizer

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Bateria: bateria adaptável e restrição de apps em 2º plano
 * (`cmd appops set RUN_IN_BACKGROUND`), tudo reversível.
 */
class BatteryActivity : AppCompatActivity() {

    private lateinit var stateView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_battery)
        stateView = findViewById(R.id.batt_state)

        findViewById<Button>(R.id.btn_batt_on).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applyAdaptive(true)
        }
        findViewById<Button>(R.id.btn_batt_off).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applyAdaptive(false)
        }
        findViewById<Button>(R.id.btn_bg_restrict).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applyBackground(packageInput(), ignore = true)
        }
        findViewById<Button>(R.id.btn_bg_allow).also { AnimHelper.attachPress(it) }.setOnClickListener {
            applyBackground(packageInput(), ignore = false)
        }
        findViewById<Button>(R.id.btn_bg_check).also { AnimHelper.attachPress(it) }.setOnClickListener { checkBackground() }
    }

    private fun packageInput(): String =
        findViewById<EditText>(R.id.input_batt_pkg).text.toString().trim()

    private fun applyAdaptive(on: Boolean) {
        Thread {
            val r = ShizukuShell.settingsPut("global", "adaptive_battery_management_enabled", if (on) "1" else "0")
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (r.ok) getString(if (on) R.string.batt_adaptive_on else R.string.batt_adaptive_off)
                    else getString(R.string.verdict_failed),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }.start()
    }

    private fun applyBackground(pkg: String, ignore: Boolean) {
        if (pkg.isEmpty()) return
        Thread {
            val mode = if (ignore) "ignore" else "allow"
            val r = ShizukuShell.run("cmd appops set --user 0 $pkg RUN_IN_BACKGROUND $mode")
            runOnUiThread {
                val verdict = if (r.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, "$verdict: $pkg", Toast.LENGTH_LONG).show()
                checkBackground()
            }
        }.start()
    }

    private fun checkBackground() {
        val pkg = packageInput()
        if (pkg.isEmpty()) return
        Thread {
            val r = ShizukuShell.run("cmd appops get $pkg RUN_IN_BACKGROUND")
            runOnUiThread {
                stateView.text = getString(R.string.batt_state, r.output.ifEmpty { "?" })
            }
        }.start()
    }
}
