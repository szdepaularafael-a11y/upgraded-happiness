package br.nexus.superphone.display

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import br.nexus.superphone.core.EventLog
import br.nexus.superphone.core.NexusStore

/** DISPLAY LAB: brilho do sistema (exige WRITE_SETTINGS concedida pelo usuário) e atalhos de configurações. */
object DisplayLab {
    const val MIN_BRIGHTNESS = 10   // piso de segurança: nunca deixa a tela preta
    const val MAX_BRIGHTNESS = 255

    fun canWrite(ctx: Context) = Settings.System.canWrite(ctx)

    fun getBrightness(ctx: Context): Int = try {
        Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    } catch (e: Exception) {
        -1
    }

    /** Guarda o brilho/modo originais na primeira alteração, para que a restauração seja possível. */
    fun setBrightness(ctx: Context, store: NexusStore, value: Int): Boolean {
        if (!canWrite(ctx)) return false
        return EventLog.guard("setBrightness") {
            val cr = ctx.contentResolver
            if (store.origBrightness < 0) {
                store.origBrightness = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128)
                store.origBrightnessMode = Settings.System.getInt(
                    cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
            }
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, value.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS))
            true
        } ?: false
    }

    fun hasOriginal(store: NexusStore) = store.origBrightness >= 0

    fun restoreBrightness(ctx: Context, store: NexusStore): Boolean {
        if (!canWrite(ctx) || store.origBrightness < 0) return false
        return EventLog.guard("restoreBrightness") {
            val cr = ctx.contentResolver
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, store.origBrightness)
            if (store.origBrightnessMode >= 0) {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, store.origBrightnessMode)
            }
            store.origBrightness = -1
            store.origBrightnessMode = -1
            EventLog.add("Brilho original restaurado")
            true
        } ?: false
    }
}

/** Atalhos para telas de configurações do Android (abrem a tela do sistema; não alteram nada sozinhos). */
object Shortcuts {
    fun open(ctx: Context, action: String, withPackage: Boolean = false) {
        try {
            val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (withPackage) i.data = Uri.parse("package:" + ctx.packageName)
            ctx.startActivity(i)
        } catch (e: Exception) {
            EventLog.add("Atalho indisponível: $action")
            Toast.makeText(ctx, "Tela de configurações indisponível neste aparelho", Toast.LENGTH_SHORT).show()
        }
    }

    fun display(ctx: Context) = open(ctx, Settings.ACTION_DISPLAY_SETTINGS)
    fun sound(ctx: Context) = open(ctx, Settings.ACTION_SOUND_SETTINGS)
    fun wifi(ctx: Context) = open(ctx, Settings.ACTION_WIFI_SETTINGS)
    fun battery(ctx: Context) = open(ctx, Settings.ACTION_BATTERY_SAVER_SETTINGS)
    fun overlayPermission(ctx: Context) = open(ctx, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true)
    fun writeSettingsPermission(ctx: Context) = open(ctx, Settings.ACTION_MANAGE_WRITE_SETTINGS, true)
}
