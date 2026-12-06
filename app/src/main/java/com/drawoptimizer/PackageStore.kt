package com.drawoptimizer

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

/**
 * Leitura de pacotes instalados via `pm` (Shizuku) + PackageManager —
 * o estado é sempre lido de volta do Android, nunca inventado:
 * ENABLED / DISABLED / UNINSTALLED / UNKNOWN (quando não dá para ler).
 */
object PackageStore {

    enum class State { ENABLED, DISABLED, UNINSTALLED, UNKNOWN }

    data class AppPackage(
        val pkg: String,
        val uid: Int = -1,
        val isSystem: Boolean = false,
        var state: State = State.UNKNOWN,
        val label: String = pkg,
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

    /**
     * TODOS os pacotes (`pm list packages -u` inclui desinstalados
     * para o utilizador 0): nome, estado real, sistema ou não.
     * Nenhuma app do sistema fica de fora.
     */
    fun listAll(context: Context): List<AppPackage> {
        val all = ShizukuShell.run("pm list packages -u -U").let {
            if (!it.ok) return emptyList()
            parseList(it.output)
        }
        if (all.isEmpty()) return emptyList()
        val installed = ShizukuShell.run("pm list packages -U").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        val disabled = disabledSet()
        val systemSet = ShizukuShell.run("pm list packages -s").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        val pm = context.packageManager
        val infoMap = try {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(0).associateBy { it.packageName }
        } catch (e: Exception) {
            emptyMap()
        }
        return all.map { p ->
            val info = infoMap[p.pkg]
            val appInfo = info?.applicationInfo
            val isSystem = p.pkg in systemSet ||
                (appInfo?.let { (it.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0 } == true)
            val label = try {
                appInfo?.let { pm.getApplicationLabel(it).toString() }
            } catch (e: Exception) {
                null
            } ?: p.pkg
            val state = when {
                p.pkg !in installed -> State.UNINSTALLED
                p.pkg in disabled -> State.DISABLED
                appInfo?.enabled == false -> State.DISABLED
                else -> State.ENABLED
            }
            AppPackage(p.pkg, p.uid, isSystem, state, label)
        }.sortedWith(compareBy({ !it.isSystem }, { it.label.lowercase() }))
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

    /** Ícone do app (null se não houver — ex.: desinstalado para o user 0). */
    fun loadIcon(pm: PackageManager, pkg: String): Drawable? {
        return try {
            pm.getApplicationIcon(pkg)
        } catch (e: Exception) {
            try {
                pm.getApplicationIcon("android")
            } catch (e2: Exception) {
                null
            }
        }
    }
}
