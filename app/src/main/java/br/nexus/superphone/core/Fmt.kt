package br.nexus.superphone.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Funções puras de formatação/estatística (testáveis sem Android). */
object Fmt {
    fun duration(ms: Long): String {
        val s = (ms.coerceAtLeast(0L)) / 1000
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
    }

    fun median(values: List<Long>): Long? {
        if (values.isEmpty()) return null
        val s = values.sorted()
        val mid = s.size / 2
        return if (s.size % 2 == 1) s[mid] else (s[mid - 1] + s[mid]) / 2
    }

    fun clock(epochMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMs))

    fun dateTime(epochMs: Long): String =
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(epochMs))

    fun gb(bytes: Long): String = String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)

    fun mb(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
}
