package com.drawoptimizer

import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Limpeza de caches: apara os caches de todos os apps (`pm trim-caches`)
 * medindo o espaço livre antes/depois. Não existe `pm clear-cache` por app
 * no Android — a única limpeza de cache sem root é o trim global, por
 * isso "limpar selecionados" corre o trim global (que inclui esses apps).
 */
class CacheActivity : AppCompatActivity() {

    private lateinit var adapter: CacheAdapter
    private var allPackages: List<PackageStore.AppPackage> = emptyList()
    private val selected = mutableSetOf<String>()
    private var query = ""
    private lateinit var beforeView: TextView
    private lateinit var afterView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cache)
        findViewById<Button>(R.id.btn_info).also { AnimHelper.attachPress(it) }.setOnClickListener { ExplainDialog.show(this, R.string.cache_title, R.string.explain_section_cache) }
        beforeView = findViewById(R.id.cache_before)
        afterView = findViewById(R.id.cache_after)
        refreshFreeSpace(beforeView, R.string.cache_before)

        val recycler = findViewById<RecyclerView>(R.id.cache_list)
        recycler.layoutManager = LinearLayoutManager(this)
        adapter = CacheAdapter()
        recycler.adapter = adapter

        findViewById<EditText>(R.id.search_box).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                query = s?.toString()?.trim()?.lowercase() ?: ""
                applyFilter()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        findViewById<Button>(R.id.btn_trim_all).also { AnimHelper.attachPress(it) }.setOnClickListener { trimAll() }
        findViewById<Button>(R.id.btn_clear_selected).also { AnimHelper.attachPress(it) }.setOnClickListener { clearSelected() }

        Thread {
            allPackages = (PackageStore.listSystem(this) + PackageStore.listUser(this)).distinctBy { it.pkg }
            runOnUiThread { applyFilter() }
        }.start()
    }

    private fun freeBytes(): Long = try {
        StatFs(Environment.getDataDirectory().absolutePath).availableBytes
    } catch (e: Exception) {
        -1
    }

    private fun format(bytes: Long): String {
        if (bytes < 0) return "?"
        val mb = bytes / (1024 * 1024)
        return if (mb >= 1024) "%.2f GB".format(mb / 1024.0) else "$mb MB"
    }

    private fun refreshFreeSpace(view: TextView, res: Int) {
        view.text = getString(res, format(freeBytes()))
    }

    private fun applyFilter() {
        val list = allPackages.filter { query.isEmpty() || it.pkg.lowercase().contains(query) }
        adapter.submit(list)
    }

    private fun trimAll() {
        val before = freeBytes()
        Toast.makeText(this, R.string.cache_trim_running, Toast.LENGTH_SHORT).show()
        Thread {
            val result = ShizukuShell.run("pm trim-caches 2147483648")
            val after = freeBytes()
            val freed = if (before >= 0 && after >= 0) after - before else -1
            runOnUiThread {
                refreshFreeSpace(beforeView, R.string.cache_before)
                afterView.text = getString(R.string.cache_after, format(after)) +
                    " · " + getString(R.string.cache_freed, format(freed))
                val verdict = if (result.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, "$verdict: ${result.output}", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun clearSelected() {
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.cache_none_sel, Toast.LENGTH_SHORT).show()
            return
        }
        val targets = selected.toList()
        Toast.makeText(this, R.string.cache_trim_running, Toast.LENGTH_SHORT).show()
        Thread {
            // Não existe `pm clear-cache <pkg>` no Android: a única limpeza
            // de cache sem root é o trim global (inclui os apps escolhidos).
            val result = ShizukuShell.run("pm trim-caches 2147483648")
            val after = freeBytes()
            runOnUiThread {
                refreshFreeSpace(beforeView, R.string.cache_before)
                afterView.text = getString(R.string.cache_after, format(after))
                val verdict = if (result.ok) getString(R.string.verdict_applied) else getString(R.string.verdict_failed)
                Toast.makeText(this, verdict, Toast.LENGTH_LONG).show()
                selected.clear()
                applyFilter()
            }
        }.start()
    }

    private inner class CacheAdapter : RecyclerView.Adapter<CacheAdapter.Holder>() {
        private var items: List<PackageStore.AppPackage> = emptyList()

        fun submit(list: List<PackageStore.AppPackage>) {
            items = list
            notifyDataSetChanged()
        }

        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.pkg_name)
            val check: CheckBox = v.findViewById(R.id.pkg_check)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_cache, parent, false)
            return Holder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(h: Holder, pos: Int) {
            val pkg = items[pos]
            h.name.text = pkg.pkg
            h.check.setOnCheckedChangeListener(null)
            h.check.isChecked = selected.contains(pkg.pkg)
            h.check.setOnCheckedChangeListener { _, checked ->
                if (checked) selected.add(pkg.pkg) else selected.remove(pkg.pkg)
            }
        }
    }
}
