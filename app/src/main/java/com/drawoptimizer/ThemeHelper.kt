package com.drawoptimizer

import android.app.Activity
import android.content.Context

/**
 * Aparência: Liquid Glass é o estilo principal; Preto AMOLED
 * normal é o modo sóbrio; Preto AMOLED com vídeo mantém o vídeo
 * de fundo ligado. A escolha fica guardada; aplica-se com
 * setTheme() antes de super.onCreate() — chamar apply() na
 * primeira linha de onCreate.
 */
object ThemeHelper {

    private const val PREFS = "draw_optimizer_prefs"
    private const val KEY_APPEARANCE = "appearance"

    const val APPEARANCE_GLASS = "glass"
    const val APPEARANCE_AMOLED = "amoled"
    const val APPEARANCE_AMOLED_VIDEO = "amoled_video"

    fun getAppearance(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_APPEARANCE, APPEARANCE_GLASS) ?: APPEARANCE_GLASS

    fun setAppearance(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_APPEARANCE, mode).apply()
    }

    fun isGlass(context: Context): Boolean = getAppearance(context) == APPEARANCE_GLASS

    /** Vídeo de fundo ligado no Liquid Glass e no AMOLED com vídeo. */
    fun isVideoBgEnabled(context: Context): Boolean =
        getAppearance(context) != APPEARANCE_AMOLED

    /** Chamar na primeira linha de onCreate(), antes de super.onCreate(). */
    fun apply(activity: Activity) {
        activity.setTheme(
            if (isGlass(activity)) R.style.Theme_DrawOptimizer_Glass
            else R.style.Theme_DrawOptimizer,
        )
    }
}
