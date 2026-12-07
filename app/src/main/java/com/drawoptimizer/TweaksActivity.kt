package com.drawoptimizer

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Lista de ajustes de uma categoria (Boost, GPU, CPU, Áudio ou Jogos).
 * Cada ajuste tem Ativar e Desativar (reversível) e uma estrela para
 * fixar nos Favoritos da tela principal. Ajustes de 1 toque só têm
 * "Executar".
 */
class TweaksActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CATEGORY = "category"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tweaks)
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: Tweaks.CAT_BOOST
        findViewById<TextView>(R.id.tweaks_title).text = getString(titleFor(category))
        findViewById<View>(R.id.meteor_bg)?.let {
            it.visibility = if (MeteorView.isEnabled(this)) View.VISIBLE else View.GONE
        }

        val container = findViewById<LinearLayout>(R.id.tweak_container)
        for (tweak in Tweaks.byCategory(category)) {
            val row = layoutInflater.inflate(R.layout.item_tweak, container, false)
            row.findViewById<TextView>(R.id.tweak_title).text = getString(tweak.titleRes)
            row.findViewById<TextView>(R.id.tweak_desc).text = getString(tweak.descRes)
            val btnOn = row.findViewById<Button>(R.id.btn_enable)
            val btnOff = row.findViewById<Button>(R.id.btn_disable)
            val btnFav = row.findViewById<Button>(R.id.btn_fav)
            AnimHelper.attachPress(btnOn)
            AnimHelper.attachPress(btnOff)
            AnimHelper.attachPress(btnFav)
            val btnInfo = row.findViewById<Button>(R.id.btn_info)
            AnimHelper.attachPress(btnInfo)
            btnInfo.setOnClickListener { ExplainDialog.show(this, getString(tweak.titleRes), tweak.infoRes) }
            if (tweak.oneShot) {
                btnOn.text = getString(R.string.run_now)
                btnOff.visibility = View.GONE
            }
            btnOn.setOnClickListener { runTweak(tweak, enable = true) }
            btnOff.setOnClickListener { runTweak(tweak, enable = false) }
            updateFavLabel(btnFav, tweak)
            btnFav.setOnClickListener {
                val nowFav = FavoritesStore.toggle(
                    this, "tweak", tweak.id, getString(tweak.titleRes),
                )
                updateFavLabel(btnFav, tweak)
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

    private fun updateFavLabel(btnFav: Button, tweak: Tweaks.Tweak) {
        val fav = FavoritesStore.isFavorite(this, "tweak", tweak.id)
        btnFav.text = if (fav) "★" else "☆"
    }

    private fun titleFor(category: String): Int = when (category) {
        Tweaks.CAT_GPU -> R.string.tab_gpu
        Tweaks.CAT_CPU -> R.string.tab_cpu
        Tweaks.CAT_AUDIO -> R.string.tab_audio
        Tweaks.CAT_GAMES -> R.string.cat_games
        else -> R.string.tab_boost
    }

    private fun runTweak(tweak: Tweaks.Tweak, enable: Boolean) {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (!ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        TweakRunner.apply(this, tweak, enable) { result ->
            runOnUiThread { Toast.makeText(this, result, Toast.LENGTH_LONG).show() }
        }
    }
}
