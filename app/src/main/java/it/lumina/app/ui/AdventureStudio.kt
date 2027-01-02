package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import it.lumina.app.data.AdventureWork
import it.lumina.app.data.PendingStep
import it.lumina.domain.*

@Composable
internal fun AdventureStudio(vm: LuminaViewModel, onImport: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studio = remember(vm) { StudioController(context, vm, scope) }
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val w = studio.work
    LaunchedEffect(studio) { studio.open() }
    DisposableEffect(studio) {
        onDispose {
            studio.token = ""
            if (!vm.gate.unlocked.value) vm.authoring.openStudio = true
        }
    }
    LaunchedEffect(w?.requestId, studio.message) {
        if (studio.message.isNotBlank() || studio.running) {
            focus.clearFocus()
            scroll.scrollTo(0)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("adventure-studio"),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        SceneHeader("Avventure con ChatGPT", "Dall’indice all’ultima tappa", ArtLibrary.workshop)
        if (studio.message.isNotBlank()) Text(studio.message,
            Modifier.semantics { liveRegion=LiveRegionMode.Polite },
            color=if(studio.failure) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        if (!studio.loaded) {
            if (studio.running) LinearProgressIndicator(Modifier.fillMaxWidth())
            else OutlinedButton(onClick=studio::open) { Text("Riprova ad aprire il progetto") }
        } else if (w == null) {
            StudioSetup(studio, onImport)
        } else {
            val plan = w.plan
            val prompt = if (!studio.running && !plan.done) remember(w) { runCatching { w.prompt() } } else null
            LuminaCard(Modifier.fillMaxWidth()) {
                Text(plan.draft?.title ?: plan.spec.topic, style=MaterialTheme.typography.titleLarge)
                StudioProgress(plan)
                prompt?.getOrNull()?.let { text ->
                    val target = if (plan.draft == null) "l’indice" else "la tappa ${plan.completed + 1} di ${plan.total}"
                    Text("Prima dell’invio controlla il testo ed evita dati degli alunni.", style=MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick={ studio.showRequest = !studio.showRequest }) {
                        Text(if (studio.showRequest) "Nascondi richiesta" else "Leggi richiesta")
                    }
                    if (studio.showRequest) Text(text,Modifier.fillMaxWidth().heightIn(max=260.dp).verticalScroll(rememberScrollState()))
                    PrimaryButton("Copia prompt per $target", { studio.copy(context,text) }, Modifier.testTag("studio-copy-step"))
                }
                if (studio.running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (studio.generating) {
                        Text("Richiesta o controllo in corso. Resta in questa scheda. Dopo 5 minuti senza interazioni l’Officina si blocca. Puoi riprendere dall’ultimo passaggio salvato.")
                        OutlinedButton(onClick=studio::cancel) { Text("Sospendi") }
                    }
                }
                if (plan.done && !studio.running) PrimaryButton("Salva come bozza", { studio.confirm = StudioAction.SAVE })
                plan.draft?.let { course ->
                    OutlinedButton(onClick={ studio.showIndex = !studio.showIndex }) {
                        Text(if (studio.showIndex) "Chiudi indice" else "Indice e anteprima")
                    }
                    if (studio.showIndex) CourseIndex(course)
                }
            }
            if (prompt != null) {
                if (prompt.isSuccess) {
                    val text = prompt.getOrThrow()
                    if (studio.origin.isNotBlank()) RemoteActions(studio,w)
                    LuminaCard(Modifier.fillMaxWidth()) {
                        Text("Con ChatGPT · Senza chiave API",style=MaterialTheme.typography.titleLarge)
                        Text("Invia il prompt copiato a ChatGPT o condividilo direttamente. Incolla qui la risposta completa, da @LUMINA 2 a @FINE_LUMINA.")
                        OutlinedButton(onClick={ studio.share(context,text) }) { Text("Condividi richiesta") }
                        OutlinedTextField(studio.state.studioInput,{ studio.state.studioInput=it },
                            label={ Text("Risposta di ChatGPT") },minLines=3,maxLines=8,
                            modifier=Modifier.fillMaxWidth().testTag("studio-input"))
                        OutlinedButton(onClick={
                            vm.action { vm.gate.authorize(); vm.transfer.value=TransferPlan("studio") }
                        }) { Text("Apri risposta da file") }
                        PrimaryButton("Verifica e mostra anteprima", studio::inspectInput,
                            enabled=studio.state.studioInput.isNotBlank())
                    }
                } else Text(prompt.exceptionOrNull()?.message ?: "Controlla il progetto.")
            }
            if (!studio.running) TextButton(onClick={ studio.confirm=StudioAction.REMOVE }) {
                Text("Elimina progetto in corso")
            }
        }
        if (studio.loaded && !studio.running && w?.plan?.done != true) ConnectionSettings(studio)
    }

    studio.state.sharedText?.let { text ->
        val active = w != null && !w.plan.done
        if (studio.loaded && !studio.running) ManuscriptDialog(
            onDismissRequest={ studio.state.sharedText=null },
            title={ Text("Testo ricevuto · ${text.length} caratteri") },
            text={ Text((if (active) "Usalo per ${w?.plan?.label}. Sostituirà il testo non ancora verificato."
                else "Aprilo in «Importa o incolla» per verificarlo prima di salvarlo.")+"\n\n"+text.take(420),
                Modifier.verticalScroll(rememberScrollState())) },
            confirmButton={ TextButton(onClick={
                vm.action {
                    vm.gate.authorize()
                    studio.state.sharedText=null
                    if (active) studio.state.studioInput=text
                    else { studio.state.receive(text); onImport() }
                }
            }) { Text(if (active) "Usa per questo passaggio" else "Apri in «Importa o incolla»") } },
            dismissButton={ TextButton(onClick={ studio.state.sharedText=null }) { Text("Scarta") } })
    }
    studio.confirm?.let { StudioConfirmation(studio,it) }
    studio.pending?.let { StepPreviewDialog(it, studio::confirmInput, studio::dismissPreview) }
}

@Composable
internal fun StepPreviewDialog(step: PendingStep, confirm: () -> Unit, dismiss: () -> Unit) {
    val plan = step.work.plan
    val result = step.preview
    val next = result.next
    val course = next?.draft
    val unit = if (plan.draft != null) course?.chapters?.get(plan.completed / plan.spec.units)
        ?.units?.get(plan.completed % plan.spec.units) else null
    var showActivities by remember(step) { mutableStateOf(false) }
    if (showActivities && unit != null) {
        PreviewDialog(unit.activities) { showActivities = false }
        return
    }
    ManuscriptDialog(
        onDismissRequest = dismiss,
        title = { Text(when {
            next == null -> "Risposta da correggere"
            unit != null -> "Anteprima della tappa"
            else -> "Anteprima dell’indice"
        }) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max=450.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(unit?.title ?: course?.title ?: plan.label, style=MaterialTheme.typography.titleMedium)
                result.problem?.let {
                    Text(it.take(800), Modifier.testTag("studio-error"), color=MaterialTheme.colorScheme.error)
                    Text("Il testo originale è ancora nel campo di risposta. Il progetto è invariato.")
                }
                result.scan?.let { scan ->
                    Text("Marcatori rilevati / attesi", style=MaterialTheme.typography.labelLarge)
                    Text(scan.summary(plan), Modifier.testTag("studio-counts"))
                    scan.corrections.forEach { Text(it, color=MaterialTheme.colorScheme.primary) }
                    if (scan.lastLines.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Ultime righe riconosciute", style=MaterialTheme.typography.labelLarge)
                        Text(scan.lastLines.joinToString("\n"), Modifier.testTag("studio-tail"))
                    }
                }
                val suggestions=if (unit!=null) unit.pictures + unit.activities.flatMap { it.pictures }
                    else course?.allPictures().orEmpty()
                if (suggestions.isNotEmpty()) {
                    Text("Immagini proposte · ${suggestions.size}",style=MaterialTheme.typography.titleMedium)
                    suggestions.forEach { p -> Text("${p.position.label} · ${p.title} · ${p.description}") }
                }
                if (unit != null) {
                    OutlinedButton(onClick={ showActivities = true }) { Text("Prova le attività") }
                } else if (course != null) {
                    course.chapters.forEachIndexed { index, chapter ->
                        Text("${index+1} · ${chapter.title}", style=MaterialTheme.typography.titleSmall)
                        Text(chapter.units.joinToString("\n") { "• ${it.title}" })
                    }
                }
            }
        },
        confirmButton = {
            if (next != null) TextButton(onClick=confirm) { Text("Aggiungi al progetto") }
            else TextButton(onClick=dismiss) { Text("Correggi il testo") }
        },
        dismissButton = { if (next != null) TextButton(onClick=dismiss) { Text("Torna al testo") } }
    )
}

@Composable
private fun StudioProgress(plan: AdventurePlan) {
    val spec = plan.spec
    val completed = plan.completed.toLong()
    val total = plan.total.toLong()
    if (!plan.done) Text(if (plan.draft == null) "Primo passaggio · Solo indice" else "Indice verificato · Tappa ${completed + 1} di $total",
        color=MaterialTheme.colorScheme.primary, style=MaterialTheme.typography.labelLarge)
    Text(plan.label, Modifier.semantics { liveRegion=LiveRegionMode.Polite }, style=MaterialTheme.typography.titleMedium)
    if (spec.encounterPlacement != EncounterPlacement.NONE)
        Text("${spec.encounterPlacement.label} · ${spec.bossLabel()}", style = MaterialTheme.typography.bodyMedium)
    if (plan.draft == null) {
        Text("La prima risposta contiene i capitoli e i titoli delle tappe. Verifica l’indice anche se le tappe sono vuote. Lumina preparerà il prompt per la prima tappa.")
    } else {
        LinearProgressIndicator(progress={ plan.completed.toFloat()/plan.total },modifier=Modifier.fillMaxWidth())
        // Every accepted step has exactly the configured readings, quizzes and four hints per quiz.
        Text("Tappe $completed/$total · Letture ${completed * spec.readings}/${total * spec.readings} · " +
            "Quiz ${completed * spec.total}/${total * spec.total} · Aiuti ${completed * spec.total * 4}/${total * spec.total * 4}",
            Modifier.testTag("studio-completeness"))
        if (!plan.done) {
            val readings = if (spec.readings == 1) "una lettura" else "${spec.readings} letture"
            Text("Chiedi $readings e ${spec.total} quiz per questa tappa. Ogni quiz deve avere soluzione, spiegazione e quattro aiuti.")
            if (spec.mix && spec.matching > 0) Text("Abbinamenti · ${spec.matching * spec.multiplier} da ${spec.matchPairs} coppie ciascuno")
        }
    }
}

@Composable
private fun StudioSetup(studio: StudioController, onImport: () -> Unit) {
    val s = studio.spec
    LuminaCard(Modifier.fillMaxWidth()) {
        Text("Progetta un’avventura",style=MaterialTheme.typography.titleLarge)
        Text("Qui costruisci l’avventura in più passaggi. La prima richiesta genera solo l’indice. Poi completi una tappa alla volta. Lumina salva ogni passaggio verificato sul tablet.")
        OutlinedTextField(s.topic,{ studio.spec=s.copy(topic=it) }, label={ Text("Argomento dell’avventura") },
            modifier=Modifier.fillMaxWidth().testTag("studio-topic"),maxLines=5)
        val stops = s.chapters.toLong() * s.units
        Text("${s.school} · Capitoli ${s.chapters} · Tappe per capitolo ${s.units} · Letture per tappa ${s.readings} · Quiz per tappa ${s.total}")
        if (s.mix && s.matching > 0) Text("Abbinamenti per tappa · ${s.matching * s.multiplier} da ${s.matchPairs} coppie ciascuno")
        if (stops in 1L..Int.MAX_VALUE.toLong()) {
            Text("Richieste previste · ${stops + 1} (una per l’indice e una per ciascuna tappa)")
        }
        OutlinedButton(onClick={ studio.showSettings=!studio.showSettings }) {
            Text(if (studio.showSettings) "Chiudi impostazioni" else "Struttura e obiettivi")
        }
        if (studio.showSettings) {
            ScriptSettings(s) { studio.spec=it }
            StudioEncounters(s) { studio.spec=it }
        } else if (s.encounterPlacement != EncounterPlacement.NONE) {
            Text("${s.encounterPlacement.label} · ${s.bossLabel()}")
        }
        PrimaryButton("Prepara il progetto",studio::start,enabled=s.topic.isNotBlank() && !studio.running)
        Text("Puoi usare la condivisione senza chiave API o il tuo servizio privato per la generazione automatica. Preparare il progetto non invia dati.")
    }
    TextButton(onClick=onImport) { Text("Vuoi un’avventura completa in un solo file JSON? Apri «Importa o incolla»") }
}

private fun ScriptSpec.bossLabel() = encounterBoss?.let { bestiary.getOrNull(it)?.name }
    ?: if (encounterPlacement == EncounterPlacement.ADVENTURE) bestiary.first().name else "Alterna gli avversari"

@Composable
private fun StudioEncounters(spec: ScriptSpec, update: (ScriptSpec) -> Unit) {
    Text("Scontri con i boss", style = MaterialTheme.typography.titleMedium)
    var choosePlacement by remember { mutableStateOf(false) }
    var chooseBoss by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { choosePlacement = true }, modifier = Modifier.testTag("studio-encounters")) {
            Text(spec.encounterPlacement.label)
        }
        DropdownMenu(choosePlacement, { choosePlacement = false }) {
            EncounterPlacement.entries.forEach { placement ->
                DropdownMenuItem(text = { Text(placement.label) }, onClick = {
                    update(spec.copy(encounterPlacement = placement))
                    choosePlacement = false
                })
            }
        }
    }
    if (spec.encounterPlacement == EncounterPlacement.NONE) return
    Text("Lumina usa gli ultimi tre quiz disponibili per ogni scontro. Puoi cambiare avversario, durata e ricompensa nella bozza.",
        style = MaterialTheme.typography.bodySmall)
    Box {
        OutlinedButton(onClick = { chooseBoss = true }, modifier = Modifier.testTag("studio-boss")) {
            Text(spec.bossLabel())
        }
        DropdownMenu(chooseBoss, { chooseBoss = false }) {
            if (spec.encounterPlacement != EncounterPlacement.ADVENTURE)
                DropdownMenuItem(text = { Text("Alterna gli avversari") }, onClick = {
                    update(spec.copy(encounterBoss = null))
                    chooseBoss = false
                })
            bestiary.forEachIndexed { index, boss ->
                DropdownMenuItem(text = { Text(boss.name) },
                    leadingIcon = { BossPortrait(index, Modifier.size(44.dp)) },
                    onClick = { update(spec.copy(encounterBoss = index)); chooseBoss = false })
            }
        }
    }
}

