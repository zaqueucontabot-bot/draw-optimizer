package com.drawoptimizer

import android.animation.ObjectAnimator
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

/**
 * Tela de carregamento com vídeo vertical em loop (borboleta),
 * "Bem-vindo" + "criado por Draw" por cima e barra fina de
 * progresso estilo iOS. Se o vídeo falhar, mostra a imagem parada.
 * Mostra ~1,2 s e abre a tela principal com fade.
 */
class SplashActivity : AppCompatActivity() {

    private var videoView: VideoView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        LanguageHelper.applySaved(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val video = findViewById<VideoView>(R.id.splash_video)
        val fallback = findViewById<ImageView>(R.id.splash_fallback)
        videoView = video
        val bar = findViewById<ProgressBar>(R.id.splash_progress)
        ObjectAnimator.ofInt(bar, "progress", 0, 100).setDuration(1100).start()

        try {
            val uri = Uri.parse("android.resource://$packageName/${R.raw.login_video}")
            video.setVideoURI(uri)
            video.setOnPreparedListener { mp ->
                mp.isLooping = true
                video.start()
            }
            video.setOnErrorListener { _, _, _ ->
                video.visibility = View.GONE
                fallback.visibility = View.VISIBLE
                true
            }
        } catch (e: Exception) {
            video.visibility = View.GONE
            fallback.visibility = View.VISIBLE
        }

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java))
            overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
            finish()
        }, 1200)
    }

    override fun onDestroy() {
        try {
            videoView?.stopPlayback()
        } catch (e: Exception) {
        }
        super.onDestroy()
    }
}
