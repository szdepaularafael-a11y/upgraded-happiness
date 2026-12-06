package br.nexus.superphone.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** Identidade visual NEXUS: preto profundo, azul-grafite, verde-limão, ciano e violeta. */
object Ui {
    val BG = 0xFF05080F.toInt()
    val PANEL = 0xFF0B1220.toInt()
    val CARD = 0xFF111B2E.toInt()
    val LINE = 0xFF22304A.toInt()
    val LIME = 0xFFB6FF3B.toInt()
    val CYAN = 0xFF22E5FF.toInt()
    val VIOLET = 0xFF9B5CFF.toInt()
    val GOLD = 0xFFFFC53D.toInt()
    val TEXT = 0xFFE8F0FF.toInt()
    val MUTED = 0xFF8FA0B8.toInt()
    val DANGER = 0xFFFF5470.toInt()
    val OK = 0xFF3DDC84.toInt()

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun rounded(ctx: Context, fill: Int, stroke: Int, radiusDp: Int, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (strokeDp > 0) setStroke(dp(ctx, strokeDp), stroke)
        }

    fun text(ctx: Context, s: CharSequence, sp: Float, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s
            textSize = sp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun mono(ctx: Context, s: CharSequence, sp: Float, color: Int): TextView =
        text(ctx, s, sp, color, true).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }

    /** Botão com área de toque mínima de 48dp. */
    fun button(ctx: Context, label: String, accent: Int = CYAN, onClick: () -> Unit): TextView =
        TextView(ctx).apply {
            text = label
            textSize = 13f
            setTextColor(accent)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dp(ctx, 48)
            setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8))
            background = rounded(ctx, PANEL, accent, 12)
            isClickable = true
            isFocusable = true
            contentDescription = label
            setOnClickListener { onClick() }
        }

    fun chip(ctx: Context, label: String, selected: Boolean, accent: Int, onClick: () -> Unit): TextView =
        button(ctx, label, accent, onClick).apply {
            textSize = 11f
            applyChipState(this, selected, accent)
        }

    fun applyChipState(v: TextView, selected: Boolean, accent: Int) {
        val ctx = v.context
        v.background = rounded(ctx, if (selected) accent else PANEL, accent, 12)
        v.setTextColor(if (selected) BG else accent)
    }

    fun section(ctx: Context, title: String, accent: Int = LIME): TextView =
        text(ctx, title, 12f, accent, true).apply {
            letterSpacing = 0.15f
            setPadding(0, dp(ctx, 14), 0, dp(ctx, 6))
        }

    fun spacer(ctx: Context, hDp: Int): View = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(ctx, hDp))
    }

    fun seek(ctx: Context, max: Int, progress: Int, accent: Int, onChange: (Int, Boolean) -> Unit): SeekBar =
        SeekBar(ctx).apply {
            this.max = max
            this.progress = progress
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            minimumHeight = dp(ctx, 48)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) = onChange(p, fromUser)
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

    fun switchRow(ctx: Context, label: String, checked: Boolean, accent: Int = CYAN, onChange: (Boolean) -> Unit): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 48)
            val t = text(ctx, label, 13f).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val sw = Switch(ctx).apply {
                isChecked = checked
                contentDescription = label
                thumbTintList = ColorStateList.valueOf(accent)
                trackTintList = ColorStateList.valueOf(LINE)
                setOnCheckedChangeListener { _, c -> onChange(c) }
            }
            addView(t)
            addView(sw)
        }

    fun card(ctx: Context, accent: Int = LINE): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(ctx, CARD, accent, 16)
        setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(ctx, 12) }
    }

    fun matchWrap(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

    fun weight(ctx: Context, margin: Int = 3): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(ctx, margin), dp(ctx, margin), dp(ctx, margin), dp(ctx, margin))
        }
}
