package com.drawoptimizer

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

/**
 * Draw Optimizer — ecrã principal organizado por categorias.
 * Nada aqui roda como root direto: tudo passa pelo Shizuku (pareado via ADB).
 * Cada módulo tem Ativar e Desativar; Desativar reverte o que Ativar fez.
 */
class MainActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    private val shizukuListener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
            if (requestCode == shizukuPermissionCode) {
                val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    getString(R.string.shizuku_authorized)
                } else {
                    getString(R.string.shizuku_denied)
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                updateShizukuStatus()
            }
        }
    }

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageHelper.applySaved(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusView = findViewById(R.id.shizuku_status)

        findViewById<Button>(R.id.btn_check_shizuku).setOnClickListener { checkShizuku() }
        findViewById<Button>(R.id.btn_request_shizuku).setOnClickListener { requestShizuku() }
        findViewById<Button>(R.id.btn_log).setOnClickListener {
            startActivity(Intent(this, LogActivity::class.java))
        }

        val categories = listOf(
            R.id.card_optimize to ModulesActivity.CAT_OPTIMIZE,
            R.id.card_games to ModulesActivity.CAT_GAMES,
            R.id.card_system to ModulesActivity.CAT_SYSTEM,
            R.id.card_battery to BatteryActivity::class.java,
            R.id.card_screen to ResolutionActivity::class.java,
            R.id.card_touch to TouchActivity::class.java,
            R.id.card_network to NetworkActivity::class.java,
        )
        for ((viewId, target) in categories) {
            findViewById<View>(viewId).setOnClickListener {
                when (target) {
                    is String -> startActivity(
                        Intent(this, ModulesActivity::class.java)
                            .putExtra(ModulesActivity.EXTRA_CATEGORY, target),
                    )
                    is Class<*> -> startActivity(Intent(this, target))
                }
            }
        }

        val langSpinner = findViewById<Spinner>(R.id.spinner_language)
        val langs = listOf(getString(R.string.lang_pt), getString(R.string.lang_en))
        langSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, langs)
        langSpinner.setSelection(if (LanguageHelper.current(this) == LanguageHelper.EN) 1 else 0)
        langSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onItemSelected(parent: android.widget.AdapterView<*>, v: View?, pos: Int, id: Long) {
                if (first) {
                    first = false
                    return
                }
                val lang = if (pos == 1) LanguageHelper.EN else LanguageHelper.PT
                if (lang != LanguageHelper.current(this@MainActivity)) {
                    LanguageHelper.set(this@MainActivity, lang)
                    recreate()
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {}
        }

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        updateShizukuStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        super.onDestroy()
    }

    private fun checkShizuku() {
        val ok = ShizukuShell.isPaired()
        updateShizukuStatus()
        if (!ok) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestShizuku() {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.shizuku_already, Toast.LENGTH_SHORT).show()
        } else {
            Shizuku.requestPermission(shizukuPermissionCode)
        }
    }

    private fun updateShizukuStatus() {
        statusView.text = when {
            ShizukuShell.isAuthorized() -> getString(R.string.shizuku_ok)
            ShizukuShell.isPaired() -> getString(R.string.shizuku_no_auth)
            else -> getString(R.string.shizuku_not_paired)
        }
    }
}
