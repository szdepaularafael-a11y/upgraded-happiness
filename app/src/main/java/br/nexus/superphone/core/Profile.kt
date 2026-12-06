package br.nexus.superphone.core

import org.json.JSONException
import org.json.JSONObject

object ProfileLimits {
    const val INTENSITY_MIN = 0
    const val INTENSITY_MAX = 100
    const val ORB_MIN_DP = 40
    const val ORB_MAX_DP = 80
    const val OPACITY_MIN = 30
    const val OPACITY_MAX = 100
    const val NAME_MAX = 32
    const val IMPORT_MAX_CHARS = 2000
}

/** Perfil NEXUS: somente estes campos podem ser alterados por um perfil (lista permitida). */
data class Profile(
    val name: String,
    val preset: String,
    val intensity: Int,
    val vignette: Boolean,
    val orbSizeDp: Int,
    val orbOpacity: Int
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("preset", preset)
        .put("intensity", intensity)
        .put("vignette", vignette)
        .put("orbSizeDp", orbSizeDp)
        .put("orbOpacity", orbOpacity)

    companion object {
        /** Perfil inicial equilibrado para o Moto E40: estabilidade, legibilidade, baixo consumo. */
        val MOTO_E40 = Profile("Moto E40 Equilibrado", Preset.CYAN.id, 15, false, 52, 85)
    }
}

/** Valida perfis importados contra dados inválidos ou maliciosos. Lança IllegalArgumentException. */
object ProfileValidator {
    private val ALLOWED_KEYS = setOf("name", "preset", "intensity", "vignette", "orbSizeDp", "orbOpacity")
    private val NAME_RE = Regex("^[\\p{L}\\p{N} ._-]{1,${ProfileLimits.NAME_MAX}}$")

    fun parse(text: String): Profile {
        require(text.length <= ProfileLimits.IMPORT_MAX_CHARS) { "Arquivo grande demais" }
        val obj = try {
            JSONObject(text.trim())
        } catch (e: JSONException) {
            throw IllegalArgumentException("JSON inválido")
        }
        return fromJson(obj)
    }

    fun fromJson(o: JSONObject): Profile {
        val keys = HashSet<String>()
        val it = o.keys()
        while (it.hasNext()) keys.add(it.next())
        val unknown = keys - ALLOWED_KEYS
        require(unknown.isEmpty()) { "Campo não permitido: ${unknown.first()}" }

        val name = (o.opt("name") as? String)?.trim().orEmpty()
        require(NAME_RE.matches(name)) { "Nome inválido" }

        val preset = o.opt("preset") as? String
        require(preset != null && Preset.values().any { it.id == preset }) { "Preset inválido" }

        val vignette = o.opt("vignette")
        require(vignette is Boolean) { "Campo vignette inválido" }

        return Profile(
            name = name,
            preset = preset!!,
            intensity = intIn(o, "intensity", ProfileLimits.INTENSITY_MIN, ProfileLimits.INTENSITY_MAX),
            vignette = vignette as Boolean,
            orbSizeDp = intIn(o, "orbSizeDp", ProfileLimits.ORB_MIN_DP, ProfileLimits.ORB_MAX_DP),
            orbOpacity = intIn(o, "orbOpacity", ProfileLimits.OPACITY_MIN, ProfileLimits.OPACITY_MAX)
        )
    }

    private fun intIn(o: JSONObject, key: String, min: Int, max: Int): Int {
        val v = o.opt(key)
        require(v is Int) { "Campo $key inválido" }
        require(v in min..max) { "Campo $key fora do intervalo $min..$max" }
        return v
    }
}
