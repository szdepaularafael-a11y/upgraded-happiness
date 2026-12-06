package br.nexus.superphone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileValidatorTest {
    private val valid = """{"name":"Jogo Noite","preset":"violet","intensity":40,"vignette":true,"orbSizeDp":52,"orbOpacity":80}"""

    @Test fun acceptsValidProfile() {
        val p = ProfileValidator.parse(valid)
        assertEquals("Jogo Noite", p.name)
        assertEquals(40, p.intensity)
        assertEquals(true, p.vignette)
    }

    @Test fun roundTripsThroughJson() {
        val p = Profile.MOTO_E40
        assertEquals(p, ProfileValidator.fromJson(p.toJson()))
    }

    @Test fun rejectsUnknownField() {
        assertThrows(IllegalArgumentException::class.java) {
            ProfileValidator.parse(valid.replace("}", ",\"brightness\":255}"))
        }
    }

    @Test fun rejectsOutOfRange() {
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("\"intensity\":40", "\"intensity\":500")) }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("\"orbSizeDp\":52", "\"orbSizeDp\":5")) }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("\"orbOpacity\":80", "\"orbOpacity\":0")) }
    }

    @Test fun rejectsBadPresetAndName() {
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("violet", "rootkit")) }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("Jogo Noite", "<script>")) }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("Jogo Noite", "")) }
    }

    @Test fun rejectsWrongTypes() {
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("\"intensity\":40", "\"intensity\":\"40\"")) }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse(valid.replace("true", "\"true\"")) }
    }

    @Test fun rejectsGarbageAndHugeInput() {
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse("não é json") }
        assertThrows(IllegalArgumentException::class.java) { ProfileValidator.parse("x".repeat(5000)) }
    }
}
