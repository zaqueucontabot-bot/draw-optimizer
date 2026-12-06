package com.drawoptimizer

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Secção Root — separada de tudo o resto e bem marcada.
 * Só aqui corre alguma coisa como root (su). O Ghost build.prop escreve
 * em /system/build.prop: faz backup antes e restaurar repõe o backup.
 * Sem root, nada disto funciona — o veredito diz isso honestamente.
 */
class RootActivity : AppCompatActivity() {

    private val backupPath = "/sdcard/Download/build.prop.draw.bak"

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_root)
        findViewById<TextView>(R.id.root_title).text = getString(R.string.root_title)
        findViewById<View>(R.id.meteor_bg)?.let {
            it.visibility = if (MeteorView.isEnabled(this)) View.VISIBLE else View.GONE
        }

        val statusView = findViewById<TextView>(R.id.root_status)
        Thread {
            val rooted = RootShell.isRooted()
            runOnUiThread {
                statusView.text = if (rooted) {
                    getString(R.string.root_ok)
                } else {
                    getString(R.string.root_missing)
                }
            }
        }.start()

        val btnApply = findViewById<Button>(R.id.btn_root_apply)
        val btnRevert = findViewById<Button>(R.id.btn_root_revert)
        AnimHelper.attachPress(btnApply)
        AnimHelper.attachPress(btnRevert)
        btnApply.setOnClickListener { applyGhost() }
        btnRevert.setOnClickListener { revertGhost() }

        findViewById<android.widget.LinearLayout>(R.id.root_root).post {
            AnimHelper.enterStagger(findViewById(R.id.root_root))
        }
    }

    private fun requireRoot(): Boolean {
        if (!RootShell.isRooted()) {
            Toast.makeText(this, R.string.root_missing, Toast.LENGTH_LONG).show()
            return false
        }
        return true
    }

    private fun runAssetScript(assetPath: String): Pair<Int, Int> {
        val lines = assets.open("scripts/$assetPath").bufferedReader().readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
        var ok = 0
        var fail = 0
        for (line in lines) {
            val r = RootShell.run(line)
            if (r.ok) ok++ else fail++
        }
        return ok to fail
    }

    private fun applyGhost() {
        if (!requireRoot()) return
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            val backup = RootShell.run("cp /system/build.prop $backupPath")
            RootShell.run("mount -o remount,rw /system")
            val (ok, fail) = runAssetScript("ghost/script_ram.sh")
            RootShell.run("mount -o remount,ro /system")
            val summary = if (backup.ok && fail == 0) {
                getString(R.string.verdict_applied) + " ($ok)"
            } else {
                getString(R.string.debloat_result, ok, fail)
            }
            runOnUiThread { Toast.makeText(this, summary, Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun revertGhost() {
        if (!requireRoot()) return
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            RootShell.run("mount -o remount,rw /system")
            val r = RootShell.run("cp $backupPath /system/build.prop")
            RootShell.run("mount -o remount,ro /system")
            runOnUiThread {
                val verdict = if (r.ok) {
                    getString(R.string.verdict_applied)
                } else {
                    getString(R.string.root_no_backup)
                }
                Toast.makeText(this, verdict, Toast.LENGTH_LONG).show()
            }
        }.start()
    }
}
