package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.lumina.app.data.*

@Composable fun ResetPanel(data:AppData,vm:LuminaViewModel,busy:Boolean,onBackup:()->Unit) {
    var confirmation by remember { mutableStateOf<Pair<String,()->Unit>?>(null) }
    var factory by remember { mutableStateOf(false) }
    var guardian by remember { mutableStateOf<ProfileRow?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Ricomincia o elimina dati",style=MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick=onBackup) { Text("Esporta prima un backup") }
        Text("Ricominciare un percorso conserva i premi già guadagnati e impedisce di riceverli due volte. Azzera profilo elimina anche premi e diario. Le eliminazioni sono definitive.")
        data.profiles.forEach { p -> LuminaCard(Modifier.fillMaxWidth()) {
            Text(p.name,style=MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick={ guardian=p },enabled=!busy) { Text("Cambia Custode di ${p.name}") }
            OutlinedButton(onClick={ confirmation="Azzerare ${p.name}? Tutti i progressi, le risposte, i premi e il diario saranno eliminati. Restano percorsi, assegnazioni, accessibilità e PIN." to { vm.resetProfile(p.id) } },enabled=!busy) { Text("Azzera il profilo") }
            data.assignments.filter { it.profileId==p.id }.forEach { assignment ->
                val title=data.adventures.find { it.id==assignment.adventureId }?.title.orEmpty()
                TextButton(onClick={ confirmation="Ricominciare $title per ${p.name}? Saranno eliminate risposte, sessioni e avanzamento di questo percorso. I premi restano e non saranno duplicati." to { vm.action { vm.repository.resetCourse(p.id,assignment.adventureId) } } },enabled=!busy) { Text("Ricomincia: $title") }
            }
        } }
        data.adventures.forEach { a -> OutlinedButton(onClick={ confirmation="Eliminare definitivamente ${a.title}? Verranno eliminati contenuti, versioni, assegnazioni, risposte e progressi collegati di tutti i profili. I premi già ottenuti restano. Esporta prima un backup." to { vm.action { vm.repository.deleteCourse(a.id) } } },enabled=!busy) { Text("Elimina percorso: ${a.title}") } }
        MetalButton(onClick={ factory=true },enabled=!busy) { Text("Ripristina tutta l’app") }
    }
    guardian?.let { p -> GuardianPicker(p,{ g -> vm.action { vm.repository.changeGuardian(p.id,g); guardian=null } },{ guardian=null }) }
    confirmation?.let { (message,operation) -> ManuscriptDialog(onDismissRequest={ confirmation=null },title={ Text("Conferma eliminazione") },text={ Text(message) },confirmButton={ TextButton(onClick={ operation(); confirmation=null },enabled=!busy) { Text("Confermo") } },dismissButton={ TextButton(onClick={ confirmation=null }) { Text("Annulla") } }) }
    if(factory) {
        var pin by remember { mutableStateOf("") }; var acknowledged by remember { mutableStateOf(false) }
        ManuscriptDialog(onDismissRequest={ factory=false },title={ Text("Ripristino completo") },text={ Column {
            Text("Tutti i dati locali, i contenuti, i profili e il PIN saranno cancellati. Android chiuderà Lumina: riaprila per configurarla da zero. I backup già esportati restano nella destinazione scelta.")
            TextButton(onClick={ factory=false; onBackup() }) { Text("Prima voglio un backup") }
            SettingToggle("Confermo la cancellazione di tutti i dati",acknowledged) { acknowledged=it }
            PinField("PIN docente corrente",pin,{ pin=it })
        } },confirmButton={ TextButton(onClick={ val entered=pin; pin=""; vm.factoryReset(entered) },enabled=acknowledged && pin.length==6 && !busy) { Text("Cancella tutto") } },dismissButton={ TextButton(onClick={ factory=false }) { Text("Annulla") } })
    }
}
