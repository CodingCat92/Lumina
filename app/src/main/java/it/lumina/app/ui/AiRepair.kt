package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.domain.*

internal data class RepairTarget(val chapter:Chapter, val unit:UnitContent, val activity:Activity)

@Composable
internal fun RepairDialog(
    target:RepairTarget, report:ScriptReview, reference:List<Activity>,
    copy:(String)->Unit, close:()->Unit, apply:(Activity)->Unit
) {
    val original=target.activity
    var edited by remember { mutableStateOf(original) }
    var raw by remember { mutableStateOf("") }
    var external by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val reason=report.issues.filter { it.activityId==original.id }.joinToString(" ") { it.reason }
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),shape=PaperShape) {
            Column(Modifier.manuscript().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("${target.unit.title} · ${original.type.title}",style=MaterialTheme.typography.titleLarge,maxLines=2)
                if(original.type in AiAuthoring.quizTypes) Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    FilterChip(!external,{ external=false },label={ Text("Editor") })
                    FilterChip(external,{ external=true },label={ Text("Ripara con AI") })
                }
                if(external) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text(reason.ifBlank { "Controlla la domanda e la soluzione." })
                        Text(original.prompt)
                        OutlinedButton(onClick={
                            notice=try {
                                copy(repairPrompt(target.unit,original,reason,reference))
                                "Prompt copiato. Al ritorno riapri «Importa o incolla» e la stessa domanda."
                            } catch(e:Exception) { e.message ?: "Impossibile copiare il prompt." }
                        }) { Text("Copia prompt di riparazione") }
                        OutlinedTextField(raw,{ raw=it; notice="" },Modifier.fillMaxWidth(),label={ Text("Incolla il solo quiz corretto") },minLines=4,maxLines=8)
                        OutlinedButton(onClick={
                            try {
                                edited=ScriptReviewEngine.repair(raw,original)
                                external=false
                                notice="Correzione letta. Verifica le risposte prima di applicare."
                            } catch(e:Exception) { notice=e.message ?: "Controlla il quiz." }
                        },enabled=raw.isNotBlank()) { Text("Verifica la correzione") }
                    }
                } else Box(Modifier.weight(1f)) { ActivityEditor(edited,target.chapter.concepts) { edited=it; notice="" } }
                if(notice.isNotEmpty()) Text(notice,Modifier.heightIn(max=88.dp).verticalScroll(rememberScrollState()))
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick=close) { Text("Annulla") }
                    if(!external) MetalButton(onClick={
                        val errors=ScriptReviewEngine.problems(edited)
                        if(errors.isEmpty()) apply(edited) else notice=errors.joinToString("\n")
                    }) { Text("Applica correzione") }
                }
            }
        }
    }
}

@Composable
internal fun ReviewCenter(report:ScriptReview,onClose:()->Unit,onEdit:((RepairTarget)->Unit)?) {
    var onlyIssues by remember { mutableStateOf(report.invalidIds.isNotEmpty()) }
    val activityIssues=remember(report) { report.issues.groupBy { it.activityId } }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),shape=PaperShape) {
            Column(Modifier.manuscript().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("Centro di validazione",style=MaterialTheme.typography.titleLarge)
                SettingToggle("Solo attività da controllare",onlyIssues) { onlyIssues=it }
                LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    item { Text(report.summary) }
                    items(activityIssues[null].orEmpty()) { issue ->
                        Text("${issue.place} · ${issue.reason}",color=if(issue.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                    report.document.adventures.forEach { a ->
                        a.chapters.forEach { c ->
                            c.units.forEach { u ->
                                val activities=u.activities.filter { !onlyIssues || it.id in activityIssues }
                                if(activities.isNotEmpty() || !onlyIssues) {
                                    item { Text("${a.title} / ${c.title} / ${u.title}",style=MaterialTheme.typography.titleMedium) }
                                    items(activities) { act ->
                                        LuminaCard(Modifier.fillMaxWidth()) {
                                            Text("${act.type.title} · ${act.prompt}",maxLines=4)
                                            if(act.type==ActivityType.MATCH) Text(AnswerReview.solution(act))
                                            activityIssues[act.id].orEmpty().forEach { issue ->
                                                Text("${issue.place} · ${issue.reason}",color=if(issue.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                            }
                                            if(onEdit!=null) OutlinedButton(onClick={ onEdit(RepairTarget(c,u,act)) }) {
                                                Text(if(act.type in AiAuthoring.quizTypes) "Modifica o ripara quiz" else "Modifica attività")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton(onClick=onClose) { Text("Torna all’importazione") }
            }
        }
    }
}
