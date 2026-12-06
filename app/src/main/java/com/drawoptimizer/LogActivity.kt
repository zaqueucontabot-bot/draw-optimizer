package com.drawoptimizer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Registo de comandos: cada mudança mostra o comando exato e a saída,
 * com veredito (aplicado / não aplicado / recusado / falhou).
 * Copiar ou partilhar a um toque.
 */
class LogActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)
        val recycler = findViewById<RecyclerView>(R.id.log_list)
        recycler.layoutManager = LinearLayoutManager(this)
        val entries = CommandLog.all()
        if (entries.isEmpty()) {
            findViewById<TextView>(R.id.log_empty).visibility = View.VISIBLE
        }
        recycler.adapter = LogAdapter(entries)
    }

    private inner class LogAdapter(private val items: List<CommandLog.Entry>) :
        RecyclerView.Adapter<LogAdapter.Holder>() {

        inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
            val cmd: TextView = v.findViewById(R.id.log_cmd)
            val verdict: TextView = v.findViewById(R.id.log_verdict)
            val output: TextView = v.findViewById(R.id.log_output)
            val btnCopy: Button = v.findViewById(R.id.btn_copy)
            val btnShare: Button = v.findViewById(R.id.btn_share)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_log, parent, false)
            return Holder(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(h: Holder, pos: Int) {
            val e = items[pos]
            val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(e.timeMillis))
            h.cmd.text = "[$time] $ ${e.command}"
            val verdictRes = if (e.exitCode == 0) R.string.verdict_applied else R.string.verdict_failed
            h.verdict.text = "${getString(verdictRes)} (exit ${e.exitCode})"
            h.output.text = e.output.ifEmpty { "—" }
            val full = "${h.cmd.text}\n${h.verdict.text}\n${e.output}"
            AnimHelper.attachPress(h.btnCopy)
            AnimHelper.attachPress(h.btnShare)
            h.btnCopy.setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("draw-optimizer-log", full))
                Toast.makeText(this@LogActivity, R.string.log_copied, Toast.LENGTH_SHORT).show()
            }
            h.btnShare.setOnClickListener {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, full)
                }
                startActivity(Intent.createChooser(intent, getString(R.string.log_share)))
            }
        }
    }
}
