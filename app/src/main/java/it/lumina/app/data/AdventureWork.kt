package it.lumina.app.data

import android.util.AtomicFile
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** One local checkpoint per installation. No profile, token or server configuration. */
@Serializable
internal data class AdventureWork(
    val plan: AdventurePlan,
    val requestId: String = newId(),
    val ticket: Boolean = false,
    val correction: String = ""
) {
    val remaining get() = plan.total - plan.completed + if (plan.draft == null) 1 else 0
    fun prompt(): String {
        val base = plan.prompt()
        val retry = if (correction.isBlank()) "" else
            "\nRipeti solo questo passaggio. Risolvi il problema rilevato dal validatore di Lumina: $correction"
        return (base + retry).takeIf { it.toByteArray().size <= 64000 } ?: base
    }
}

/** Serialize short checkpoint operations even when an Activity is recreated during an HTTP request. */
internal class AdventureStore(folder: File, private val gate: TeacherAuthorization) {
    private val file = AtomicFile(File(folder, "authoring-v1.json"))
    private companion object { val lock = Mutex() }

    private fun read(): AdventureWork? {
        val bytes = try { file.readFully() } catch (e: java.io.FileNotFoundException) {
            if (file.baseFile.exists()) throw e
            return null
        }
        return LuminaJson.decodeFromString<AdventureWork>(bytes.decodeToString())
    }

    suspend fun load(): AdventureWork? {
        val cap = gate.authorize()
        return withContext(Dispatchers.IO) {
            lock.withLock {
                gate.check(cap)
                read().also { gate.check(cap) }
            }
        }
    }

    suspend fun replace(current: AdventureWork?, next: AdventureWork?, cap: Long) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                gate.check(cap)
                val stored = read()
                require(stored?.requestId == current?.requestId && stored?.ticket == current?.ticket) {
                    "Il progetto è cambiato. Riapri ChatGPT nell’Officina."
                }
                if (next == null) {
                    gate.check(cap)
                    file.delete()
                    check(!file.baseFile.exists()) { "Impossibile rimuovere il progetto." }
                } else {
                    val bytes = LuminaJson.encodeToString(next).toByteArray()
                    val out = file.startWrite()
                    try {
                        out.write(bytes)
                        currentCoroutineContext().ensureActive()
                        gate.check(cap)
                        file.finishWrite(out)
                    } catch (error: Throwable) {
                        file.failWrite(out)
                        throw error
                    }
                }
            }
        }
}

/** A manual import is tied to the exact response, teacher session and saved step.
 * Kept in memory only. Do not include the original text in logs or in saved state. */
internal class PendingStep(
    val work: AdventureWork,
    val original: String,
    val session: Long,
    val preview: GuidedPreview
)

private fun checkReplyLimit(text: String) {
    require(text.toByteArray().size <= 512000) {
        "La risposta supera 512 kB. Accorcia la singola tappa."
    }
}

/** No automatic retry of a billable call. A rejected reply gets a fresh id for a teacher-initiated retry. */
internal class AdventureRunner(
    private val gate: TeacherAuthorization,
    private val store: AdventureStore
) {
    suspend fun inspect(work: AdventureWork, response: String): PendingStep {
        val session = gate.authorize()
        val preview = withContext(Dispatchers.Default) {
            checkReplyLimit(response)
            work.plan.preview(response)
        }
        gate.check(session)
        return PendingStep(work, response, session, preview)
    }

    suspend fun confirm(step: PendingStep, response: String): AdventureWork {
        gate.check(step.session)
        require(step.original == response) { "La risposta è cambiata. Verifica di nuovo il testo." }
        val next = AdventureWork(requireNotNull(step.preview.next) { "Correggi prima la risposta." })
        // replace also checks the current request ID under the store mutex.
        store.replace(step.work, next, step.session)
        gate.check(step.session)
        return next
    }

    suspend fun run(
        start: AdventureWork,
        batch: Boolean,
        reply: suspend (id: String, prompt: String) -> String?,
        updated: (AdventureWork) -> Unit,
        rejected: (String) -> Unit
    ) {
        require(!start.plan.done && (!start.ticket || !batch))
        val session = gate.authorize()
        var work = start
        do {
            currentCoroutineContext().ensureActive()
            gate.check(session)
            val prompt = withContext(Dispatchers.Default) { work.prompt() }
            gate.check(session)
            val response = reply(work.requestId, prompt) ?: return
            currentCoroutineContext().ensureActive()
            gate.check(session)
            val next = try {
                withContext(Dispatchers.Default) {
                    checkReplyLimit(response)
                    AdventureWork(work.plan.accept(response))
                }
            } catch (e: IllegalArgumentException) {
                val reason = e.message.orEmpty().take(360).ifBlank { "Controlla la struttura della risposta." }
                // Do not feed untrusted model text into the next network request.
                val retry = AdventureWork(work.plan, correction="Verifica titolo, chiusure, quantità, aiuti e soluzioni. Non aggiungere testo esterno.")
                store.replace(work, retry, session)
                gate.check(session)
                updated(retry)
                rejected(response.take(512000))
                throw IllegalArgumentException("${work.plan.label} · $reason")
            }
            store.replace(work, next, session)
            gate.check(session)
            work = next
            updated(next)
        } while (batch && !work.plan.done)
    }
}
