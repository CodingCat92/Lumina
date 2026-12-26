package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import it.lumina.app.data.ProfileRow
import it.lumina.app.data.RewardRow
import it.lumina.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val day=DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Two ways to navigate the same stars. Text mode retains all actions, including previews. */
@Composable internal fun Observatory(
    profile:ProfileRow,points:Points,rewards:List<RewardRow>,latest:Long?=null,
    busy:Boolean=false,commit:(VaultAction)->Unit
) {
    val p=LocalLuminaPreferences.current
    val sound=LocalLuminaAudio.current
    val guardian=Guardian.valueOf(profile.guardian)
    val level=Progression.level(points.xp)
    val stage=p.vault.visible(p.economy,level.number)
    val m=remember(points,p.vault,p.economy) { StarPower(points,p.vault,p.economy) }
    val recent=remember(rewards,profile.id) {
        rewards.asSequence().filter { it.profileId==profile.id && it.parts().any { n->n>0 } }
            .maxByOrNull { it.at }?.parts()?.let { parts -> parts.indices.maxBy { parts[it] }+1 }
    }
    var selected by rememberSaveable(profile.id,latest) { mutableIntStateOf(if(latest==null) -1 else recent ?: 0) }
    var figure by rememberSaveable(profile.id) { mutableStateOf(false) }
    var text by rememberSaveable(profile.id) { mutableStateOf(false) }
    var pending by remember(m) { mutableStateOf<VaultAction?>(null) }
    val active=if(selected>=5 && selected-5 !in m.slots) 0 else selected
    fun select(index:Int) {
        sound?.event(SoundEvent.SELECT)
        selected=index
    }
    if(figure) ConstellationFigure(guardian,stage) { figure=false }
    pending?.let { action ->
        val after=remember(m,action) { m.trial(action) }
        ManuscriptDialog(onDismissRequest={ pending=null },title={ Text("Anteprima del potere") },
            text={ Text(m.comparison(after),Modifier.verticalScroll(rememberScrollState())) },
            confirmButton={ TextButton({
                pending=null
                selected=0
                commit(action)
            },enabled=!busy) { Text("Conferma") } },
            dismissButton={ TextButton({ pending=null }) { Text("Annulla") } })
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width=maxWidth
        val fontScale=LocalDensity.current.fontScale
        val simple=p.focus || p.highContrast || fontScale>1.22f || width<360.dp
        val list=simple || text
        val wide=width>=860.dp && !list
        val height=(width*.57f).coerceIn(470.dp,640.dp)
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("La costellazione di ${profile.guardianName} · Livello ${level.number}",style=MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                if(!simple) {
                    OutlinedButton({ figure=true }) { Text("Figura celeste") }
                    OutlinedButton({ text=!text }) { Text(if(text) "Torna al cielo" else "Vista testuale") }
                }
                if(recent!=null) OutlinedButton({ select(recent) }) { Text("Ultima crescita") }
                if(active!=-1) TextButton({ select(-1) }) { Text("Vista completa") }
            }
            @Composable fun detail() {
                key(active) {
                    // In portrait and text mode a selected star may be far from its
                    // details. Reveal the heading, without jumping to the card's end.
                    val heading=remember { BringIntoViewRequester() }
                    LaunchedEffect(heading,wide) {
                        if(!wide) {
                            withFrameNanos { }
                            heading.bringIntoView()
                        }
                    }
                    LuminaCard(Modifier.fillMaxWidth()) {
                        Column(if(wide) Modifier.heightIn(max=height-44.dp).verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
                            verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            StarDetail(active,m,rewards,profile.id,heading,::select) { pending=it }
                            TextButton({ select(-1) }) { Text("Chiudi dettaglio") }
                        }
                    }
                }
            }
            if(list) {
                if(active!=-1) detail()
                LuminaCard(Modifier.fillMaxWidth()) {
                    TextButton({ select(0) }) { Text("Potere del Custode · ${m.power}") }
                    elements.forEachIndexed { i,e ->
                        OutlinedButton({ select(i+1) },Modifier.fillMaxWidth()) {
                            Text("${e.direction} · ${e.name}\n${e.quality} · ${m.base[i]} + ${m.bonus[i]} = ${m.totals[i]}")
                        }
                    }
                    Treasury.slots.forEachIndexed { i,label ->
                        if(i in m.slots) TextButton({ select(i+5) }) { Text("$label · ${m.name(i)}") }
                        else Text("$label · Libero")
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    StarChart(m,guardian,stage,active,Modifier.weight(1f).height(height).clip(MaterialTheme.shapes.large),::select)
                    if(wide && active!=-1) Box(Modifier.width(326.dp)) { detail() }
                }
                if(!wide && active!=-1) detail()
                if(active==-1) Text("Tocca il Custode, un elemento o un oggetto per scoprirne i legami.")
            }
            Text("${points.xp} XP complessivi · ${points.crystals.crystalCount()} · ${level.current} / ${level.next} XP verso il prossimo livello")
            LinearProgressIndicator(progress={ level.current.toFloat()/level.next },modifier=Modifier.fillMaxWidth())
            Text("Il potere misura le qualità del Custode. I bonus degli oggetti non cambiano i tuoi XP o la padronanza dei concetti.",
                style=MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable private fun StarDetail(
    index:Int,m:StarPower,rewards:List<RewardRow>,owner:String,request:BringIntoViewRequester,select:(Int)->Unit,preview:(VaultAction)->Unit
) {
    val heading=Modifier.bringIntoViewRequester(request).testTag("star-detail")
    val title=MaterialTheme.typography.titleLarge
    val prefs=LocalLuminaPreferences.current
    when(index) {
        0 -> {
            Text("Potere del Custode · ${m.power}",heading,style=title)
            Text("${m.points.xp} XP + ${m.bonus.sum()} punti equipaggiamento")
            elements.forEachIndexed { i,e ->
                OutlinedButton({ select(i+1) },Modifier.fillMaxWidth()) {
                    Text("${e.quality}\n${m.base[i]} + ${m.bonus[i]} = ${m.totals[i]}")
                }
            }
            Text("Equipaggiamento · ${m.slots.size} / ${Treasury.slots.size}")
            Treasury.slots.forEachIndexed { i,label ->
                if(i in m.slots) TextButton({ select(i+5) }) { Text("$label · ${m.name(i)}") }
                else Text("$label · Libero")
            }
        }
        in 1..4 -> {
            val i=index-1
            val e=elements[i]
            Text("${e.direction} · ${e.name}",heading,style=title)
            Text(e.quality,style=MaterialTheme.typography.titleMedium)
            Text("${m.base[i]} + ${m.bonus[i]} = ${m.totals[i]} punti")
            Text(e.story)
            LinearProgressIndicator(progress={ (m.base[i]%100)/100f },modifier=Modifier.fillMaxWidth())
            Text("Prossimo traguardo · ${m.base[i]/100*100+100} punti base")
            for(slot in m.slots) {
                val direct=m.direct(slot) ?: continue
                if(direct.first==i) TextButton({ select(5+slot) }) {
                    Text("${m.name(slot)} · +${direct.second}")
                }
            }
            for((group,items) in m.groups) {
                val gain=m.setBonuses(group)[i] ?: continue
                Text("Set · ${SoundRouting.settings[group]} · +$gain")
                items.forEach { item -> TextButton({ select(item.slot+5) }) { Text(item.name) } }
            }
            val events=remember(rewards,owner,i) { growthStars(rewards,owner,i) }
            Text("Stelle della crescita",style=MaterialTheme.typography.titleMedium)
            if(events.isEmpty()) Text("Qui appariranno i tuoi primi progressi.")
            var first by remember(events) { mutableIntStateOf(0) }
            events.asSequence().drop(first).take(4).forEach {
                val date=Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).format(day)
                Text("$date · ${it.event}\n+${it.gain} · Totale ${it.total}",style=MaterialTheme.typography.bodyMedium)
            }
            if(first>0) TextButton({ first-=4 }) { Text("Più recenti") }
            if(first+4<events.size) TextButton({ first+=4 }) { Text("Precedenti") }
            TextButton({ select(0) }) { Text("Torna al Custode") }
        }
        else -> {
            val slot=index-5
            val piece=m.pieces[slot]
            val direct=m.direct(slot) ?: return
            Text(m.name(slot).orEmpty(),heading,style=title)
            if(!prefs.focus && !prefs.highContrast) m.slotArt(slot)?.let {
                CinematicArt(it,Modifier.size(116.dp).clip(MaterialTheme.shapes.medium))
            }
            if(piece!=null) {
                Text("${Treasury.slots[slot]} · ${Treasury.rarity[piece.rank]} · Livello ${m.vault.owned[piece.id]}")
                Text(Treasury.lore[piece.collection])
            } else Text(m.relic?.story.orEmpty())
            OutlinedButton({ select(direct.first+1) }) { Text("${elements[direct.first].quality} · +${direct.second}") }
            if(piece!=null) {
                Text("Set · ${SoundRouting.settings[piece.collection]} · ${m.groups[piece.collection]?.size} pezzi")
                m.setBonuses(piece.collection).forEach { (stat,gain) ->
                    TextButton({ select(stat+1) }) { Text("Bonus condiviso · ${elements[stat].quality} +$gain") }
                }
                m.groups.getValue(piece.collection).filter { it!=piece }.forEach {
                    TextButton({ select(it.slot+5) }) { Text(it.name) }
                }
            }
            OutlinedButton({ preview(if(piece!=null) VaultAction.Wear(piece.id) else VaultAction.Link(null)) }) {
                Text("Simula rimozione")
            }
            TextButton({ select(0) }) { Text("Torna al Custode") }
        }
    }
}
