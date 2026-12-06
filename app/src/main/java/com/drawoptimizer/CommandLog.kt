package com.drawoptimizer

/**
 * Registo central de comandos executados: comando exato, código de saída
 * e saída. Cada mudança lida de volta do Android mostra um veredito.
 * Fica em memória durante a sessão; o LogActivity mostra e partilha.
 */
object CommandLog {

    data class Entry(
        val command: String,
        val exitCode: Int,
        val output: String,
        val timeMillis: Long = System.currentTimeMillis(),
    )

    private val entries = mutableListOf<Entry>()

    @Synchronized
    fun add(command: String, result: ShizukuShell.Result) {
        entries.add(0, Entry(command, result.exitCode, result.output))
        if (entries.size > 300) entries.removeAt(entries.size - 1)
    }

    @Synchronized
    fun all(): List<Entry> = entries.toList()

    @Synchronized
    fun clear() = entries.clear()
}
