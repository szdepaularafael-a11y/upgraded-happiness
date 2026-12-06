package br.nexus.superphone.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetAndFmtTest {
    @Test fun offPresetIsAlwaysTransparent() {
        assertEquals(0f, Preset.OFF.alphaFor(100), 0f)
    }

    @Test fun alphaNeverExceedsAbsoluteCap() {
        for (p in Preset.values()) for (i in listOf(-50, 0, 50, 100, 999)) {
            assertTrue(p.alphaFor(i) in 0f..Preset.ABSOLUTE_MAX_ALPHA)
        }
    }

    @Test fun unknownIdFallsBackToOff() {
        assertEquals(Preset.OFF, Preset.fromId("???"))
        assertEquals(Preset.OFF, Preset.fromId(null))
        assertEquals(Preset.GOLD, Preset.fromId("gold"))
    }

    @Test fun durationFormat() {
        assertEquals("00:00:00", Fmt.duration(0))
        assertEquals("00:01:05", Fmt.duration(65_000))
        assertEquals("01:00:00", Fmt.duration(3_600_000))
        assertEquals("00:00:00", Fmt.duration(-5))
    }

    @Test fun medianValues() {
        assertNull(Fmt.median(emptyList()))
        assertEquals(30L, Fmt.median(listOf(30L)))
        assertEquals(20L, Fmt.median(listOf(50L, 10L, 20L)))
        assertEquals(25L, Fmt.median(listOf(10L, 40L, 20L, 30L)))
    }
}
