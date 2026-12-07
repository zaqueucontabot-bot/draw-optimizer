package com.drawoptimizer

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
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
 * Pareamento do Shizuku sozinho, sem PC — caminho principal MANUAL:
 * o utilizador vê o IP, a porta e o código em "Emparelhar dispositivo
 * com código" (Opções de programador > Depuração sem fios), escreve-os
 * no passo 3 e toca em "Parear com código" — sem depender do mDNS.
 * "Procurar pareamento" (mDNS, 5 s) só serve para preencher o IP e
 * a porta sozinhos e abrir o diálogo do código; se não achar nada,
 * mostra logo o caminho manual. Depois de pareado, o passo 4 liga-se
 * por ADB e arranca o servidor Shizuku. Inclui "Ligar por porta" e o
 * pedido de autorização ao Shizuku: quando o binder chega e o app
 * ainda não está autorizado, o pedido é enviado sozinho — é esse
 * pedido que faz o Draw Optimizer aparecer na lista de apps
 * autorizadas do app Shizuku.
 */
class PairingActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    private var pairingHost: String? = null
    private var pairingPort: Int = -1
    private var authRequestedThisBinder = false

    private lateinit var logView: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var tvPairStatus: TextView
    private lateinit var tvWirelessStatus: TextView
    private lateinit var btnFindPairing: Button
    private lateinit var btnPairManual: Button
    private lateinit var btnSkipPair: Button
    private lateinit var btnStart: Button
    private lateinit var btnConnectPort: Button
    private lateinit var btnAuthorize: Button
    private lateinit var btnOpenShizuku: Button
    private lateinit var tvPairingFound: TextView
    private lateinit var pairManualHost: EditText
    private lateinit var pairManualPort: EditText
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
        tvPairStatus = findViewById(R.id.tv_pair_status)
        tvWirelessStatus = findViewById(R.id.tv_wireless_status)
        btnFindPairing = findViewById(R.id.btn_find_pairing)
        btnPairManual = findViewById(R.id.btn_pair_manual)
        btnSkipPair = findViewById(R.id.btn_skip_pair)
        btnStart = findViewById(R.id.btn_start)
        btnConnectPort = findViewById(R.id.btn_connect_port)
        btnAuthorize = findViewById(R.id.btn_authorize)
        btnOpenShizuku = findViewById(R.id.btn_open_shizuku)
        tvPairingFound = findViewById(R.id.tv_pairing_found)
        pairManualHost = findViewById(R.id.pair_manual_host)
        pairManualPort = findViewById(R.id.pair_manual_port)
        pairCode = findViewById(R.id.pair_code)
        pairHostPort = findViewById(R.id.pair_host_port)

        findViewById<Button>(R.id.btn_open_dev).setOnClickListener {
            AdbPairing.openDevSettings(this)
        }
        btnFindPairing.setOnClickListener { findPairing() }
        btnPairManual.setOnClickListener { onPairManualClicked() }
        btnSkipPair.setOnClickListener { checkSkipPairing() }
        btnStart.setOnClickListener { doStart() }
        btnConnectPort.setOnClickListener { doConnectByPort() }
        btnAuthorize.setOnClickListener { requestAuth() }
        btnOpenShizuku.setOnClickListener { openShizukuOrInstall() }
        findViewById<Button>(R.id.btn_done).setOnClickListener { finish() }

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        refreshWirelessStatus()
        refreshState()
        if (ShizukuShell.state(this) == ShizukuShell.State.PAIRED) {
            log(getString(R.string.pair_ok_shizuku_running))
        }
    }

    override fun onResume() {
        super.onResume()
        // O utilizador pode ter ligado a depuração sem fios e voltado:
        // atualizar o estado sempre que a tela reaparece.
        refreshWirelessStatus()
        refreshState()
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

    /** Estado grande no topo da tela + registo: nenhum passo falha em silêncio. */
    private fun setStatus(msg: String) {
        runOnUiThread { tvPairStatus.text = msg }
        log(msg)
    }

    private fun setWorking(working: Boolean) {
        btnFindPairing.isEnabled = !working
        btnPairManual.isEnabled = !working
        btnSkipPair.isEnabled = !working
        btnStart.isEnabled = !working
        btnConnectPort.isEnabled = !working
    }

    /** Mostra se a depuração sem fios está ligada (lido de Settings.Global). */
    private fun refreshWirelessStatus() {
        tvWirelessStatus.text = when (AdbPairing.isWirelessDebuggingEnabled(this)) {
            true -> getString(R.string.pair_wireless_on)
            false -> getString(R.string.pair_wireless_off)
            null -> getString(R.string.pair_wireless_unknown)
        }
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

    /**
     * Procura o serviço de pareamento por mDNS, mas só 5 segundos:
     * se não aparecer, NÃO fica parado — mostra logo o caminho manual
     * (IP, porta e código) que está sempre visível no passo 3.
     * Quando encontra, preenche o IP e a porta e abre o diálogo do código.
     */
    private fun findPairing() {
        log(getString(R.string.pair_searching_pairing_quick))
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val svc = withContext(Dispatchers.IO) {
                AdbPairing.discoverPairingService(
                    this@PairingActivity,
                    AdbPairing.DISCOVERY_QUICK_MS,
                )
            }
            setWorking(false)
            if (svc != null) {
                pairingHost = svc.first
                pairingPort = svc.second
                pairManualHost.setText(svc.first)
                pairManualPort.setText(svc.second.toString())
                tvPairingFound.text = getString(R.string.pair_found_pairing, svc.first, svc.second)
                log(getString(R.string.pair_found_fill))
                showCodeDialog(svc.first, svc.second)
            } else {
                tvPairingFound.text = getString(R.string.pair_no_service_quick)
                log(getString(R.string.pair_no_service_quick))
                Toast.makeText(
                    this@PairingActivity,
                    R.string.pair_no_service_quick,
                    Toast.LENGTH_LONG,
                ).show()
                pairManualHost.requestFocus()
            }
        }
    }

    /** Diálogo grande e óbvio a pedir o código de 6 dígitos (estilo Shizuku). */
    private fun showCodeDialog(host: String, port: Int) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(6))
            textSize = 28f
            gravity = Gravity.CENTER
            hint = getString(R.string.pair_code_hint)
        }
        val container = FrameLayout(this).apply {
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, pad / 2)
            addView(
                input,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.pair_code_dialog_title)
            .setMessage(getString(R.string.pair_code_dialog_msg, host, port))
            .setView(container)
            .setPositiveButton(R.string.pair_do) { _, _ ->
                val code = input.text.toString().trim()
                pairCode.setText(code)
                doPair(host, port, code)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        input.requestFocus()
        input.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    /**
     * "Parear com código" — caminho principal, sem mDNS: usa o IP e a
     * porta escritos pelo utilizador (ou os do serviço descoberto, se
     * os campos estiverem vazios) e chama pair() diretamente.
     * Sem código escrito, abre o diálogo grande do código.
     */
    private fun onPairManualClicked() {
        val host = pairManualHost.text.toString().trim().ifEmpty { pairingHost }
        val portText = pairManualPort.text.toString().trim()
        val port = portText.toIntOrNull() ?: if (pairingHost != null) pairingPort else -1
        val code = pairCode.text.toString().trim()
        if (host.isNullOrEmpty() || port <= 0) {
            Toast.makeText(this, R.string.pair_err_no_host_port, Toast.LENGTH_LONG).show()
            log(getString(R.string.pair_err_no_host_port))
            return
        }
        if (code.length != 6 || !code.all { it.isDigit() }) {
            showCodeDialog(host, port)
            return
        }
        doPair(host, port, code)
    }

    private fun doPair(host: String, port: Int, code: String) {
        if (code.length != 6 || !code.all { it.isDigit() }) {
            Toast.makeText(this, R.string.pair_err_code_length, Toast.LENGTH_SHORT).show()
            log(getString(R.string.pair_err_code_length))
            return
        }
        log(getString(R.string.pair_pairing_with, host, port))
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                AdbPairing.pair(this@PairingActivity, host, port, code)
            }
            setWorking(false)
            when (result) {
                is AdbPairing.StepOutcome.Ok -> {
                    setStatus(getString(R.string.pair_ok_paired))
                    Toast.makeText(
                        this@PairingActivity,
                        R.string.pair_ok_paired,
                        Toast.LENGTH_LONG,
                    ).show()
                    btnStart.isEnabled = true
                    // Pareou — avançar sozinho para o passo 4 (ligar e arrancar).
                    doStart()
                }
                is AdbPairing.StepOutcome.Failed -> {
                    val msg = logOutcome(result)
                    setStatus(msg)
                    Toast.makeText(this@PairingActivity, msg, Toast.LENGTH_LONG).show()
                    if (result.messageRes == R.string.pair_err_wrong_code) {
                        log(getString(R.string.pair_hint_skip))
                    }
                }
            }
        }
    }

    /**
     * "Já pareei — ligar direto": verifica se a nossa chave ADB já está
     * emparelhada (liga ao serviço ADB). Se sim, SALTA o passo do código
     * e vai direto a arrancar o servidor. Se não, diz que falta o passo 3.
     * Isto resolve o caso do utilizador que já vê o "shizuku" em
     * "Dispositivos emparelhados" nas definições: o que falta é só
     * arrancar o servidor, não emparelhar outra vez.
     */
    private fun checkSkipPairing() {
        setStatus(getString(R.string.pair_checking_paired))
        setWorking(true)
        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                AdbPairing.checkAlreadyPaired(this@PairingActivity) { msg -> log(msg) }
            }
            when (result) {
                is AdbPairing.StepOutcome.Ok -> {
                    setStatus(getString(R.string.pair_ok_already_paired))
                    val start = withContext(Dispatchers.IO) {
                        AdbPairing.startShizukuOnConnection(this@PairingActivity) { msg -> log(msg) }
                    }
                    setWorking(false)
                    handleStartResult(start)
                }
                is AdbPairing.StepOutcome.Failed -> {
                    setWorking(false)
                    val msg = logOutcome(result)
                    setStatus(msg)
                    Toast.makeText(this@PairingActivity, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun doStart() {
        setStatus(getString(R.string.pair_starting_now))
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
                        setStatus(getString(R.string.pair_ok_shizuku_running))
                        refreshState()
                    }
                    ShizukuShell.State.NOT_AUTHORIZED -> {
                        setStatus(getString(R.string.pair_ok_started_not_authorized))
                        btnAuthorize.visibility = View.VISIBLE
                        maybeAutoRequestAuth()
                    }
                    else -> setStatus(getString(R.string.pair_err_shizuku_not_started))
                }
            }
            is AdbPairing.StepOutcome.Failed -> {
                if (result.messageRes == R.string.pair_err_start_script) {
                    // O app Shizuku cria o script start.sh ao abrir: abrir
                    // o app e pedir para tocar em Ligar outra vez.
                    setStatus(getString(R.string.pair_err_start_script))
                    log(getString(R.string.pair_open_shizuku_hint))
                    if (AdbPairing.openShizukuApp(this)) {
                        log(getString(R.string.pair_opened_shizuku_retry))
                    }
                } else {
                    setStatus(logOutcome(result))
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
