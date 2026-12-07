package com.drawoptimizer

import android.app.AlertDialog
import android.content.Context
import androidx.annotation.StringRes

/**
 * Diálogo de explicação (engrenagem ⚙): explica para que serve uma
 * opção — o que faz, o que muda no aparelho, os riscos e como reverter.
 * O texto vem sempre de um recurso de string (values/explain.xml).
 */
object ExplainDialog {

    /** Título por recurso e corpo por recurso. */
    fun show(context: Context, @StringRes titleRes: Int, @StringRes bodyRes: Int) {
        AlertDialog.Builder(context)
            .setTitle(titleRes)
            .setMessage(bodyRes)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Título em texto (ex.: nome da app) e corpo por recurso. */
    fun show(context: Context, title: String, @StringRes bodyRes: Int) {
        AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage(bodyRes)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** Título e corpo já compostos em texto (ex.: debloat, por app). */
    fun showText(context: Context, title: String, body: String) {
        AlertDialog.Builder(context)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }
}
