package com.drawoptimizer

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import rikka.shizuku.Shizuku

/**
 * Draw Optimizer v4 — tela principal em preto e branco:
 * cartão do aparelho com processador exato, botão grande
 * LIGAR/DESLIGAR, perfis, favoritos, abas JOGOS / BOOST / GPU /
 * CPU / ÁUDIO, desempenho ao vivo, detalhes do aparelho e cartões.
 * Nada aqui roda como root direto: tudo passa pelo Shizuku.
 * O que exige root vive separado, na RootActivity.
 */
class MainActivity : AppCompatActivity() {

    private val shizukuPermissionCode = 1001

    /**
     * O pedido de autorização só chega ao app Shizuku se for enviado
     * COM o binder vivo: sem isto o Draw Optimizer nunca aparecia na
     * lista de apps autorizadas. Quando o binder chega e falta
     * autorizar, o pedido é enviado sozinho (1x por binder); se o
     * utilizador tocou em Autorizar antes do binder chegar, o pedido
     * fica pendente e dispara quando ele chegar.
     */
    private var authRequestedThisBinder = false
    private var pendingAuthRequest = false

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

    /**
     * O binder do Shizuku chega de forma assíncrona (via ShizukuProvider):
     * sem estes listeners o estado ficava preso em "não pareado" para
     * sempre quando a verificação corria antes do binder chegar.
     * Os callbacks podem vir de outra thread — por isso o runOnUiThread.
     */
    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            authRequestedThisBinder = false
            updateShizukuStatus()
            maybeAutoRequestAuth()
        }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            authRequestedThisBinder = false
            updateShizukuStatus()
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
        ThemeHelper.apply(this)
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
        findViewById<Button>(R.id.btn_pair_self).setOnClickListener {
            AnimHelper.go(this, Intent(this, PairingActivity::class.java))
        }
        findViewById<Button>(R.id.btn_profile_info).setOnClickListener { showProfileInfo() }
        findViewById<Button>(R.id.btn_log).setOnClickListener {
            AnimHelper.go(this, Intent(this, LogActivity::class.java))
        }
        findViewById<Button>(R.id.btn_clear_cache).setOnClickListener { clearCacheOneTap() }

        powerButton.setOnClickListener {
            togglePower()
        }
        AnimHelper.attachPress(powerButton)

        profileButtons[Profiles.EXTREME] = findViewById(R.id.btn_profile_extreme)
        profileButtons[Profiles.BALANCED] = findViewById(R.id.btn_profile_balanced)
        profileButtons[Profiles.BATTERY] = findViewById(R.id.btn_profile_battery)
        profileButtons[Profiles.CUSTOM] = findViewById(R.id.btn_profile_custom)
        for ((id, button) in profileButtons) {
            AnimHelper.attachPress(button)
            button.setOnClickListener {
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
            val tabView = findViewById<Button>(viewId)
            AnimHelper.attachPress(tabView)
            tabView.setOnClickListener { view ->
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
            R.id.card_perf to Intent(this, PerfActivity::class.java),
            R.id.card_details to Intent(this, DeviceDetailsActivity::class.java),
            R.id.card_account to Intent(this, AccountActivity::class.java),
        )
        for ((viewId, intent) in cards) {
            val cardView = findViewById<View>(viewId)
            AnimHelper.attachPress(cardView, 0.97f)
            cardView.setOnClickListener { view ->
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

        val appearanceGroup = findViewById<RadioGroup>(R.id.appearance_group)
        when (ThemeHelper.getAppearance(this)) {
            ThemeHelper.APPEARANCE_AMOLED -> appearanceGroup.check(R.id.radio_appearance_amoled)
            ThemeHelper.APPEARANCE_AMOLED_VIDEO -> appearanceGroup.check(R.id.radio_appearance_amoled_video)
            else -> appearanceGroup.check(R.id.radio_appearance_glass)
        }
        appearanceGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.radio_appearance_amoled -> ThemeHelper.APPEARANCE_AMOLED
                R.id.radio_appearance_amoled_video -> ThemeHelper.APPEARANCE_AMOLED_VIDEO
                else -> ThemeHelper.APPEARANCE_GLASS
            }
            if (mode != ThemeHelper.getAppearance(this)) {
                ThemeHelper.setAppearance(this, mode)
                recreate()
            }
        }

        Shizuku.addRequestPermissionResultListener(shizukuListener)
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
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
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        super.onDestroy()
    }

    private fun fillDeviceCard() {
        val info = DeviceInfo.get(this)
        findViewById<TextView>(R.id.dev_model).text = info.model
        findViewById<TextView>(R.id.dev_cpu).text = info.cpu
        findViewById<TextView>(R.id.dev_gpu).text = info.gpu
        findViewById<TextView>(R.id.dev_hz).text = info.refreshHz
        findViewById<TextView>(R.id.dev_android).text = info.androidVersion
        findViewById<TextView>(R.id.dev_ram).text = info.ram
        findViewById<TextView>(R.id.dev_storage).text = info.storage
        // GPU real via OpenGL (GL_RENDERER): se a tabela não souber a
        // GPU, lê o valor exato do aparelho e corrige o cartão.
        if (info.gpu == "—" || info.gpu == "Adreno" || info.gpu == "Mali") {
            DeviceInfo.probeGpuRenderer { renderer ->
                if (renderer != null) {
                    runOnUiThread {
                        findViewById<TextView>(R.id.dev_gpu).text = renderer
                    }
                }
            }
        }
    }

    /** Limpar cache de 1 toque na home (pm trim-caches via Shizuku). */
    private fun clearCacheOneTap() {
        if (!ShizukuShell.isPaired()) {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
            return
        }
        if (!ShizukuShell.isAuthorized()) {
            Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.cache_trim_running, Toast.LENGTH_SHORT).show()
        Thread {
            val before = freeBytes()
            val result = ShizukuShell.run("pm trim-caches 2147483648")
            val after = freeBytes()
            val freed = if (before >= 0 && after >= 0) after - before else -1
            runOnUiThread {
                val verdict = if (result.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                val freedText = if (freed >= 0) DeviceInfo.formatBytes(freed) else "?"
                Toast.makeText(this, "$verdict: ${getString(R.string.cache_cleared, freedText)}", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun freeBytes(): Long = try {
        StatFs(Environment.getDataDirectory().absolutePath).availableBytes
    } catch (e: Exception) {
        -1
    }

    private fun checkShizuku() {
        val state = ShizukuShell.state(this)
        updateShizukuStatus()
        when (state) {
            ShizukuShell.State.NOT_INSTALLED,
            ShizukuShell.State.NOT_RUNNING -> showPairingHelp()
            ShizukuShell.State.NOT_AUTHORIZED ->
                Toast.makeText(this, R.string.authorize_first, Toast.LENGTH_LONG).show()
            ShizukuShell.State.PAIRED ->
                Toast.makeText(this, R.string.shizuku_ok, Toast.LENGTH_SHORT).show()
        }
    }

    /** Passos claros para parear: o Shizuku tem de estar a correr primeiro. */
    private fun showPairingHelp() {
        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.shizuku_how_title)
            .setMessage(R.string.shizuku_how_msg)
            .setPositiveButton(R.string.ok_btn, null)
        if (ShizukuShell.isShizukuAppInstalled(this)) {
            builder.setNeutralButton(R.string.shizuku_open_app) { _, _ -> openShizukuApp() }
        }
        builder.show()
    }

    private fun openShizukuApp() {
        val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            Toast.makeText(this, R.string.shizuku_not_paired, Toast.LENGTH_LONG).show()
        }
    }

    private fun requestShizuku() {
        when (ShizukuShell.state(this)) {
            ShizukuShell.State.NOT_INSTALLED -> {
                Toast.makeText(this, R.string.shizuku_install_msg, Toast.LENGTH_LONG).show()
            }
            ShizukuShell.State.NOT_RUNNING -> {
                // Binder ainda não chegou: não falha em silêncio — o pedido
                // fica pendente e dispara sozinho quando o servidor ligar.
                pendingAuthRequest = true
                Toast.makeText(this, R.string.shizuku_auth_pending, Toast.LENGTH_LONG).show()
                showPairingHelp()
            }
            ShizukuShell.State.PAIRED -> {
                Toast.makeText(this, R.string.shizuku_already, Toast.LENGTH_SHORT).show()
            }
            ShizukuShell.State.NOT_AUTHORIZED -> {
                requestAuth()
            }
        }
    }

    /** Envia o pedido de autorização ao Shizuku (é isto que põe o app na lista dele). */
    private fun requestAuth() {
        if (!ShizukuShell.isPaired()) {
            pendingAuthRequest = true
            Toast.makeText(this, R.string.shizuku_auth_pending, Toast.LENGTH_LONG).show()
            return
        }
        try {
            Shizuku.requestPermission(shizukuPermissionCode)
            Toast.makeText(this, R.string.shizuku_auth_sent, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            pendingAuthRequest = true
            Toast.makeText(this, R.string.shizuku_auth_pending, Toast.LENGTH_LONG).show()
        }
    }

    /** Quando o binder chega e falta autorizar, envia o pedido sozinho. */
    private fun maybeAutoRequestAuth() {
        if (authRequestedThisBinder) return
        if (ShizukuShell.state(this) != ShizukuShell.State.NOT_AUTHORIZED) return
        authRequestedThisBinder = true
        val wasPending = pendingAuthRequest
        pendingAuthRequest = false
        if (wasPending) {
            Toast.makeText(this, R.string.shizuku_auth_sent, Toast.LENGTH_LONG).show()
        }
        try {
            Shizuku.requestPermission(shizukuPermissionCode)
        } catch (e: Exception) {
            pendingAuthRequest = true
        }
    }

    /** Explicação dos 4 perfis (engrenagem ao lado do título). */
    private fun showProfileInfo() {
        val text = listOf(
            getString(R.string.profile_extreme) to getString(R.string.profile_extreme_desc),
            getString(R.string.profile_balanced) to getString(R.string.profile_balanced_desc),
            getString(R.string.profile_battery) to getString(R.string.profile_battery_desc),
            getString(R.string.profile_custom) to getString(R.string.profile_custom_desc),
        ).joinToString("\n\n") { (name, desc) -> "$name — $desc" }
        AlertDialog.Builder(this)
            .setTitle(R.string.profile_title)
            .setMessage(text)
            .setPositiveButton(R.string.ok_btn, null)
            .show()
    }

    /** 4 estados reais no ecrã: nunca inventar "pareado" sem o binder. */
    private fun updateShizukuStatus() {
        val (text, color) = when (ShizukuShell.state(this)) {
            ShizukuShell.State.PAIRED -> getString(R.string.dev_shizuku_ready) to
                ContextCompat.getColor(this, R.color.ok)
            ShizukuShell.State.NOT_AUTHORIZED -> getString(R.string.dev_shizuku_no_auth) to
                ContextCompat.getColor(this, R.color.warn)
            ShizukuShell.State.NOT_RUNNING -> getString(R.string.dev_shizuku_not_running) to
                ContextCompat.getColor(this, R.color.danger)
            ShizukuShell.State.NOT_INSTALLED -> getString(R.string.dev_shizuku_not_installed) to
                ContextCompat.getColor(this, R.color.danger)
        }
        statusView.text = text
        statusView.setTextColor(color)
    }

    private fun updateProfileChips() {
        val selected = Profiles.selected(this)
        val activeBg = ContextCompat.getColor(this, R.color.chip_bg_active)
        val inactiveBg = ContextCompat.getColor(this, R.color.chip_bg)
        val activeText = Color.BLACK
        val inactiveText = ContextCompat.getColor(this, R.color.on_surface)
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

    /** Pop de mola no chip do perfil recém-selecionado (chamado após selectProfile). */
    private fun popSelectedProfileChip() {
        profileButtons[Profiles.selected(this)]?.let { AnimHelper.pop(it) }
    }

    private fun updatePowerUI() {
        val on = Profiles.isOn(this)
        powerButton.text = getString(if (on) R.string.power_off else R.string.power_on)
        // Monocromático: ligado = branco com texto preto; desligado =
        // preto puro com contorno branco subtil e texto branco.
        val materialButton = powerButton as MaterialButton
        val density = resources.displayMetrics.density
        if (on) {
            materialButton.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.accent),
            )
            materialButton.setTextColor(ContextCompat.getColor(this, android.R.color.black))
            materialButton.strokeWidth = 0
        } else {
            materialButton.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.surface2),
            )
            materialButton.setTextColor(ContextCompat.getColor(this, R.color.on_surface))
            materialButton.strokeColor = ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.chip_stroke),
            )
            materialButton.strokeWidth = (2 * density).toInt()
        }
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
        popSelectedProfileChip()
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
            AnimHelper.attachPress(button)
            button.setOnClickListener {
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
