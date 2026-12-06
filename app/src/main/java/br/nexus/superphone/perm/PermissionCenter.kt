package br.nexus.superphone.perm

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

enum class PermId { OVERLAY, WRITE_SETTINGS, NOTIFICATIONS }

data class PermState(
    val id: PermId,
    val title: String,
    val why: String,
    val granted: Boolean,
    val required: Boolean
)

/** PERMISSION CENTER: explica cada permissão e mostra seu estado real. Nada é solicitado em segundo plano. */
object PermissionCenter {

    fun overlayGranted(ctx: Context) = Settings.canDrawOverlays(ctx)

    fun notificationsGranted(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun states(ctx: Context): List<PermState> = listOf(
        PermState(
            PermId.OVERLAY, "Exibir sobre outros apps",
            "Necessária para o botão flutuante, o painel e a camada de cor. Sem ela, nada aparece sobre os outros apps.",
            overlayGranted(ctx), true
        ),
        PermState(
            PermId.NOTIFICATIONS, "Notificações",
            "O Android exige uma notificação visível enquanto o painel roda. Nela ficam os botões \"Efeitos OFF\" e \"Encerrar\".",
            notificationsGranted(ctx), false
        ),
        PermState(
            PermId.WRITE_SETTINGS, "Modificar configurações do sistema",
            "Opcional. Só serve para o controle de brilho. O brilho original é guardado e pode ser restaurado.",
            Settings.System.canWrite(ctx), false
        )
    )
}
