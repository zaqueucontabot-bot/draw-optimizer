package com.drawoptimizer

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager

/**
 * Guarda central do debloat: classifica cada pacote em Safe /
 * Caution / Core, com uma explicação curta por app, e bloqueia
 * totalmente só o núcleo crítico (desativar isto parte o sistema).
 * Isto é uma orientação, não uma garantia — o utilizador revê tudo antes.
 */
object DebloatData {

    enum class Risk { SAFE, CAUTION, CORE }

    /** Núcleo crítico: nunca mexer (nomes exatos). */
    private val coreExact = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.vending", // Play Store: instalador — protegido
        "moe.shizuku.privileged.api", // o próprio Shizuku
        "com.drawoptimizer",
        "com.android.providers.settings",
        "com.android.providers.media",
        "com.android.providers.downloads",
        "com.android.providers.telephony",
        "com.android.contacts",
        "com.android.mms",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.android.wallpaper",
    )

    /** Prefixos de pacotes de sistema críticos. */
    private val corePrefixes = listOf(
        "com.android.providers.",
        "com.google.android.gms", // Google Play Services: quebrar isto parte o sistema
        "com.google.android.gsf",
    )

    /** Padrões de bloatware conhecido e normalmente seguro de desativar. */
    private val safePatterns = listOf(
        "com.facebook.", "com.meta.",
        "com.netflix.mediaclient",
        "com.spotify.music",
        "com.microsoft.office.", "com.microsoft.skydrive", "com.microsoft.teams",
        "com.amazon.", "com.audible.",
        "com.booking",
        "com.samsung.android.email", "com.samsung.android.app.sbrowser",
        "com.samsung.android.game.", "com.samsung.android.bixby.",
        "com.miui.player", "com.miui.videoplayer", "com.xiaomi.mipicks",
        "com.oppo.", "com.coloros.",
        "com.vivo.",
        "com.huawei.",
        "com.google.android.apps.photos", "com.google.android.youtube",
        "com.google.android.apps.maps", "com.google.android.gm",
        "com.google.android.apps.docs", "com.google.android.apps.tachyon",
        "com.google.android.apps.subscriptions.red",
        "com.google.android.music", "com.google.android.videos",
        "com.google.android.apps.magazines",
        "com.linkedin.android",
        "com.twitter.android",
        "com.instagram.android",
        "com.snapchat.android",
        "com.tiktok",
        "com.zhiliaoapp.musically",
    )

    /**
     * Bloqueio total: estes pacotes não podem ser desativados nem
     * desinstalados de forma nenhuma — desativar parte o sistema,
     * o arranque ou o próprio Draw Optimizer.
     */
    private val hardBlockedExact = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.vending",
        "moe.shizuku.privileged.api",
        "com.drawoptimizer",
        "com.android.providers.settings",
        "com.android.providers.media",
        "com.android.providers.downloads",
        "com.android.providers.telephony",
    )

    /** Launcher e teclado atuais — detetados no aparelho, nunca mexer. */
    fun protectedDynamic(context: Context): Set<String> {
        val out = mutableSetOf<String>()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName?.let { out.add(it) }
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        try {
            imm?.enabledInputMethodList?.forEach { out.add(it.packageName) }
        } catch (e: Exception) {
            // ignora
        }
        return out
    }

    fun riskOf(pkg: String, dynamicProtected: Set<String>): Risk {
        if (pkg in coreExact || pkg in dynamicProtected) return Risk.CORE
        if (corePrefixes.any { pkg.startsWith(it) }) return Risk.CORE
        if (safePatterns.any { pkg.startsWith(it) }) return Risk.SAFE
        return Risk.CAUTION
    }

    fun isProtected(pkg: String, dynamicProtected: Set<String>): Boolean =
        riskOf(pkg, dynamicProtected) == Risk.CORE

    /** Bloqueio total (nem com aviso forte se pode mexer). */
    fun isHardBlocked(pkg: String, dynamicProtected: Set<String>): Boolean =
        pkg in hardBlockedExact || pkg in dynamicProtected ||
            corePrefixes.any { pkg.startsWith(it) }

    /** Explicação curta do risco de cada app (recurso de string). */
    fun riskExplainRes(pkg: String, dynamicProtected: Set<String>): Int {
        if (isHardBlocked(pkg, dynamicProtected)) return R.string.debloat_exp_core_hard
        for ((prefix, res) in explainPatterns) {
            if (pkg.startsWith(prefix)) return res
        }
        return when (riskOf(pkg, dynamicProtected)) {
            Risk.SAFE -> R.string.debloat_exp_safe
            Risk.CAUTION -> R.string.debloat_exp_caution
            Risk.CORE -> R.string.debloat_exp_core
        }
    }

    /** Explicações por família de apps (prefixo -> string). */
    private val explainPatterns = listOf(
        "com.facebook." to R.string.debloat_exp_meta,
        "com.meta." to R.string.debloat_exp_meta,
        "com.instagram.android" to R.string.debloat_exp_meta,
        "com.samsung.android.game." to R.string.debloat_exp_samsung_game,
        "com.samsung.android.bixby." to R.string.debloat_exp_bixby,
        "com.samsung.android.email" to R.string.debloat_exp_samsung_email,
        "com.samsung.android.app.sbrowser" to R.string.debloat_exp_samsung_browser,
        "com.miui.player" to R.string.debloat_exp_miui_media,
        "com.miui.videoplayer" to R.string.debloat_exp_miui_media,
        "com.xiaomi.mipicks" to R.string.debloat_exp_miui_store,
        "com.google.android.apps.photos" to R.string.debloat_exp_google_photos,
        "com.google.android.youtube" to R.string.debloat_exp_google_media,
        "com.google.android.apps.maps" to R.string.debloat_exp_google_maps,
        "com.google.android.gm" to R.string.debloat_exp_google_mail,
        "com.google.android.apps.docs" to R.string.debloat_exp_google_docs,
        "com.netflix.mediaclient" to R.string.debloat_exp_streaming,
        "com.spotify.music" to R.string.debloat_exp_streaming,
        "com.microsoft.office." to R.string.debloat_exp_microsoft,
        "com.microsoft.skydrive" to R.string.debloat_exp_microsoft,
        "com.microsoft.teams" to R.string.debloat_exp_microsoft,
        "com.tiktok" to R.string.debloat_exp_social,
        "com.zhiliaoapp.musically" to R.string.debloat_exp_social,
        "com.twitter.android" to R.string.debloat_exp_social,
        "com.snapchat.android" to R.string.debloat_exp_social,
        "com.linkedin.android" to R.string.debloat_exp_social,
        "com.amazon." to R.string.debloat_exp_amazon,
        "com.booking" to R.string.debloat_exp_booking,
    )
}
