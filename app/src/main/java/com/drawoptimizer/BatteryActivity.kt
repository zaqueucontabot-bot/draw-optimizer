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
        findViewById<Button>(R.id.btn_info).also { AnimHelper.attachPress(it) }.setOnClickListener { ExplainDialog.show(this, R.string.batt_title, R.string.explain_section_battery) }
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
        refreshDetails()
    }

    /** Detalhes reais da bateria: nivel, estado, saude, temperatura, voltagem,
     *  corrente, capacidade, fonte de carga e ciclos (dumpsys, se disponivel). */
    private fun refreshDetails() {
        Thread {
            val batt = PerfMonitor.batterySnapshot(this)
            val extra = PerfMonitor.batteryExtra()
            val lines = listOf(
                "${getString(R.string.det_batt_level)}: ${if (batt.level >= 0) "${batt.level}%" else "—"}",
                "${getString(R.string.det_batt_status)}: ${battStatusText(batt.status)}",
                "${getString(R.string.det_batt_health)}: ${battHealthText(batt.health)}",
                "${getString(R.string.det_batt_temp)}: ${if (batt.tempC >= 0) "%.1f °C".format(batt.tempC) else "—"}",
                "${getString(R.string.det_batt_voltage)}: ${if (batt.voltageV >= 0) "%.2f V".format(batt.voltageV) else "—"}",
                "${getString(R.string.det_batt_current)}: ${if (batt.currentMa != 0) "${batt.currentMa} mA" else "—"}",
                "${getString(R.string.det_batt_capacity)}: ${if (batt.capacityMah > 0) "${batt.capacityMah} mAh" else "—"}",
                "${getString(R.string.det_batt_plugged)}: ${pluggedText(batt.plugged)}",
                "${getString(R.string.det_batt_cycles)}: ${extra["cycles"] ?: "—"}",
            )
            runOnUiThread { findViewById<TextView>(R.id.batt_details).text = lines.joinToString("\n") }
        }.start()
    }

    private fun battStatusText(status: String): String = when (status) {
        "charging" -> getString(R.string.batt_status_charging)
        "discharging" -> getString(R.string.batt_status_discharging)
        "full" -> getString(R.string.batt_status_full)
        "not_charging" -> getString(R.string.batt_status_not_charging)
        else -> "—"
    }

    private fun battHealthText(health: String): String = when (health) {
        "good" -> getString(R.string.batt_health_good)
        "overheat" -> getString(R.string.batt_health_overheat)
        "dead" -> getString(R.string.batt_health_dead)
        "over_voltage" -> getString(R.string.batt_health_over_voltage)
        "cold" -> getString(R.string.batt_health_cold)
        else -> "—"
    }

    private fun pluggedText(plugged: String): String = when (plugged) {
        "ac" -> getString(R.string.batt_plugged_ac)
        "usb" -> getString(R.string.batt_plugged_usb)
        "wireless" -> getString(R.string.batt_plugged_wireless)
        else -> "—"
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
