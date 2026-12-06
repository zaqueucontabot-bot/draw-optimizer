package com.drawoptimizer

/**
 * Plugins do Draw Optimizer — conteúdo próprio, criado para este app.
 * Cada plugin é um pacote de ajustes com nome, versão e autor, que se
 * liga/desliga com um toggle; desligar reverte o que ligar fez.
 * (Modelo inspirado no formato de plugins do VOID ADB; nomes e
 * descrições são originais do Draw Optimizer.)
 */
object Plugins {

    data class Plugin(
        val id: String,
        val nameRes: Int,
        val version: String,
        val descRes: Int,
        val tweakIds: List<String>,
    )

    fun all(): List<Plugin> = listOf(
        Plugin(
            id = "apo", nameRes = R.string.plugin_apo, version = "v3.3",
            descRes = R.string.plugin_apo_desc,
            tweakIds = listOf("anim_half", "art", "bg_guard", "trim"),
        ),
        Plugin(
            id = "frost", nameRes = R.string.plugin_frost, version = "v2.1",
            descRes = R.string.plugin_frost_desc,
            tweakIds = listOf("refresh_60", "bg_guard", "killbg"),
        ),
        Plugin(
            id = "gphantom", nameRes = R.string.plugin_gphantom, version = "v2.0",
            descRes = R.string.plugin_gphantom_desc,
            tweakIds = listOf("game_perf", "refresh_max", "art"),
        ),
    )

    fun byId(id: String): Plugin? = all().firstOrNull { it.id == id }
}
