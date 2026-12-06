package com.drawoptimizer

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager

/**
 * Guarda central do debloat: recusa mexer em pacotes protegidos e
 * classifica cada pacote do sistema em Safe / Caution / Core.
 * Isto é uma orientação, não uma garantia — o utilizador revê tudo antes.
 */
object DebloatData {

    enum class Risk { SAFE, CAUTION, CORE }

    /** Pacotes que nunca podem ser mexidos (nomes exatos). */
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
}
