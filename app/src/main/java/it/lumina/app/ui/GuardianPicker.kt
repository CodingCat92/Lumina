package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.lumina.app.data.ProfileRow
import it.lumina.domain.Guardian

@Composable fun GuardianPicker(profile:ProfileRow,onChoose:(Guardian)->Unit,onClose:()->Unit) {
    ManuscriptDialog(onDismissRequest=onClose,title={ Text("Scegli il tuo Custode") },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Livello, XP, cristalli, progressi e risposte rimangono tuoi. Tutti i Custodi hanno le stesse opportunità. Il nome personalizzato viene conservato.")
            Guardian.entries.forEach { guardian -> OutlinedButton(onClick={ onChoose(guardian) },modifier=Modifier.fillMaxWidth(),enabled=profile.guardian!=guardian.name) {
                GuardianArt(guardian,Modifier.size(64.dp)); Text(guardian.title+" · "+guardian.creature,Modifier.weight(1f))
            } }
        }
    },confirmButton={ TextButton(onClick=onClose) { Text("Torna al percorso") } })
}
