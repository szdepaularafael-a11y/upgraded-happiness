package br.nexus.superphone.core

/**
 * Presets da camada de cor NEXUS.
 * IMPORTANTE: é uma camada translúcida desenhada sobre a tela. Ela NÃO processa os pixels
 * de outros aplicativos (não é nitidez, HDR nem super-resolução).
 */
enum class Preset(
    val id: String,
    val label: String,
    val rgb: Int,
    val maxAlpha: Float
) {
    OFF("off", "DESLIGADO", 0x000000, 0f),
    LIME("lime", "NEXUS LIME", 0xB6FF3B, 0.22f),
    CYAN("cyan", "CYBER CYAN", 0x22E5FF, 0.22f),
    VIOLET("violet", "OMEGA VIOLET", 0x9B5CFF, 0.26f),
    GOLD("gold", "TITAN GOLD", 0xFFC53D, 0.24f),
    CINEMATIC("cinematic", "CINEMATIC", 0xFF9A4D, 0.18f);

    /** Opacidade final (0..[ABSOLUTE_MAX_ALPHA]) para uma intensidade de 0 a 100. */
    fun alphaFor(intensity: Int): Float {
        val i = intensity.coerceIn(0, 100) / 100f
        return (maxAlpha * i).coerceAtMost(ABSOLUTE_MAX_ALPHA)
    }

    companion object {
        /** Teto de segurança: a camada nunca compromete a legibilidade do que está embaixo. */
        const val ABSOLUTE_MAX_ALPHA = 0.30f

        fun fromId(id: String?): Preset = values().firstOrNull { it.id == id } ?: OFF
    }
}
