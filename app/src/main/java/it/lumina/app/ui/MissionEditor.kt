package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.domain.*

@Composable fun MissionEditorDialog(missions:List<MissionDefinition>,onChange:(List<MissionDefinition>)->Unit,onClose:()->Unit) {
    var deleting by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxWidth(.94f).fillMaxHeight(.9f).widthIn(max=760.dp),shape=MaterialTheme.shapes.large) {
            Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                SectionTitle("Missioni dell’avventura","Titoli, obiettivi e premi sono definiti da te e compariranno in Allenamento dopo la pubblicazione.")
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    if(missions.isEmpty()) Text("Nessuna missione preimpostata. Aggiungi gli obiettivi utili al tuo percorso.")
                    missions.forEach { mission -> key(mission.id) {
                        fun update(next:MissionDefinition) { onChange(missions.map { if(it.id==next.id) next else it }) }
                        OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(mission.title,{ update(mission.copy(title=it)) },Modifier.fillMaxWidth().testTag("mission-title"),label={ Text("Titolo della missione") })
                            OutlinedTextField(mission.description,{ update(mission.copy(description=it)) },Modifier.fillMaxWidth(),label={ Text("Descrizione per l’alunno") },minLines=2)
                            var expanded by remember { mutableStateOf(false) }
                            Box { OutlinedButton(onClick={ expanded=true },modifier=Modifier.fillMaxWidth()) { Text(mission.objective.label) }; DropdownMenu(expanded,{ expanded=false }) { MissionObjective.entries.forEach { objective -> DropdownMenuItem(text={ Text(objective.label) },onClick={ update(mission.copy(objective=objective)); expanded=false }) } } }
                            MissionNumberField("Obiettivo da raggiungere",mission.target,"mission-target") { update(mission.copy(target=it)) }
                            MissionNumberField("Cristalli della ricompensa",mission.crystals,"mission-crystals") { update(mission.copy(crystals=it)) }
                            SettingToggle("Missione attiva",mission.enabled) { update(mission.copy(enabled=it)) }
                            Text("Si rinnova ogni giorno secondo il calendario del tablet. Il premio si ottiene una sola volta al giorno; non si perde nulla per un’assenza.",style=MaterialTheme.typography.bodySmall)
                            Row { TextButton(onClick={ onChange(missions+mission.copy(id=newId(),title=mission.title+" (copia)")) }) { Text("Duplica") }; TextButton(onClick={ deleting=mission.id }) { Text("Elimina") } }
                        } }
                    } }
                    OutlinedButton(onClick={ onChange(missions+MissionDefinition()) },modifier=Modifier.fillMaxWidth()) { Text("Aggiungi missione") }
                }
                PrimaryButton("Torna al percorso",onClose)
            }
        }
    }
    deleting?.let { id -> AlertDialog(onDismissRequest={ deleting=null },title={ Text("Rimuovere la missione dalla bozza?") },text={ Text("I premi già ottenuti restano conservati.") },confirmButton={ TextButton(onClick={ onChange(missions.filterNot { it.id==id }); deleting=null }) { Text("Rimuovi") } },dismissButton={ TextButton(onClick={ deleting=null }) { Text("Conserva") } }) }
}
@Composable private fun MissionNumberField(label:String,value:Int,tag:String,onChange:(Int)->Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(text,{ entered -> text=entered; entered.toIntOrNull()?.let(onChange) },Modifier.fillMaxWidth().testTag(tag),label={ Text(label) },keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=text.toIntOrNull()==null)
}
