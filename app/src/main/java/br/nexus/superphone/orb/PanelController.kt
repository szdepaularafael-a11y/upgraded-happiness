package br.nexus.superphone.orb

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import br.nexus.superphone.MainActivity
import br.nexus.superphone.core.Fmt
import br.nexus.superphone.core.NexusStore
import br.nexus.superphone.core.Preset
import br.nexus.superphone.display.DisplayLab
import br.nexus.superphone.display.Shortcuts
import br.nexus.superphone.game.GameSession
import br.nexus.superphone.lab.BatteryReader
import br.nexus.superphone.lab.NetworkLab
import br.nexus.superphone.ui.Ui

/** Painel expandido do NEXUS ORB: Vision, Display, Game Mode, System Lab e atalhos. */
class PanelController(
    private val ctx: Context,
    private val store: NexusStore,
    private val game: GameSession,
    private val actions: Actions
) {
    interface Actions {
        fun collapse()
        fun hideOrb()
        fun stopAll()
    }

    private val main = Handler(Looper.getMainLooper())
    private val chips = ArrayList<Pair<Preset, TextView>>()
    private var timerText: TextView? = null
    private var sessionBtn: TextView? = null
    private var liveText: TextView? = null
    private var pingText: TextView? = null
    private var pingBtn: TextView? = null
    private var intensityLabel: TextView? = null
    private var intensitySeek: SeekBar? = null

    val view: View = build()

    private fun accentFor(p: Preset) = when (p) {
        Preset.LIME -> Ui.LIME
        Preset.CYAN -> Ui.CYAN
        Preset.VIOLET -> Ui.VIOLET
        Preset.GOLD -> Ui.GOLD
        Preset.CINEMATIC -> 0xFFFF9A4D.toInt()
        Preset.OFF -> Ui.MUTED
    }

    private fun iconButton(label: String, desc: String, accent: Int, onClick: () -> Unit): TextView =
        Ui.button(ctx, label, accent, onClick).apply {
            contentDescription = desc
            minWidth = Ui.dp(ctx, 48)
            val lp = LinearLayout.LayoutParams(Ui.dp(ctx, 48), Ui.dp(ctx, 48))
            lp.leftMargin = Ui.dp(ctx, 6)
            layoutParams = lp
            setPadding(0, 0, 0, 0)
        }

    private fun build(): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.rounded(ctx, Ui.PANEL, Ui.LIME, 22, 2)
        }

        // ----- Cabeçalho -----
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(ctx, 14), Ui.dp(ctx, 10), Ui.dp(ctx, 8), Ui.dp(ctx, 6))
        }
        val titles = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(Ui.text(ctx, "NEXUS SUPERPHONE X", 14f, Ui.LIME, true))
            addView(Ui.text(ctx, "VISION OMEGA", 10f, Ui.CYAN, true))
        }
        header.addView(titles)
        header.addView(iconButton("—", "Recolher painel", Ui.CYAN) { actions.collapse() })
        header.addView(iconButton("◌", "Ocultar botão flutuante", Ui.GOLD) { actions.hideOrb() })
        header.addView(iconButton("✕", "Encerrar NEXUS", Ui.DANGER) { actions.stopAll() })
        root.addView(header)

        val scroll = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 14), 0, Ui.dp(ctx, 14), Ui.dp(ctx, 14))
        }
        scroll.addView(body)
        root.addView(scroll)

        // ----- VISION -----
        body.addView(Ui.section(ctx, "VISION · camada de cor", Ui.LIME))
        val all = Preset.values().toList()
        for (row in all.chunked(3)) {
            val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            for (p in row) {
                val chip = Ui.chip(ctx, p.label, store.preset == p, accentFor(p)) {
                    store.preset = p
                    refresh()
                }
                chip.layoutParams = Ui.weight(ctx, 2)
                chips.add(p to chip)
                r.addView(chip)
            }
            body.addView(r, Ui.matchWrap())
        }
        intensityLabel = Ui.text(ctx, "", 12f, Ui.MUTED)
        body.addView(intensityLabel)
        intensitySeek = Ui.seek(ctx, 100, store.intensity, Ui.LIME) { p, fromUser ->
            if (fromUser) store.intensity = p
            intensityLabel?.text = "Intensidade: $p%"
        }
        body.addView(intensitySeek, Ui.matchWrap())
        body.addView(Ui.switchRow(ctx, "Vinheta cinematográfica", store.vignette, Ui.LIME) { store.vignette = it })
        body.addView(
            Ui.text(ctx, "Camada translúcida sobre a tela. Não altera pixels de outros apps (não é nitidez, HDR nem super-resolução). Segure o botão flutuante para desligar tudo.", 10.5f, Ui.MUTED)
        )

        // ----- DISPLAY -----
        body.addView(Ui.section(ctx, "DISPLAY · brilho", Ui.CYAN))
        if (DisplayLab.canWrite(ctx)) {
            val cur = DisplayLab.getBrightness(ctx).let { if (it < 0) 128 else it }
            val label = Ui.text(ctx, "", 12f, Ui.MUTED)
            fun setLabel(v: Int) { label.text = "Brilho: ${v * 100 / DisplayLab.MAX_BRIGHTNESS}%" }
            setLabel(cur)
            body.addView(label)
            body.addView(
                Ui.seek(ctx, DisplayLab.MAX_BRIGHTNESS - DisplayLab.MIN_BRIGHTNESS, (cur - DisplayLab.MIN_BRIGHTNESS).coerceAtLeast(0), Ui.CYAN) { p, fromUser ->
                    val v = p + DisplayLab.MIN_BRIGHTNESS
                    setLabel(v)
                    if (fromUser) DisplayLab.setBrightness(ctx, store, v)
                },
                Ui.matchWrap()
            )
            if (DisplayLab.hasOriginal(store)) {
                body.addView(Ui.button(ctx, "Restaurar brilho original", Ui.CYAN) {
                    DisplayLab.restoreBrightness(ctx, store)
                    actions.collapse()
                }, Ui.matchWrap())
            }
        } else {
            body.addView(Ui.text(ctx, "O controle de brilho precisa da permissão \"Modificar configurações do sistema\".", 11f, Ui.MUTED))
            body.addView(Ui.button(ctx, "Permitir ajuste de brilho", Ui.CYAN) {
                Shortcuts.writeSettingsPermission(ctx)
                actions.collapse()
            }, Ui.matchWrap())
        }

        // ----- GAME MODE -----
        body.addView(Ui.section(ctx, "GAME MODE · sessão", Ui.VIOLET))
        timerText = Ui.mono(ctx, "00:00:00", 26f, Ui.CYAN)
        body.addView(timerText)
        sessionBtn = Ui.button(ctx, "Iniciar sessão", Ui.VIOLET) { toggleSession() }
        body.addView(sessionBtn, Ui.matchWrap())
        liveText = Ui.text(ctx, "", 11.5f, Ui.TEXT)
        body.addView(liveText)
        pingText = Ui.text(ctx, "Latência: ainda não medida", 11.5f, Ui.MUTED)
        body.addView(pingText)
        pingBtn = Ui.button(ctx, "Testar latência (TCP ${NetworkLab.DEFAULT_HOST})", Ui.VIOLET) { runPing() }
        body.addView(pingBtn, Ui.matchWrap())

        // ----- ATALHOS -----
        body.addView(Ui.section(ctx, "ATALHOS DO ANDROID", Ui.GOLD))
        val sc = listOf<Pair<String, () -> Unit>>(
            "Tela" to { Shortcuts.display(ctx) },
            "Som" to { Shortcuts.sound(ctx) },
            "Wi-Fi" to { Shortcuts.wifi(ctx) },
            "Bateria" to { Shortcuts.battery(ctx) }
        )
        for (pair in sc.chunked(2)) {
            val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            for ((label, act) in pair) {
                val b = Ui.button(ctx, label, Ui.GOLD) { act(); actions.collapse() }
                b.layoutParams = Ui.weight(ctx, 2)
                r.addView(b)
            }
            body.addView(r, Ui.matchWrap())
        }
        body.addView(Ui.spacer(ctx, 8))
        body.addView(Ui.button(ctx, "Abrir NEXUS (perfis e diagnóstico)", Ui.LIME) {
            val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            actions.collapse()
        }, Ui.matchWrap())

        refresh()
        return root
    }

    private fun toggleSession() {
        val bat = BatteryReader.read(ctx)?.percent ?: -1
        if (game.active) {
            val rec = game.stop(bat)
            if (rec != null && store.saveHistory) store.addSession(rec)
        } else {
            game.start(bat)
        }
        refresh()
    }

    private fun runPing() {
        pingBtn?.isEnabled = false
        pingText?.text = "Medindo…"
        Thread {
            val r = NetworkLab.measure()
            main.post {
                pingText?.text = "Latência: " + r.describe()
                pingBtn?.isEnabled = true
            }
        }.start()
    }

    /** Atualiza textos dinâmicos. Chamado pelo serviço a cada segundo enquanto o painel está aberto. */
    fun refresh() {
        for ((p, v) in chips) Ui.applyChipState(v, store.preset == p, accentFor(p))
        intensityLabel?.text = "Intensidade: ${store.intensity}%"
        timerText?.text = Fmt.duration(game.elapsedMs())
        sessionBtn?.text = if (game.active) "Encerrar sessão" else "Iniciar sessão"

        val b = BatteryReader.read(ctx)
        val bat = if (b != null && b.percent >= 0) {
            val t = if (b.tempC != null) String.format(" · %.1f °C", b.tempC) else " · temp. indisponível"
            "Bateria ${b.percent}%$t" + if (b.charging) " · carregando" else ""
        } else "Bateria indisponível"
        val am = ctx.getSystemService(ActivityManager::class.java)
        val mem = if (am != null) {
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            "RAM livre ${Fmt.gb(mi.availMem)} de ${Fmt.gb(mi.totalMem)}"
        } else "RAM indisponível"
        liveText?.text = "$bat\n$mem\nFonte: BatteryManager / ActivityManager · ${Fmt.clock(System.currentTimeMillis())}"
    }
}
