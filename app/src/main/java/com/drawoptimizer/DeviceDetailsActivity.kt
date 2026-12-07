package com.drawoptimizer

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Detalhes completos do aparelho e da bateria, tudo com valores
 * reais: processador, GPU, RAM, armazenamento, ecrã, sistema,
 * bateria (capacidade, saúde, temperatura, voltagem, corrente),
 * sensores e rede.
 */
class DeviceDetailsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_details)
        val container = findViewById<LinearLayout>(R.id.details_container)
        val info = DeviceInfo.get(this)
        val (res, size, dpi) = DeviceInfo.displayInfo(this)
        val batt = PerfMonitor.batterySnapshot(this)

        section(container, R.string.det_section_device)
        row(container, R.string.det_model, info.model)
        row(container, R.string.det_brand, "${Build.BRAND} · ${Build.MANUFACTURER}")
        row(container, R.string.det_board, Build.BOARD)
        row(container, R.string.det_hardware, Build.HARDWARE)
        row(container, R.string.det_soc, info.cpu)
        row(container, R.string.det_cores, DeviceInfo.cpuCores().toString())
        row(container, R.string.det_cpu_model, DeviceInfo.cpuModelLine())
        row(container, R.string.det_gpu, info.gpu)

        section(container, R.string.det_section_screen)
        row(container, R.string.det_screen_res, res)
        row(container, R.string.det_screen_size, size)
        row(container, R.string.det_screen_dpi, dpi)
        row(container, R.string.det_screen_density, DeviceInfo.screenDensity(this))
        row(container, R.string.det_screen_hz, info.refreshHz)

        section(container, R.string.det_section_system)
        row(container, R.string.det_android, "Android ${Build.VERSION.RELEASE}")
        row(container, R.string.det_api, "API ${Build.VERSION.SDK_INT}")
        row(container, R.string.det_patch, Build.VERSION.SECURITY_PATCH)
        row(container, R.string.det_kernel, DeviceInfo.kernelVersion())
        row(container, R.string.det_build, Build.ID)
        row(container, R.string.det_build_display, Build.DISPLAY)
        row(container, R.string.det_fingerprint, Build.FINGERPRINT)
        row(container, R.string.det_bootloader, Build.BOOTLOADER)

        section(container, R.string.det_section_memory)
        row(container, R.string.det_ram_total, info.ram)
        row(container, R.string.det_ram_free, info.ramFree)
        row(container, R.string.det_storage_total, DeviceInfo.storageInfo())

        section(container, R.string.det_section_battery)
        row(container, R.string.det_batt_level, if (batt.level >= 0) "${batt.level}%" else "—")
        row(container, R.string.det_batt_status, battStatusText(batt.status))
        row(container, R.string.det_batt_health, battHealthText(batt.health))
        row(container, R.string.det_batt_temp, if (batt.tempC >= 0) "%.1f °C".format(batt.tempC) else "—")
        row(container, R.string.det_batt_voltage, if (batt.voltageV >= 0) "%.2f V".format(batt.voltageV) else "—")
        row(container, R.string.det_batt_capacity, if (batt.capacityMah > 0) "${batt.capacityMah} mAh" else "—")
        row(container, R.string.det_batt_current, if (batt.currentMa != 0) "${batt.currentMa} mA" else "—")
        row(container, R.string.det_batt_plugged, pluggedText(batt.plugged))
        val cyclesView = row(container, R.string.det_batt_cycles, "—")
        val chargeCounterView = row(container, R.string.det_batt_charge_counter, "—")
        Thread {
            val extra = PerfMonitor.batteryExtra()
            runOnUiThread {
                cyclesView.text = extra["cycles"] ?: "—"
                chargeCounterView.text = extra["charge_counter"]?.toLongOrNull()
                    ?.let { "${it / 1000} mAh" } ?: "—"
            }
        }.start()
        row(container, R.string.det_batt_tech, batt.technology)

        section(container, R.string.det_section_sensors)
        row(container, R.string.det_sensor_count, sensorCount().toString())
        row(container, R.string.det_sensors, sensorList())

        section(container, R.string.det_section_network)
        row(container, R.string.det_network, networkType())

        findViewById<LinearLayout>(R.id.details_root).post {
            AnimHelper.enterStagger(findViewById(R.id.details_root))
        }
    }

    private fun section(container: LinearLayout, titleRes: Int) {
        val title = TextView(this).apply {
            text = getString(titleRes)
            setTextColor(getColor(R.color.primary))
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.topMargin = 24
            layoutParams = params
        }
        container.addView(title)
    }

    private fun row(container: LinearLayout, labelRes: Int, value: String): TextView {
        val label = TextView(this).apply {
            text = getString(labelRes)
            setTextColor(getColor(R.color.on_surface_muted))
            textSize = 12f
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.topMargin = 12
            layoutParams = params
        }
        val text = TextView(this).apply {
            text = value.ifBlank { "—" }
            setTextColor(getColor(R.color.on_surface))
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val divider = View(this).apply {
            setBackgroundColor(getColor(R.color.border))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1,
            ).apply { topMargin = 10 }
        }
        container.addView(label)
        container.addView(text)
        container.addView(divider)
        return text
    }

    private fun pluggedText(plugged: String): String = when (plugged) {
        "ac" -> getString(R.string.batt_plugged_ac)
        "usb" -> getString(R.string.batt_plugged_usb)
        "wireless" -> getString(R.string.batt_plugged_wireless)
        else -> "—"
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

    private fun sensorCount(): Int {
        return try {
            val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sm.getSensorList(Sensor.TYPE_ALL).size
        } catch (e: Exception) {
            0
        }
    }

    private fun sensorList(): String {
        return try {
            val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sm.getSensorList(Sensor.TYPE_ALL).map { it.name }.distinct().take(25)
                .joinToString(", ").ifBlank { "—" }
        } catch (e: Exception) {
            "—"
        }
    }

    private fun networkType(): String {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "—"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> getString(R.string.det_net_mobile)
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "—"
            }
        } catch (e: Exception) {
            "—"
        }
    }
}
