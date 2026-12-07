package com.drawoptimizer

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

/**
 * Leitura de pacotes instalados via PackageManager — funciona SEM
 * Shizuku nem root, por isso a lista do debloat nunca fica vazia
 * num aparelho normal. O Shizuku só é usado para refinar estados
 * (desativado / desinstalado para o utilizador 0) e para as AÇÕES
 * (desativar, ativar, desinstalar), que continuam a exigi-lo.
 * O estado é sempre lido de volta do Android, nunca inventado:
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

    private fun isSystemApp(app: ApplicationInfo): Boolean =
        (app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0

    @Suppress("DEPRECATION")
    private fun installedApps(pm: PackageManager, flags: Int): List<ApplicationInfo> = try {
        pm.getInstalledApplications(flags)
    } catch (e: Exception) {
        emptyList()
    }

    private fun labelOf(pm: PackageManager, app: ApplicationInfo): String = try {
        pm.getApplicationLabel(app).toString()
    } catch (e: Exception) {
        app.packageName
    }

    /**
     * TODAS as apps instaladas, com PackageManager: inclui apps
     * desinstaladas para o utilizador 0 (GET_UNINSTALLED_PACKAGES)
     * e nenhuma app do sistema fica de fora. Sem Shizuku, o estado
     * vem de ApplicationInfo.enabled; com Shizuku, é refinado com
     * `pm list packages -d` / `-u`, que é a fonte mais exata.
     */
    fun listAll(context: Context): List<AppPackage> {
        val pm = context.packageManager
        val allApps = installedApps(pm, PackageManager.GET_UNINSTALLED_PACKAGES)
        if (allApps.isEmpty()) return emptyList()
        val installedPkgs = installedApps(pm, 0).map { it.packageName }.toSet()
        val disabled = if (ShizukuShell.isPaired()) disabledSet() else emptySet()
        val uninstalled = if (ShizukuShell.isPaired()) uninstalledSet() else emptySet()
        return allApps.map { app ->
            val state = when {
                app.packageName in uninstalled || app.packageName !in installedPkgs -> State.UNINSTALLED
                app.packageName in disabled || !app.enabled -> State.DISABLED
                else -> State.ENABLED
            }
            AppPackage(app.packageName, app.uid, isSystemApp(app), state, labelOf(pm, app))
        }.sortedWith(compareBy({ !it.isSystem }, { it.label.lowercase() }))
    }

    /** Apps do sistema instaladas (PackageManager; sem Shizuku). */
    fun listSystem(context: Context): List<AppPackage> {
        val pm = context.packageManager
        val disabled = if (ShizukuShell.isPaired()) disabledSet() else emptySet()
        val uninstalled = if (ShizukuShell.isPaired()) uninstalledSet() else emptySet()
        return installedApps(pm, PackageManager.GET_UNINSTALLED_PACKAGES)
            .filter { isSystemApp(it) }
            .map {
                val state = when {
                    it.packageName in uninstalled -> State.UNINSTALLED
                    it.packageName in disabled || !it.enabled -> State.DISABLED
                    else -> State.ENABLED
                }
                AppPackage(it.packageName, it.uid, true, state, labelOf(pm, it))
            }.sortedBy { it.label.lowercase() }
    }

    /** Apps de utilizador instaladas (PackageManager; sem Shizuku). */
    fun listUser(context: Context): List<AppPackage> {
        val pm = context.packageManager
        val disabled = if (ShizukuShell.isPaired()) disabledSet() else emptySet()
        return installedApps(pm, 0)
            .filter { !isSystemApp(it) }
            .map {
                val state = if (it.packageName in disabled || !it.enabled) State.DISABLED else State.ENABLED
                AppPackage(it.packageName, it.uid, false, state, labelOf(pm, it))
            }.sortedBy { it.label.lowercase() }
    }

    /** Conjunto de pacotes desativados: `pm` via Shizuku, senão PackageManager. */
    fun disabledSet(): Set<String> {
        if (ShizukuShell.isPaired()) {
            val r = ShizukuShell.run("pm list packages -d")
            if (r.ok) return parseList(r.output).map { it.pkg }.toSet()
        }
        return emptySet()
    }

    /** Conjunto de pacotes desativados, lido com PackageManager. */
    fun disabledSet(context: Context): Set<String> {
        if (ShizukuShell.isPaired()) {
            val r = ShizukuShell.run("pm list packages -d")
            if (r.ok) return parseList(r.output).map { it.pkg }.toSet()
        }
        return installedApps(context.packageManager, 0)
            .filter { !it.enabled }.map { it.packageName }.toSet()
    }

    /** Conjunto de pacotes desinstalados para o utilizador 0. */
    fun uninstalledSet(): Set<String> {
        if (!ShizukuShell.isPaired()) return emptySet()
        val installed = ShizukuShell.run("pm list packages").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        val withUninstalled = ShizukuShell.run("pm list packages -u").let {
            if (it.ok) parseList(it.output).map { p -> p.pkg }.toSet() else emptySet()
        }
        return withUninstalled - installed
    }

    /** Conjunto de pacotes desinstalados para o utilizador 0 (PackageManager). */
    fun uninstalledSet(context: Context): Set<String> {
        if (ShizukuShell.isPaired()) return uninstalledSet()
        val pm = context.packageManager
        val installed = installedApps(pm, 0).map { it.packageName }.toSet()
        val all = installedApps(pm, PackageManager.GET_UNINSTALLED_PACKAGES)
            .map { it.packageName }.toSet()
        return all - installed
    }

    /** Estado atual de um pacote, lido do Android (PackageManager primeiro). */
    fun stateOf(context: Context, pkg: String): State {
        val pm = context.packageManager
        return try {
            @Suppress("DEPRECATION")
            val app = pm.getApplicationInfo(pkg, PackageManager.GET_UNINSTALLED_PACKAGES)
            val installed = try {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
                true
            } catch (e: PackageManager.NameNotFoundException) {
                false
            }
            when {
                !installed -> State.UNINSTALLED
                !app.enabled -> State.DISABLED
                else -> State.ENABLED
            }
        } catch (e: PackageManager.NameNotFoundException) {
            if (uninstalledSet(context).contains(pkg)) State.UNINSTALLED
            else if (ShizukuShell.isPaired()) {
                val r = ShizukuShell.run("pm list packages $pkg")
                if (r.ok && r.output.contains(pkg)) State.ENABLED else State.UNKNOWN
            } else {
                State.UNKNOWN
            }
        } catch (e: Exception) {
            State.UNKNOWN
        }
    }

    /** UID de um pacote (PackageManager primeiro, `pm` via Shizuku a seguir). */
    fun uidOf(context: Context, pkg: String): Int {
        try {
            @Suppress("DEPRECATION")
            return context.packageManager.getApplicationInfo(pkg, 0).uid
        } catch (e: Exception) {
            // cai para o Shizuku
        }
        if (!ShizukuShell.isPaired()) return -1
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
