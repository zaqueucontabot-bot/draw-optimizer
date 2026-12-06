package com.drawoptimizer

/**
 * Execução com root (su), usada APENAS pela secção Root, separada do resto.
 * Nada do app corre como root fora daqui: tudo o resto passa pelo Shizuku.
 */
object RootShell {

    data class Result(val exitCode: Int, val output: String) {
        val ok: Boolean get() = exitCode == 0
    }

    fun isRooted(): Boolean {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val code = p.waitFor()
            code == 0
        } catch (e: Exception) {
            false
        }
    }

    /** Corre `su -c "<cmd>"` e devolve código de saída + saída. */
    fun run(cmd: String): Result {
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = StringBuilder()
            val t1 = Thread {
                try {
                    p.inputStream.bufferedReader().forEachLine { out.appendLine(it) }
                } catch (e: Exception) {
                }
            }
            val t2 = Thread {
                try {
                    p.errorStream.bufferedReader().forEachLine { out.appendLine(it) }
                } catch (e: Exception) {
                }
            }
            t1.start()
            t2.start()
            val code = p.waitFor()
            t1.join(3000)
            t2.join(3000)
            Result(code, out.toString().trim())
        } catch (e: Exception) {
            Result(-1, e.message ?: "su indisponível")
        }
    }
}
