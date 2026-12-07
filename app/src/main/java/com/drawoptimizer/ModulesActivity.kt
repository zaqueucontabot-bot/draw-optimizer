package com.drawoptimizer

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Lista de módulos de uma categoria (Otimização, Jogos ou Sistema).
 * Cada módulo tem Ativar e Desativar; Desativar reverte o que Ativar fez.
 * A categoria Sistema dá ainda acesso ao Debloat e à limpeza de caches.
 */
class ModulesActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CATEGORY = "category"
        const val CAT_OPTIMIZE = "optimize"
        const val CAT_GAMES = "games"
        const val CAT_SYSTEM = "system"

        /** Em que categoria vive um módulo (para abrir os Favoritos). */
        fun findCategoryForModule(moduleId: String): String? {
            for (category in listOf(CAT_OPTIMIZE, CAT_GAMES, CAT_SYSTEM)) {
                if (modulesForStatic(category).any { it.enableFile == moduleId }) return category
            }
            return null
        }

        private fun modulesForStatic(category: String): List<Module> = when (category) {
            CAT_OPTIMIZE -> listOf(
                Module("Performance Brevent", "brevent/ativar.txt", "brevent/excluir.txt", false, R.string.explain_module_brevent, R.string.module_brevent_short),
                Module("Ghost — RAM / sistema", "ghost/adicionar.txt", "ghost/remover.txt", false, R.string.explain_module_ghost, R.string.module_ghost_short),
                Module("Xzen Performance", "xzen/on.sh", "xzen/off.sh", false, R.string.explain_module_xzen, R.string.module_xzen_short),
                Module("Chipset Exynos", "chipset/exynos_boost.sh", "chipset/exynos_remove.sh", false, R.string.explain_module_exynos, R.string.module_exynos_short),
                Module("Chipset Kirin", "chipset/kirin_boost.sh", "chipset/kirin_remove.sh", false, R.string.explain_module_kirin, R.string.module_kirin_short),
                Module("Chipset Mediatek", "chipset/mediatek_boost.sh", "chipset/mediatek_remove.sh", false, R.string.explain_module_mediatek, R.string.module_mediatek_short),
                Module("Chipset Octacore", "chipset/octacore_boost.sh", "chipset/octacore_remove.sh", false, R.string.explain_module_octacore, R.string.module_octacore_short),
                Module("Chipset Snapdragon", "chipset/snapdragon_boost.sh", "chipset/snapdragon_remove.sh", false, R.string.explain_module_snapdragon, R.string.module_snapdragon_short),
                Module("Chipset Unisoc", "chipset/unisoc_boost.sh", "chipset/unisoc_remove.sh", false, R.string.explain_module_unisoc, R.string.module_unisoc_short),
            )
            CAT_GAMES -> listOf(
                Module("Gaming (Free Fire / ML / PUBG / etc.)", "gaming/gaming.sh", null, false, R.string.explain_module_gaming, R.string.module_gaming_short),
            )
            else -> listOf(
                Module("Apps do sistema", "apps/ativar.sh", "apps/desativar.sh", true, R.string.explain_module_apps_system, R.string.module_apps_system_short),
            )
        }
    }

    private data class Module(
        val title: String,
        val enableFile: String,
        val disableFile: String?,
        val confirmBeforeEnable: Boolean,
        val infoRes: Int,
        val shortRes: Int,
    ) {
        val id: String get() = enableFile
    }

    private fun modulesFor(category: String): List<Module> = modulesForStatic(category)

    private fun titleFor(category: String): Int = when (category) {
        CAT_OPTIMIZE -> R.string.cat_optimize
        CAT_GAMES -> R.string.cat_games
        else -> R.string.cat_system
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_modules)
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: CAT_OPTIMIZE
        findViewById<TextView>(R.id.modules_title).text = getString(titleFor(category))
        findViewById<View>(R.id.meteor_bg)?.let {
            it.visibility = if (MeteorView.isEnabled(this)) View.VISIBLE else View.GONE
        }

        if (category == CAT_SYSTEM) {
            findViewById<Button>(R.id.btn_open_debloat).apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    AnimHelper.go(this@ModulesActivity, Intent(this@ModulesActivity, DebloatActivity::class.java))
                }
            }
            findViewById<Button>(R.id.btn_open_cache).apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    AnimHelper.go(this@ModulesActivity, Intent(this@ModulesActivity, CacheActivity::class.java))
                }
            }
        }

        val container = findViewById<LinearLayout>(R.id.module_container)
        for (module in modulesFor(category)) {
            val row = layoutInflater.inflate(R.layout.item_module, container, false)
            row.findViewById<TextView>(R.id.module_title).text = module.title
            row.findViewById<TextView>(R.id.module_desc).text = getString(module.shortRes)
            val btnOn = row.findViewById<Button>(R.id.btn_enable)
            val btnOff = row.findViewById<Button>(R.id.btn_disable)
            val btnFav = row.findViewById<Button>(R.id.btn_fav)
            AnimHelper.attachPress(btnOn)
            AnimHelper.attachPress(btnOff)
            AnimHelper.attachPress(btnFav)
            val btnInfo = row.findViewById<Button>(R.id.btn_info)
            AnimHelper.attachPress(btnInfo)
            btnInfo.setOnClickListener { ExplainDialog.show(this, module.title, module.infoRes) }
            btnOn.setOnClickListener { runModule(module, enable = true) }
            btnOff.isEnabled = module.disableFile != null
            btnOff.setOnClickListener { runModule(module, enable = false) }
            btnFav.text = if (FavoritesStore.isFavorite(this, "module", module.id)) "★" else "☆"
            btnFav.setOnClickListener {
                val nowFav = FavoritesStore.toggle(this, "module", module.id, module.title)
                btnFav.text = if (nowFav) "★" else "☆"
                AnimHelper.pop(btnFav)
                Toast.makeText(
                    this,
                    if (nowFav) R.string.fav_added else R.string.fav_removed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            container.addView(row)
        }
        AnimHelper.enterStagger(container)
    }

    private fun runModule(module: Module, enable: Boolean) {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (!ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            return
        }
        val file = if (enable) module.enableFile else module.disableFile ?: return
        val action = {
            Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
            Thread {
                val result = ShizukuShell.runScriptAsset(this, file)
                runOnUiThread { Toast.makeText(this, result, Toast.LENGTH_LONG).show() }
            }.start()
        }
        if (enable && module.confirmBeforeEnable) {
            AlertDialog.Builder(this)
                .setTitle(R.string.dlg_confirm_title)
                .setMessage(R.string.confirm_disable_apps)
                .setPositiveButton(R.string.yes) { _, _ -> action() }
                .setNegativeButton(R.string.cancel, null)
                .show()
        } else {
            action()
        }
    }
}
