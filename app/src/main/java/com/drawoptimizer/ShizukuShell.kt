package com.drawoptimizer

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.File

/**
 * Execução de comandos via Shizuku (pareado por ADB).
 *
 * Na API 13.1.5 o `Shizuku.newProcess` não é acessível diretamente,
 * por isso é chamado por reflexão (mesma correção que deixou a build #10 verde).
 * Nada aqui usa root direto: tudo passa pelo Shizuku.
 */
object ShizukuShell {

    data class Result(val exitCode: Int, val output: String) {
        val ok: Boolean get() = exitCode == 0
    }

    /** Estados reais do Shizuku, por ordem de verificação. */
    enum class State {
        NOT_INSTALLED,
        NOT_RUNNING,
        NOT_AUTHORIZED,
        PAIRED,
    }

    fun isPaired(): Boolean = try { Shizuku.pingBinder() } catch (e: Exception) { false }

    fun isAuthorized(): Boolean =
        isPaired() && try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }

    /** Estado completo: app Shizuku instalado? serviço a correr? autorizado? */
    fun state(context: Context): State {
        if (!isShizukuAppInstalled(context)) return State.NOT_INSTALLED
        if (!isPaired()) return State.NOT_RUNNING
        return if (isAuthorized()) State.PAIRED else State.NOT_AUTHORIZED
    }

    fun isShizukuAppInstalled(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Chama Shizuku.newProcess por reflexão (tenta as assinaturas conhecidas). */
    private fun newProcess(cmd: Array<String>): Process? {
        val candidates = listOf(
            arrayOf<Class<*>>(Array<String>::class.java, Array<String>::class.java, String::class.java),
            arrayOf<Class<*>>(Array<String>::class.java, Array<String>::class.java, File::class.java),
        )
        for (sig in candidates) {
            try {
                val m = Shizuku::class.java.getDeclaredMethod("newProcess", *sig)
                m.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                return m.invoke(null, cmd, null, null) as? Process
            } catch (e: Exception) {
                // tenta a próxima assinatura
            }
        }
        return null
    }

    /** Corre `sh -c "<cmd>"` via Shizuku e devolve código de saída + saída. */
    fun run(cmd: String): Result {
        val process = newProcess(arrayOf("sh", "-c", cmd))
            ?: return Result(-1, "Shizuku.newProcess indisponível nesta versão da API.")
        val out = StringBuilder()
        val t1 = Thread {
            try {
                process.inputStream.bufferedReader().forEachLine { out.appendLine(it) }
            } catch (e: Exception) {
                // ignora
            }
        }
        val t2 = Thread {
            try {
                process.errorStream.bufferedReader().forEachLine { out.appendLine(it) }
            } catch (e: Exception) {
                // ignora
            }
        }
        t1.start()
        t2.start()
        val code = try {
            process.waitFor()
        } catch (e: Exception) {
            -1
        }
        t1.join(3000)
        t2.join(3000)
        val result = Result(code, out.toString().trim())
        CommandLog.add(cmd, result)
        return result
    }

    fun runAsync(cmd: String, onDone: (Result) -> Unit) {
        Thread { onDone(run(cmd)) }.start()
    }

    fun settingsGet(namespace: String, key: String): String? {
        val r = run("settings get $namespace $key")
        if (!r.ok) return null
        val v = r.output.trim()
        return if (v.isEmpty() || v == "null") null else v
    }

    fun settingsPut(namespace: String, key: String, value: String): Result =
        run("settings put $namespace $key $value")

    /**
     * Corre um script inteiro de uma vez (`sh -s`, conteúdo no stdin).
     * Os scripts têm blocos { }, funções e redirecionamentos — correr
     * linha a linha com `sh -c` partia-os (erros de sintaxe, funções
     * nunca definidas) e contava falhas falsas.
     */
    fun runScriptContent(script: String): Result {
        val process = newProcess(arrayOf("sh", "-s"))
            ?: return Result(-1, "Shizuku.newProcess indisponível nesta versão da API.")
        val out = StringBuilder()
        val t1 = Thread {
            try {
                process.inputStream.bufferedReader().forEachLine { out.appendLine(it) }
            } catch (e: Exception) {
                // ignora
            }
        }
        val t2 = Thread {
            try {
                process.errorStream.bufferedReader().forEachLine { out.appendLine(it) }
            } catch (e: Exception) {
                // ignora
            }
        }
        t1.start()
        t2.start()
        try {
            process.outputStream.bufferedWriter().use { it.write(script.replace("\r\n", "\n")) }
        } catch (e: Exception) {
            // ignora
        }
        val code = try {
            process.waitFor()
        } catch (e: Exception) {
            -1
        }
        t1.join(3000)
        t2.join(3000)
        val result = Result(code, out.toString().trim())
        CommandLog.add("sh -s <script ${script.length} chars>", result)
        return result
    }

    /**
     * Executa o ficheiro inteiro em assets/scripts/<assetPath> de uma vez.
     */
    fun runScriptAsset(context: Context, assetPath: String): String {
        return try {
            val script = context.assets.open("scripts/$assetPath").bufferedReader().readText()
            val r = runScriptContent(script)
            if (r.ok) "$assetPath: aplicado." else "$assetPath: erro (código ${r.exitCode}). ${r.output.take(200)}"
        } catch (e: Exception) {
            "Não consegui ler $assetPath: ${e.message}"
        }
    }
}
