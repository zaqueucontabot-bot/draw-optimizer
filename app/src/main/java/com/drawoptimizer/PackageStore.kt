package com.drawoptimizer

/**
 * Leitura de pacotes instalados via `pm` (Shizuku) e verificação de estado
 * lida de volta do Android — nada é assumido, tudo é conferido.
 */
object PackageStore {

    enum class State { ENABLED, DISABLED, UNINSTALLED, UNKNOWN }

    data class AppPackage(
        val pkg: String,
        val uid: Int = -1,
        val isSystem: Boolean = false,
        var state: State = State.UNKNOWN,
    )

    private val pkgLine = Regex("""^package:(\S+)(?:\s+uid:(\d+))?""")

    private fun parseList(output: String): List<AppPackage> {
        val list = mutableListOf<AppPackage>()
        for (line in output.lines()) {
            val m = pkgLine.find(line.trim()) ?: continue
            val uid = m.groupValues.getOrNull(2)?.toIntOrNull() ?: -1
            list.add(AppPackage(m.groupValues[1], uid))
        }
        return list
    }

    /** Todos os pacotes do sistema (`pm list packages -s`). */
    fun listSystem(): List<AppPackage> {
        val r = ShizukuShell.run("pm list packages -s -U")
        if (!r.ok) return emptyList()
        val disabled = disabledSet()
        val uninstalled = uninstalledSet()
        return parseList(r.output).map {
            it.copy(
                isSystem = true,
                state = when {
                    uninstalled.contains(it.pkg) -> State.UNINSTALLED
                    disabled.contains(it.pkg) -> State.DISABLED
                    else -> State.ENABLED
                },
            )
        }.sortedBy { it.pkg }
    }

    /** Pacotes de utilizador (`pm list packages -3`). */
    fun listUser(): List<AppPackage> {
        val r = ShizukuShell.run("pm list packages -3 -U")
        if (!r.ok) return emptyList()
        val disabled = disabledSet()
        return parseList(r.output).map {
            it.copy(isSystem = false, state = if (disabled.contains(it.pkg)) State.DISABLED else State.ENABLED)
        }.sortedBy { it.pkg }
    }

    /** Conjunto de pacotes desativados (`pm list packages -d`). */
    fun disabledSet(): Set<String> {
        val r = ShizukuShell.run("pm list packages -d")
        if (!r.ok) return emptySet()
        return parseList(r.output).map { it.pkg }.toSet()
    }

    /** Conjunto de pacotes desinstalados para o utilizador 0 (`pm list packages -u`). */
    fun uninstalledSet(): Set<String> {
        val installed = ShizukuShell.run("pm list packages").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        val withUninstalled = ShizukuShell.run("pm list packages -u").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        return withUninstalled - installed
    }

    /** Estado atual de um pacote, lido do Android. */
    fun stateOf(pkg: String): State {
        if (uninstalledSet().contains(pkg)) return State.UNINSTALLED
        if (disabledSet().contains(pkg)) return State.DISABLED
        val r = ShizukuShell.run("pm list packages $pkg")
        return if (r.ok && r.output.contains(pkg)) State.ENABLED else State.UNKNOWN
    }

    /** UID de um pacote (`pm list packages -U <pkg>`). */
    fun uidOf(pkg: String): Int {
        val r = ShizukuShell.run("pm list packages -U $pkg")
        if (!r.ok) return -1
        return parseList(r.output).firstOrNull()?.uid ?: -1
    }
}
