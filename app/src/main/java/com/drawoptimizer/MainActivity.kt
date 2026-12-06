package com.drawoptimizer

import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Draw Optimizer — otimização via Shizuku.
 *
 * Nada aqui roda como root direto: todos os comandos vão pelo Shizuku
 * (pareado via ADB), que é o que permite `settings put`, `cmd` e `pm`.
 * Cada módulo tem Ativar e Desativar; Desativar reverte o que Ativar fez.
 * Antes de desativar apps do sistema, o app pede confirmação, porque a
 * lista inclui Play Store, Chrome e YouTube.
 */
class MainActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    private val shizukuListener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
            if (requestCode == shizukuPermissionCode) {
                val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku autorizado."
                } else {
                    "Permissão do Shizuku negada. Autorize no app Shizuku."
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                updateShizukuStatus()
            }
        }
    }

    // (título, arquivo ativar, arquivo desativar, pede confirmação ao ativar)
    private val modules = listOf(
        Module("Apps do sistema", "apps/ativar.sh", "apps/desativar.sh", true),
        Module("Performance Brevent", "brevent/ativar.txt", "brevent/excluir.txt", false),
        Module("Ghost — RAM / sistema", "ghost/adicionar.txt", "ghost/remover.txt", false),
        Module("Ghost — build.prop (exige root)", "ghost/script_ram.sh", null, false),
        Module("Xzen Performance", "xzen/on.sh", "xzen/off.sh", false),
        Module("Gaming (Free Fire / ML / PUBG / etc.)", "gaming/gaming.sh", null, false),
        Module("Chipset Exynos", "chipset/exynos_boost.sh", "chipset/exynos_remove.sh", false),
        Module("Chipset Kirin", "chipset/kirin_boost.sh", "chipset/kirin_remove.sh", false),
        Module("Chipset Mediatek", "chipset/mediatek_boost.sh", "chipset/mediatek_remove.sh", false),
        Module("Chipset Octacore", "chipset/octacore_boost.sh", "chipset/octacore_remove.sh", false),
        Module("Chipset Snapdragon", "chipset/snapdragon_boost.sh", "chipset/snapdragon_remove.sh", false),
        Module("Chipset Unisoc", "chipset/unisoc_boost.sh", "chipset/unisoc_remove.sh", false),
    )

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusView = findViewById(R.id.shizuku_status)

        findViewById<Button>(R.id.btn_check_shizuku).setOnClickListener { checkShizuku() }
        findViewById<Button>(R.id.btn_request_shizuku).setOnClickListener { requestShizuku() }

        val container = findViewById<LinearLayout>(R.id.module_container)
        for (module in modules) {
            val title = TextView(this).apply {
                text = module.title
                textSize = 18f
                setPadding(0, 24, 0, 8)
            }
            container.addView(title)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val btnOn = Button(this).apply {
                text = "Ativar"
                setOnClickListener { runModule(module, enable = true) }
            }
            val btnOff = Button(this).apply {
                text = "Desativar"
                isEnabled = module.disableFile != null
                setOnClickListener { runModule(module, enable = false) }
            }
            row.addView(btnOn)
            row.addView(btnOff)
            container.addView(row)
        }

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        updateShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        super.onDestroy()
    }

    private fun checkShizuku() {
        val ok = try { Shizuku.pingBinder() } catch (e: Exception) { false }
        updateShizukuStatus()
        if (!ok) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestShizuku() {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Shizuku já autorizado.", Toast.LENGTH_SHORT).show()
        } else {
            Shizuku.requestPermission(shizukuPermissionCode)
        }
    }

    private fun updateShizukuStatus() {
        val paired = try { Shizuku.pingBinder() } catch (e: Exception) { false }
        val granted = paired && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        statusView.text = when {
            granted -> "Shizuku: pareado e autorizado."
            paired -> "Shizuku: pareado, sem autorização. Toque em \"Autorizar no Shizuku\"."
            else -> getString(R.string.shizuku_not_paired)
        }
    }

    private fun runModule(module: Module, enable: Boolean) {
        if (!Shizuku.pingBinder()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Autorize o Draw Optimizer no app Shizuku primeiro.", Toast.LENGTH_LONG).show()
            return
        }
        val file = if (enable) module.enableFile else module.disableFile ?: return
        val action = {
            Thread {
                val result = runScriptFile(file)
                runOnUiThread {
                    Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                }
            }.start()
        }
        if (enable && module.confirmBeforeEnable) {
            AlertDialog.Builder(this)
                .setTitle("Confirmar")
                .setMessage(R.string.confirm_disable_apps)
                .setPositiveButton("Sim") { _, _ -> action() }
                .setNegativeButton("Cancelar", null)
                .show()
        } else {
            action()
        }
    }

    /**
     * Cria um processo remoto via Shizuku. Na API 13.1.5 o método
     * Shizuku.newProcess é privado, por isso é chamado por reflexão.
     * O valor devolvido é um Process normal (ShizukuRemoteProcess).
     */
    private fun newShizukuProcess(cmd: Array<String>): Process {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, cmd, null, null) as Process
    }

    /**
     * Executa cada linha de comando do arquivo em assets/scripts/<file>
     * via Shizuku (`sh -c "<linha>"`). Linhas vazias e comentários são ignoradas.
     * O arquivo de build.prop (ghost/script_ram.sh) exige root e vai falhar
     * sem ele — o erro é mostrado ao usuário, sem travar o app.
     */
    private fun runScriptFile(assetPath: String): String {
        return try {
            val lines = assets.open("scripts/$assetPath").bufferedReader().readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("echo") && !it.startsWith("sleep") }
            var ok = 0
            var fail = 0
            for (line in lines) {
                try {
                    val process = newShizukuProcess(arrayOf("sh", "-c", line))
                    process.waitFor()
                    if (process.exitValue() == 0) ok++ else fail++
                } catch (e: Exception) {
                    fail++
                }
            }
            "$assetPath: $ok comandos ok, $fail com erro."
        } catch (e: Exception) {
            "Não consegui ler $assetPath: ${e.message}"
        }
    }

    private data class Module(
        val title: String,
        val enableFile: String,
        val disableFile: String?,
        val confirmBeforeEnable: Boolean,
    )
}
