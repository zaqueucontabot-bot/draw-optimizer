package com.drawoptimizer

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.annotation.StringRes
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.android.AdbMdns
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.Certificate
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.security.auth.x500.X500Principal

/**
 * Pareamento do Shizuku sozinho por depuração sem fios (Android 11+), sem PC.
 *
 * Como funciona (igual ao LADB / Shizuku):
 * 1. O utilizador liga a depuração sem fios e abre "Emparelhar dispositivo
 *    com código" nas Opções de programador.
 * 2. O aparelho anuncia o serviço de pareamento por mDNS
 *    (_adb-tls-pairing._tcp); o app descobre host e porta sozinho.
 * 3. O app emparelha com o código de 6 dígitos (SPAKE2 + TLS 1.3 —
 *    feito pela libadb-android, Apache-2.0; o SDK Android não tem
 *    SPAKE2 nem exportação de material TLS, por isso é impossível
 *    fazer isto em Kotlin puro sem uma biblioteca).
 * 4. Depois de pareado, o app liga-se ao serviço de ligação
 *    (_adb-tls-connect._tcp) e corre o script de arranque do Shizuku
 *    por shell ADB: `sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh`
 *    (comando oficial do manual do Shizuku, v11.2.0+).
 * 5. O pareamento fica guardado no adbd: nas próximas vezes só é
 *    preciso ligar e arrancar, sem código.
 *
 * Chave ADB: RSA 2048 gerada uma vez no AndroidKeyStore (nunca sai
 * do aparelho) com certificado auto-assinado — é a identidade que o
 * adbd passa a confiar. A MESMA chave é usada no pareamento e na
 * ligação; se mudar, o pareamento deixa de valer.
 *
 * Regra de ouro: se um passo falhar, tenta-se a alternativa seguinte
 * (descoberta automática -> connectTls automático -> porta manual ->
 * script alternativo -> abrir o app Shizuku). Nunca se inventa sucesso:
 * cada erro diz exatamente o que falhou e o que fazer.
 */
object AdbPairing {

    private const val TAG = "AdbPairing"

    /** Comando oficial do manual do Shizuku para arrancar o servidor por ADB. */
    const val SHIZUKU_START_SCRIPT = "sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"
    const val SHIZUKU_START_SCRIPT_ALT = "sh /storage/emulated/0/Android/data/moe.shizuku.privileged.api/start.sh"

    const val DISCOVERY_TIMEOUT_MS = 30_000L
    const val DISCOVERY_QUICK_MS = 5_000L
    const val CONNECT_TIMEOUT_MS = 15_000L
    const val SHELL_READ_TIMEOUT_MS = 8_000L

    sealed class StepOutcome {
        data class Ok(val detail: String = "") : StepOutcome()
        data class Failed(@StringRes val messageRes: Int, val detail: String = "") : StepOutcome()
    }

    /** Chave ADB persistente no AndroidKeyStore (RSA 2048 + certificado auto-assinado). */
    object AdbKeyStore {
        private const val ALIAS = "draw_optimizer_adb"
        private const val PROVIDER = "AndroidKeyStore"

        fun getKeyPair(context: Context): KeyPair {
            val ks = KeyStore.getInstance(PROVIDER).apply { load(null) }
            if (ks.containsAlias(ALIAS)) {
                val cert = ks.getCertificate(ALIAS)
                val key = ks.getKey(ALIAS, null) as? PrivateKey
                if (cert != null && key != null) return KeyPair(cert.publicKey, key)
            }
            val spec = KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setKeySize(2048)
                .setCertificateSubject(X500Principal("CN=Draw Optimizer"))
                .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
                .setCertificateNotBefore(Date(System.currentTimeMillis() - 60_000))
                .setCertificateNotAfter(Date(System.currentTimeMillis() + 10L * 365 * 24 * 60 * 60 * 1000))
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .build()
            val kpg = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, PROVIDER)
            kpg.initialize(spec)
            return kpg.generateKeyPair()
        }

