package com.drawoptimizer

import android.content.Context
import android.content.pm.ApplicationInfo

/**
 * Catálogo de ajustes (tweaks) com Ativar/Desativar reversível via Shizuku.
 *
 * Cada ajuste corre por comandos `settings`/`cmd`/`pm`/`sm` — todos
 * reversíveis: os valores originais das `settings` são guardados na
 * primeira alteração e repostos ao Desativar. O veredito é lido de volta
 * do Android (código de saída de cada comando).
 *
 * Categorias: boost, gpu, cpu, audio, games.
 */
object Tweaks {

    const val CAT_BOOST = "boost"
    const val CAT_GPU = "gpu"
    const val CAT_CPU = "cpu"
    const val CAT_AUDIO = "audio"
    const val CAT_GAMES = "games"

    const val ORIGINAL = "ORIGINAL"

    data class Tweak(
        val id: String,
        val category: String,
        val titleRes: Int,
        val descRes: Int,
        val infoRes: Int,
        val enableCmds: List<String> = emptyList(),
        val disableCmds: List<String> = emptyList(),
        val enableSettings: List<Triple<String, String, String>> = emptyList(),
        val disableSettings: List<Triple<String, String, String>> = emptyList(),
        val deleteOnEnable: List<Pair<String, String>> = emptyList(),
        val deleteOnDisable: List<Pair<String, String>> = emptyList(),
        val oneShot: Boolean = false,
        val gameMode: Int? = null,
        val gameModeDisable: Int? = null,
    )

    /** Apps pesados usados pelas guardas de 2º plano. */
    val heavyPackages = listOf(
        "com.facebook.katana",
        "com.instagram.android",
        "com.zhiliaoapp.musically",
        "com.google.android.youtube",
        "com.whatsapp",
        "com.spotify.music",
        "com.netflix.mediaclient",
        "com.snapchat.android",
    )

