package com.drawoptimizer

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.io.File

/**
 * Amostras reais de desempenho, sem dependências novas:
 * CPU via /proc/stat, RAM via /proc/meminfo, bateria via
 * BatteryManager + intent ACTION_BATTERY_CHANGED, temperatura
 * do aparelho via zonas térmicas (/sys/class/thermal).
 */
object PerfMonitor {

    data class Sample(
        val cpuPct: Float,
        val ramPct: Float,
        val battPct: Int,
        val battTempC: Float,
        val battVoltageV: Float,
        val battHealth: String,
        val battStatus: String,
        val deviceTempC: Float,
    )

    private var prevIdle: Long = -1
    private var prevTotal: Long = -1

    fun sample(context: Context): Sample {
        val batt = batterySnapshot(context)
        return Sample(
            cpuPct = cpuPct(),
            ramPct = ramPct(),
            battPct = batt.level,
            battTempC = batt.tempC,
            battVoltageV = batt.voltageV,
            battHealth = batt.health,
            battStatus = batt.status,
            deviceTempC = deviceTempC(),
        )
    }

    /** % de CPU desde a última amostra (diferença em /proc/stat). */
    fun cpuPct(): Float {
        return try {
            val parts = File("/proc/stat").readLines().firstOrNull()
                ?.split("\\s+".toRegex())?.drop(1)?.mapNotNull { it.toLongOrNull() }
                ?: return -1f
            if (parts.size < 4) return -1f
            val idle = parts[3] + if (parts.size > 4) parts[4] else 0L
            val total = parts.sum()
            if (prevIdle < 0 || prevTotal < 0) {
                prevIdle = idle
                prevTotal = total
                return 0f
            }
            val totalDiff = total - prevTotal
            val idleDiff = idle - prevIdle
            prevIdle = idle
            prevTotal = total
            if (totalDiff <= 0) 0f else ((totalDiff - idleDiff) * 100f / totalDiff).coerceIn(0f, 100f)
        } catch (e: Exception) {
            -1f
        }
    }

    /** % de RAM usada (MemTotal - MemAvailable). */
    fun ramPct(): Float {
        return try {
            var total = -1L
            var avail = -1L
            File("/proc/meminfo").readLines().forEach { line ->
                when {
                    line.startsWith("MemTotal:") -> total = line.split("\\s+".toRegex())[1].toLong()
                    line.startsWith("MemAvailable:") -> avail = line.split("\\s+".toRegex())[1].toLong()
                }
            }
            if (total <= 0 || avail < 0) -1f
            else ((total - avail) * 100f / total).coerceIn(0f, 100f)
        } catch (e: Exception) {
            -1f
        }
    }

    data class BatterySnapshot(
        val level: Int,
        val tempC: Float,
        val voltageV: Float,
        val health: String,
        val status: String,
        val technology: String,
        val charging: Boolean,
        val capacityMah: Int,
        val currentMa: Int = 0, // mA, negativo = a descarregar; 0 = desconhecido
        val plugged: String = "—", // ac | usb | wireless | —
    )

    fun batterySnapshot(context: Context): BatterySnapshot {
        var level = -1
        var tempC = -1f
        var voltageV = -1f
        var health = "—"
        var status = "—"
        var technology = "—"
        var charging = false
        var currentMa = 0
        var plugged = "—"
        try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val rawCurrent = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (rawCurrent != Int.MIN_VALUE) currentMa = rawCurrent / 1000
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            intent?.let {
                val rawTemp = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                if (rawTemp > 0) tempC = rawTemp / 10f
                val rawVolt = it.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
                if (rawVolt > 0) voltageV = rawVolt / 1000f
                technology = it.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "—"
                health = when (it.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "good"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "overheat"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "dead"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "over_voltage"
                    BatteryManager.BATTERY_HEALTH_COLD -> "cold"
                    else -> "unknown"
                }
                val st = it.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                status = when (st) {
                    BatteryManager.BATTERY_STATUS_CHARGING -> "charging"
                    BatteryManager.BATTERY_STATUS_DISCHARGING -> "discharging"
                    BatteryManager.BATTERY_STATUS_FULL -> "full"
                    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "not_charging"
                    else -> "unknown"
                }
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING ||
                    st == BatteryManager.BATTERY_STATUS_FULL
                plugged = when (it.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) {
                    BatteryManager.BATTERY_PLUGGED_AC -> "ac"
                    BatteryManager.BATTERY_PLUGGED_USB -> "usb"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "wireless"
                    else -> "—"
                }
            }
        } catch (e: Exception) {
            // Valores "-1"/"—" assinalam indisponível.
        }
        return BatterySnapshot(level, tempC, voltageV, health, status, technology, charging, batteryCapacityMah(context), currentMa, plugged)
    }

    /**
     * Ciclos e contador de carga via `dumpsys battery` (Shizuku).
     * Chaves: "cycles" (ex.: 123) e "charge_counter" (uAh).
     * Devolve mapa vazio se o Shizuku nao estiver pareado ou se o
     * aparelho nao expuser estes valores — nunca inventa numeros.
     */
    fun batteryExtra(): Map<String, String> {
        return try {
            val out = ShizukuShell.run("dumpsys battery").output
            val map = mutableMapOf<String, String>()
            Regex("""(?i)cycle.?count:\s*(\d+)""").find(out)
                ?.groupValues?.getOrNull(1)?.let { map["cycles"] = it }
            Regex("""Charge counter:\s*(\d+)""").find(out)
                ?.groupValues?.getOrNull(1)?.let { map["charge_counter"] = it }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /** Capacidade em mAh via PowerProfile (interno); -1 se indisponível. */
    fun batteryCapacityMah(context: Context): Int {
        return try {
            val clazz = Class.forName("com.android.internal.os.PowerProfile")
            val profile = clazz.getConstructor(Context::class.java).newInstance(context)
            val method = clazz.getMethod("getBatteryCapacity")
            (method.invoke(profile) as? Double)?.toInt() ?: -1
        } catch (e: Exception) {
            -1
        }
    }

    /** Temperatura do aparelho: maior zona térmica plausível (25–110 °C). */
    fun deviceTempC(): Float {
        return try {
            var best = -1f
            val dir = File("/sys/class/thermal")
            dir.listFiles()?.filter { it.name.startsWith("thermal_zone") }?.forEach { zone ->
                try {
                    val raw = File(zone, "temp").readText().trim().toFloatOrNull() ?: return@forEach
                    val c = if (raw > 1000) raw / 1000f else raw
                    if (c in 20f..115f && c > best) best = c
                } catch (ignored: Exception) {
                }
            }
            best
        } catch (e: Exception) {
            -1f
        }
    }
}
