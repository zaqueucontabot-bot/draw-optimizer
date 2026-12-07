package com.drawoptimizer

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Rede: dados móveis e Wi-Fi (`svc data` / `svc wifi`) e bloqueio de dados
 * em 2º plano por app (`cmd netpolicy ... restrict-background-blacklist`),
 * tudo reversível.
 */
class NetworkActivity : AppCompatActivity() {

    private lateinit var stateView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_network)
        findViewById<Button>(R.id.btn_info).also { AnimHelper.attachPress(it) }.setOnClickListener { ExplainDialog.show(this, R.string.net_title, R.string.explain_section_network) }
        stateView = findViewById(R.id.net_state)

        findViewById<Button>(R.id.btn_data_on).also { AnimHelper.attachPress(it) }.setOnClickListener { runSvc("svc data enable") }
        findViewById<Button>(R.id.btn_data_off).also { AnimHelper.attachPress(it) }.setOnClickListener { runSvc("svc data disable") }
        findViewById<Button>(R.id.btn_wifi_on).also { AnimHelper.attachPress(it) }.setOnClickListener { runSvc("svc wifi enable") }
        findViewById<Button>(R.id.btn_wifi_off).also { AnimHelper.attachPress(it) }.setOnClickListener { runSvc("svc wifi disable") }
        findViewById<Button>(R.id.btn_net_block).also { AnimHelper.attachPress(it) }.setOnClickListener { applyBlock(block = true) }
        findViewById<Button>(R.id.btn_net_unblock).also { AnimHelper.attachPress(it) }.setOnClickListener { applyBlock(block = false) }
    }

    private fun packageInput(): String =
        findViewById<EditText>(R.id.input_net_pkg).text.toString().trim()

    private fun runSvc(cmd: String) {
        Thread {
            val r = ShizukuShell.run(cmd)
            runOnUiThread {
                val verdict = if (r.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, "$verdict: $cmd", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun applyBlock(block: Boolean) {
        val pkg = packageInput()
        if (pkg.isEmpty()) return
        Thread {
            val uid = PackageStore.uidOf(this, pkg)
            if (uid < 0) {
                runOnUiThread {
                    Toast.makeText(this, "UID não encontrado: $pkg", Toast.LENGTH_LONG).show()
                }
                return@Thread
            }
            val verb = if (block) "add" else "remove"
            val r = ShizukuShell.run("cmd netpolicy $verb restrict-background-blacklist $uid")
            val check = ShizukuShell.run("cmd netpolicy list restrict-background-blacklist")
            runOnUiThread {
                val verdict = if (r.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                stateView.text = getString(R.string.net_state, check.output.ifEmpty { "?" })
                Toast.makeText(this, "$verdict: $pkg (uid $uid)", Toast.LENGTH_LONG).show()
            }
        }.start()
    }
}
