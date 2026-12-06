package br.nexus.superphone.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class SessionRecord(val startMs: Long, val durationMs: Long, val batteryStart: Int, val batteryEnd: Int)

/** NEXUS CORE / PROFILE ENGINE: estado global persistido localmente (SharedPreferences). */
class NexusStore(context: Context) {
    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var preset: Preset
        get() = Preset.fromId(prefs.getString(K_PRESET, null))
        set(v) = prefs.edit().putString(K_PRESET, v.id).apply()

    var intensity: Int
        get() = prefs.getInt(K_INTENSITY, Profile.MOTO_E40.intensity)
            .coerceIn(ProfileLimits.INTENSITY_MIN, ProfileLimits.INTENSITY_MAX)
        set(v) = prefs.edit().putInt(K_INTENSITY, v.coerceIn(ProfileLimits.INTENSITY_MIN, ProfileLimits.INTENSITY_MAX)).apply()

    var vignette: Boolean
        get() = prefs.getBoolean(K_VIGNETTE, false)
        set(v) = prefs.edit().putBoolean(K_VIGNETTE, v).apply()

    var orbSizeDp: Int
        get() = prefs.getInt(K_ORB_SIZE, Profile.MOTO_E40.orbSizeDp)
            .coerceIn(ProfileLimits.ORB_MIN_DP, ProfileLimits.ORB_MAX_DP)
        set(v) = prefs.edit().putInt(K_ORB_SIZE, v.coerceIn(ProfileLimits.ORB_MIN_DP, ProfileLimits.ORB_MAX_DP)).apply()

    var orbOpacity: Int
        get() = prefs.getInt(K_ORB_OPACITY, Profile.MOTO_E40.orbOpacity)
            .coerceIn(ProfileLimits.OPACITY_MIN, ProfileLimits.OPACITY_MAX)
        set(v) = prefs.edit().putInt(K_ORB_OPACITY, v.coerceIn(ProfileLimits.OPACITY_MIN, ProfileLimits.OPACITY_MAX)).apply()

    var autoCollapse: Boolean
        get() = prefs.getBoolean(K_AUTO_COLLAPSE, true)
        set(v) = prefs.edit().putBoolean(K_AUTO_COLLAPSE, v).apply()

    /** Histórico de sessões de jogo: desligado por padrão, só com consentimento. */
    var saveHistory: Boolean
        get() = prefs.getBoolean(K_SAVE_HISTORY, false)
        set(v) = prefs.edit().putBoolean(K_SAVE_HISTORY, v).apply()

    var orbX: Int
        get() = prefs.getInt(K_ORB_X, -1)
        set(v) = prefs.edit().putInt(K_ORB_X, v).apply()

    var orbY: Int
        get() = prefs.getInt(K_ORB_Y, -1)
        set(v) = prefs.edit().putInt(K_ORB_Y, v).apply()

    /** Brilho/modo originais, guardados antes da primeira alteração para permitir restauração. */
    var origBrightness: Int
        get() = prefs.getInt(K_ORIG_BRIGHT, -1)
        set(v) = prefs.edit().putInt(K_ORIG_BRIGHT, v).apply()

    var origBrightnessMode: Int
        get() = prefs.getInt(K_ORIG_MODE, -1)
        set(v) = prefs.edit().putInt(K_ORIG_MODE, v).apply()

    // ---------- Perfis ----------

    fun currentAsProfile(name: String) =
        Profile(name, preset.id, intensity, vignette, orbSizeDp, orbOpacity)

    fun applyProfile(p: Profile) {
        prefs.edit()
            .putString(K_PRESET, p.preset)
            .putInt(K_INTENSITY, p.intensity)
            .putBoolean(K_VIGNETTE, p.vignette)
            .putInt(K_ORB_SIZE, p.orbSizeDp)
            .putInt(K_ORB_OPACITY, p.orbOpacity)
            .apply()
        EventLog.add("Perfil aplicado: ${p.name}")
    }

