package br.nexus.superphone.lab

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import android.view.Display
import br.nexus.superphone.core.Fmt

enum class Kind(val label: String) {
    REAL("real"),
    ESTIMATED("estimado"),
    UNAVAILABLE("indisponível")
}

/** Cada métrica informa origem, horário da leitura e se é real, estimada ou indisponível. */
data class Metric(val name: String, val value: String, val source: String, val readAt: Long, val kind: Kind)

data class BatteryInfo(val percent: Int, val tempC: Float?, val charging: Boolean)

object BatteryReader {
    fun read(ctx: Context): BatteryInfo? {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryInfo(pct, if (t == Int.MIN_VALUE) null else t / 10f, charging)
    }
}

/** SYSTEM LAB + PERFORMANCE LAB: apenas dados que as APIs públicas do Android realmente fornecem. */
object SystemLab {

    fun collect(ctx: Context): List<Metric> {
        val now = System.currentTimeMillis()
        val out = ArrayList<Metric>()

        out.add(Metric("Android", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})", "android.os.Build", now, Kind.REAL))
        out.add(Metric("Dispositivo", "${Build.MANUFACTURER} ${Build.MODEL}", "android.os.Build", now, Kind.REAL))

        val am = ctx.getSystemService(ActivityManager::class.java)
        if (am != null) {
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            out.add(Metric("RAM livre / total", "${Fmt.gb(mi.availMem)} / ${Fmt.gb(mi.totalMem)}", "ActivityManager.getMemoryInfo", now, Kind.REAL))
            out.add(Metric("Memória baixa (sistema)", if (mi.lowMemory) "sim" else "não", "ActivityManager.getMemoryInfo", now, Kind.REAL))
        }

        try {
            val st = StatFs(Environment.getDataDirectory().path)
            out.add(Metric("Armazenamento livre / total", "${Fmt.gb(st.availableBytes)} / ${Fmt.gb(st.totalBytes)}", "StatFs(/data)", now, Kind.REAL))
        } catch (e: Exception) {
            out.add(Metric("Armazenamento", "indisponível", "StatFs falhou: ${e.javaClass.simpleName}", now, Kind.UNAVAILABLE))
        }

        val b = BatteryReader.read(ctx)
        if (b != null && b.percent >= 0) {
            out.add(Metric("Bateria", "${b.percent}%" + if (b.charging) " (carregando)" else "", "ACTION_BATTERY_CHANGED", now, Kind.REAL))
            out.add(
                if (b.tempC != null) Metric("Temperatura da bateria", String.format("%.1f °C", b.tempC), "ACTION_BATTERY_CHANGED", now, Kind.REAL)
                else Metric("Temperatura da bateria", "indisponível", "o aparelho não informa", now, Kind.UNAVAILABLE)
            )
        } else {
            out.add(Metric("Bateria", "indisponível", "ACTION_BATTERY_CHANGED", now, Kind.UNAVAILABLE))
        }

        val dm = ctx.resources.displayMetrics
        out.add(Metric("Tela (área do app)", "${dm.widthPixels}×${dm.heightPixels} px · ${dm.densityDpi} dpi", "Resources.displayMetrics", now, Kind.REAL))
        try {
            val d = ctx.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            if (d != null) {
                out.add(Metric("Taxa de atualização", String.format("%.0f Hz", d.refreshRate), "Display.getRefreshRate", now, Kind.REAL))
            }
        } catch (e: Exception) {
            out.add(Metric("Taxa de atualização", "indisponível", e.javaClass.simpleName, now, Kind.UNAVAILABLE))
        }

        out.add(networkMetric(ctx, now))

        val rt = Runtime.getRuntime()
        val heap = rt.totalMemory() - rt.freeMemory()
        out.add(Metric("Memória do próprio NEXUS (heap + nativa)", Fmt.mb(heap + Debug.getNativeHeapAllocatedSize()), "Runtime + Debug.getNativeHeapAllocatedSize", now, Kind.REAL))

        // Itens que o Android NÃO disponibiliza a um aplicativo comum: declarados, nunca inventados.
        out.add(Metric("Temperatura / uso da GPU", "indisponível", "sem API pública", now, Kind.UNAVAILABLE))
        out.add(Metric("FPS de outros aplicativos e jogos", "indisponível", "sem API pública", now, Kind.UNAVAILABLE))
        out.add(Metric("Processos de outros apps", "indisponível", "restrito pelo Android", now, Kind.UNAVAILABLE))
        return out
    }

    private fun networkMetric(ctx: Context, now: Long): Metric {
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val v = when {
                caps == null -> "sem conexão ativa"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados móveis"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "outra"
            }
            Metric("Conexão", v, "ConnectivityManager", now, Kind.REAL)
        } catch (e: Exception) {
            Metric("Conexão", "indisponível", e.javaClass.simpleName, now, Kind.UNAVAILABLE)
        }
    }
}
