package br.nexus.superphone

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import br.nexus.superphone.core.EventLog
import br.nexus.superphone.core.Fmt
import br.nexus.superphone.core.NexusStore
import br.nexus.superphone.core.Preset
import br.nexus.superphone.core.Profile
import br.nexus.superphone.core.ProfileLimits
import br.nexus.superphone.core.ProfileValidator
import br.nexus.superphone.display.Shortcuts
import br.nexus.superphone.lab.Kind
import br.nexus.superphone.lab.NetworkLab
import br.nexus.superphone.lab.SystemLab
import br.nexus.superphone.orb.OrbService
import br.nexus.superphone.perm.PermId
import br.nexus.superphone.perm.PermissionCenter
import br.nexus.superphone.ui.Ui

/** Tela principal do NEXUS SUPERPHONE X: ativação, permissões, perfis, diagnóstico e matriz de capacidades. */
class MainActivity : Activity() {

    private lateinit var store: NexusStore
    private lateinit var scroll: ScrollView
    private var pingLine: String = "Latência: ainda não medida"
    private var pingView: TextView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = NexusStore(this)
        window.statusBarColor = Ui.BG
        window.navigationBarColor = Ui.BG
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
        render() // permissões e estado do serviço podem ter mudado nas configurações do sistema
    }

    private fun render() {
        val y = scroll.scrollY
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val p = Ui.dp(this@MainActivity, 16)
            setPadding(p, p, p, p * 2)
        }
        scroll.removeAllViews()
        scroll.addView(root)

        header(root)
        launchCard(root)
        permissionCard(root)
        visionCard(root)
        orbCard(root)
        profilesCard(root)
        historyCard(root)
        labCard(root)
        capabilityCard(root)
        eventCard(root)
        footer(root)

        scroll.post { scroll.scrollTo(0, y) }
    }

    // ------------------------------------------------------------------ seções

    private fun header(root: LinearLayout) {
        root.addView(Ui.text(this, "NEXUS SUPERPHONE X", 26f, Ui.LIME, true))
        root.addView(Ui.text(this, "VISION OMEGA", 13f, Ui.CYAN, true).apply { letterSpacing = 0.3f })
        root.addView(
            Ui.text(
                this,
                "Painel flutuante de controle sobre o Android. Toda função listada aqui é real; o que o Android não permite a um aplicativo comum aparece como indisponível, nunca como promessa.",
                12.5f, Ui.MUTED
            ).apply { setPadding(0, Ui.dp(this@MainActivity, 8), 0, Ui.dp(this@MainActivity, 14)) }
        )
    }

    private fun launchCard(root: LinearLayout) {
        val running = OrbService.isRunning
        val c = Ui.card(this, if (running) Ui.LIME else Ui.LINE)
        c.addView(Ui.text(this, if (running) "● PAINEL ATIVO" else "○ PAINEL INATIVO", 14f, if (running) Ui.OK else Ui.MUTED, true))
        c.addView(
            Ui.text(
                this,
                if (running) "O botão N está flutuando sobre os outros apps. Toque para abrir o painel; segure para desligar os efeitos."
                else "Ative para exibir o botão flutuante N sobre qualquer app. Você encerra quando quiser.",
                12f, Ui.TEXT
            )
        )
        c.addView(Ui.spacer(this, 8))
        if (running) {
            c.addView(Ui.button(this, "ENCERRAR PAINEL FLUTUANTE", Ui.DANGER) {
                OrbService.stop(this); render()
            }, Ui.matchWrap())
        } else {
            c.addView(Ui.button(this, "ATIVAR PAINEL FLUTUANTE", Ui.LIME) { activate() }, Ui.matchWrap())
        }
        root.addView(c)
    }

    private fun activate() {
        if (!PermissionCenter.overlayGranted(this)) {
            Toast.makeText(this, "Permita \"Exibir sobre outros apps\" para o NEXUS e volte.", Toast.LENGTH_LONG).show()
            Shortcuts.overlayPermission(this)
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && !PermissionCenter.notificationsGranted(this)) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
            return
        }
        startPanel()
    }

    private fun startPanel() {
        try {
            OrbService.start(this)
            // O serviço sobe de forma assíncrona; atualiza a tela logo depois.
            scroll.postDelayed({ render() }, 600)
        } catch (e: Exception) {
            EventLog.add("Falha ao iniciar serviço: ${e.message}")
            Toast.makeText(this, "Não foi possível iniciar o painel", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTIF) startPanel() // o painel funciona mesmo sem notificação visível
    }

    private fun permissionCard(root: LinearLayout) {
        root.addView(Ui.section(this, "PERMISSION CENTER", Ui.CYAN))
        val c = Ui.card(this)
        for (s in PermissionCenter.states(this)) {
            c.addView(Ui.text(this, (if (s.granted) "✓ " else "✗ ") + s.title + if (s.required) "  (obrigatória)" else "  (opcional)", 13f, if (s.granted) Ui.OK else Ui.GOLD, true))
            c.addView(Ui.text(this, s.why, 11.5f, Ui.MUTED))
            if (!s.granted) {
                c.addView(Ui.button(this, "Conceder", Ui.CYAN) {
                    when (s.id) {
                        PermId.OVERLAY -> Shortcuts.overlayPermission(this)
                        PermId.WRITE_SETTINGS -> Shortcuts.writeSettingsPermission(this)
                        PermId.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF + 1)
                    }
                }, Ui.matchWrap())
            }
            c.addView(Ui.spacer(this, 10))
        }
        root.addView(c)
    }

    private fun visionCard(root: LinearLayout) {
        root.addView(Ui.section(this, "VISION CONTROL · camada de cor", Ui.LIME))
        val c = Ui.card(this)
        val presets = Preset.values().toList()
        val chipViews = ArrayList<Pair<Preset, TextView>>()
        for (row in presets.chunked(3)) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (p in row) {
                val accent = when (p) {
                    Preset.LIME -> Ui.LIME
                    Preset.CYAN -> Ui.CYAN
                    Preset.VIOLET -> Ui.VIOLET
                    Preset.GOLD -> Ui.GOLD
                    Preset.CINEMATIC -> 0xFFFF9A4D.toInt()
                    Preset.OFF -> Ui.MUTED
                }
                val chip = Ui.chip(this, p.label, store.preset == p, accent) {
                    store.preset = p
                    chipViews.forEach { (q, v) -> Ui.applyChipState(v, store.preset == q, accentOf(q)) }
                }
                chip.layoutParams = Ui.weight(this, 2)
                chipViews.add(p to chip)
                r.addView(chip)
            }
            c.addView(r, Ui.matchWrap())
        }
        val lbl = Ui.text(this, "Intensidade: ${store.intensity}%", 12f, Ui.MUTED)
        c.addView(lbl)
        c.addView(Ui.seek(this, 100, store.intensity, Ui.LIME) { p, fromUser ->
            if (fromUser) store.intensity = p
            lbl.text = "Intensidade: $p%"
        }, Ui.matchWrap())
        c.addView(Ui.switchRow(this, "Vinheta cinematográfica", store.vignette, Ui.LIME) { store.vignette = it })
        c.addView(
            Ui.text(
                this,
                "É uma camada translúcida (máx. 30% de opacidade) desenhada sobre a tela. Não altera os pixels dos outros apps: não há nitidez, HDR, super-resolução nem interpolação de quadros aqui. A tela física continua com a resolução do painel.",
                11f, Ui.MUTED
            )
        )
        c.addView(Ui.spacer(this, 6))
        c.addView(Ui.button(this, "Desligar efeitos / restaurar", Ui.MUTED) {
            store.preset = Preset.OFF
            render()
        }, Ui.matchWrap())
        root.addView(c)
    }

    private fun accentOf(p: Preset) = when (p) {
        Preset.LIME -> Ui.LIME
        Preset.CYAN -> Ui.CYAN
        Preset.VIOLET -> Ui.VIOLET
        Preset.GOLD -> Ui.GOLD
        Preset.CINEMATIC -> 0xFFFF9A4D.toInt()
        Preset.OFF -> Ui.MUTED
    }

    private fun orbCard(root: LinearLayout) {
        root.addView(Ui.section(this, "NEXUS ORB · botão flutuante", Ui.VIOLET))
        val c = Ui.card(this)
        val sizeLbl = Ui.text(this, "Tamanho: ${store.orbSizeDp} dp", 12f, Ui.MUTED)
        c.addView(sizeLbl)
        c.addView(Ui.seek(this, ProfileLimits.ORB_MAX_DP - ProfileLimits.ORB_MIN_DP, store.orbSizeDp - ProfileLimits.ORB_MIN_DP, Ui.VIOLET) { p, fromUser ->
            val v = p + ProfileLimits.ORB_MIN_DP
            sizeLbl.text = "Tamanho: $v dp"
            if (fromUser) store.orbSizeDp = v
        }, Ui.matchWrap())
        val opLbl = Ui.text(this, "Opacidade: ${store.orbOpacity}%", 12f, Ui.MUTED)
        c.addView(opLbl)
        c.addView(Ui.seek(this, ProfileLimits.OPACITY_MAX - ProfileLimits.OPACITY_MIN, store.orbOpacity - ProfileLimits.OPACITY_MIN, Ui.VIOLET) { p, fromUser ->
            val v = p + ProfileLimits.OPACITY_MIN
            opLbl.text = "Opacidade: $v%"
            if (fromUser) store.orbOpacity = v
        }, Ui.matchWrap())
        c.addView(Ui.switchRow(this, "Recolher o painel ao tocar fora", store.autoCollapse, Ui.VIOLET) { store.autoCollapse = it })
        root.addView(c)
    }

    private fun profilesCard(root: LinearLayout) {
        root.addView(Ui.section(this, "PROFILE ENGINE · perfis", Ui.GOLD))
        val c = Ui.card(this)
        val list = store.profiles()
        for (p in list) {
            val label = Preset.fromId(p.preset).label
            c.addView(Ui.text(this, p.name, 14f, Ui.TEXT, true))
            c.addView(Ui.text(this, "$label · intensidade ${p.intensity}% · botão ${p.orbSizeDp}dp/${p.orbOpacity}%" + if (p.vignette) " · vinheta" else "", 11f, Ui.MUTED))
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(Ui.button(this, "Aplicar", Ui.GOLD) { store.applyProfile(p); render() }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
            r.addView(Ui.button(this, "Duplicar", Ui.CYAN) {
                if (!store.upsertProfile(p.copy(name = store.uniqueName(p.name)))) toast("Limite de ${NexusStore.MAX_PROFILES} perfis")
                render()
            }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
            r.addView(Ui.button(this, "Renomear", Ui.CYAN) { askName("Renomear perfil", p.name) { n -> rename(p, n) } }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
            r.addView(Ui.button(this, "Excluir", Ui.DANGER) { store.deleteProfile(p.name); render() }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
            c.addView(r, Ui.matchWrap())
            c.addView(Ui.spacer(this, 8))
        }
        c.addView(Ui.button(this, "Salvar configuração atual como perfil", Ui.LIME) {
            askName("Nome do novo perfil", store.uniqueName("Meu perfil")) { n ->
                if (!store.upsertProfile(store.currentAsProfile(n))) toast("Limite de ${NexusStore.MAX_PROFILES} perfis")
                render()
            }
        }, Ui.matchWrap())
        val r2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r2.addView(Ui.button(this, "Exportar atual (copiar)", Ui.CYAN) { exportCurrent() }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
        r2.addView(Ui.button(this, "Importar (colar)", Ui.CYAN) { importFromClipboard() }.apply { layoutParams = Ui.weight(this@MainActivity, 2) })
        c.addView(r2, Ui.matchWrap())
        c.addView(Ui.text(this, "Perfis só podem alterar: preset, intensidade, vinheta e botão. Importações são validadas e qualquer campo desconhecido é recusado.", 10.5f, Ui.MUTED))
        root.addView(c)
    }

    private fun rename(p: Profile, newName: String) {
        try {
            val renamed = ProfileValidator.fromJson(p.copy(name = newName.trim()).toJson())
            val others = store.profiles().filterNot { it.name == p.name }
            if (others.any { it.name.equals(renamed.name, ignoreCase = true) }) {
                toast("Já existe um perfil com esse nome"); return
            }
            store.saveProfiles(store.profiles().map { if (it.name == p.name) renamed else it })
            render()
        } catch (e: IllegalArgumentException) {
            toast(e.message ?: "Nome inválido")
        }
    }

    private fun exportCurrent() {
        val json = store.currentAsProfile(store.uniqueName("Exportado")).toJson().toString()
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("NEXUS perfil", json))
        toast("Perfil copiado para a área de transferência")
    }

    private fun importFromClipboard() {
        val cm = getSystemService(ClipboardManager::class.java)
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        try {
            val p = ProfileValidator.parse(text)
            val named = if (store.profiles().any { it.name.equals(p.name, true) }) p.copy(name = store.uniqueName(p.name)) else p
            if (!store.upsertProfile(named)) { toast("Limite de ${NexusStore.MAX_PROFILES} perfis"); return }
            toast("Perfil \"${named.name}\" importado")
            render()
        } catch (e: IllegalArgumentException) {
            EventLog.add("Importação recusada: ${e.message}")
            toast("Importação recusada: ${e.message}")
        }
    }

    private fun askName(title: String, initial: String, onOk: (String) -> Unit) {
        val et = EditText(this).apply {
            setText(initial)
            inputType = InputType.TYPE_CLASS_TEXT
            setSelection(text.length)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(et)
            .setPositiveButton("OK") { _, _ ->
                val n = et.text.toString().trim()
                try {
                    ProfileValidator.fromJson(store.currentAsProfile(n).toJson())
                    onOk(n)
                } catch (e: IllegalArgumentException) {
                    toast("Nome inválido (até ${ProfileLimits.NAME_MAX} letras, números, espaço . _ -)")
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun historyCard(root: LinearLayout) {
        root.addView(Ui.section(this, "GAME MODE · histórico", Ui.VIOLET))
        val c = Ui.card(this)
        c.addView(Ui.switchRow(this, "Salvar histórico de sessões neste aparelho", store.saveHistory, Ui.VIOLET) { store.saveHistory = it; render() })
        c.addView(Ui.text(this, "Desligado por padrão. Guarda apenas início, duração e bateria, localmente (últimas ${NexusStore.MAX_SESSIONS}). Nada é enviado.", 10.5f, Ui.MUTED))
        val ss = store.sessions().asReversed()
        if (ss.isEmpty()) {
            c.addView(Ui.text(this, "Nenhuma sessão registrada.", 12f, Ui.MUTED))
        } else {
            for (s in ss.take(8)) {
                c.addView(Ui.text(this, "${Fmt.dateTime(s.startMs)} · ${Fmt.duration(s.durationMs)} · bateria ${s.batteryStart}% → ${s.batteryEnd}%", 12f, Ui.TEXT))
            }
            c.addView(Ui.spacer(this, 6))
            c.addView(Ui.button(this, "Apagar histórico", Ui.DANGER) { store.clearSessions(); render() }, Ui.matchWrap())
        }
        root.addView(c)
    }

    private fun labCard(root: LinearLayout) {
        root.addView(Ui.section(this, "SYSTEM LAB · PERFORMANCE LAB · NETWORK LAB", Ui.CYAN))
        val c = Ui.card(this)
        for (m in SystemLab.collect(this)) {
            val color = when (m.kind) {
                Kind.REAL -> Ui.OK
                Kind.ESTIMATED -> Ui.GOLD
                Kind.UNAVAILABLE -> Ui.MUTED
            }
            c.addView(Ui.text(this, m.name, 11f, Ui.MUTED))
            c.addView(Ui.text(this, m.value, 13.5f, Ui.TEXT, true))
            c.addView(Ui.text(this, "${m.kind.label} · ${m.source} · ${Fmt.clock(m.readAt)}", 10f, color))
            c.addView(Ui.spacer(this, 6))
        }
        val ping = Ui.text(this, pingLine, 12f, Ui.TEXT)
        pingView = ping
        c.addView(ping)
        c.addView(Ui.button(this, "Medir latência (TCP ${NetworkLab.DEFAULT_HOST}:${NetworkLab.DEFAULT_PORT})", Ui.CYAN) {
            ping.text = "Medindo…"
            Thread {
                val r = NetworkLab.measure()
                runOnUiThread {
                    pingLine = "Latência: " + r.describe()
                    pingView?.text = pingLine
                }
            }.start()
        }, Ui.matchWrap())
        c.addView(Ui.text(this, "Medição, não otimização: o NEXUS não reduz ping.", 10.5f, Ui.MUTED))
        root.addView(c)
    }

    private fun capabilityCard(root: LinearLayout) {
        root.addView(Ui.section(this, "MATRIZ DE CAPACIDADES", Ui.LIME))
        val c = Ui.card(this)
        fun block(title: String, color: Int, body: String) {
            c.addView(Ui.text(this, title, 12.5f, color, true))
            c.addView(Ui.text(this, body, 11.5f, Ui.TEXT))
            c.addView(Ui.spacer(this, 8))
        }
        block("A · Sem root, sem permissão especial", Ui.OK,
            "Perfis (salvar, duplicar, exportar, importar), diagnóstico de RAM/armazenamento/bateria/conexão do próprio aparelho, medição de latência TCP, atalhos para configurações, histórico local.")
        block("B · Permissão especial + consentimento", Ui.CYAN,
            "Botão flutuante e painel (exibir sobre outros apps), camada de cor e vinheta, ajuste de brilho (modificar configurações), serviço em primeiro plano com notificação.")
        block("C · Exige root, APIs privilegiadas ou integração de sistema (NÃO implementado)", Ui.GOLD,
            "Nitidez global, super-resolução, HDR universal, equalizador global de áudio, mudar resolução/densidade da tela (só via ADB ou sistema modificado), temperatura da GPU.")
        block("D · Impossível ou não garantido em app comum", Ui.DANGER,
            "Transformar a tela do Moto E40 em 4K/8K, aumentar a potência da GPU, garantir FPS, interpolar quadros de outros apps, reduzir ping com um botão, alterar jogos de terceiros ou contornar antitrapaça.")
        root.addView(c)
    }

    private fun eventCard(root: LinearLayout) {
        root.addView(Ui.section(this, "SAFETY ENGINE · eventos recentes", Ui.MUTED))
        val c = Ui.card(this)
        val ev = EventLog.snapshot()
        if (ev.isEmpty()) c.addView(Ui.text(this, "Sem eventos nesta execução.", 12f, Ui.MUTED))
        for (e in ev.take(12)) c.addView(Ui.text(this, "${Fmt.clock(e.at)}  ${e.text}", 10.5f, Ui.TEXT))
        root.addView(c)
    }

    private fun footer(root: LinearLayout) {
        root.addView(Ui.button(this, "Restaurar TODAS as preferências do NEXUS", Ui.DANGER) {
            AlertDialog.Builder(this)
                .setTitle("Restaurar padrão?")
                .setMessage("Apaga perfis, histórico e preferências do NEXUS. Não altera configurações do sistema.")
                .setPositiveButton("Restaurar") { _, _ -> store.resetDefaults(); render() }
                .setNegativeButton("Cancelar", null)
                .show()
        }, Ui.matchWrap())
        root.addView(
            Ui.text(this, "NEXUS SUPERPHONE X · VISION OMEGA · v${BuildConfigLike.VERSION}", 10f, Ui.MUTED)
                .apply { gravity = Gravity.CENTER; setPadding(0, Ui.dp(this@MainActivity, 14), 0, 0) }
        )
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private object BuildConfigLike {
        val VERSION: String = "1.0.0"
    }

    companion object {
        private const val REQ_NOTIF = 77
    }
}
