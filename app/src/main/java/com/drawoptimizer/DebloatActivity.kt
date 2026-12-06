package com.drawoptimizer

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Debloat: lista completa de pacotes com busca e filtros (todos, sistema,
 * utilizador, desativados, removidos). Cada app tem etiqueta Safe / Caution /
 * Core, ações 1 por 1 (desativar, suspender, parar, limpar dados, permissões
 * via AppOps, notificações, 2º plano), revisão antes de aplicar, snapshot
 * antes de mudanças arriscadas e desfazer por pacote. Pacotes protegidos
 * (framework, System UI, Settings, telefone, instaladores, Shizuku, launcher
 * e teclado atuais) são recusados pela guarda central.
 */
class DebloatActivity : AppCompatActivity() {

    private lateinit var adapter: PackageAdapter
    private var allPackages: List<PackageStore.AppPackage> = emptyList()
    private var dynamicProtected: Set<String> = emptySet()
    private val selected = mutableSetOf<String>()
    private var filter = 0 // 0 todos, 1 sistema, 2 utilizador, 3 desativados, 4 removidos
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_debloat)

        val recycler = findViewById<RecyclerView>(R.id.pkg_list)
        recycler.layoutManager = LinearLayoutManager(this)
        adapter = PackageAdapter()
        recycler.adapter = adapter

        val filterSpinner = findViewById<Spinner>(R.id.filter_spinner)
        val filters = listOf(
            getString(R.string.filter_all),
            getString(R.string.filter_system),
            getString(R.string.filter_user),
            getString(R.string.filter_disabled),
            getString(R.string.filter_removed),
        )
        filterSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, filters)
        filterSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>, v: View?, pos: Int, id: Long) {
                filter = pos
                applyFilter()
            }

            override fun onNothingSelected(p: android.widget.AdapterView<*>) {}
        }

        findViewById<EditText>(R.id.search_box).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                query = s?.toString()?.trim()?.lowercase() ?: ""
                applyFilter()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        findViewById<Button>(R.id.btn_apply).setOnClickListener { reviewAndApply() }

        loadPackages()
    }

    private fun loadPackages() {
        findViewById<TextView>(R.id.pkg_count).text = getString(R.string.loading)
        Thread {
            dynamicProtected = DebloatData.protectedDynamic(this)
            val system = PackageStore.listSystem()
            val user = PackageStore.listUser()
            allPackages = (system + user).distinctBy { it.pkg }
            runOnUiThread {
                applyFilter()
                findViewById<TextView>(R.id.pkg_count).text =
                    "${allPackages.size} ${getString(R.string.filter_all).lowercase()}"
            }
        }.start()
    }

    private fun visiblePackages(): List<PackageStore.AppPackage> {
        return allPackages.filter { pkg ->
            val matchesFilter = when (filter) {
                1 -> pkg.isSystem
                2 -> !pkg.isSystem
                3 -> pkg.state == PackageStore.State.DISABLED
                4 -> pkg.state == PackageStore.State.UNINSTALLED
                else -> true
            }
            val matchesQuery = query.isEmpty() || pkg.pkg.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }

    private fun applyFilter() {
        adapter.submit(visiblePackages())
        findViewById<Button>(R.id.btn_apply).text =
            "${getString(R.string.debloat_apply)} (${selected.size})"
    }

    /** Revisão antes de aplicar + snapshot + veredito por pacote. */
    private fun reviewAndApply() {
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.debloat_select_none, Toast.LENGTH_SHORT).show()
            return
        }
        val targets = allPackages.filter { selected.contains(it.pkg) }
        val protected = targets.filter { DebloatData.isProtected(it.pkg, dynamicProtected) }
        if (protected.isNotEmpty()) {
            Toast.makeText(
                this,
                "${getString(R.string.debloat_protected)}: ${protected.joinToString { it.pkg }}",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        val lines = targets.joinToString("\n") { pkg ->
            val risk = DebloatData.riskOf(pkg.pkg, dynamicProtected)
            "• ${pkg.pkg} [${getString(riskString(risk))}]"
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.dlg_review_title)
            .setMessage("${getString(R.string.debloat_hint)}\n\n$lines")
            .setPositiveButton(R.string.apply_btn) { _, _ -> applyDisable(targets) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun applyDisable(targets: List<PackageStore.AppPackage>) {
        Toast.makeText(this, R.string.loading, Toast.LENGTH_SHORT).show()
        Thread {
            for (pkg in targets) {
                SnapshotStore.save(this, pkg.pkg, pkg.state)
                ShizukuShell.run("pm disable-user --user 0 ${pkg.pkg}")
            }
            // Verificação única, lida de volta do Android.
            val disabledNow = PackageStore.disabledSet()
            var applied = 0
            var failed = 0
            for (pkg in targets) {
                if (disabledNow.contains(pkg.pkg)) applied++ else failed++
            }
            val msg = getString(R.string.debloat_result, applied, failed) +
                " " + getString(R.string.debloat_snapshot)
            runOnUiThread {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                selected.clear()
                loadPackages()
            }
        }.start()
    }

    private fun riskString(risk: DebloatData.Risk): Int = when (risk) {
        DebloatData.Risk.SAFE -> R.string.risk_safe
        DebloatData.Risk.CAUTION -> R.string.risk_caution
        DebloatData.Risk.CORE -> R.string.risk_core
    }

    /** Ações 1 por 1 num pacote (cartão por app). */
    private fun showActions(pkg: PackageStore.AppPackage) {
        val actions = resources.getStringArray(R.array.app_actions)
        AlertDialog.Builder(this)
            .setTitle(pkg.pkg)
            .setItems(actions) { _, which -> runPackageAction(pkg, which) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun runPackageAction(pkg: PackageStore.AppPackage, action: Int) {
        if (action != 1 && action != 10 && action != 11 &&
            DebloatData.isProtected(pkg.pkg, dynamicProtected)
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
                    .setPositiveButton(R.string.yes) { _, _ -> execAndVerdict(pkg, "pm clear ${pkg.pkg}") { PackageStore.stateOf(pkg.pkg) == PackageStore.State.ENABLED } }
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
        execAndVerdict(pkg, cmd) { PackageStore.stateOf(pkg.pkg) != PackageStore.State.UNKNOWN }
    }

    /** Corre o comando e lê o resultado de volta do Android (veredito). */
    private fun execAndVerdict(pkg: PackageStore.AppPackage, cmd: String, verify: () -> Boolean) {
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
                Toast.makeText(this, "$verdict: ${pkg.pkg}\n${result.output}", Toast.LENGTH_LONG).show()
                loadPackages()
            }
        }.start()
    }

    private inner class PackageAdapter : RecyclerView.Adapter<PackageAdapter.Holder>() {
        private var items: List<PackageStore.AppPackage> = emptyList()

        fun submit(list: List<PackageStore.AppPackage>) {
            items = list
            notifyDataSetChanged()
        }

        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.pkg_name)
            val state: TextView = v.findViewById(R.id.pkg_state)
            val risk: TextView = v.findViewById(R.id.pkg_risk)
            val check: CheckBox = v.findViewById(R.id.pkg_check)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_package, parent, false)
            return Holder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(h: Holder, pos: Int) {
            val pkg = items[pos]
            val risk = DebloatData.riskOf(pkg.pkg, dynamicProtected)
            h.name.text = pkg.pkg
            h.state.text = when (pkg.state) {
                PackageStore.State.ENABLED -> getString(R.string.state_enabled)
                PackageStore.State.DISABLED -> getString(R.string.state_disabled)
                PackageStore.State.UNINSTALLED -> getString(R.string.state_uninstalled)
                PackageStore.State.UNKNOWN -> "?"
            }
            h.risk.text = getString(riskString(risk))
            h.risk.setBackgroundColor(
                when (risk) {
                    DebloatData.Risk.SAFE -> 0xFF00C853.toInt()
                    DebloatData.Risk.CAUTION -> 0xFFFFB300.toInt()
                    DebloatData.Risk.CORE -> 0xFFFF5252.toInt()
                },
            )
            val isCore = risk == DebloatData.Risk.CORE
            h.check.isEnabled = !isCore
            h.check.setOnCheckedChangeListener(null)
            h.check.isChecked = selected.contains(pkg.pkg)
            h.check.setOnCheckedChangeListener { _, checked ->
                if (checked) selected.add(pkg.pkg) else selected.remove(pkg.pkg)
                applyFilter()
            }
            h.itemView.setOnClickListener { showActions(pkg) }
        }
    }
}
