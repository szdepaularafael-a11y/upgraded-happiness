package br.nexus.superphone.orb

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import br.nexus.superphone.MainActivity
import br.nexus.superphone.R
import br.nexus.superphone.core.EventLog
import br.nexus.superphone.core.NexusStore
import br.nexus.superphone.core.Preset
import br.nexus.superphone.game.GameSession
import br.nexus.superphone.lab.BatteryReader
import br.nexus.superphone.ui.Ui
import br.nexus.superphone.vision.TintView
import kotlin.math.abs
import kotlin.math.min

/**
 * NEXUS ORB + NEXUS CORE: serviço em primeiro plano que mantém o botão flutuante, o painel e a
 * camada de cor. Inicia e encerra somente por ação do usuário (START_NOT_STICKY).
 */
class OrbService : Service(), SharedPreferences.OnSharedPreferenceChangeListener, PanelController.Actions {

    companion object {
        const val ACTION_START = "br.nexus.superphone.action.START"
        const val ACTION_EFFECTS_OFF = "br.nexus.superphone.action.EFFECTS_OFF"
        const val ACTION_SHOW_ORB = "br.nexus.superphone.action.SHOW_ORB"
        const val ACTION_STOP = "br.nexus.superphone.action.STOP"
        private const val CHANNEL_ID = "nexus_orb"
        private const val NOTIF_ID = 1001

        @Volatile
        var isRunning = false
            private set

        fun start(ctx: Context) {
            ctx.startForegroundService(Intent(ctx, OrbService::class.java).setAction(ACTION_START))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, OrbService::class.java))
        }
    }

    private lateinit var store: NexusStore
    private lateinit var wm: WindowManager
    private val game = GameSession()
    private val handler = Handler(Looper.getMainLooper())

    private var orb: View? = null
    private var orbLp: WindowManager.LayoutParams? = null
    private var panel: PanelController? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var tint: TintView? = null
    private var panelClosedAt = 0L
    private var ready = false

    // ------------------------------------------------------------------ ciclo de vida

    override fun onCreate() {
        super.onCreate()
        store = NexusStore(this)
        wm = getSystemService(WindowManager::class.java)
        createChannel()
        startInForeground()
        if (!Settings.canDrawOverlays(this)) {
            EventLog.add("Permissão de sobreposição ausente: serviço encerrado")
            stopSelf()
            return
        }
        ready = EventLog.guard("iniciar painel") {
            addOrb()
            applyTint()
            store.prefs.registerOnSharedPreferenceChangeListener(this)
            handler.postDelayed(watchdog, 5000)
            true
        } ?: false
        if (ready) {
            isRunning = true
            EventLog.add("NEXUS ORB iniciado")
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ready) return START_NOT_STICKY
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_EFFECTS_OFF -> effectsOff()
            ACTION_SHOW_ORB -> showOrb()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        if (ready) store.prefs.unregisterOnSharedPreferenceChangeListener(this)
        closePanel(animated = false)
        removeView(orb); orb = null
        removeView(tint); tint = null
        EventLog.add("NEXUS ORB encerrado")
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // Rotação: reposiciona o botão dentro dos novos limites e fecha o painel.
        closePanel(animated = false)
        orbLp?.let { clampOrb(it); safeUpdate(orb, it) }
    }

    /** Vigia: se a permissão de sobreposição for revogada, encerra com segurança. */
    private val watchdog = object : Runnable {
        override fun run() {
            if (!Settings.canDrawOverlays(this@OrbService)) {
                EventLog.add("Permissão de sobreposição revogada: encerrando")
                stopSelf()
                return
            }
            handler.postDelayed(this, 5000)
        }
    }

    /** Atualização do painel aberto (1 s). Só roda enquanto o painel existe. */
    private val panelTick = object : Runnable {
        override fun run() {
            panel?.refresh()
            if (panel != null) handler.postDelayed(this, 1000)
        }
    }

    // ------------------------------------------------------------------ notificação

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "NEXUS painel flutuante", NotificationManager.IMPORTANCE_LOW)
        ch.description = "Mantém o botão flutuante NEXUS ativo"
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun pending(action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            this, code, Intent(this, OrbService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun startInForeground() {
        val icon = Icon.createWithResource(this, R.drawable.ic_stat_nexus)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_nexus)
            .setContentTitle("NEXUS SUPERPHONE X ativo")
            .setContentText("Toque no botão flutuante para abrir o painel.")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(icon, "Efeitos OFF", pending(ACTION_EFFECTS_OFF, 1)).build())
            .addAction(Notification.Action.Builder(icon, "Mostrar botão", pending(ACTION_SHOW_ORB, 2)).build())
            .addAction(Notification.Action.Builder(icon, "Encerrar", pending(ACTION_STOP, 3)).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    // ------------------------------------------------------------------ helpers de janela

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun screen(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun statusBarPx(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun overlayParams(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
    )

    private fun removeView(v: View?) {
        if (v == null) return
        try {
            wm.removeViewImmediate(v)
        } catch (e: IllegalArgumentException) {
            // já removida
        }
    }

    private fun safeUpdate(v: View?, lp: WindowManager.LayoutParams) {
        if (v == null) return
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: IllegalArgumentException) {
            // janela não está anexada
        }
    }

    // ------------------------------------------------------------------ orb

    private fun clampOrb(lp: WindowManager.LayoutParams) {
        val (sw, sh) = screen()
        lp.x = lp.x.coerceIn(0, (sw - lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(statusBarPx(), (sh - lp.height).coerceAtLeast(statusBarPx()))
    }

    private fun addOrb() {
        if (orb != null) return
        val size = dp(store.orbSizeDp)
        val v = OrbView(this)
        v.alpha = store.orbOpacity / 100f
        val lp = overlayParams(
            size, size,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        )
        lp.gravity = Gravity.TOP or Gravity.START
        val (sw, sh) = screen()
        lp.x = if (store.orbX >= 0) store.orbX else sw - size - dp(4)
        lp.y = if (store.orbY >= 0) store.orbY else sh / 3
        clampOrb(lp)
        v.setOnTouchListener(OrbTouch(lp))
        wm.addView(v, lp)
        orb = v
        orbLp = lp
    }

    private fun rebuildOrb() {
        closePanel(animated = false)
        removeView(orb); orb = null
        EventLog.guard("recriar botão") { addOrb() }
    }

    private fun showOrb() {
        if (orb == null) EventLog.guard("mostrar botão") { addOrb() }
    }

    override fun hideOrb() {
        closePanel(animated = false)
        removeView(orb)
        orb = null
        Toast.makeText(this, "Botão oculto. Use a notificação para mostrá-lo.", Toast.LENGTH_LONG).show()
    }

    private inner class OrbTouch(private val lp: WindowManager.LayoutParams) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(this@OrbService).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false
        private var longFired = false
        private var longRunnable: Runnable? = null

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y
                    moved = false; longFired = false
                    val r = Runnable {
                        if (!moved) {
                            longFired = true
                            effectsOff()
                        }
                    }
                    longRunnable = r
                    v.postDelayed(r, 800)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) {
                        moved = true
                        longRunnable?.let { v.removeCallbacks(it) }
                        closePanel(animated = false)
                    }
                    if (moved) {
                        lp.x = startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        clampOrb(lp)
                        safeUpdate(v, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    longRunnable?.let { v.removeCallbacks(it) }
                    if (moved) snapToEdge() else if (!longFired) togglePanel()
                }
                MotionEvent.ACTION_CANCEL -> longRunnable?.let { v.removeCallbacks(it) }
            }
            return true
        }
    }

    private fun snapToEdge() {
        val lp = orbLp ?: return
        val v = orb ?: return
        val (sw, _) = screen()
        val target = if (lp.x + lp.width / 2 < sw / 2) dp(4) else sw - lp.width - dp(4)
        val anim = ValueAnimator.ofInt(lp.x, target)
        anim.duration = 180
        anim.addUpdateListener {
            lp.x = it.animatedValue as Int
            safeUpdate(v, lp)
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                store.orbX = lp.x
                store.orbY = lp.y
            }
        })
        anim.start()
    }

    // ------------------------------------------------------------------ painel

    private fun togglePanel() {
        if (panel != null) {
            closePanel(animated = true)
        } else if (SystemClock.uptimeMillis() - panelClosedAt > 350) {
            openPanel()
        }
    }

    private fun openPanel() {
        if (panel != null) return
        EventLog.guard("abrir painel") {
            val (sw, sh) = screen()
            val w = min(sw - dp(24), dp(360))
            val maxH = (sh * 0.78f).toInt()
            val ctrl = PanelController(this, store, game, this)
            val root = ctrl.view
            root.measure(
                View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val h = min(root.measuredHeight, maxH)
            val lp = overlayParams(
                w, h,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            )
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = (sw - w) / 2
            val o = orbLp
            val below = o == null || o.y < sh / 2
            val wanted = if (o == null) dp(48) else if (below) o.y + o.height + dp(8) else o.y - h - dp(8)
            lp.y = wanted.coerceIn(statusBarPx(), (sh - h).coerceAtLeast(statusBarPx()))
            root.setOnTouchListener { _, ev ->
                if (ev.action == MotionEvent.ACTION_OUTSIDE && store.autoCollapse) closePanel(animated = true)
                false
            }
            root.alpha = 0f
            wm.addView(root, lp)
            root.animate().alpha(1f).setDuration(140).start()
            panel = ctrl
            panelLp = lp
            handler.removeCallbacks(panelTick)
            handler.postDelayed(panelTick, 1000)
        }
    }

    private fun closePanel(animated: Boolean) {
        val p = panel ?: return
        panel = null
        panelLp = null
        panelClosedAt = SystemClock.uptimeMillis()
        handler.removeCallbacks(panelTick)
        val v = p.view
        if (animated) {
            v.animate().alpha(0f).setDuration(120).withEndAction { removeView(v) }.start()
        } else {
            v.animate().cancel()
            removeView(v)
        }
    }

    override fun collapse() = closePanel(animated = true)

    override fun stopAll() {
        stopSelf()
    }

    // ------------------------------------------------------------------ camada de cor

    private fun effectsOff() {
        if (store.preset != Preset.OFF) {
            store.preset = Preset.OFF
            Toast.makeText(this, "Efeitos NEXUS desligados", Toast.LENGTH_SHORT).show()
            EventLog.add("Efeitos desligados pelo usuário")
        }
    }

    private fun applyTint() {
        val p = store.preset
        val a = p.alphaFor(store.intensity)
        if (p == Preset.OFF || a <= 0f) {
            removeView(tint)
            tint = null
            return
        }
        val vig = if (store.vignette) 0.55f * store.intensity / 100f else 0f
        var t = tint
        if (t == null) {
            t = TintView(this)
            val lp = overlayParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            t.update(p.rgb or Color.BLACK, a, vig)
            wm.addView(t, lp)
            tint = t
            raiseOverlays()
        } else {
            t.update(p.rgb or Color.BLACK, a, vig)
        }
    }

    /** A camada de cor deve ficar ABAIXO do botão e do painel: recoloca-os por cima. */
    private fun raiseOverlays() {
        val o = orb
        val ol = orbLp
        if (o != null && ol != null) {
            removeView(o)
            wm.addView(o, ol)
        }
        val p = panel
        val pl = panelLp
        if (p != null && pl != null) {
            removeView(p.view)
            wm.addView(p.view, pl)
        }
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        if (key == null) return
        when {
            key in NexusStore.VISION_KEYS -> EventLog.guard("camada de cor") { applyTint() }
            key in NexusStore.ORB_KEYS -> rebuildOrb()
        }
    }
}