@Composable
private fun CourseIndex(course: Adventure) {
    var preview by remember { mutableStateOf<UnitContent?>(null) }
    var selected by remember { mutableIntStateOf(-1) }
    Text(course.subject)
    val count=course.allPictures().size
    if(count>0) Text("Immagini proposte · $count. Dopo il salvataggio apri la bozza e seleziona Immagini per scegliere i file.")
    course.chapters.forEachIndexed { i,c ->
        TextButton(onClick={ selected=if (selected==i) -1 else i }) { Text("${i+1} · ${c.title}") }
        if (selected==i) {
            Text(c.narrative)
            c.units.forEach { u ->
                if(u.activities.isEmpty()) Text("Da preparare · ${u.title}")
                else OutlinedButton(onClick={ preview=u }) { Text("Anteprima · ${u.title}") }
            }
        }
    }
    preview?.let { PreviewDialog(it.activities) { preview=null } }
}

@Composable
private fun RemoteActions(studio: StudioController, w: AdventureWork) {
    val context = LocalContext.current
    LuminaCard(Modifier.fillMaxWidth()) {
        Text("Servizio privato",style=MaterialTheme.typography.titleLarge)
        Text(studio.origin)
        if (w.ticket) {
            Text("Richiesta ${w.requestId}\nConsegna il messaggio al GPT configurato e recupera qui la sua risposta entro 30 minuti.")
            OutlinedButton(onClick={ studio.copy(context,"Leggi la richiesta Lumina ${w.requestId} e prepara il passaggio richiesto.") }) {
                Text("Copia messaggio per il GPT")
            }
            PrimaryButton("Recupera risposta del GPT",studio::poll)
        } else {
            Text("Con API OpenAI · ${w.remaining} passaggi rimasti")
            PrimaryButton("Genera tutto il percorso", { studio.confirm=StudioAction.GENERATE_ALL })
            OutlinedButton(onClick={ studio.confirm=StudioAction.GENERATE_ONE }) { Text("Genera solo questo passaggio") }
            Text("Con GPT privato e Actions")
            OutlinedButton(onClick={ studio.confirm=StudioAction.SEND_GPT }) { Text("Prepara richiesta per il GPT") }
        }
        TextButton(onClick={ studio.confirm=StudioAction.RENEW }) { Text("Richiedi un nuovo identificativo") }
    }
}

