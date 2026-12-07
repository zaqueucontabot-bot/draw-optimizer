package com.drawoptimizer

import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Debloat refeito: TODAS as apps do sistema (nenhuma fica de fora),
 * com ícone, nome, pacote e o ESTADO REAL lido do Android
 * (ativada / desativada / desinstalada / desconhecido).
 * Cada linha tem engrenagem (detalhes/permissões), botão
 * Ativar/Desativar e Desinstalar (quando permitido).
 * Categorias Safe (verde) / Médio (amarelo) / Risky (vermelho),
 * cada uma com explicação, e botão "Desativar todas do Safe".
 * Core crítico (sistema, arranque, Shizuku, launcher, teclado)
 * está bloqueado — nem com aviso se pode mexer.
 */
class DebloatActivity : AppCompatActivity() {

    private lateinit var adapter: PackageAdapter
    private var allPackages: List<PackageStore.AppPackage> = emptyList()
    private var dynamicProtected: Set<String> = emptySet()
    private var riskFilter: DebloatData.Risk? = null // null = todos os riscos
    private var stateFilter: PackageStore.State? = null // null = todos os estados
    private var query = ""
    private val iconCache = mutableMapOf<String, Drawable?>()

    // 0 todos, 1 safe, 2 médio, 3 risky, 4 desativadas, 5 desinstaladas
    private var chipFilter = 0
    private var shizukuOk = false // acoes (desativar/ativar/desinstalar) exigem Shizuku
    private val chipButtons = mutableListOf<Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_debloat)

        val recycler = findViewById<RecyclerView>(R.id.pkg_list)
        recycler.layoutManager = LinearLayoutManager(this)
        adapter = PackageAdapter()
        recycler.adapter = adapter

        findViewById<EditText>(R.id.search_box).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                query = s?.toString()?.trim()?.lowercase() ?: ""
                applyFilter()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        val chips = listOf(
            R.id.chip_all to 0,
            R.id.chip_safe to 1,
            R.id.chip_caution to 2,
            R.id.chip_core to 3,
            R.id.chip_disabled to 4,
            R.id.chip_uninstalled to 5,
        )
        for ((viewId, id) in chips) {
            val button = findViewById<Button>(viewId)
            chipButtons.add(button)
            AnimHelper.attachPress(button)
            button.setOnClickListener {
                if (chipFilter == id) return@setOnClickListener
                chipFilter = id
                riskFilter = when (id) {
                    1 -> DebloatData.Risk.SAFE
                    2 -> DebloatData.Risk.CAUTION
                    3 -> DebloatData.Risk.CORE
                    else -> null
                }
                stateFilter = when (id) {
                    4 -> PackageStore.State.DISABLED
                    5 -> PackageStore.State.UNINSTALLED
                    else -> null
                }
                updateChips()
                AnimHelper.pop(button)
                // A lista desliza para fora e a nova entra com crossfade (estilo iOS).
                AnimHelper.swapContent(findViewById(R.id.pkg_list)) { applyFilter() }
            }
        }
        updateChips()

        val disableAllBtn = findViewById<Button>(R.id.btn_disable_all_safe)
        AnimHelper.attachPress(disableAllBtn)
        disableAllBtn.setOnClickListener { disableAllSafe() }

        loadPackages()
    }

    private fun updateChips() {
        for ((index, button) in chipButtons.withIndex()) {
            val active = index == chipFilter
            if (active) {
                button.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(this, R.color.chip_bg_active),
                    )
                button.setTextColor(android.graphics.Color.BLACK)
            } else {
                button.backgroundTintList =
                    android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(this, R.color.chip_bg),
                    )
                button.setTextColor(ContextCompat.getColor(this, R.color.on_surface))
            }
        }
    }

    private fun loadPackages() {
        findViewById<TextView>(R.id.pkg_count).text = getString(R.string.loading)
        Thread {
            dynamicProtected = DebloatData.protectedDynamic(this)
            allPackages = PackageStore.listAll(this) // PackageManager: funciona sem Shizuku
            shizukuOk = ShizukuShell.isPaired() && ShizukuShell.isAuthorized()
            runOnUiThread {
                updateStats()
                applyFilter()
                if (!shizukuOk) {
                    Toast.makeText(this, R.string.debloat_no_shizuku, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun updateStats() {
        val safe = allPackages.count { DebloatData.riskOf(it.pkg, dynamicProtected) == DebloatData.Risk.SAFE }
        val caution = allPackages.count { DebloatData.riskOf(it.pkg, dynamicProtected) == DebloatData.Risk.CAUTION }
        val core = allPackages.count { DebloatData.riskOf(it.pkg, dynamicProtected) == DebloatData.Risk.CORE }
        val disabled = allPackages.count { it.state == PackageStore.State.DISABLED }
        findViewById<TextView>(R.id.stat_safe).text = safe.toString()
        findViewById<TextView>(R.id.stat_caution).text = caution.toString()
        findViewById<TextView>(R.id.stat_core).text = core.toString()
        findViewById<TextView>(R.id.pkg_count).text =
            getString(R.string.debloat_count, allPackages.size, disabled)
        findViewById<Button>(R.id.btn_disable_all_safe).apply {
            text = "${getString(R.string.debloat_safe_all)} ($safe)"
            isEnabled = shizukuOk
            alpha = if (shizukuOk) 1f else 0.4f
        }
    }

    private fun visiblePackages(): List<PackageStore.AppPackage> {
        return allPackages.filter { pkg ->
            val risk = DebloatData.riskOf(pkg.pkg, dynamicProtected)
            val matchesRisk = riskFilter == null || risk == riskFilter
            val matchesState = stateFilter == null || pkg.state == stateFilter
            val matchesQuery = query.isEmpty() ||
                pkg.pkg.lowercase().contains(query) ||
                pkg.label.lowercase().contains(query)
            matchesRisk && matchesState && matchesQuery
        }
    }

    private fun applyFilter() {
        val list = visiblePackages()
        adapter.submit(list)
        findViewById<TextView>(R.id.empty_view).visibility =
            if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Desativar todas as apps Safe que ainda estão ativas, com revisão. */
    private fun disableAllSafe() {
        if (!shizukuOk) {
            Toast.makeText(this, R.string.debloat_no_shizuku, Toast.LENGTH_LONG).show()
            return
        }
        val targets = allPackages.filter {
            DebloatData.riskOf(it.pkg, dynamicProtected) == DebloatData.Risk.SAFE &&
                it.state == PackageStore.State.ENABLED
        }
        if (targets.isEmpty()) {
            Toast.makeText(this, R.string.debloat_safe_all_empty, Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.debloat_safe_all)
            .setMessage(getString(R.string.debloat_safe_all_confirm, targets.size))
            .setPositiveButton(R.string.apply_btn) { _, _ -> runDisableAll(targets) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun runDisableAll(targets: List<PackageStore.AppPackage>) {
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            for (pkg in targets) {
                SnapshotStore.save(this, pkg.pkg, pkg.state)
                ShizukuShell.run("pm disable-user --user 0 ${pkg.pkg}")
            }
            val disabledNow = PackageStore.disabledSet(this)
            val applied = targets.count { disabledNow.contains(it.pkg) }
            val msg = getString(R.string.debloat_result, applied, targets.size - applied)
            runOnUiThread {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                loadPackages()
            }
        }.start()
    }

    private fun riskString(risk: DebloatData.Risk): Int = when (risk) {
        DebloatData.Risk.SAFE -> R.string.risk_safe
        DebloatData.Risk.CAUTION -> R.string.risk_caution
        DebloatData.Risk.CORE -> R.string.risk_core
    }

    private fun riskColor(risk: DebloatData.Risk): Int = when (risk) {
        DebloatData.Risk.SAFE -> ContextCompat.getColor(this, R.color.ok)
        DebloatData.Risk.CAUTION -> ContextCompat.getColor(this, R.color.warn)
        DebloatData.Risk.CORE -> ContextCompat.getColor(this, R.color.danger)
    }

    private fun stateColor(state: PackageStore.State): Int = when (state) {
        PackageStore.State.ENABLED -> ContextCompat.getColor(this, R.color.ok)
        PackageStore.State.DISABLED -> ContextCompat.getColor(this, R.color.warn)
        PackageStore.State.UNINSTALLED -> ContextCompat.getColor(this, R.color.danger)
        PackageStore.State.UNKNOWN -> ContextCompat.getColor(this, R.color.on_surface_muted)
    }

    /** Ativar/Desativar 1 por 1, com aviso conforme o risco. */
    private fun togglePackage(pkg: PackageStore.AppPackage) {
        if (!shizukuOk) {
            Toast.makeText(this, R.string.debloat_no_shizuku, Toast.LENGTH_LONG).show()
            return
        }
        if (DebloatData.isHardBlocked(pkg.pkg, dynamicProtected)) {
            Toast.makeText(this, R.string.debloat_protected, Toast.LENGTH_LONG).show()
            return
        }
        val risk = DebloatData.riskOf(pkg.pkg, dynamicProtected)
        when (pkg.state) {
            PackageStore.State.DISABLED -> enablePackage(pkg)
            PackageStore.State.UNINSTALLED -> reinstallPackage(pkg)
            PackageStore.State.ENABLED -> {
                when (risk) {
                    DebloatData.Risk.CORE -> {
                        AlertDialog.Builder(this)
                            .setTitle(R.string.debloat_risky_warn_title)
                            .setMessage(
                                getString(R.string.debloat_risky_warn) + "\n\n" +
                                    getString(DebloatData.riskExplainRes(pkg.pkg, dynamicProtected)),
                            )
                            .setPositiveButton(R.string.yes) { _, _ -> disablePackage(pkg) }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    DebloatData.Risk.CAUTION -> {
                        AlertDialog.Builder(this)
                            .setTitle(R.string.dlg_confirm_title)
                            .setMessage(getString(DebloatData.riskExplainRes(pkg.pkg, dynamicProtected)))
                            .setPositiveButton(R.string.yes) { _, _ -> disablePackage(pkg) }
                            .setNegativeButton(R.string.cancel, null)
                            .show()
                    }
                    DebloatData.Risk.SAFE -> disablePackage(pkg)
                }
            }
            PackageStore.State.UNKNOWN -> {
                Toast.makeText(this, R.string.state_unknown, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun disablePackage(pkg: PackageStore.AppPackage) {
        SnapshotStore.save(this, pkg.pkg, pkg.state)
        execAndReload(pkg, "pm disable-user --user 0 ${pkg.pkg}") {
            PackageStore.stateOf(this, pkg.pkg) == PackageStore.State.DISABLED
        }
    }

    private fun enablePackage(pkg: PackageStore.AppPackage) {
        execAndReload(pkg, "pm enable ${pkg.pkg}") {
            PackageStore.stateOf(this, pkg.pkg) == PackageStore.State.ENABLED
        }
    }

    private fun reinstallPackage(pkg: PackageStore.AppPackage) {
        execAndReload(pkg, "cmd package install-existing --user 0 ${pkg.pkg}") {
            PackageStore.stateOf(this, pkg.pkg) != PackageStore.State.UNINSTALLED
        }
    }

    private fun uninstallPackage(pkg: PackageStore.AppPackage) {
        if (!shizukuOk) {
            Toast.makeText(this, R.string.debloat_no_shizuku, Toast.LENGTH_LONG).show()
            return
        }
        if (DebloatData.isHardBlocked(pkg.pkg, dynamicProtected)) {
            Toast.makeText(this, R.string.debloat_protected, Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.debloat_uninstall)
            .setMessage(getString(R.string.debloat_uninstall_confirm, pkg.label))
            .setPositiveButton(R.string.yes) { _, _ ->
                SnapshotStore.save(this, pkg.pkg, pkg.state)
                execAndReload(pkg, "pm uninstall --user 0 ${pkg.pkg}") {
                    PackageStore.stateOf(this, pkg.pkg) == PackageStore.State.UNINSTALLED
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Corre o comando, lê o estado real de volta e recarrega a lista. */
    private fun execAndReload(pkg: PackageStore.AppPackage, cmd: String, verify: () -> Boolean) {
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            val result = ShizukuShell.run(cmd)
            val applied = result.ok && try {
                verify()
            } catch (e: Exception) {
                false
            }
            val verdict = when {
                !result.ok -> getString(R.string.verdict_failed)
                applied -> getString(R.string.verdict_applied)
                else -> getString(R.string.verdict_not_applied)
            }
            runOnUiThread {
                Toast.makeText(this, "$verdict: ${pkg.label}", Toast.LENGTH_LONG).show()
                loadPackages()
            }
        }.start()
    }

    /** Engrenagem ⚙: explica o que desativar esta app faz, com acesso às ações. */
    private fun showExplain(pkg: PackageStore.AppPackage) {
        val body = getString(DebloatData.riskExplainRes(pkg.pkg, dynamicProtected)) +
            "\n\n" + getString(R.string.explain_debloat)
        AlertDialog.Builder(this)
            .setTitle("${pkg.label}\n${pkg.pkg}")
            .setMessage(body)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.explain_more_actions) { _, _ -> showActions(pkg) }
            .show()
    }

    /** Engrenagem: detalhes, permissões e mais ações por app. */
    private fun showActions(pkg: PackageStore.AppPackage) {
        val actions = resources.getStringArray(R.array.app_actions)
        AlertDialog.Builder(this)
            .setTitle("${pkg.label}\n${pkg.pkg}")
            .setItems(actions) { _, which -> runPackageAction(pkg, which) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun runPackageAction(pkg: PackageStore.AppPackage, action: Int) {
        if (action != 1 && action != 10 && action != 11 &&
            DebloatData.isHardBlocked(pkg.pkg, dynamicProtected)
        ) {
            Toast.makeText(this, R.string.debloat_protected, Toast.LENGTH_LONG).show()
            return
        }
        when (action) {
            10 -> {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:${pkg.pkg}")),
                )
                return
            }
            5 -> {
                AlertDialog.Builder(this)
                    .setTitle(R.string.dlg_confirm_title)
                    .setMessage("pm clear ${pkg.pkg}")
                    .setPositiveButton(R.string.yes) { _, _ ->
                        execAndReload(pkg, "pm clear ${pkg.pkg}") {
                            PackageStore.stateOf(this, pkg.pkg) != PackageStore.State.UNKNOWN
                        }
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                return
            }
            11 -> {
                Thread {
                    val msg = SnapshotStore.restore(this, pkg.pkg)
                    runOnUiThread {
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        loadPackages()
                    }
                }.start()
                return
            }
            12 -> {
                uninstallPackage(pkg)
                return
            }
        }
        val cmd = when (action) {
            0 -> "pm disable-user --user 0 ${pkg.pkg}"
            1 -> if (pkg.state == PackageStore.State.UNINSTALLED) {
                "cmd package install-existing --user 0 ${pkg.pkg}"
            } else {
                "pm enable ${pkg.pkg}"
            }
            2 -> "pm suspend ${pkg.pkg}"
            3 -> "pm unsuspend ${pkg.pkg}"
            4 -> "am force-stop ${pkg.pkg}"
            6 -> "cmd appops set --user 0 ${pkg.pkg} POST_NOTIFICATION ignore"
            7 -> "cmd appops set --user 0 ${pkg.pkg} POST_NOTIFICATION allow"
            8 -> "cmd appops set --user 0 ${pkg.pkg} RUN_IN_BACKGROUND ignore"
            9 -> "cmd appops set --user 0 ${pkg.pkg} RUN_IN_BACKGROUND allow"
            else -> return
        }
        if (action == 0) SnapshotStore.save(this, pkg.pkg, pkg.state)
        execAndReload(pkg, cmd) {
            PackageStore.stateOf(this, pkg.pkg) != PackageStore.State.UNKNOWN
        }
    }

    private inner class PackageAdapter : RecyclerView.Adapter<PackageAdapter.Holder>() {
        private var items: List<PackageStore.AppPackage> = emptyList()

        fun submit(list: List<PackageStore.AppPackage>) {
            items = list
            notifyDataSetChanged()
        }

        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val icon: ImageView = v.findViewById(R.id.pkg_icon)
            val name: TextView = v.findViewById(R.id.pkg_name)
            val pkg: TextView = v.findViewById(R.id.pkg_package)
            val state: TextView = v.findViewById(R.id.pkg_state)
            val risk: TextView = v.findViewById(R.id.pkg_risk)
            val explain: TextView = v.findViewById(R.id.pkg_explain)
            val gear: Button = v.findViewById(R.id.btn_gear)
            val toggle: Button = v.findViewById(R.id.btn_toggle)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_package, parent, false)
            return Holder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(h: Holder, pos: Int) {
            val pkg = items[pos]
            val risk = DebloatData.riskOf(pkg.pkg, dynamicProtected)
            val hardBlocked = DebloatData.isHardBlocked(pkg.pkg, dynamicProtected)
            h.name.text = pkg.label
            h.pkg.text = pkg.pkg
            h.state.text = when (pkg.state) {
                PackageStore.State.ENABLED -> getString(R.string.state_enabled)
                PackageStore.State.DISABLED -> getString(R.string.state_disabled)
                PackageStore.State.UNINSTALLED -> getString(R.string.state_uninstalled)
                PackageStore.State.UNKNOWN -> getString(R.string.state_unknown)
            }
            h.state.setTextColor(stateColor(pkg.state))
            h.risk.text = getString(riskString(risk))
            h.risk.setTextColor(riskColor(risk))
            h.explain.text = getString(DebloatData.riskExplainRes(pkg.pkg, dynamicProtected))
            h.toggle.text = when (pkg.state) {
                PackageStore.State.ENABLED -> getString(R.string.disable)
                PackageStore.State.DISABLED -> getString(R.string.enable)
                PackageStore.State.UNINSTALLED -> getString(R.string.debloat_reinstall)
                PackageStore.State.UNKNOWN -> getString(R.string.enable)
            }
            // O toggle mostra o ESTADO REAL da app (vem de applicationInfo.enabled):
            // "Desativar" = app ativada, "Ativar" = app desativada. Sem Shizuku o
            // botão continua visível com o estado certo; o Shizuku só é exigido
            // ao tocar (togglePackage avisa), por isso nunca fica tudo cinzento.
            h.toggle.isEnabled = !hardBlocked
            h.toggle.alpha = if (hardBlocked) 0.4f else 1f
            h.toggle.setOnClickListener { togglePackage(pkg) }
            h.gear.setOnClickListener { showExplain(pkg) }
            loadIcon(h, pkg)
        }

        private fun loadIcon(h: Holder, pkg: PackageStore.AppPackage) {
            h.icon.tag = pkg.pkg
            val cached = iconCache[pkg.pkg]
            if (cached != null) {
                h.icon.setImageDrawable(cached)
                return
            }
            h.icon.setImageDrawable(null)
            Thread {
                val drawable = PackageStore.loadIcon(packageManager, pkg.pkg)
                iconCache[pkg.pkg] = drawable
                h.icon.post {
                    if (h.icon.tag == pkg.pkg) h.icon.setImageDrawable(drawable)
                }
            }.start()
        }
    }
}
