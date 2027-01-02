package it.lumina.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*
import kotlin.math.*
import kotlinx.coroutines.delay

@Composable private fun NumberField(label:String,n:Int,change:(Int)->Unit) {
    OutlinedTextField(if(n==0) "" else n.toString(),{ input ->
        if(input.isEmpty()) change(0) else input.toIntOrNull()?.takeIf { it in 0..10000 }?.let(change)
    },Modifier.fillMaxWidth(),singleLine=true,label={ Text(label) },placeholder={ Text("0") },
        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Number))
}
@Composable internal fun EconomyPanel(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    var id by remember { mutableStateOf(data.profiles.firstOrNull()?.id) }
    val player=data.profiles.find { it.id==id } ?: data.profiles.firstOrNull() ?: return
    val current=LuminaJson.decodeFromString<Preferences>(player.settings).economy
    var e by remember(player.id,current) { mutableStateOf(current) }
    var rank by remember { mutableIntStateOf(0) }
    var edit by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Ribbon(data.profiles.map { it.name },data.profiles.indexOf(player)) { id=data.profiles[it].id }
        Text("Economia di ${player.name}",style=MaterialTheme.typography.headlineSmall)
        Text("Salva prima di cambiare profilo. Le ricompense già ricevute restano nel registro.")
        SettingToggle("Forzieri",e.treasures) { e=e.copy(treasures=it) }
        SettingToggle("Forgia",e.forging) { e=e.copy(forging=it) }
        SettingToggle("Forziere regalo per capitolo e avventura",e.gifts) { e=e.copy(gifts=it) }
        SettingToggle("Abilita i Boss previsti dal docente",e.encounters) { e=e.copy(encounters=it) }
        NumberField("Livello della seconda forma",e.evolution) { e=e.copy(evolution=it) }
        NumberField("Livello della terza forma",e.ancient) { e=e.copy(ancient=it) }
        Text("Forzieri · scegli una rarità")
        Ribbon(Treasury.rarity,rank) { rank=it }
        NumberField("Prezzo in cristalli",e.prices[rank]) { e=e.copy(prices=e.prices.toMutableList().apply { set(rank,it) }) }
        NumberField("Potenza base degli oggetti",e.power[rank]) { e=e.copy(power=e.power.toMutableList().apply { set(rank,it) }) }
        SettingToggle("Scegli i premi disponibili",edit) { edit=it }
        if(edit) Treasury.items.filter { it.rank==rank }.forEach { item ->
            SettingToggle(item.name,item.id !in e.hidden) { e=e.copy(hidden=if(it) e.hidden-item.id else e.hidden+item.id) }
        }
        NumberField("Forgia · costo per livello",e.forge) { e=e.copy(forge=it) }
        NumberField("Bonus Crescita del set da quattro",e.setBonus) { e=e.copy(setBonus=it) }
        Text("Cristalli per traguardo")
        NumberField("Tappa",e.unit) { e=e.copy(unit=it) }
        NumberField("Capitolo",e.chapter) { e=e.copy(chapter=it) }
        NumberField("Avventura",e.adventure) { e=e.copy(adventure=it) }
        NumberField("Ripasso",e.review) { e=e.copy(review=it) }
        NumberField("Errore superato",e.recovery) { e=e.copy(recovery=it) }
        NumberField("Carta ottenuta",e.award) { e=e.copy(award=it) }
        if(!e.valid()) Text("Livelli crescenti fra 2 e 1000. Potenza fra 1 e 1000.",color=MaterialTheme.colorScheme.error)
        MetalButton({ vm.action { vm.repository.economy(player.id,e) } },enabled=!busy && e.valid() && e!=current) { Text(if(e==current) "Impostazioni salvate" else "Salva economia") }
    }
}

@Composable internal fun RelicEditor(r:Relic?,change:(Relic?)->Unit) {
    SettingToggle("Reliquia di fine avventura",r!=null) { change(if(it) Relic("Reliquia del Regno") else null) }
    if(r!=null) {
        OutlinedTextField(r.title,{ change(r.copy(title=it)) },label={ Text("Nome reliquia") })
        OutlinedTextField(r.story,{ change(r.copy(story=it)) },label={ Text("Storia della reliquia") })
        Ribbon(Treasury.rarity,r.rank) { change(r.copy(rank=it)) }
        Ribbon(Treasury.stats,r.stat) { change(r.copy(stat=it)) }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            repeat(16) { i -> Artifact(i,Modifier.size(64.dp).clickable { change(r.copy(icon=i)) }.border(if(i==r.icon) 3.dp else 0.dp,Brass).padding(5.dp),"Illustrazione ${i+1}") }
        }
    }
}

@Composable internal fun MotionSettings(t:Theatre,save:(Theatre)->Unit) {
    LuminaCard(Modifier.fillMaxWidth()) {
        Text("Animazioni e atmosfera",style=MaterialTheme.typography.titleLarge)
        Ribbon(listOf("Essenziale","Bilanciata","Cinematografica","Ultra"),t.quality) { save(t.copy(quality=it)) }
        Text("Luce dei paesaggi")
        Ribbon(listOf("Automatica","Alba","Giorno","Tramonto","Notte"),t.sky) { save(t.copy(sky=it)) }
        Ribbon(listOf("Clima del Regno","Pioggia","Temporale","Neve","Nebbia","Aurora"),t.weather) { save(t.copy(weather=it)) }
        SettingToggle("Particelle e clima",t.particles) { save(t.copy(particles=it)) }
        SettingToggle("Sequenze animate",t.films) { save(t.copy(films=it)) }
        SettingToggle("Introduzione all’avvio",t.intro) { save(t.copy(intro=it)) }
        SettingToggle("Risparmio energetico",t.economyMode) { save(t.copy(economyMode=it)) }
    }
}
