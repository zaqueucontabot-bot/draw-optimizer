package com.drawoptimizer

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.Interpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.cos
import kotlin.math.exp

/**
 * Animações estilo iOS/Apple: física de mola, FastOutSlowIn, 60 fps,
 * durações curtas (250–400 ms) para tudo parecer fluido e percetível.
 *
 * - Entrada de cartões em cascata com overshoot (mola).
 * - Botões/cartões encolhem ao toque e voltam com mola.
 * - Troca de categoria/aba: conteúdo desliza + crossfade, sem cortes secos.
 * - Transições entre telas: slide + fade (estilo iOS).
 * - Expansão/colapso de secções com altura animada.
 *
 * Sem dependências novas: o interpolador de mola é implementado aqui
 * (oscilação amortecida) e o FastOutSlowIn usa PathInterpolator nativo.
 */
object AnimHelper {

    /** Curva FastOutSlowIn (a mesma do iOS/Material): arranque rápido, travagem suave. */
    val fastOutSlowIn: Interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)

    /** Mola sub-amortecida: ultrapassa ligeiramente o alvo e assenta (efeito iOS). */
    class SpringInterpolator(
        private val damping: Double = 0.75,
        private val frequency: Double = 12.0,
    ) : Interpolator {
        override fun getInterpolation(input: Float): Float {
            val t = input.toDouble()
            // 1 - e^(-damping * w * t) * cos(w * t), normalizado para acabar em 1.
            val decay = exp(-damping * frequency * t)
            val value = 1.0 - decay * cos(frequency * t)
            // Normaliza para o valor final ser exatamente 1.
            val end = 1.0 - exp(-damping * frequency) * cos(frequency)
            return (value / end).toFloat().coerceIn(0f, 1.15f)
        }
    }

    private val spring = SpringInterpolator()
    private val overshoot = OvershootInterpolator(0.9f)

    /** Cartões entram em cascata: fade + deslize de baixo + leve overshoot de mola. */
    fun enterStagger(container: ViewGroup, startDelay: Long = 60L) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            child.alpha = 0f
            child.translationY = 28f
            child.scaleX = 0.97f
            child.scaleY = 0.97f
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(startDelay + i * 45L)
                .setDuration(380)
                .setInterpolator(overshoot)
                .start()
        }
    }

    /**
     * Feedback de toque ao vivo: ao pressionar encolhe (120 ms, FastOutSlowIn);
     * ao soltar volta com mola (~350 ms). Devolve false para o clique continuar.
     * Chamar uma vez por vista, na criação da tela.
     */
    fun attachPress(view: View, scale: Float = 0.93f) {
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(scale).scaleY(scale)
                        .setDuration(120)
                        .setInterpolator(fastOutSlowIn)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f).scaleY(1f)
                        .setDuration(350)
                        .setInterpolator(spring)
                        .start()
                }
            }
            false
        }
    }

    /** Liga o feedback de toque a todas as vistas clicáveis dentro de um contentor. */
    fun applyPress(container: ViewGroup) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            if (child is ViewGroup) {
                applyPress(child)
            } else if (child.isClickable) {
                attachPress(child)
            }
        }
        if (container.isClickable) attachPress(container)
    }

    /** Feedback rápido de toque (para usar dentro de um onClick, quando não há attachPress). */
    fun press(view: View) {
        view.animate().cancel()
        view.animate()
            .scaleX(0.93f).scaleY(0.93f)
            .setDuration(110)
            .setInterpolator(fastOutSlowIn)
            .withEndAction {
                view.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(350)
                    .setInterpolator(spring)
                    .start()
            }
            .start()
    }

    /** "Pop" de seleção: a vista cresce ligeiramente e volta com mola (chip/aba ativa). */
    fun pop(view: View) {
        view.animate().cancel()
        view.animate()
            .scaleX(1.08f).scaleY(1.08f)
            .setDuration(130)
            .setInterpolator(fastOutSlowIn)
            .withEndAction {
                view.animate()
                    .scaleX(1f).scaleY(1f)
                    .setDuration(350)
                    .setInterpolator(spring)
                    .start()
            }
            .start()
    }

    /**
     * Troca de conteúdo (categoria/aba/filtro): o conteúdo atual desliza para o
     * lado e desvanece, e o novo entra a deslizar do outro lado com crossfade.
     * [onSwap] corre no meio (trocar dados/adaptador) e depois o conteúdo volta.
     */
    fun swapContent(container: View, direction: Int = 1, onSwap: () -> Unit) {
        container.animate().cancel()
        container.animate()
            .alpha(0f)
            .translationX((-26 * direction).toFloat())
            .setDuration(160)
            .setInterpolator(fastOutSlowIn)
            .withEndAction {
                onSwap()
                container.translationX = (26 * direction).toFloat()
                container.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setDuration(300)
                    .setInterpolator(spring)
                    .start()
            }
            .start()
    }

    /** Expande uma secção com altura animada (300 ms, FastOutSlowIn). */
    fun expand(view: View, onDone: (() -> Unit)? = null) {
        view.measure(
            View.MeasureSpec.makeMeasureSpec((view.parent as View).width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val targetHeight = view.measuredHeight
        view.layoutParams.height = 0
        view.visibility = View.VISIBLE
        ValueAnimator.ofInt(0, targetHeight).apply {
            duration = 300
            interpolator = fastOutSlowIn
            addUpdateListener {
                view.layoutParams.height = it.animatedValue as Int
                view.requestLayout()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    view.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    onDone?.invoke()
                }
            })
            start()
        }
    }

    /** Colapsa uma secção com altura animada (300 ms, FastOutSlowIn). */
    fun collapse(view: View, onDone: (() -> Unit)? = null) {
        val startHeight = view.height
        ValueAnimator.ofInt(startHeight, 0).apply {
            duration = 300
            interpolator = fastOutSlowIn
            addUpdateListener {
                view.layoutParams.height = it.animatedValue as Int
                view.requestLayout()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    view.visibility = View.GONE
                    view.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    onDone?.invoke()
                }
            })
            start()
        }
    }

    /** Abre uma tela com transição de deslizar + fade (estilo iOS). */
    fun go(activity: Activity, intent: Intent) {
        activity.startActivity(intent)
        activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
    }

    /** Volta à tela anterior com transição de deslizar + fade. */
    fun goBack(activity: Activity) {
        activity.finish()
        activity.overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right)
    }
}
