package com.drawoptimizer

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * Pareamento do Shizuku sozinho, sem PC — 4 passos:
 * 1) ligar a depuração sem fios; 2) descobrir o serviço de pareamento;
 * 3) meter o código de 6 dígitos; 4) ligar e arrancar o servidor Shizuku.
 * Inclui "Ligar por porta" (host:porta manual) e o pedido de autorização
 * ao Shizuku: quando o binder chega e o app ainda não está autorizado,
 * o pedido é enviado sozinho — é esse pedido que faz o Draw Optimizer
 * aparecer na lista de apps autorizadas do app Shizuku.
 */
class PairingActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    private var pairingHost: String? = null
    private var pairingPort: Int = -1
    private var authRequestedThisBinder = false

    private lateinit var logView: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var btnFindPairing: Button
    private lateinit var btnPair: Button
    private lateinit var btnStart: Button
    private lateinit var btnConnectPort: Button
    private lateinit var btnAuthorize: Button
    private lateinit var btnOpenShizuku: Button
    private lateinit var tvPairingFound: TextView
    private lateinit var pairCode: EditText
    private lateinit var pairHostPort: EditText

    private val shizukuListener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
            if (requestCode != shizukuPermissionCode) return
            val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                getString(R.string.shizuku_authorized)
            } else {
                getString(R.string.shizuku_denied)
            }
            Toast.makeText(this@PairingActivity, msg, Toast.LENGTH_LONG).show()
            log(msg)
            refreshState()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            authRequestedThisBinder = false
            log(getString(R.string.pair_binder_arrived))
            refreshState()
            maybeAutoRequestAuth()
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            authRequestedThisBinder = false
            refreshState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        LanguageHelper.applySaved(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pairing)

        logView = findViewById(R.id.pair_log)
        logScroll = findViewById(R.id.pair_log_scroll)
        btnFindPairing = findViewById(R.id.btn_find_pairing)
        btnPair = findViewById(R.id.btn_pair)
        btnStart = findViewById(R.id.btn_start)
        btnConnectPort = findViewById(R.id.btn_connect_port)
        btnAuthorize = findViewById(R.id.btn_authorize)
        btnOpenShizuku = findViewById(R.id.btn_open_shizuku)
        tvPairingFound = findViewById(R.id.tv_pairing_found)
        pairCode = findViewById(R.id.pair_code)
        pairHostPort = findViewById(R.id.pair_host_port)

        findViewById<Button>(R.id.btn_open_dev).setOnClickListener {
            AdbPairing.openDevSettings(this)
        }
        btnFindPairing.setOnClickListener { findPairing() }
        btnPair.setOnClickListener { doPair() }
        btnStart.setOnClickListener { doStart() }
        btnConnectPort.setOnClickListener { doConnectByPort() }
        btnAuthorize.setOnClickListener { requestAuth() }
        btnOpenShizuku.setOnClickListener { openShizukuOrInstall() }
        findViewById<Button>(R.id.btn_done).setOnClickListener { finish() }

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        refreshState()
        if (ShizukuShell.state(this) == ShizukuShell.State.PAIRED) {
            log(getString(R.string.pair_ok_shizuku_running))
        }
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        super.onDestroy()
    }

    private fun log(msg: String) {
        runOnUiThread {
            val cur = logView.text.toString()
            logView.text = if (cur.isEmpty()) msg else "$cur\n$msg"
            logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun setWorking(working: Boolean) {
        btnFindPairing.isEnabled = !working
        btnPair.isEnabled = !working && pairingHost != null
        btnStart.isEnabled = !working
        btnConnectPort.isEnabled = !working
    }

    private fun refreshState() {
        when (ShizukuShell.state(this)) {
            ShizukuShell.State.PAIRED -> btnAuthorize.visibility = View.GONE
            ShizukuShell.State.NOT_AUTHORIZED -> btnAuthorize.visibility = View.VISIBLE
            ShizukuShell.State.NOT_INSTALLED -> {
                btnOpenShizuku.text = getString(R.string.pair_install_shizuku)
                log(getString(R.string.shizuku_install_msg))
            }
            ShizukuShell.State.NOT_RUNNING -> { /* nada: é o estado normal antes de ligar */ }
        }
    }

    /** Pede autorização ao Shizuku — é isto que faz o app aparecer na lista dele. */
    private fun requestAuth() {
        if (!ShizukuShell.isPaired()) {
            log(getString(R.string.shizuku_auth_pending))
            Toast.makeText(this, R.string.shizuku_auth_pending, Toast.LENGTH_LONG).show()
            return
        }
        try {
            Shizuku.requestPermission(shizukuPermissionCode)
            log(getString(R.string.shizuku_auth_sent))
        } catch (e: Exception) {
            log(getString(R.string.shizuku_auth_pending))
        }
    }

    /** Quando o binder chega e falta autorizar, envia o pedido sozinho. */
    private fun maybeAutoRequestAuth() {
        if (authRequestedThisBinder) return
        if (ShizukuShell.state(this) != ShizukuShell.State.NOT_AUTHORIZED) return
        authRequestedThisBinder = true
        requestAuth()
    }

    private fun findPairing() {
        log(getString(R.string.pair_searching_pairing))
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val svc = withContext(Dispatchers.IO) {
                AdbPairing.discoverPairingService(this@PairingActivity)
            }
            setWorking(false)
            if (svc != null) {
                pairingHost = svc.first
                pairingPort = svc.second
                tvPairingFound.text = getString(R.string.pair_found_pairing, svc.first, svc.second)
                pairCode.isEnabled = true
                btnPair.isEnabled = true
                log(getString(R.string.pair_found_pairing, svc.first, svc.second))
            } else {
                tvPairingFound.text = getString(R.string.pair_err_no_pairing_service)
                log(getString(R.string.pair_err_no_pairing_service))
            }
        }
    }

    private fun doPair() {
        val code = pairCode.text.toString().trim()
        if (code.length != 6 || !code.all { it.isDigit() }) {
            Toast.makeText(this, R.string.pair_err_code_length, Toast.LENGTH_SHORT).show()
            log(getString(R.string.pair_err_code_length))
            return
        }
        val host = pairingHost
        if (host == null || pairingPort <= 0) {
            Toast.makeText(this, R.string.pair_err_no_pairing_service, Toast.LENGTH_LONG).show()
            log(getString(R.string.pair_err_no_pairing_service))
            return
        }
        log(getString(R.string.pair_pairing_with, host, pairingPort))
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                AdbPairing.pair(this@PairingActivity, host, pairingPort, code)
            }
            setWorking(false)
            when (result) {
                is AdbPairing.StepOutcome.Ok -> {
                    log(getString(R.string.pair_ok_paired))
                    btnStart.isEnabled = true
                }
                is AdbPairing.StepOutcome.Failed -> {
                    log(logOutcome(result))
                }
            }
        }
    }

    private fun doStart() {
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                AdbPairing.startShizukuAuto(this@PairingActivity) { msg -> log(msg) }
            }
            setWorking(false)
            handleStartResult(result)
        }
    }

    private fun doConnectByPort() {
        val text = pairHostPort.text.toString()
        if (AdbPairing.parseHostPort(text) == null) {
            Toast.makeText(this, R.string.pair_err_bad_host_port, Toast.LENGTH_LONG).show()
            log(getString(R.string.pair_err_bad_host_port, text))
            return
        }
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                AdbPairing.connectByPort(this@PairingActivity, text) { msg -> log(msg) }
            }
            setWorking(false)
            handleStartResult(result)
        }
    }

    private fun handleStartResult(result: AdbPairing.StepOutcome) {
        when (result) {
            is AdbPairing.StepOutcome.Ok -> {
                when (ShizukuShell.state(this)) {
                    ShizukuShell.State.PAIRED -> {
                        log(getString(R.string.pair_ok_shizuku_running))
                        refreshState()
                    }
                    ShizukuShell.State.NOT_AUTHORIZED -> {
                        log(getString(R.string.pair_ok_started_not_authorized))
                        btnAuthorize.visibility = View.VISIBLE
                        maybeAutoRequestAuth()
                    }
                    else -> log(getString(R.string.pair_err_shizuku_not_started))
                }
            }
            is AdbPairing.StepOutcome.Failed -> {
                if (result.messageRes == R.string.pair_err_start_script) {
                    // O app Shizuku cria o script start.sh ao abrir: abrir
                    // o app e pedir para tocar em Ligar outra vez.
                    log(getString(R.string.pair_err_start_script))
                    log(getString(R.string.pair_open_shizuku_hint))
                    if (AdbPairing.openShizukuApp(this)) {
                        log(getString(R.string.pair_opened_shizuku_retry))
                    }
                } else {
                    log(logOutcome(result))
                }
            }
        }
    }

    /** Erro formatado: o genérico leva o detalhe no %1$s; os outros juntam-no. */
    private fun logOutcome(result: AdbPairing.StepOutcome.Failed): String {
        return if (result.messageRes == R.string.pair_err_generic) {
            getString(result.messageRes, result.detail)
        } else {
            getString(result.messageRes) +
                if (result.detail.isNotEmpty()) " (${result.detail})" else ""
        }
    }

    private fun openShizukuOrInstall() {
        if (ShizukuShell.isShizukuAppInstalled(this)) {
            if (!AdbPairing.openShizukuApp(this)) {
                Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            }
        } else {
            val uri = Uri.parse(
                "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api",
            )
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e: Exception) {
                Toast.makeText(this, R.string.shizuku_install_msg, Toast.LENGTH_LONG).show()
            }
        }
    }
}