    private val animKeys = listOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale",
    )

    fun all(): List<Tweak> = listOf(
        // ---- BOOST ----
        Tweak(
            id = "turbo", category = CAT_BOOST,
            titleRes = R.string.tweak_turbo, descRes = R.string.tweak_turbo_desc, infoRes = R.string.explain_tweak_turbo,
            enableCmds = listOf(
                "cmd package bg-dexopt-job",
                "pm trim-caches 1073741824",
                "am kill-all",
            ),
            oneShot = true,
        ),
        Tweak(
            id = "art", category = CAT_BOOST,
            titleRes = R.string.tweak_art, descRes = R.string.tweak_art_desc, infoRes = R.string.explain_tweak_art,
            enableCmds = listOf("cmd package compile -m speed -a"),
            disableCmds = listOf("cmd package compile -m speed-profile -a"),
        ),
        Tweak(
            id = "trim", category = CAT_BOOST,
            titleRes = R.string.tweak_trim, descRes = R.string.tweak_trim_desc, infoRes = R.string.explain_tweak_trim,
            enableCmds = listOf("pm trim-caches 1073741824"),
            oneShot = true,
        ),
        Tweak(
            id = "fstrim", category = CAT_BOOST,
            titleRes = R.string.tweak_fstrim, descRes = R.string.tweak_fstrim_desc, infoRes = R.string.explain_tweak_fstrim,
            enableCmds = listOf("sm fstrim"),
            oneShot = true,
        ),
        Tweak(
            id = "idle", category = CAT_BOOST,
            titleRes = R.string.tweak_idle, descRes = R.string.tweak_idle_desc, infoRes = R.string.explain_tweak_idle,
            enableCmds = listOf("sm idle-maint run"),
            oneShot = true,
        ),
        Tweak(
            id = "killbg", category = CAT_BOOST,
            titleRes = R.string.tweak_killbg, descRes = R.string.tweak_killbg_desc, infoRes = R.string.explain_tweak_killbg,
            enableCmds = listOf("am kill-all"),
            oneShot = true,
        ),
        // ---- GPU ----
        Tweak(
            id = "refresh_max", category = CAT_GPU,
            titleRes = R.string.tweak_refresh_max, descRes = R.string.tweak_refresh_max_desc, infoRes = R.string.explain_tweak_refresh_max,
            enableSettings = listOf(
                Triple("system", "peak_refresh_rate", "120"),
                Triple("system", "min_refresh_rate", "120"),
            ),
            deleteOnDisable = listOf("system" to "peak_refresh_rate", "system" to "min_refresh_rate"),
        ),
        Tweak(
            id = "refresh_60", category = CAT_GPU,
            titleRes = R.string.tweak_refresh_60, descRes = R.string.tweak_refresh_60_desc, infoRes = R.string.explain_tweak_refresh_60,
            enableSettings = listOf(
                Triple("system", "peak_refresh_rate", "60"),
                Triple("system", "min_refresh_rate", "60"),
            ),
            deleteOnDisable = listOf("system" to "peak_refresh_rate", "system" to "min_refresh_rate"),
        ),
        Tweak(
            id = "refresh_auto", category = CAT_GPU,
            titleRes = R.string.tweak_refresh_auto, descRes = R.string.tweak_refresh_auto_desc, infoRes = R.string.explain_tweak_refresh_auto,
            deleteOnEnable = listOf("system" to "peak_refresh_rate", "system" to "min_refresh_rate"),
            disableSettings = listOf(
                Triple("system", "peak_refresh_rate", "120"),
                Triple("system", "min_refresh_rate", "120"),
            ),
        ),
        Tweak(
            id = "anim_off", category = CAT_GPU,
            titleRes = R.string.tweak_anim_off, descRes = R.string.tweak_anim_off_desc, infoRes = R.string.explain_tweak_anim_off,
            enableSettings = animKeys.map { Triple("global", it, "0") },
            disableSettings = animKeys.map { Triple("global", it, ORIGINAL) },
        ),
        Tweak(
            id = "anim_half", category = CAT_GPU,
            titleRes = R.string.tweak_anim_half, descRes = R.string.tweak_anim_half_desc, infoRes = R.string.explain_tweak_anim_half,
            enableSettings = animKeys.map { Triple("global", it, "0.5") },
            disableSettings = animKeys.map { Triple("global", it, ORIGINAL) },
        ),
        // ---- CPU ----
        Tweak(
            id = "bg_guard", category = CAT_CPU,
            titleRes = R.string.tweak_bg_guard, descRes = R.string.tweak_bg_guard_desc, infoRes = R.string.explain_tweak_bg_guard,
            enableCmds = heavyPackages.flatMap {
                listOf("cmd appops set $it RUN_IN_BACKGROUND ignore", "am set-standby-bucket $it restricted")
            },
            disableCmds = heavyPackages.flatMap {
                listOf("cmd appops set $it RUN_IN_BACKGROUND allow", "am set-standby-bucket $it active")
            },
        ),
        Tweak(
            id = "doze", category = CAT_CPU,
            titleRes = R.string.tweak_doze, descRes = R.string.tweak_doze_desc, infoRes = R.string.explain_tweak_doze,
            enableCmds = listOf("dumpsys deviceidle enable", "dumpsys deviceidle force-idle"),
            disableCmds = listOf("dumpsys deviceidle unforce", "dumpsys deviceidle enable"),
        ),
        Tweak(
            id = "standby", category = CAT_CPU,
            titleRes = R.string.tweak_standby, descRes = R.string.tweak_standby_desc, infoRes = R.string.explain_tweak_standby,
            enableCmds = heavyPackages.map { "am set-standby-bucket $it restricted" },
            disableCmds = heavyPackages.map { "am set-standby-bucket $it active" },
        ),
        Tweak(
            id = "lowpower", category = CAT_CPU,
            titleRes = R.string.tweak_lowpower, descRes = R.string.tweak_lowpower_desc, infoRes = R.string.explain_tweak_lowpower,
            enableSettings = listOf(Triple("global", "low_power", "1")),
            disableSettings = listOf(Triple("global", "low_power", "0")),
        ),
        // ---- ÁUDIO ----
        Tweak(
            id = "absvol", category = CAT_AUDIO,
            titleRes = R.string.tweak_absvol, descRes = R.string.tweak_absvol_desc, infoRes = R.string.explain_tweak_absvol,
            enableSettings = listOf(Triple("global", "bluetooth_disable_absolute_volume", "1")),
            disableSettings = listOf(Triple("global", "bluetooth_disable_absolute_volume", "0")),
        ),
        Tweak(
            id = "mono", category = CAT_AUDIO,
            titleRes = R.string.tweak_mono, descRes = R.string.tweak_mono_desc, infoRes = R.string.explain_tweak_mono,
            enableSettings = listOf(Triple("secure", "accessibility_mono_audio", "1")),
            disableSettings = listOf(Triple("secure", "accessibility_mono_audio", "0")),
        ),
        Tweak(
            id = "dtmf", category = CAT_AUDIO,
            titleRes = R.string.tweak_dtmf, descRes = R.string.tweak_dtmf_desc, infoRes = R.string.explain_tweak_dtmf,
            enableSettings = listOf(Triple("system", "dtmf_tone", "0")),
            disableSettings = listOf(Triple("system", "dtmf_tone", "1")),
        ),
        Tweak(
            id = "sfx", category = CAT_AUDIO,
            titleRes = R.string.tweak_sfx, descRes = R.string.tweak_sfx_desc, infoRes = R.string.explain_tweak_sfx,
            enableSettings = listOf(Triple("system", "sound_effects_enabled", "0")),
            disableSettings = listOf(Triple("system", "sound_effects_enabled", "1")),
        ),
        Tweak(
            id = "haptic", category = CAT_AUDIO,
            titleRes = R.string.tweak_haptic, descRes = R.string.tweak_haptic_desc, infoRes = R.string.explain_tweak_haptic,
            enableSettings = listOf(Triple("system", "haptic_feedback_enabled", "0")),
            disableSettings = listOf(Triple("system", "haptic_feedback_enabled", "1")),
        ),
        // ---- JOGOS ----
        Tweak(
            id = "game_perf", category = CAT_GAMES,
            titleRes = R.string.tweak_game_perf, descRes = R.string.tweak_game_perf_desc, infoRes = R.string.explain_tweak_game_perf,
            gameMode = 2, gameModeDisable = 1,
        ),
        Tweak(
            id = "game_batt", category = CAT_GAMES,
            titleRes = R.string.tweak_game_batt, descRes = R.string.tweak_game_batt_desc, infoRes = R.string.explain_tweak_game_batt,
            gameMode = 3, gameModeDisable = 1,
        ),
        // ---- NOVOS (v4.2): ecra, bateria, notificacoes ----
        Tweak(
            id = "adaptive_brightness", category = CAT_GPU,
            titleRes = R.string.tweak_adaptive_brightness, descRes = R.string.tweak_adaptive_brightness_desc, infoRes = R.string.explain_tweak_adaptive_brightness,
            enableSettings = listOf(Triple("system", "screen_brightness_mode", "1")),
            disableSettings = listOf(Triple("system", "screen_brightness_mode", ORIGINAL)),
        ),
        Tweak(
            id = "font_scale", category = CAT_GPU,
            titleRes = R.string.tweak_font_scale, descRes = R.string.tweak_font_scale_desc, infoRes = R.string.explain_tweak_font_scale,
            enableSettings = listOf(Triple("system", "font_scale", "1.15")),
            disableSettings = listOf(Triple("system", "font_scale", ORIGINAL)),
        ),
        Tweak(
            id = "dark_force", category = CAT_GPU,
            titleRes = R.string.tweak_dark_force, descRes = R.string.tweak_dark_force_desc, infoRes = R.string.explain_tweak_dark_force,
            enableSettings = listOf(Triple("secure", "ui_night_mode", "2")),
            disableSettings = listOf(Triple("secure", "ui_night_mode", ORIGINAL)),
        ),
        Tweak(
            id = "auto_rotate", category = CAT_GPU,
            titleRes = R.string.tweak_auto_rotate, descRes = R.string.tweak_auto_rotate_desc, infoRes = R.string.explain_tweak_auto_rotate,
            enableSettings = listOf(Triple("system", "accelerometer_rotation", "1")),
            disableSettings = listOf(Triple("system", "accelerometer_rotation", "0")),
        ),
        Tweak(
            id = "batt_percent", category = CAT_CPU,
            titleRes = R.string.tweak_batt_percent, descRes = R.string.tweak_batt_percent_desc, infoRes = R.string.explain_tweak_batt_percent,
            enableSettings = listOf(Triple("system", "status_bar_show_battery_percent", "1")),
            disableSettings = listOf(Triple("system", "status_bar_show_battery_percent", "0")),
        ),
        Tweak(
            id = "screen_timeout", category = CAT_CPU,
            titleRes = R.string.tweak_screen_timeout, descRes = R.string.tweak_screen_timeout_desc, infoRes = R.string.explain_tweak_screen_timeout,
            enableSettings = listOf(Triple("system", "screen_off_timeout", "300000")),
            disableSettings = listOf(Triple("system", "screen_off_timeout", ORIGINAL)),
        ),
        Tweak(
            id = "notif_badges", category = CAT_CPU,
            titleRes = R.string.tweak_notif_badges, descRes = R.string.tweak_notif_badges_desc, infoRes = R.string.explain_tweak_notif_badges,
            enableSettings = listOf(Triple("secure", "notification_badging", "1")),
            disableSettings = listOf(Triple("secure", "notification_badging", "0")),
        ),
        Tweak(
            id = "heads_up", category = CAT_CPU,
            titleRes = R.string.tweak_heads_up, descRes = R.string.tweak_heads_up_desc, infoRes = R.string.explain_tweak_heads_up,
            enableSettings = listOf(Triple("global", "heads_up_notifications_enabled", "1")),
            disableSettings = listOf(Triple("global", "heads_up_notifications_enabled", "0")),
        ),
        Tweak(
            id = "stay_on", category = CAT_CPU,
            titleRes = R.string.tweak_stay_on, descRes = R.string.tweak_stay_on_desc, infoRes = R.string.explain_tweak_stay_on,
            enableSettings = listOf(Triple("global", "stay_on_while_plugged_in", "3")),
            disableSettings = listOf(Triple("global", "stay_on_while_plugged_in", "0")),
        ),
    )

    fun byId(id: String): Tweak? = all().firstOrNull { it.id == id }

    fun byCategory(category: String): List<Tweak> = all().filter { it.category == category }

    fun titleFor(context: Context, id: String): String =
        byId(id)?.let { context.getString(it.titleRes) } ?: id
}

