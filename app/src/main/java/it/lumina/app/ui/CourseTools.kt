package it.lumina.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.lumina.domain.*

@Composable
internal fun CourseGoals(state: AuthoringState, data: AppData, dest: Adventure?, plan: CourseCompletion?, enabled: Boolean) {
    val spec = state.spec
    val create = state.goal == AuthoringGoal.CREATE
    val labels = mapOf("Avventura" to "Avventura completa", "Indice" to "Solo indice",
        "Capitolo" to "Capitolo completo", "Tappa" to "Tappa completa")
    Text("Che cosa vuoi creare?", style = MaterialTheme.typography.titleMedium)
    listOf(listOf("Regno","Avventura","Indice"),listOf("Capitolo","Tappa","Letture","Quiz")).forEach { group ->
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            group.forEach { scope ->
                FilterChip(create && spec.scope==scope,{ state.chooseScope(scope) },
                    label={ Text(labels[scope] ?: scope) },enabled=enabled)
            }
        }
    }
    if(state.strictJson) {
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(state.goal==AuthoringGoal.COMPLETE,{ if(state.goal!=AuthoringGoal.COMPLETE) state.complete() },
                label={ Text("Completa avventura") },enabled=enabled)
            FilterChip(state.goal==AuthoringGoal.REVIEW,{ state.chooseScope("Quiz",AuthoringGoal.REVIEW) },
                label={ Text("Genera ripasso") },enabled=enabled)
        }
    }
    when(state.goal) {
        AuthoringGoal.CREATE -> {
            Text(when {
                spec.index -> "Solo titoli, ambientazioni e narrazione. Non include attività. Dopo il salvataggio scegli Completa avventura."
                spec.fragment -> "Il materiale viene inserito nella tappa selezionata. Controlla se stai aggiungendo o sostituendo attività."
                else -> "Ogni tappa deve contenere letture e quiz con soluzioni, spiegazioni e quattro aiuti. Per un corso molto lungo puoi procedere per capitoli o tappe."
            })
            ScriptDestination(state,data,dest)
        }
        AuthoringGoal.REVIEW -> {
            Text("Aggiungi alla tappa nuovi quiz sui concetti delle sue letture. Le attività esistenti restano intatte.")
            ScriptDestination(state,data,dest)
        }
        AuthoringGoal.COMPLETE -> {
            Text("Verranno riempite solo le tappe vuote. Titoli, ordine, attività già presenti e progressi resteranno al loro posto.")
            if(state.importedOutline==null) {
                if(data.adventures.isEmpty()) Text("Nessuna bozza. Incolla l’indice in Avventura completa per iniziare.")
                data.adventures.forEach { row ->
                    FilterChip(state.target==row.id, { state.select(row.id) },label={ Text(row.title) },enabled=enabled)
                }
            } else Text("Indice importato in memoria. Salva la bozza prima di chiudere Lumina.")
            if(plan!=null) {
                val coverage=remember(plan) { plan.source.coverage(spec) }
                Text(coverage)
                if(plan.missing==0) Text("Nessuna tappa vuota. Per una tappa parziale scegli Letture o Quiz.")
                else {
                    if(plan.missing>1) SettingToggle("Procedi una tappa alla volta",state.oneAtATime,state::stepByStep)
                    Text(if(plan.single) "Prossima tappa · ${plan.target?.title}. È richiesto un file Tappa. Con numeri diversi di tappe vuote per capitolo si procede una alla volta."
                        else "La risposta dovrà includere tutte le ${plan.missing} tappe vuote, nello stesso ordine.")
                }
            }
        }
    }
}

@Composable
internal fun OutlineDialog(
    outline: Adventure, spec: ScriptSpec, onGenerate: () -> Unit, onSave: () -> Unit, onCancel: () -> Unit
) {
    val summary = remember(outline,spec) { outline.coverage(spec) }
    val empty = outline.units().all { it.activities.isEmpty() }
    ManuscriptDialog(onDismissRequest=onCancel,
        title={ Text(if(spec.index && empty) "Indice riconosciuto" else "Avventura incompleta") },
        text={
            Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(summary)
                Text(if(empty) "Hai ricevuto i titoli delle tappe. Mancano letture e quiz."
                    else "Ci sono tappe vuote. Puoi completarle senza sostituire le attività già scritte.")
                Text("Il prompt usa le tappe rilevate e le quantità per tappa impostate. Il materiale verrà salvato solo dopo la tua conferma.")
                MetalButton(onClick=onGenerate) { Text("Genera prompt di completamento") }
                OutlinedButton(onClick=onSave) { Text(if(empty) "Salva come indice" else "Conserva bozza parziale") }
                outline.chapters.forEach { c ->
                    Text(c.title,style=MaterialTheme.typography.titleMedium)
                    Text(c.units.joinToString("\n") { if(it.activities.isEmpty()) "• ${it.title} · da completare" else "• ${it.title}" })
                }
            }
        },
        confirmButton={ TextButton(onClick=onCancel) { Text("Annulla") } })
}
