package it.lumina.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.*
import it.lumina.app.data.*
import it.lumina.app.MainActivity
import it.lumina.domain.*
import kotlinx.coroutines.*

internal enum class StudioAction { GENERATE_ONE, GENERATE_ALL, SEND_GPT, REMOVE, SAVE, DISCONNECT, RENEW }

/** A screen-scoped job is cancelled on lock or navigation. Only validated steps survive process death. */
internal class StudioController(
    context: Context,
    private val vm: LuminaViewModel,
    private val scope: CoroutineScope
) {
    private val gate = vm.gate
    val state = vm.authoring
    private val store = AdventureStore(context.noBackupFilesDir, gate)
    private val runner = AdventureRunner(gate, store)
    private val bridge = AuthorBridge(context.applicationContext, gate)
    var work by mutableStateOf<AdventureWork?>(null)
        private set
    var spec by mutableStateOf(state.spec.copy(scope="Avventura", adventures=1))
    var loaded by mutableStateOf(false)
    var origin by mutableStateOf("")
    var address by mutableStateOf("")
    var token by mutableStateOf("")
    var showSettings by mutableStateOf(false)
    var showConnection by mutableStateOf(false)
    var showRequest by mutableStateOf(false)
    var showIndex by mutableStateOf(false)
    var confirm by mutableStateOf<StudioAction?>(null)
    var pending by mutableStateOf<PendingStep?>(null)
        private set
    var message by mutableStateOf("")
    var failure by mutableStateOf(false)
    var running by mutableStateOf(false)
        private set
    var generating by mutableStateOf(false)
        private set
    private var task: Job? = null

    private fun execute(remote: Boolean = false, block: suspend (Long) -> Unit) {
        if (running) return
        running = true
        generating = remote
        message = ""
        failure = false
        task = scope.launch {
            try {
                block(gate.authorize())
            } catch (e: CancellationException) {
                message = "Generazione sospesa. I passaggi già convalidati restano disponibili."
                throw e
            } catch (e: Exception) {
                failure = true
                message = when (e) {
                    is IllegalStateException, is IllegalArgumentException -> e.message?.take(600)
                    else -> null
                } ?: "Operazione interrotta. Controlla la memoria disponibile e riprova."
            } finally {
                running = false
                generating = false
            }
        }
    }

    fun open() = execute { session ->
        work = store.load()
        gate.check(session)
        loaded = true
        if (work?.ticket == true) showConnection = true
        origin = withContext(Dispatchers.IO) { bridge.origin() }
        address = origin
    }

    fun start() = execute { session ->
        check(loaded && work == null)
        val new = AdventureWork(AdventurePlan.start(spec))
        store.replace(null, new, session)
        work = new
        state.studioInput = ""
        showSettings = false
        message = "Progetto pronto. Scegli come generare l’indice."
    }

    fun configure() = execute { session ->
        val host = address
        val secret = token.trim()
        token = ""
        origin = withContext(Dispatchers.IO) {
            gate.check(session)
            bridge.configure(host, secret)
            bridge.origin()
        }
        address = origin
        message = "Collegamento salvato su questo dispositivo. Nessun testo inviato."
    }

    fun cancel() {
        if (generating) task?.cancel()
    }

    fun action(action: StudioAction) {
        confirm = null
        when (action) {
            StudioAction.GENERATE_ONE, StudioAction.GENERATE_ALL -> process(action)
            StudioAction.SEND_GPT -> execute(true) { session ->
                val w = requireNotNull(work)
                check(!w.ticket)
                bridge.enqueue(w.requestId, w.prompt())
                val queued = w.copy(ticket=true)
                store.replace(w, queued, session)
                work = queued
                message = "Richiesta pronta. Copia il messaggio per il tuo GPT privato."
            }
            StudioAction.DISCONNECT -> execute { session ->
                withContext(Dispatchers.IO) { gate.check(session); bridge.forget() }
                token = ""; address = ""; origin = ""
                message = "Indirizzo e token rimossi dal dispositivo."
            }
            StudioAction.RENEW -> execute { session ->
                val w = requireNotNull(work)
                val reset = w.copy(requestId=newId(), ticket=false)
                store.replace(w, reset, session)
                work = reset
                message = "Nuovo identificativo pronto. Nessuna richiesta inviata."
            }
            StudioAction.SAVE, StudioAction.REMOVE -> execute { session ->
                val w = requireNotNull(work)
                if (action == StudioAction.SAVE) {
                    require(w.plan.done)
                    val course = requireNotNull(w.plan.draft)
                    gate.check(session)
                    vm.repository.saveAuthoring(listOf(course))
                    state.savedIds = setOf(course.id)
                    message = "Bozza salvata in Percorsi. Verifica testi e soluzioni prima di pubblicarla."
                } else message = "Progetto eliminato. Le avventure salvate sono rimaste intatte."
                store.replace(w, null, session)
                work = null
                state.studioInput = ""
                showRequest = false
                showIndex = false
            }
        }
    }

    fun inspectInput() = execute {
        pending = runner.inspect(requireNotNull(work), state.studioInput)
    }

    fun dismissPreview() { pending = null }

    fun confirmInput() {
        val step = pending ?: return
        pending = null
        execute {
            require(work === step.work) { "Il progetto è cambiato. Verifica di nuovo la risposta." }
            work = runner.confirm(step, state.studioInput)
            state.studioInput = ""
            showRequest = false
            message = savedMessage(step.work)
        }
    }

    private fun savedMessage(previous: AdventureWork) = when {
        work?.plan?.done == true -> "Tutte le tappe sono valide. Controlla l’anteprima e salva la bozza."
        previous.plan.draft == null -> "Indice salvato. Ora usa il nuovo prompt per creare le letture e i quiz della prima tappa."
        else -> "Tappa salvata. Il prompt successivo è pronto. Puoi proseguire ora o tornare più tardi."
    }

    fun poll() = process(StudioAction.SEND_GPT)

    private fun process(mode: StudioAction) = execute(true) { session ->
        val w = requireNotNull(work)
        var waiting = false
        var nextStart = 0L
        runner.run(w, mode == StudioAction.GENERATE_ALL, { id, prompt ->
            // The private service allows six new requests per sliding minute.
            if (mode == StudioAction.GENERATE_ALL) {
                delay((nextStart - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                gate.check(session)
                nextStart = android.os.SystemClock.elapsedRealtime() + 10_250L
            }
            when (mode) {
                StudioAction.SEND_GPT -> bridge.poll(id).also { waiting = it == null }
                else -> bridge.generate(id, prompt)
            }
        }, { updated ->
            work = updated
            state.studioInput = ""
            showRequest = false
        }, { invalid ->
            state.studioInput = invalid
        })
        message = if (waiting) "Il GPT deve ancora consegnare la risposta. Riprova tra poco."
            else savedMessage(w)
    }

    fun copy(context: Context, text: String) = execute {
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Lumina", text))
        message = if (text.startsWith("https://")) "Link copiato." else "Copiato. Incolla il messaggio nella conversazione con ChatGPT."
    }

    fun share(context: Context, text: String) = execute {
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        val chooser = Intent.createChooser(intent, "Scegli ChatGPT o un altro assistente")
        chooser.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS,
            arrayOf(android.content.ComponentName(context, MainActivity::class.java)))
        gate.close()
        state.openStudio = true
        context.startActivity(chooser)
    }
}