/** Executa um ajuste (Ativar ou Desativar), guardando os originais. */
object TweakRunner {

    private const val PREFS = "draw_optimizer_prefs"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun saveOriginal(context: Context, namespace: String, key: String) {
        val prefKey = "orig_${namespace}_$key"
        if (!prefs(context).contains(prefKey)) {
            val current = ShizukuShell.settingsGet(namespace, key)
            prefs(context).edit().putString(prefKey, current ?: "").apply()
        }
    }

    private fun restoreOriginal(context: Context, namespace: String, key: String): Boolean {
        val prefKey = "orig_${namespace}_$key"
        val orig = prefs(context).getString(prefKey, null)
        return if (!orig.isNullOrEmpty()) {
            ShizukuShell.settingsPut(namespace, key, orig).ok
        } else if (key.endsWith("_animation_scale") || key == "animator_duration_scale") {
            ShizukuShell.settingsPut(namespace, key, "1").ok
        } else {
            ShizukuShell.run("settings delete $namespace $key").ok
        }
    }

    private fun installedGames(context: Context): List<String> {
        return try {
            context.packageManager.getInstalledApplications(0)
                .filter { it.category == ApplicationInfo.CATEGORY_GAME }
                .map { it.packageName }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private var gameServiceChecked: Boolean? = null

    /** O serviço `game` só existe no Android 12+; no 11 o comando falha sempre. */
    private fun gameServiceAvailable(): Boolean {
        gameServiceChecked?.let { return it }
        val r = ShizukuShell.run("service check game")
        val found = r.ok && r.output.contains("found") && !r.output.contains("not found")
        gameServiceChecked = found
        return found
    }

    /** Corre o ajuste numa thread e chama onDone com o resumo. */
    fun apply(context: Context, tweak: Tweaks.Tweak, enable: Boolean, onDone: (String) -> Unit) {
        Thread {
            var ok = 0
            var fail = 0
            fun count(r: ShizukuShell.Result) { if (r.ok) ok++ else fail++ }

            if (tweak.gameMode != null || tweak.gameModeDisable != null) {
                if (gameServiceAvailable()) {
                    tweak.gameMode?.let { mode ->
                        if (enable) {
                            for (pkg in installedGames(context)) {
                                count(ShizukuShell.run("cmd game set --mode $mode $pkg"))
                            }
                        }
                    }
                    if (!enable) {
                        tweak.gameModeDisable?.let { mode ->
                            for (pkg in installedGames(context)) {
                                count(ShizukuShell.run("cmd game set --mode $mode $pkg"))
                            }
                        }
                    }
                }
            }
            val settings = if (enable) tweak.enableSettings else tweak.disableSettings
            for ((ns, key, value) in settings) {
                if (enable) saveOriginal(context, ns, key)
                if (value == Tweaks.ORIGINAL) {
                    if (restoreOriginal(context, ns, key)) ok++ else fail++
                } else {
                    count(ShizukuShell.settingsPut(ns, key, value))
                }
            }
            for ((ns, key) in if (enable) tweak.deleteOnEnable else tweak.deleteOnDisable) {
                count(ShizukuShell.run("settings delete $ns $key"))
            }
            val cmds = if (enable) tweak.enableCmds else tweak.disableCmds
            for (cmd in cmds) count(ShizukuShell.run(cmd))

            val total = ok + fail
            val result = if (total == 0) {
                context.getString(R.string.verdict_not_applied)
            } else if (fail == 0) {
                context.getString(R.string.verdict_applied) + " ($ok)"
            } else {
                context.getString(R.string.debloat_result, ok, fail)
            }
            onDone(result)
        }.start()
    }
}