    fun profiles(): List<Profile> {
        val raw = prefs.getString(K_PROFILES, null) ?: return listOf(Profile.MOTO_E40)
        val out = ArrayList<Profile>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                try {
                    out.add(ProfileValidator.fromJson(arr.getJSONObject(i)))
                } catch (e: IllegalArgumentException) {
                    EventLog.add("Perfil inválido ignorado: ${e.message}")
                }
            }
        } catch (e: Exception) {
            EventLog.add("Lista de perfis corrompida, restaurando padrão")
            return listOf(Profile.MOTO_E40)
        }
        return if (out.isEmpty()) listOf(Profile.MOTO_E40) else out
    }

    fun saveProfiles(list: List<Profile>) {
        val arr = JSONArray()
        list.take(MAX_PROFILES).forEach { arr.put(it.toJson()) }
        prefs.edit().putString(K_PROFILES, arr.toString()).apply()
    }

    /** Adiciona ou substitui (por nome) um perfil. Retorna false se o limite foi atingido. */
    fun upsertProfile(p: Profile): Boolean {
        val list = profiles().toMutableList()
        val idx = list.indexOfFirst { it.name.equals(p.name, ignoreCase = true) }
        if (idx >= 0) list[idx] = p else {
            if (list.size >= MAX_PROFILES) return false
            list.add(p)
        }
        saveProfiles(list)
        return true
    }

    fun deleteProfile(name: String) {
        val list = profiles().filterNot { it.name == name }
        saveProfiles(if (list.isEmpty()) listOf(Profile.MOTO_E40) else list)
    }

    fun uniqueName(base: String): String {
        val names = profiles().map { it.name.lowercase() }.toSet()
        var n = 2
        var candidate = base.take(ProfileLimits.NAME_MAX - 4)
        while (candidate.lowercase() in names) {
            candidate = "${base.take(ProfileLimits.NAME_MAX - 4)} $n"
            n++
        }
        return candidate
    }

    // ---------- Histórico de sessões ----------

    fun sessions(): List<SessionRecord> {
        val raw = prefs.getString(K_SESSIONS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SessionRecord(o.getLong("s"), o.getLong("d"), o.getInt("b0"), o.getInt("b1"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addSession(r: SessionRecord) {
        val all = (sessions() + r).takeLast(MAX_SESSIONS)
        val arr = JSONArray()
        all.forEach {
            arr.put(JSONObject().put("s", it.startMs).put("d", it.durationMs).put("b0", it.batteryStart).put("b1", it.batteryEnd))
        }
        prefs.edit().putString(K_SESSIONS, arr.toString()).apply()
    }

    fun clearSessions() = prefs.edit().remove(K_SESSIONS).apply()

    /** Restaura TODAS as preferências do NEXUS (não mexe em configurações do sistema). */
    fun resetDefaults() {
        prefs.edit().clear().apply()
        EventLog.add("Preferências NEXUS restauradas ao padrão")
    }

    companion object {
        private const val PREFS = "nexus_superphone"
        private const val K_PRESET = "preset"
        private const val K_INTENSITY = "intensity"
        private const val K_VIGNETTE = "vignette"
        private const val K_ORB_SIZE = "orb_size_dp"
        private const val K_ORB_OPACITY = "orb_opacity"
        private const val K_AUTO_COLLAPSE = "auto_collapse"
        private const val K_SAVE_HISTORY = "save_history"
        private const val K_ORB_X = "orb_x"
        private const val K_ORB_Y = "orb_y"
        private const val K_ORIG_BRIGHT = "orig_brightness"
        private const val K_ORIG_MODE = "orig_brightness_mode"
        private const val K_PROFILES = "profiles"
        private const val K_SESSIONS = "sessions"
        const val MAX_PROFILES = 12
        const val MAX_SESSIONS = 30

        // Chaves observadas pelo serviço
        val VISION_KEYS = setOf(K_PRESET, K_INTENSITY, K_VIGNETTE)
        val ORB_KEYS = setOf(K_ORB_SIZE, K_ORB_OPACITY)
    }
}
