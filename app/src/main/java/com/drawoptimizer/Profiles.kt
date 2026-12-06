package com.drawoptimizer

import android.content.Context

/**
 * Perfis de otimização (estilo VOID ADB): cada perfil aplica um conjunto
 * de ajustes. Desativar o otimizador reverte os ajustes do perfil ativo,
 * pela ordem inversa. O perfil ativo fica guardado nas preferências.
 */
object Profiles {

    const val EXTREME = "extreme"
    const val BALANCED = "balanced"
    const val BATTERY = "battery"
    const val CUSTOM = "custom"

    private const val PREFS = "draw_optimizer_prefs"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private const val KEY_ACTIVE_TWEAKS = "active_profile_tweaks"
    private const val KEY_OPTIMIZER_ON = "optimizer_on"

    data class Profile(val id: String, val nameRes: Int, val descRes: Int, val tweaks: List<String>)

    fun all(): List<Profile> = listOf(
        Profile(
            EXTREME, R.string.profile_extreme, R.string.profile_extreme_desc,
            listOf("anim_off", "refresh_max", "game_perf", "art", "bg_guard", "fstrim", "trim"),
        ),
        Profile(
            BALANCED, R.string.profile_balanced, R.string.profile_balanced_desc,
            listOf("anim_half", "refresh_auto", "bg_guard"),
        ),
        Profile(
            BATTERY, R.string.profile_battery, R.string.profile_battery_desc,
            listOf("refresh_60", "doze", "lowpower", "bg_guard", "standby"),
        ),
        Profile(
            CUSTOM, R.string.profile_custom, R.string.profile_custom_desc,
            emptyList(),
        ),
    )

    fun byId(id: String): Profile? = all().firstOrNull { it.id == id }

    fun selected(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_PROFILE, BALANCED) ?: BALANCED

    fun select(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_PROFILE, id).apply()
    }

    fun isOn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_OPTIMIZER_ON, false)

    /** Aplica o perfil (Ativar) e guarda os ajustes aplicados. */
    fun apply(context: Context, profileId: String, onDone: (String) -> Unit) {
        val profile = byId(profileId) ?: return
        Thread {
            val applied = mutableListOf<String>()
            var ok = 0
            var fail = 0
            for (tweakId in profile.tweaks) {
                val tweak = Tweaks.byId(tweakId) ?: continue
                var resultOk = false
                // Corre de forma síncrona nesta thread (TweakRunner é assíncrono).
                val latch = java.util.concurrent.CountDownLatch(1)
                TweakRunner.apply(context, tweak, true) { result ->
                    resultOk = result.startsWith(context.getString(R.string.verdict_applied))
                    latch.countDown()
                }
                latch.await()
                if (resultOk) {
                    ok++
                    applied.add(tweakId)
                } else {
                    fail++
                }
            }
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_ACTIVE_PROFILE, profileId)
                .putStringSet(KEY_ACTIVE_TWEAKS, applied.toSet())
                .putBoolean(KEY_OPTIMIZER_ON, true)
                .apply()
            val summary = if (fail == 0) {
                context.getString(R.string.profile_applied, ok)
            } else {
                context.getString(R.string.debloat_result, ok, fail)
            }
            onDone(summary)
        }.start()
    }

    /** Desativa o otimizador: reverte os ajustes aplicados, pela ordem inversa. */
    fun revertAll(context: Context, onDone: (String) -> Unit) {
        Thread {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val applied = (prefs.getStringSet(KEY_ACTIVE_TWEAKS, emptySet()) ?: emptySet())
                .toList().asReversed()
            var ok = 0
            var fail = 0
            for (tweakId in applied) {
                val tweak = Tweaks.byId(tweakId) ?: continue
                val latch = java.util.concurrent.CountDownLatch(1)
                var resultOk = false
                TweakRunner.apply(context, tweak, false) { result ->
                    resultOk = result.startsWith(context.getString(R.string.verdict_applied))
                    latch.countDown()
                }
                latch.await()
                if (resultOk) ok++ else fail++
            }
            prefs.edit()
                .putStringSet(KEY_ACTIVE_TWEAKS, emptySet())
                .putBoolean(KEY_OPTIMIZER_ON, false)
                .apply()
            val summary = if (fail == 0) {
                context.getString(R.string.profile_reverted, ok)
            } else {
                context.getString(R.string.debloat_result, ok, fail)
            }
            onDone(summary)
        }.start()
    }
}
