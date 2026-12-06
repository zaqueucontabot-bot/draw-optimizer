package com.drawoptimizer

import android.content.Context

/**
 * Snapshots antes de mudanças arriscadas: guarda o estado anterior
 * (ativo / desativado / removido) de cada pacote, para desfazer por pacote.
 */
object SnapshotStore {

    private const val PREFS = "draw_optimizer_snapshots"
    private const val KEY = "snapshots"

    /** Guarda o estado atual de um pacote (antes de o alterar). */
    fun save(context: Context, pkg: String, state: PackageStore.State) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val map = loadAll(context).toMutableMap()
        if (!map.containsKey(pkg)) map[pkg] = state.name
        prefs.edit().putString(KEY, map.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }

    fun loadAll(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull {
            val parts = it.split("=")
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
    }

    fun savedState(context: Context, pkg: String): PackageStore.State? {
        val name = loadAll(context)[pkg] ?: return null
        return try {
            PackageStore.State.valueOf(name)
        } catch (e: Exception) {
            null
        }
    }

    /** Repõe um pacote no estado guardado. Devolve o veredito. */
    fun restore(context: Context, pkg: String): String {
        val saved = savedState(context, pkg) ?: return "Sem snapshot guardado para $pkg."
        val result = when (saved) {
            PackageStore.State.ENABLED -> ShizukuShell.run("pm enable $pkg")
            PackageStore.State.DISABLED -> ShizukuShell.run("pm disable-user --user 0 $pkg")
            PackageStore.State.UNINSTALLED -> ShizukuShell.run("cmd package install-existing --user 0 $pkg")
            PackageStore.State.UNKNOWN -> return "Estado guardado desconhecido."
        }
        return if (result.ok) "Restaurado: $pkg voltou a ${saved.name.lowercase()}." else "Falhou o restauro: ${result.output}"
    }

    fun forget(context: Context, pkg: String) {
        val map = loadAll(context).toMutableMap()
        map.remove(pkg)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, map.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }
}
