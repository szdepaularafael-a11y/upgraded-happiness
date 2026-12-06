package br.nexus.superphone.vision

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.hypot

/**
 * VISION CONTROL: camada translúcida de cor (+ vinheta opcional) desenhada sobre a tela.
 * Não é tocável e não captura a tela. Não processa pixels de outros aplicativos.
 */
class TintView(context: Context) : View(context) {
    private var rgb = 0
    private var alphaF = 0f
    private var vignetteF = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shader: RadialGradient? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun update(rgb: Int, alpha: Float, vignette: Float) {
        this.rgb = rgb
        this.alphaF = alpha.coerceIn(0f, 1f)
        this.vignetteF = vignette.coerceIn(0f, 1f)
        rebuildShader()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShader()
    }

    private fun rebuildShader() {
        if (width <= 0 || height <= 0 || vignetteF <= 0f) {
            shader = null
            return
        }
        val edge = Color.argb((vignetteF * 255).toInt(), 0, 0, 0)
        shader = RadialGradient(
            width / 2f, height / 2f, hypot(width.toDouble(), height.toDouble()).toFloat() / 2f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, edge),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (alphaF > 0f) {
            canvas.drawColor(
                Color.argb((alphaF * 255).toInt(), Color.red(rgb), Color.green(rgb), Color.blue(rgb))
            )
        }
        val s = shader
        if (s != null) {
            paint.shader = s
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
    }
}
