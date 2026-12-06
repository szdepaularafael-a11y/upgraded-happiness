package br.nexus.superphone.game

import android.os.SystemClock
import br.nexus.superphone.core.SessionRecord

/**
 * GAME MODE: temporizador de sessão e registro opcional (local, com consentimento).
 * Não interfere em jogos de terceiros nem promete FPS.
 */
class GameSession {
    private var startedElapsed = 0L
    private var startedWall = 0L
    private var startBattery = -1

    val active: Boolean get() = startedElapsed != 0L

    fun start(batteryPercent: Int) {
        startedElapsed = SystemClock.elapsedRealtime()
        startedWall = System.currentTimeMillis()
        startBattery = batteryPercent
    }

    fun elapsedMs(): Long = if (active) SystemClock.elapsedRealtime() - startedElapsed else 0L

    /** Encerra a sessão e devolve o registro (o chamador decide se salva, conforme o consentimento). */
    fun stop(batteryPercent: Int): SessionRecord? {
        if (!active) return null
        val rec = SessionRecord(startedWall, elapsedMs(), startBattery, batteryPercent)
        startedElapsed = 0L
        startedWall = 0L
        startBattery = -1
        return rec
    }
}
