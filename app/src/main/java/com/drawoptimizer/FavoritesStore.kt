package com.drawoptimizer

import android.content.Context

/**
 * Favoritos: fixa módulos e ajustes com a estrela para aparecerem
 * na secção "Favoritos" da tela principal.
 * Guardado como "tipo:id:título" nas preferências do app.
 */
object FavoritesStore {

    private const val PREFS = "draw_optimizer_prefs"
    private const val KEY = "favorites"

    data class Fav(val type: String, val id: String, val title: String) {
        fun encode(): String = "$type|$id|$title"
    }

    fun all(context: Context): List<Fav> {
        val set = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY, emptySet()) ?: emptySet()
        return set.mapNotNull { raw ->
            val parts = raw.split("|")
            if (parts.size == 3) Fav(parts[0], parts[1], parts[2]) else null
        }.sortedBy { it.title }
    }

    fun isFavorite(context: Context, type: String, id: String): Boolean =
        all(context).any { it.type == type && it.id == id }

    fun toggle(context: Context, type: String, id: String, title: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = all(context).toMutableList()
        val existing = current.firstOrNull { it.type == type && it.id == id }
        val nowFav = if (existing != null) {
            current.remove(existing)
            false
        } else {
            current.add(Fav(type, id, title))
            true
        }
        prefs.edit().putStringSet(KEY, current.map { it.encode() }.toSet()).apply()
        return nowFav
    }
}
