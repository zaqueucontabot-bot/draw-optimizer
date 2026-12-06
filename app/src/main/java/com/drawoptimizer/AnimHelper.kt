package com.drawoptimizer

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator

/**
 * Animações da interface: entrada dos cartões (fade + slide, em cascata),
 * feedback de toque nos botões (encolher e voltar) e transições entre telas.
 */
object AnimHelper {

    /** Cartões entram com fade + slide, um a seguir ao outro. */
    fun enterStagger(container: ViewGroup, startDelay: Long = 80L) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            child.alpha = 0f
            child.translationY = 36f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(startDelay + i * 45L)
                .setDuration(320)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    /** Feedback de toque: o botão encolhe ligeiramente e volta. */
    fun press(view: View) {
        view.animate()
            .scaleX(0.94f).scaleY(0.94f)
            .setDuration(90)
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
            }
            .start()
    }

    /** Abre uma tela com transição de deslizar (estilo iOS). */
    fun go(activity: Activity, intent: Intent) {
        activity.startActivity(intent)
        activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    /** Volta à tela anterior com transição de deslizar. */
    fun goBack(activity: Activity) {
        activity.finish()
        activity.overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }
}
