package br.nexus.superphone.orb

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.view.View
import br.nexus.superphone.ui.Ui

/** NEXUS ORB: botão circular com anel degradê lima → ciano → violeta e a letra N. */
class OrbView(context: Context) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 5, 8, 15) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.LIME
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val box = RectF()

    init {
        contentDescription = "Painel NEXUS. Toque para abrir. Segure para desligar os efeitos."
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val stroke = w * 0.08f
        ring.strokeWidth = stroke
        ring.shader = SweepGradient(w / 2, h / 2, intArrayOf(Ui.LIME, Ui.CYAN, Ui.VIOLET, Ui.LIME), null)
        val r = w / 2f - stroke / 2f
        canvas.drawCircle(w / 2, h / 2, r, fill)
        box.set(stroke / 2, stroke / 2, w - stroke / 2, h - stroke / 2)
        canvas.drawArc(box, 0f, 360f, false, ring)
        label.textSize = w * 0.46f
        val y = h / 2 - (label.descent() + label.ascent()) / 2
        canvas.drawText("N", w / 2, y, label)
    }
}
