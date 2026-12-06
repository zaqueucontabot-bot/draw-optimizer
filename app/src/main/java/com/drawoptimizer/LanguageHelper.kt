package com.drawoptimizer

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Idiomas: português (padrão) e inglês, com seletor dentro do app.
 * A escolha fica guardada; sem escolha, o padrão é português.
 */
object LanguageHelper {

    private const val PREFS = "draw_optimizer_prefs"
    private const val KEY_LANG = "language"
    const val PT = "pt"
    const val EN = "en"

    fun current(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANG, PT) ?: PT

    /** Aplica o idioma guardado (ou português, se ainda não houver escolha). */
    fun applySaved(context: Context) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(current(context)))
    }

    fun set(context: Context, lang: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_LANG, lang).apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
    }
}
