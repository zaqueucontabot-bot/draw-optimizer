package com.drawoptimizer

import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity

/**
 * Tela de carregamento (splash): "Bem-vindo" + "criado por Draw",
 * com barra fina de progresso — simples e minimalista, estilo iOS.
 * Mostra ~1,2 s e abre a tela principal com fade.
 */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        LanguageHelper.applySaved(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val bar = findViewById<ProgressBar>(R.id.splash_progress)
        ObjectAnimator.ofInt(bar, "progress", 0, 100).setDuration(1100).start()

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            finish()
        }, 1200)
    }
}
