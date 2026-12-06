package com.drawoptimizer

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import rikka.shizuku.Shizuku

/**
 * Draw Optimizer v3 — tela principal estilo VOID ADB (conteúdo próprio):
 * cartão do aparelho, botão grande LIGAR/DESLIGAR, perfis de otimização,
 * favoritos, abas JOGOS / BOOST / GPU / CPU / ÁUDIO e cartões de acesso.
 * Nada aqui roda como root direto: tudo passa pelo Shizuku (pareado via ADB).
 * O que exige root vive separado, na RootActivity.
 */
class MainActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    private val shizukuListener = object : Shizuku.OnRequestPermissionResultListener {
        override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
            if (requestCode == shizukuPermissionCode) {
                val msg = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    getString(R.string.shizuku_authorized)
                } else {
                    getString(R.string.shizuku_denied)
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                updateShizukuStatus()
            }
        }
    }

    private lateinit var statusView: TextView
    private lateinit var powerButton: Button
    private lateinit var powerStatus: TextView
    private lateinit var meteorView: MeteorView
    private lateinit var favContainer: LinearLayout
    private lateinit var favEmpty: TextView

    private val profileButtons = mutableMapOf<String, Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageHelper.applySaved(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusView = findViewById(R.id.shizuku_status)
        powerButton = findViewById(R.id.btn_power)
        powerStatus = findViewById(R.id.power_status)
        meteorView = findViewById(R.id.meteor_bg)
        favContainer = findViewById(R.id.fav_container)
        favEmpty = findViewById(R.id.fav_empty)

        fillDeviceCard()

        findViewById<Button>(R.id.btn_check_shizuku).setOnClickListener { checkShizuku() }
        findViewById<Button>(R.id.btn_request_shizuku).setOnClickListener { requestShizuku() }
        findViewById<Button>(R.id.btn_log).setOnClickListener {
            AnimHelper.go(this, Intent(this, LogActivity::class.java))
        }

        powerButton.setOnClickListener {
            AnimHelper.press(powerButton)
            togglePower()
        }

        profileButtons[Profiles.EXTREME] = findViewById(R.id.btn_profile_extreme)
        profileButtons[Profiles.BALANCED] = findViewById(R.id.btn_profile_balanced)
        profileButtons[Profiles.BATTERY] = findViewById(R.id.btn_profile_battery)
        profileButtons[Profiles.CUSTOM] = findViewById(R.id.btn_profile_custom)
        for ((id, button) in profileButtons) {
            button.setOnClickListener {
                AnimHelper.press(button)
                selectProfile(id)
            }
        }

        val tabs = mapOf(
            R.id.tab_games to Tweaks.CAT_GAMES,
            R.id.tab_boost to Tweaks.CAT_BOOST,
            R.id.tab_gpu to Tweaks.CAT_GPU,
            R.id.tab_cpu to Tweaks.CAT_CPU,
            R.id.tab_audio to Tweaks.CAT_AUDIO,
        )
        for ((viewId, category) in tabs) {
            findViewById<Button>(viewId).setOnClickListener { view ->
                AnimHelper.press(view)
                AnimHelper.go(
                    this,
                    Intent(this, TweaksActivity::class.java)
                        .putExtra(TweaksActivity.EXTRA_CATEGORY, category),
                )
            }
        }

        val cards = mapOf(
            R.id.card_optimize to Intent(this, ModulesActivity::class.java)
                .putExtra(ModulesActivity.EXTRA_CATEGORY, ModulesActivity.CAT_OPTIMIZE),
            R.id.card_plugins to Intent(this, PluginsActivity::class.java),
            R.id.card_system to Intent(this, ModulesActivity::class.java)
                .putExtra(ModulesActivity.EXTRA_CATEGORY, ModulesActivity.CAT_SYSTEM),
            R.id.card_root to Intent(this, RootActivity::class.java),
            R.id.card_debloat to Intent(this, DebloatActivity::class.java),
            R.id.card_cache to Intent(this, CacheActivity::class.java),
            R.id.card_screen to Intent(this, ResolutionActivity::class.java),
            R.id.card_touch to Intent(this, TouchActivity::class.java),
            R.id.card_battery to Intent(this, BatteryActivity::class.java),
            R.id.card_network to Intent(this, NetworkActivity::class.java),
        )
        for ((viewId, intent) in cards) {
            findViewById<View>(viewId).setOnClickListener { view ->
                AnimHelper.press(view)
                AnimHelper.go(this, intent)
            }
        }

        val langSpinner = findViewById<Spinner>(R.id.spinner_language)
        val langs = listOf(getString(R.string.lang_pt), getString(R.string.lang_en))
        langSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, langs)
        langSpinner.setSelection(if (LanguageHelper.current(this) == LanguageHelper.EN) 1 else 0)
        langSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            private var first = true
            override fun onItemSelected(parent: android.widget.AdapterView<*>, v: View?, pos: Int, id: Long) {
                if (first) {
                    first = false
                    return
                }
                val lang = if (pos == 1) LanguageHelper.EN else LanguageHelper.PT
                if (lang != LanguageHelper.current(this@MainActivity)) {
                    LanguageHelper.set(this@MainActivity, lang)
                    recreate()
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {}
        }

        val meteorSwitch = findViewById<Switch>(R.id.switch_meteor)
        meteorSwitch.isChecked = MeteorView.isEnabled(this)
        meteorSwitch.setOnCheckedChangeListener { _, checked ->
            MeteorView.setEnabled(this, checked)
            meteorView.visibility = if (checked) View.VISIBLE else View.GONE
        }
        meteorView.visibility = if (MeteorView.isEnabled(this)) View.VISIBLE else View.GONE

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        updateShizukuStatus()
        updateProfileChips()
        updatePowerUI()
        refreshFavorites()

        findViewById<LinearLayout>(R.id.main_root).post {
            AnimHelper.enterStagger(findViewById(R.id.main_root))
        }
    }

    override fun onResume() {
        super.onResume()
        updateShizukuStatus()
        updatePowerUI()
        refreshFavorites()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuListener)
        super.onDestroy()
    }

    private fun fillDeviceCard() {
        val info = DeviceInfo.get(this)
        findViewById<TextView>(R.id.dev_model).text = info.model
        findViewById<TextView>(R.id.dev_gpu).text = info.gpu
        findViewById<TextView>(R.id.dev_hz).text = info.refreshHz
        findViewById<TextView>(R.id.dev_android).text = info.androidVersion
        findViewById<TextView>(R.id.dev_ram).text = info.ram
    }

    private fun checkShizuku() {
        val ok = ShizukuShell.isPaired()
        updateShizukuStatus()
        if (!ok) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestShizuku() {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.shizuku_already, Toast.LENGTH_SHORT).show()
        } else {
            Shizuku.requestPermission(shizukuPermissionCode)
        }
    }

    private fun updateShizukuStatus() {
        val (text, color) = when {
            ShizukuShell.isAuthorized() -> getString(R.string.dev_shizuku_ready) to
                ContextCompat.getColor(this, R.color.ok)
            ShizukuShell.isPaired() -> getString(R.string.dev_shizuku_pending) to
                ContextCompat.getColor(this, R.color.warn)
            else -> getString(R.string.shizuku_not_paired) to
                ContextCompat.getColor(this, R.color.danger)
        }
        statusView.text = text
        statusView.setTextColor(color)
    }

    private fun updateProfileChips() {
        val selected = Profiles.selected(this)
        val activeBg = ContextCompat.getColor(this, R.color.chip_bg_active)
        val inactiveBg = ContextCompat.getColor(this, R.color.chip_bg)
        val activeText = Color.WHITE
        val inactiveText = ContextCompat.getColor(this, R.color.primary)
        for ((id, button) in profileButtons) {
            if (id == selected) {
                button.backgroundTintList = ColorStateList.valueOf(activeBg)
                button.setTextColor(activeText)
            } else {
                button.backgroundTintList = ColorStateList.valueOf(inactiveBg)
                button.setTextColor(inactiveText)
            }
        }
    }

    private fun updatePowerUI() {
        val on = Profiles.isOn(this)
        powerButton.text = getString(if (on) R.string.power_off else R.string.power_on)
        powerButton.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(this, if (on) R.color.ok else R.color.accent),
        )
        powerStatus.text = if (on) {
            val profile = Profiles.byId(Profiles.selected(this))
            val name = profile?.let { getString(it.nameRes) } ?: ""
            val count = getSharedPreferences("draw_optimizer_prefs", MODE_PRIVATE)
                .getStringSet("active_profile_tweaks", emptySet())?.size ?: 0
            getString(R.string.power_status_on, count, name)
        } else {
            getString(R.string.power_status_off)
        }
    }

    private fun selectProfile(id: String) {
        Profiles.select(this, id)
        updateProfileChips()
        if (id == Profiles.CUSTOM) {
            AnimHelper.go(
                this,
                Intent(this, TweaksActivity::class.java)
                    .putExtra(TweaksActivity.EXTRA_CATEGORY, Tweaks.CAT_BOOST),
            )
            return
        }
        if (Profiles.isOn(this)) {
            Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
            Profiles.revertAll(this) {
                Profiles.apply(this, id) { result ->
                    runOnUiThread {
                        Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                        updatePowerUI()
                    }
                }
            }
        }
    }

    private fun togglePower() {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (!ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        if (Profiles.isOn(this)) {
            Profiles.revertAll(this) { result ->
                runOnUiThread {
                    Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                    updatePowerUI()
                }
            }
        } else {
            Profiles.apply(this, Profiles.selected(this)) { result ->
                runOnUiThread {
                    Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                    updatePowerUI()
                }
            }
        }
    }

    private fun refreshFavorites() {
        favContainer.removeAllViews()
        val favs = FavoritesStore.all(this)
        favEmpty.visibility = if (favs.isEmpty()) View.VISIBLE else View.GONE
        for (fav in favs) {
            val button = Button(this, null, 0, R.style.Widget_DrawOptimizer_Button_Outline)
            button.text = "★  ${fav.title}"
            button.setOnClickListener {
                AnimHelper.press(button)
                openFavorite(fav)
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.topMargin = 8
            button.layoutParams = params
            favContainer.addView(button)
        }
    }

    private fun openFavorite(fav: FavoritesStore.Fav) {
        when (fav.type) {
            "tweak" -> {
                val category = Tweaks.byId(fav.id)?.category ?: Tweaks.CAT_BOOST
                AnimHelper.go(
                    this,
                    Intent(this, TweaksActivity::class.java)
                        .putExtra(TweaksActivity.EXTRA_CATEGORY, category),
                )
            }
            "module" -> {
                val category = ModulesActivity.findCategoryForModule(fav.id)
                    ?: ModulesActivity.CAT_OPTIMIZE
                AnimHelper.go(
                    this,
                    Intent(this, ModulesActivity::class.java)
                        .putExtra(ModulesActivity.EXTRA_CATEGORY, category),
                )
            }
        }
    }
}
