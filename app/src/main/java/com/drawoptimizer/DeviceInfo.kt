package com.drawoptimizer

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager

/**
 * Informações do aparelho para o cartão do topo (estilo VOID ADB):
 * modelo, GPU/chipset, taxa de atualização, versão do Android e RAM.
 * Tudo lido das APIs normais do Android — nada precisa de Shizuku.
 */
object DeviceInfo {

    data class Info(
        val model: String,
        val gpu: String,
        val refreshHz: String,
        val androidVersion: String,
        val ram: String,
    )

    fun get(context: Context): Info {
        val model = "${Build.BRAND} ${Build.MODEL}".trim()
        val gpu = Build.HARDWARE.ifBlank { Build.BOARD }
        val hz = try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            val rate = wm.defaultDisplay.refreshRate
            "${rate.toInt()} Hz"
        } catch (e: Exception) {
            "—"
        }
        val android = "Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}"
        val ram = try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            val gb = info.totalMem / (1024.0 * 1024.0 * 1024.0)
            "%.1f GB RAM".format(gb)
        } catch (e: Exception) {
            "—"
        }
        return Info(model, gpu, hz, android, ram)
    }
}