        fun getCertificate(context: Context): Certificate {
            getKeyPair(context) // garante que a chave existe
            val ks = KeyStore.getInstance(PROVIDER).apply { load(null) }
            return ks.getCertificate(ALIAS)
                ?: throw IllegalStateException("Sem certificado ADB no KeyStore")
        }
    }

    /** Gestor de ligação libadb com a nossa chave persistente. */
    private class DrawAdbManager(context: Context) : AbsAdbConnectionManager() {
        private val appContext = context.applicationContext

        init {
            setApi(Build.VERSION.SDK_INT)
            setTimeout(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        }

        override fun getPrivateKey(): PrivateKey = AdbKeyStore.getKeyPair(appContext).private
        override fun getCertificate(): Certificate = AdbKeyStore.getCertificate(appContext)
        override fun getDeviceName(): String = "Draw Optimizer"
    }

    @Volatile
    private var manager: DrawAdbManager? = null

    private fun manager(context: Context): DrawAdbManager = manager ?: synchronized(this) {
        manager ?: DrawAdbManager(context).also { manager = it }
    }

    /** Abre as Opções de programador (para ligar a depuração sem fios). */
    fun openDevSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Sem Opções de programador: ${e.message}")
        }
    }

    /**
     * Estado da depuração sem fios (Android 11+): true ligada, false
     * desligada, null se não dá para saber. Lê Settings.Global
     * "adb_wifi_enabled" — leitura permitida a qualquer app.
     */
    fun isWirelessDebuggingEnabled(context: Context): Boolean? {
        return try {
            when (Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", -1)) {
                1 -> true
                0 -> false
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Sem estado da depuração sem fios: ${e.message}")
            null
        }
    }

    /** Abre o app Shizuku (gera o script start.sh e tem o botão Iniciar próprio). */
    fun openShizukuApp(context: Context): Boolean {
        val intent = context.packageManager
            .getLaunchIntentForPackage("moe.shizuku.privileged.api") ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Descobre um serviço ADB por mDNS. Devolve host:porta ou null se
     * esgotar o tempo (ex.: o diálogo de pareamento não está aberto).
     */
    fun discoverService(context: Context, serviceType: String, timeoutMs: Long): Pair<String, Int>? {
        val latch = CountDownLatch(1)
        var found: Pair<String, Int>? = null
        val mdns = AdbMdns(context, serviceType) { host, port ->
            if (host != null && port > 0 && found == null) {
                found = host.hostAddress to port
                latch.countDown()
            }
        }
        mdns.start()
        try {
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: InterruptedException) {
            // tempo esgotado
        } finally {
            mdns.stop()
        }
        return found
    }

    fun discoverPairingService(context: Context, timeoutMs: Long = DISCOVERY_TIMEOUT_MS): Pair<String, Int>? =
        discoverService(context, AdbMdns.SERVICE_TYPE_TLS_PAIRING, timeoutMs)

    fun discoverConnectService(context: Context, timeoutMs: Long = DISCOVERY_TIMEOUT_MS): Pair<String, Int>? =
        discoverService(context, AdbMdns.SERVICE_TYPE_TLS_CONNECT, timeoutMs)

    /** Emparelha com o código de 6 dígitos no serviço de pareamento. */
    fun pair(context: Context, host: String, port: Int, code: String): StepOutcome {
        return try {
            val ok = manager(context).pair(host, port, code.trim())
            if (ok) StepOutcome.Ok("Pareado em $host:$port")
            else StepOutcome.Failed(R.string.pair_err_generic, "pair() devolveu false")
        } catch (e: Exception) {
            Log.w(TAG, "pair falhou", e)
            StepOutcome.Failed(mapPairError(e), e.message ?: e.javaClass.simpleName)
        }
    }

    private fun mapPairError(e: Exception): Int {
        val msg = (e.message ?: "") + " " + e.javaClass.simpleName
        val lower = msg.lowercase()
        return when {
            "spake" in lower || "pair" in lower || "code" in lower || "password" in lower ||
                "wrong" in lower || "incorrect" in lower || "invalid" in lower ->
                R.string.pair_err_wrong_code
            "timeout" in lower || "timed out" in lower -> R.string.pair_err_timeout
            "refused" in lower || "unreachable" in lower || "failed to connect" in lower ->
                R.string.pair_err_connect
            "ssl" in lower || "tls" in lower || "certificate" in lower || "handshake" in lower ->
                R.string.pair_err_tls
            else -> R.string.pair_err_generic
        }
    }

    /**
     * Verifica se a nossa chave ADB já está emparelhada: tenta ligar ao
     * serviço ADB de ligação. Se ligar, o emparelhamento já existe e o
     * pareamento com código pode ser saltado — vai direto ao arranque
     * do servidor. Se devolver pair_err_not_paired, é preciso o código
     * do passo 3. (O app Shizuku aparecer em "Dispositivos emparelhados"
     * nas definições NÃO chega: isso é o emparelhamento do app Shizuku
     * com a chave dele — o Draw Optimizer precisa da sua própria.)
     */
    fun checkAlreadyPaired(context: Context, log: (String) -> Unit): StepOutcome {
        log(context.getString(R.string.pair_checking_paired))
        val svc = discoverConnectService(context, DISCOVERY_QUICK_MS)
        if (svc != null) {
            log(context.getString(R.string.pair_found_connect, svc.first, svc.second))
            val connected = connect(context, svc.first, svc.second)
            if (connected is StepOutcome.Ok) {
                return StepOutcome.Ok("Já pareado: ${svc.first}:${svc.second}")
            }
            if (connected is StepOutcome.Failed &&
                connected.messageRes == R.string.pair_err_not_paired
            ) {
                return connected
            }
            log(context.getString(R.string.pair_trying_auto_connect))
        }
        val auto = connectAuto(context, CONNECT_TIMEOUT_MS)
        if (auto is StepOutcome.Ok) return StepOutcome.Ok("Já pareado (ligação automática)")
        return (auto as? StepOutcome.Failed)
            ?: StepOutcome.Failed(R.string.pair_err_no_connect_service)
    }

    /** Liga ao adbd em host:porta. Devolve true se a ligação ficou pronta. */
    fun connect(context: Context, host: String, port: Int): StepOutcome {
        return try {
            val mgr = manager(context)
            if (mgr.isConnected) return StepOutcome.Ok("Já ligado")
            val ok = mgr.connect(host, port)
            if (ok) StepOutcome.Ok("Ligado a $host:$port")
            else StepOutcome.Failed(R.string.pair_err_connect, "connect() devolveu false")
        } catch (e: AdbPairingRequiredException) {
            StepOutcome.Failed(R.string.pair_err_not_paired, e.message ?: "")
        } catch (e: Exception) {
            Log.w(TAG, "connect falhou", e)
            StepOutcome.Failed(R.string.pair_err_connect, e.message ?: e.javaClass.simpleName)
        }
    }

    /** Ligação automática (descoberta mDNS de TCP+TLS feita pela biblioteca). */
    fun connectAuto(context: Context, timeoutMs: Long = CONNECT_TIMEOUT_MS): StepOutcome {
        return try {
            val mgr = manager(context)
            if (mgr.isConnected) return StepOutcome.Ok("Já ligado")
            val ok = mgr.connectTls(context, timeoutMs)
            if (ok) StepOutcome.Ok("Ligado (descoberta automática)")
            else StepOutcome.Failed(R.string.pair_err_connect, "connectTls() devolveu false")
        } catch (e: AdbPairingRequiredException) {
            StepOutcome.Failed(R.string.pair_err_not_paired, e.message ?: "")
        } catch (e: Exception) {
            Log.w(TAG, "connectTls falhou", e)
            StepOutcome.Failed(R.string.pair_err_connect, e.message ?: e.javaClass.simpleName)
        }
    }

    /** Corre um comando shell por ADB e devolve a saída (lê até ao fim ou ao timeout). */
    fun runShell(context: Context, command: String, readTimeoutMs: Long = SHELL_READ_TIMEOUT_MS): StepOutcome {
        return try {
            val mgr = manager(context)
            if (!mgr.isConnected) return StepOutcome.Failed(R.string.pair_err_connect, "sem ligação ADB")
            val stream: AdbStream = mgr.openStream("shell:$command")
            val input = stream.openInputStream()
            val output = readStreamWithTimeout(input, readTimeoutMs)
            try {
                stream.close()
            } catch (e: Exception) {
                // ignora
            }
            StepOutcome.Ok(output)
        } catch (e: Exception) {
            Log.w(TAG, "runShell falhou: $command", e)
            StepOutcome.Failed(R.string.pair_err_connect, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun readStreamWithTimeout(input: InputStream, timeoutMs: Long): String {
        val out = ByteArrayOutputStream()
        val reader = Thread {
            try {
                val buf = ByteArray(4096)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            } catch (e: Exception) {
                // fluxo fechado pelo outro lado
            }
        }
        reader.isDaemon = true
        reader.start()
        reader.join(timeoutMs)
        return out.toString(Charsets.UTF_8.name())
    }

    private fun outputSaysMissingFile(output: String): Boolean {
        val lower = output.lowercase()
        return "no such file" in lower || "not found" in lower || "can't open" in lower ||
            "cannot open" in lower || "no such file or directory" in lower
    }

    /**
     * Arranca o servidor Shizuku numa ligação ADB já estabelecida:
     * tenta start.sh, depois o caminho alternativo, e espera pelo binder.
     */
    fun startShizukuOnConnection(context: Context, log: (String) -> Unit): StepOutcome {
        log(context.getString(R.string.pair_starting))
        val first = runShell(context, SHIZUKU_START_SCRIPT)
        if (first is StepOutcome.Failed) return first
        var output = (first as StepOutcome.Ok).detail
        if (outputSaysMissingFile(output)) {
            log(context.getString(R.string.pair_trying_alt_script))
            val second = runShell(context, SHIZUKU_START_SCRIPT_ALT)
            if (second is StepOutcome.Failed) return second
            output = (second as StepOutcome.Ok).detail
            if (outputSaysMissingFile(output)) {
                return StepOutcome.Failed(R.string.pair_err_start_script, output)
            }
        }
        // O servidor arranca em segundo plano: esperar pelo binder do Shizuku.
        repeat(20) {
            if (ShizukuShell.isPaired()) return StepOutcome.Ok(output)
            Thread.sleep(500)
        }
        return if (ShizukuShell.isPaired()) StepOutcome.Ok(output)
        else StepOutcome.Failed(R.string.pair_err_shizuku_not_started, output)
    }

    /**
     * Fluxo completo "ligar e arrancar", com alternativas em cadeia:
     * 1) descobrir o serviço de ligação por mDNS e ligar;
     * 2) se falhar, descoberta automática (connectTls);
     * 3) se falhar, erro exato do último passo.
     * O pareamento tem de já estar feito (se não estiver, devolve
     * pair_err_not_paired e a UI pede o código).
     */
    fun startShizukuAuto(context: Context, log: (String) -> Unit): StepOutcome {
        log(context.getString(R.string.pair_searching_connect))
        var lastError: StepOutcome.Failed? = null
        repeat(2) { attempt ->
            val svc = discoverConnectService(context, DISCOVERY_QUICK_MS)
            if (svc != null) {
                log(context.getString(R.string.pair_found_connect, svc.first, svc.second))
                val connected = connect(context, svc.first, svc.second)
                if (connected is StepOutcome.Ok) {
                    return startShizukuOnConnection(context, log)
                }
                lastError = connected as? StepOutcome.Failed
                if (connected is StepOutcome.Failed &&
                    connected.messageRes == R.string.pair_err_not_paired
                ) {
                    return connected // sem pareamento não vale tentar mais nada
                }
            }
            if (attempt == 0) Thread.sleep(1_000)
        }
        log(context.getString(R.string.pair_trying_auto_connect))
        val auto = connectAuto(context, CONNECT_TIMEOUT_MS)
        if (auto is StepOutcome.Ok) {
            return startShizukuOnConnection(context, log)
        }
        if (auto is StepOutcome.Failed &&
            auto.messageRes == R.string.pair_err_not_paired
        ) {
            return auto
        }
        return lastError
            ?: (auto as? StepOutcome.Failed)
            ?: StepOutcome.Failed(R.string.pair_err_no_connect_service)
    }

    /**
     * "Ligar por porta": liga ao host:porta escritos pelo utilizador
     * (ex.: a porta da depuração sem fios) e arranca o Shizuku.
     * Aceita "192.168.1.10:12345" ou só "12345" (usa 127.0.0.1).
     */
    fun connectByPort(context: Context, hostPort: String, log: (String) -> Unit): StepOutcome {
        val trimmed = hostPort.trim()
        val (host, port) = parseHostPort(trimmed)
            ?: return StepOutcome.Failed(R.string.pair_err_bad_host_port, trimmed)
        log(context.getString(R.string.pair_connecting_to, host, port))
        val connected = connect(context, host, port)
        if (connected is StepOutcome.Failed) return connected
        return startShizukuOnConnection(context, log)
    }

    /** "host:porta" ou "porta" (usa 127.0.0.1). Devolve null se inválido. */
    fun parseHostPort(text: String): Pair<String, Int>? {
        val t = text.trim()
        if (t.isEmpty()) return null
        return try {
            if (":" in t) {
                val host = t.substringBefore(":").trim().ifEmpty { "127.0.0.1" }
                val port = t.substringAfter(":").trim().toInt()
                if (port !in 1..65535) null else host to port
            } else {
                val port = t.toInt()
                if (port !in 1..65535) null else "127.0.0.1" to port
            }
        } catch (e: Exception) {
            null
        }
    }
}
