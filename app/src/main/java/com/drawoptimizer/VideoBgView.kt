package com.drawoptimizer

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * Fundo animado do app: o vídeo da borboleta (login_video.mp4) em
 * loop por trás do conteúdo, BEM VISÍVEL, com um véu preto
 * translúcido por cima para o texto continuar legível. Os cartões
 * são pretos opacos, por isso o texto fica sempre sobre preto.
 *
 * Se o vídeo falhar, mostra a imagem parada com movimento lento
 * de zoom (Ken Burns). Liga-se/desliga-se na secção "Aparência"
 * (Liquid Glass e AMOLED com vídeo: ligado; AMOLED normal: desligado).
 * O vídeo só toca enquanto a View está visível e sem som.
 */
class VideoBgView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {

    private val textureView = TextureView(context).apply {
        alpha = 0.85f
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }
    private val stillView = ImageView(context).apply {
        setImageResource(R.drawable.animated_bg)
        scaleType = ImageView.ScaleType.CENTER_CROP
        alpha = 0.5f
        visibility = View.GONE
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }
    /** Véu preto translúcido por cima do vídeo: texto sempre legível. */
    private val veilView = View(context).apply {
        setBackgroundColor(Color.parseColor("#66000000"))
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    private var player: MediaPlayer? = null
    private var surfaceReady = false
    private var videoFailed = false
    private var kenBurns: ValueAnimator? = null

    init {
        addView(textureView)
        addView(stillView)
        addView(veilView)
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                surfaceReady = true
                if (isShown && ThemeHelper.isVideoBgEnabled(context) && !videoFailed) {
                    startPlayer(st)
                }
            }

            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                surfaceReady = false
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ThemeHelper.isVideoBgEnabled(context)) {
            visibility = View.GONE
            return
        }
        visibility = View.VISIBLE
        if (surfaceReady && !videoFailed) startPlayer(textureView.surfaceTexture)
    }

    override fun onDetachedFromWindow() {
        releasePlayer()
        stopKenBurns()
        super.onDetachedFromWindow()
    }

    private fun startPlayer(surfaceTexture: SurfaceTexture?) {
        if (player != null || surfaceTexture == null) return
        try {
            val afd = context.resources.openRawResourceFd(R.raw.login_video)
            player = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setSurface(Surface(surfaceTexture))
                isLooping = true
                setVolume(0f, 0f)
                setOnPreparedListener { start() }
                setOnErrorListener { _, _, _ ->
                    onVideoFailed()
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            onVideoFailed()
        }
    }

    private fun onVideoFailed() {
        videoFailed = true
        releasePlayer()
        textureView.visibility = View.GONE
        stillView.visibility = View.VISIBLE
        startKenBurns()
    }

    private fun startKenBurns() {
        if (kenBurns != null) return
        kenBurns = ValueAnimator.ofFloat(1f, 1.14f).apply {
            duration = 26000
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val s = it.animatedValue as Float
                stillView.scaleX = s
                stillView.scaleY = s
            }
            start()
        }
    }

    private fun stopKenBurns() {
        kenBurns?.cancel()
        kenBurns = null
    }

    private fun releasePlayer() {
        try {
            player?.stop()
        } catch (ignored: Exception) {
        }
        try {
            player?.release()
        } catch (ignored: Exception) {
        }
        player = null
    }

    companion object {
        /** O vídeo segue a secção "Aparência" (ver ThemeHelper). */
        fun isEnabled(context: Context): Boolean = ThemeHelper.isVideoBgEnabled(context)
    }
}