@Composable
private fun ConnectionSettings(studio: StudioController) {
    val context=LocalContext.current
    OutlinedButton(onClick={ studio.showConnection=!studio.showConnection; studio.token="" }) {
        Text(if(studio.showConnection) "Chiudi collegamento" else "Collegamento automatico e GPT privato")
    }
    if (!studio.showConnection) return
    LuminaCard(Modifier.fillMaxWidth()) {
        Text("Configura il servizio HTTPS",style=MaterialTheme.typography.titleLarge)
        Text("Usa un server gestito da te o dalla scuola. Per generare in automatico il server deve avere una chiave API OpenAI. Il consumo API è fatturato separatamente da ChatGPT.")
        Text("https://github.com/CodingCat92/Lumina/tree/main/bridge")
        TextButton(onClick={ studio.copy(context,"https://github.com/CodingCat92/Lumina/tree/main/bridge") }) { Text("Copia link alla guida") }
        OutlinedTextField(studio.address,{ studio.address=it }, label={ Text("Indirizzo HTTPS del servizio") },
            singleLine=true,modifier=Modifier.fillMaxWidth(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri))
        OutlinedTextField(studio.token,{ studio.token=it }, label={ Text("Token dispositivo") },
            visualTransformation=PasswordVisualTransformation(),singleLine=true,modifier=Modifier.fillMaxWidth(),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
        Text("Usa il token del dispositivo. Non inserire qui il PIN docente, la password ChatGPT o la chiave API.")
        PrimaryButton("Salva collegamento",studio::configure,enabled=studio.address.isNotBlank() && studio.token.isNotBlank())
        TextButton(onClick={ studio.confirm=StudioAction.DISCONNECT }) { Text("Rimuovi collegamento") }
    }
}

@Composable
private fun StudioConfirmation(studio: StudioController, action: StudioAction) {
    val auto = action == StudioAction.GENERATE_ALL
    val w = studio.work
    val (label,info) = when (action) {
        StudioAction.SAVE -> "Salva come bozza" to "L’avventura sarà modificabile in Percorsi. Per renderla disponibile agli alunni dovrai pubblicarla e assegnarla."
        StudioAction.REMOVE -> "Elimina progetto" to "Verranno cancellati l’indice e le tappe in lavorazione. Questa operazione è irreversibile."
        StudioAction.DISCONNECT -> "Rimuovi collegamento" to "Cancella l’indirizzo e il token da questo dispositivo. Il progetto rimane sul tablet."
        StudioAction.RENEW -> "Nuovo identificativo" to "Il progetto resta al passaggio attuale. Se la vecchia richiesta è ancora in corso, ripetere la generazione può costare di nuovo."
        StudioAction.SEND_GPT -> "Invia al servizio" to "Il servizio ${studio.origin} conserverà la richiesta per il tuo GPT privato per 30 minuti. Per procedere dovrai passargli il messaggio."
        StudioAction.GENERATE_ONE, StudioAction.GENERATE_ALL -> "Avvia generazione" to
            "Fino a ${if (auto) w?.remaining else 1} richieste API a pagamento tramite ${studio.origin}. Lumina invierà le istruzioni e, per ogni tappa, i titoli vicini e brevi estratti dalle tappe già create. I dati dei profili restano sul tablet.\n\nLa generazione si ferma se la risposta è incompleta o esci dall’Officina. La richiesta già inviata può essere addebitata. Verifica i contenuti prima di pubblicare."
    }
    ManuscriptDialog(onDismissRequest={studio.confirm=null},title={Text(label)},
        text={ Text(info,Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={TextButton(onClick={studio.action(action)}){Text("Conferma")}},
        dismissButton={TextButton(onClick={studio.confirm=null}){Text("Annulla")}})
}
