package com.drawoptimizer

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.widget.ToggleButton
import androidx.appcompat.app.AppCompatActivity

/**
 * Plugins: cartões com nome, versão, autor "Draw Optimizer", descrição
 * e toggle. Ligar aplica o pacote de ajustes do plugin; desligar reverte.
 * O Frost Guard mostra ainda a temperatura atual da bateria.
 */
class PluginsActivity : AppCompatActivity() {

    private val prefsName = "draw_optimizer_prefs"

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_plugins)
        findViewById<TextView>(R.id.plugins_title).text = getString(R.string.plugins_title)
        findViewById<View>(R.id.meteor_bg)?.let {
            it.visibility = if (MeteorView.isEnabled(this)) View.VISIBLE else View.GONE
        }

        val container = findViewById<LinearLayout>(R.id.plugin_container)
        for (plugin in Plugins.all()) {
            val row = layoutInflater.inflate(R.layout.item_plugin, container, false)
            row.findViewById<TextView>(R.id.plugin_name).text = getString(plugin.nameRes)
            row.findViewById<TextView>(R.id.plugin_version).text =
                "${plugin.version} · ${getString(R.string.plugin_author)}"
            row.findViewById<TextView>(R.id.plugin_desc).text = getString(plugin.descRes)
            val toggle = row.findViewById<ToggleButton>(R.id.plugin_toggle)
            toggle.isChecked = isEnabled(plugin.id)
            AnimHelper.attachPress(toggle)
            val btnInfo = row.findViewById<Button>(R.id.btn_info)
            AnimHelper.attachPress(btnInfo)
            btnInfo.setOnClickListener { ExplainDialog.show(this, getString(plugin.nameRes), plugin.infoRes) }
            toggle.setOnCheckedChangeListener { _, checked ->
                AnimHelper.pop(toggle)
                applyPlugin(plugin, checked)
            }
            container.addView(row)
        }
        AnimHelper.enterStagger(container)
        refreshTemperature()
    }

    private fun isEnabled(pluginId: String): Boolean =
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .getBoolean("plugin_$pluginId", false)

    private fun setEnabled(pluginId: String, enabled: Boolean) {
        getSharedPreferences(prefsName, MODE_PRIVATE)
            .edit().putBoolean("plugin_$pluginId", enabled).apply()
    }

    private fun applyPlugin(plugin: Plugins.Plugin, enable: Boolean) {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (!ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            var ok = 0
            var fail = 0
            val ids = if (enable) plugin.tweakIds else plugin.tweakIds.asReversed()
            for (tweakId in ids) {
                val tweak = Tweaks.byId(tweakId) ?: continue
                val latch = java.util.concurrent.CountDownLatch(1)
                var resultOk = false
                TweakRunner.apply(this, tweak, enable) { result ->
                    resultOk = result.startsWith(getString(R.string.verdict_applied))
                    latch.countDown()
                }
                latch.await()
                if (resultOk) ok++ else fail++
            }
            setEnabled(plugin.id, enable)
            val summary = if (fail == 0) {
                getString(R.string.verdict_applied) + " ($ok)"
            } else {
                getString(R.string.debloat_result, ok, fail)
            }
            runOnUiThread { Toast.makeText(this, summary, Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun refreshTemperature() {
        Thread {
            val out = ShizukuShell.run("dumpsys battery").output
            val temp = Regex("""temperature:\s*(\d+)""").find(out)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()?.div(10.0)
            runOnUiThread {
                val view = findViewById<TextView>(R.id.battery_temp)
                view.text = if (temp != null) {
                    getString(R.string.batt_temp, temp)
                } else {
                    getString(R.string.batt_temp_unknown)
                }
            }
        }.start()
    }
}
