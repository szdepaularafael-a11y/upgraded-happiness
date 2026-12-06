package br.nexus.superphone.lab

import br.nexus.superphone.core.Fmt
import java.net.InetSocketAddress
import java.net.Socket

data class LatencyResult(
    val target: String,
    val samplesMs: List<Long>,
    val failures: Int,
    val at: Long
) {
    val medianMs: Long? get() = Fmt.median(samplesMs)

    fun describe(): String {
        val m = medianMs ?: return "falhou ($failures/${samplesMs.size + failures}) · $target · ${Fmt.clock(at)}"
        return "$m ms (mediana de ${samplesMs.size}) · TCP $target · ${Fmt.clock(at)}"
    }
}

/**
 * NETWORK LAB: mede o tempo real de abertura de conexão TCP até um destino conhecido.
 * É uma MEDIÇÃO; o NEXUS não reduz ping. Deve ser chamado fora da thread principal.
 */
object NetworkLab {
    const val DEFAULT_HOST = "1.1.1.1"
    const val DEFAULT_PORT = 443

    fun measure(host: String = DEFAULT_HOST, port: Int = DEFAULT_PORT, samples: Int = 3, timeoutMs: Int = 3000): LatencyResult {
        val ok = ArrayList<Long>()
        var fail = 0
        repeat(samples) {
            val t0 = System.nanoTime()
            try {
                Socket().use { s -> s.connect(InetSocketAddress(host, port), timeoutMs) }
                ok.add((System.nanoTime() - t0) / 1_000_000)
            } catch (e: Exception) {
                fail++
            }
        }
        return LatencyResult("$host:$port", ok, fail, System.currentTimeMillis())
    }
}
