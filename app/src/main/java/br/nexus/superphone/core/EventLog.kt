package br.nexus.superphone.core

import android.util.Log

/** SAFETY ENGINE: registro em memória (50 eventos) de erros e eventos importantes. Nada sai do aparelho. */
object EventLog {
    data class Entry(val at: Long, val text: String)

    private const val TAG = "NexusSuperphone"
    private const val MAX = 50
    private val entries = ArrayList<Entry>()

    @Synchronized
    fun add(text: String) {
        try {
            Log.i(TAG, text)
        } catch (_: Throwable) {
            // android.util.Log indisponível em testes JVM puros
        }
        entries.add(Entry(System.currentTimeMillis(), text))
        while (entries.size > MAX) entries.removeAt(0)
    }

    @Synchronized
    fun snapshot(): List<Entry> = entries.toList().asReversed()

    /** Executa [block]; qualquer exceção é registrada e devolve null (o serviço continua vivo). */
    inline fun <T> guard(what: String, block: () -> T): T? = try {
        block()
    } catch (e: Exception) {
        add("ERRO em $what: ${e.javaClass.simpleName}: ${e.message}")
        null
    }
}
