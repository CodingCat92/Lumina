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

@Composable internal fun Ribbon(options:List<String>,value:Int,onSelect:(Int)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i,name -> FilterChip(i==value,{ onSelect(i) },label={ Text(name) }) }
    }
}

@Composable internal fun Treasures(data:AppData,profile:ProfileRow,vm:LuminaViewModel,start:Int=0,embedded:Boolean=false) {
    val prefs=LocalLuminaPreferences.current
    val e=prefs.economy;val v=prefs.vault;val p=data.points(profile.id)
    var tab by rememberSaveable(profile.id) { mutableIntStateOf(start) }
    var slot by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var set by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var rank by remember(profile.id) { mutableIntStateOf(-1) }
    var focus by rememberSaveable { mutableIntStateOf(0) }
    var opened by remember(profile.id) { mutableStateOf<Treasure?>(null) }
    var confirm by remember(profile.id) { mutableStateOf<Pair<VaultAction,String>?>(null) }
    val busy by vm.busy.collectAsState()
    fun act(action:VaultAction) {
        vm.action {
            vm.repository.treasure(profile.id,action)
            if(action is VaultAction.Pick || action is VaultAction.Upgrade) {
                val id=if(action is VaultAction.Pick) action.id else (action as VaultAction.Upgrade).id
                opened=Treasury.items[id]
                vm.audio.event(if(action is VaultAction.Pick) SoundEvent.CHEST else SoundEvent.FORGE,3)
            } else vm.audio.event(SoundEvent.SELECT)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)) {
        if(!embedded) Ribbon(listOf("Forzieri","Inventario","Equipaggiamento","Forgia","Collezione"),tab) { tab=it;rank=-1 }
        Text("${p.crystals} cristalli  ·  ${v.ore} frammenti  ·  ${v.owned.size}/120 oggetti",style=MaterialTheme.typography.titleMedium)
        key(tab,rank) {
            LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(tab==0) {
                    if(!e.treasures) item { Text("Il docente ha disattivato i forzieri per il tuo profilo.") }
                    else if(rank<0) {
                        item { SceneHeader("La Cripta dei Tesori","Apri un forziere per vedere i premi. Spendi solo quando confermi la scelta.",ArtLibrary.setting("Rovine dimenticate")) }
                        items(6) { i ->
                            val left=Treasury.items.count { it.rank==i && it.id !in v.owned && it.id !in e.hidden }
                            LuminaCard(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    CinematicArt(ArtLibrary.crypt(i),Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)))
                                    Column(Modifier.weight(1f).padding(start=12.dp)) {
                                        Text("Forziere ${Treasury.chests[i]}",style=MaterialTheme.typography.titleLarge)
                                        Text("${Treasury.rarity[i]} · $left disponibili")
                                        Text(if(i in v.tickets) "${v.tickets.count { it==i }} aperture in regalo" else "${e.prices[i]} cristalli")
                                        OutlinedButton(onClick={ rank=i;vm.audio.event(SoundEvent.OPEN) },enabled=left>0) { Text("Mostra premi") }
                                    }
                                }
                            }
                        }
                    } else {
                        val price=if(rank in v.tickets) 0 else e.prices[rank]
                        item {
                            TextButton(onClick={ rank=-1 }) { Text("Tutti i forzieri") }
                            Box(Modifier.fillMaxWidth().height(204.dp).background(Night,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center) {
                                Magic(tones[rank],rank,Modifier.matchParentSize())
                                CinematicArt(ArtLibrary.crypt(rank),Modifier.size(184.dp).clip(RoundedCornerShape(18.dp)))
                            }
                            Text(if(price>p.crystals) "Ti mancano ${price-p.crystals} cristalli. Puoi tornare più avanti." else "Scegli un solo premio. Costo totale · $price cristalli")
                        }
                        items(v.options(e,rank),key={ it.id }) { item ->
                            GearCard(item,v,e) {
                                MetalButton({ confirm=VaultAction.Pick(item.id,price) to "Ricevi ${item.name} per $price cristalli. Saldo successivo · ${p.crystals-price}." },enabled=!busy && price<=p.crystals) {
                                    Text(if(rank in v.tickets) "Usa apertura regalo" else "Scegli · $price cristalli")
                                }
                            }
                        }
                    }
                } else if(tab==4) {
                    item {
                        SceneHeader("I dieci set","Due pezzi · +15 Intelligenza. Tre · +25 Concentrazione. Quattro · +${e.setBonus} Crescita e aura.",ArtLibrary.setting(SoundRouting.settings[set]))
                        Ribbon(SoundRouting.settings,set) { set=it }
                        Text("${v.worn.count { Treasury.items[it].collection==set }} pezzi indossati")
                    }
                    items(Treasury.items.filter { it.collection==set }) { item ->
                        GearCard(item,v,e) { Text(if(item.id in v.owned) "Nella collezione" else "Da trovare · Forziere ${Treasury.chests[item.rank]}") }
                    }
                } else {
                    if(tab==3) item {
                        SceneHeader("La Forgia","Una nuova tappa dona due frammenti. Il ripasso programmato ne dona uno. Il potenziamento è garantito.",ArtLibrary.setting("Terre di fuoco"))
                        if(!e.forging) Text("La Forgia è disattivata per questo profilo.")
                    }
                    if(tab==2) item {
                        LuminaCard(Modifier.fillMaxWidth()) {
                            Text("Potere del Custode · ${p.xp+v.stats(e).sum()}",style=MaterialTheme.typography.titleLarge)
                            Treasury.slots.forEachIndexed { i,name ->
                                val worn=v.worn.map { Treasury.items[it] }.find { it.slot==i }?.name ?: if(i==5) v.relics[v.relicKey]?.title else null
                                Text("$name · ${worn ?: "Libero"}")
                            }
                            Ribbon(listOf("Potere")+Treasury.stats,focus) { focus=it }
                            OutlinedButton({ act(VaultAction.Auto(focus-1)) },enabled=!busy && (v.owned.isNotEmpty() || v.relics.isNotEmpty())) { Text("Equipaggia automaticamente") }
                        }
                    }
                    if(tab!=3) v.relics.forEach { (id,relic) -> item {
                        LuminaCard {
                            Artifact(relic.icon,Modifier.size(80.dp))
                            Text(relic.title,style=MaterialTheme.typography.titleLarge); Text(relic.story)
                            Text("Reliquia · +${e.power[relic.rank]} ${Treasury.stats[relic.stat]}")
                            OutlinedButton({ act(VaultAction.Link(if(v.relicKey==id) null else id)) },enabled=!busy) { Text(if(v.relicKey==id) "Rimuovi reliquia" else "Usa reliquia") }
                        }
                    } }
                    item { Ribbon(listOf("Tutti")+Treasury.slots,slot) { slot=it } }
                    val items=Treasury.items.filter { it.id in v.owned && (slot==0 || it.slot==slot-1) && (tab!=2 || it.id in v.worn) }
                    if(items.isEmpty()) item { Text(if(tab==2) "Seleziona un oggetto nell’inventario per indossarlo." else "Nessun oggetto in questa categoria.") }
                    items(items,key={ it.id }) { item ->
                        val id=item.id;val n=v.owned.getValue(id)
                        GearCard(item,v,e) {
                            if(tab==3) {
                                if(n==5) Text("Livello massimo")
                                else {
                                    val cost=e.forge*n
                                    val label="Livello ${n+1} · +${item.bonus(e,n+1)} ${Treasury.stats[item.stat]} · $cost cristalli e $n frammenti"
                                    Text(label)
                                    OutlinedButton({ confirm=VaultAction.Upgrade(id,n,cost) to "${item.name}\n$label" },enabled=e.forging && !busy && v.ore>=n && p.crystals>=cost) { Text("Potenzia") }
                                }
                            } else {
                                val after=v.wear(id).stats(e);val before=v.stats(e)
                                Text(Treasury.stats.indices.filter { after[it]!=before[it] }.joinToString(" · ") { "${Treasury.stats[it]} ${before[it]} → ${after[it]}" })
                                OutlinedButton({ act(VaultAction.Wear(id)) },enabled=!busy) { Text(if(id in v.worn) "Rimuovi" else "Indossa") }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { (a,label) ->
        AlertDialog(onDismissRequest={ confirm=null },title={ Text("Confermi la scelta?") },text={ Text(label) },
            confirmButton={ TextButton({ confirm=null;act(a) },enabled=!busy) { Text("Conferma") } },
            dismissButton={ TextButton({ confirm=null }) { Text("Annulla") } })
    }
    opened?.let { item ->
        RewardFilm(item,tab==3) { opened=null; tab=1;slot=0;rank=-1 }
    }
}
@Composable private fun GearCard(item:Treasure,v:Vault,e:Economy,buttons:@Composable ()->Unit) {
    val n=v.owned[item.id]?:1
    LuminaCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            RuneIcon(item)
            Column(Modifier.weight(1f)) {
                Text(item.name,style=MaterialTheme.typography.titleLarge)
                Text("${Treasury.rarity[item.rank]} · ${Treasury.slots[item.slot]} · Livello $n")
                Text("+${item.bonus(e,n)} ${Treasury.stats[item.stat]} · ${SoundRouting.settings[item.collection]}")
            }
        }
        Text(Treasury.lore[item.collection]); buttons()
    }
}
@Composable private fun RewardFilm(item:Treasure,forged:Boolean,done:()->Unit) {
    val p=LocalLuminaPreferences.current
    val film=p.animate && p.theatre.films
    // A single timeline starts closed. The lock releases before the first notes of the motif.
    val timeline=remember(item.id,film) { Animatable(if(film) 0f else 2100f) }
    LaunchedEffect(timeline) { if(film) timeline.animateTo(2100f,tween(2100,easing=LinearEasing)) }
    Dialog(onDismissRequest=done) {
        Column(Modifier.background(Night,RoundedCornerShape(20.dp)).padding(18.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(if(forged) "Artefatto potenziato" else "Tesoro ottenuto",color=Gold,style=MaterialTheme.typography.titleLarge)
            Box(Modifier.fillMaxWidth().height(254.dp),contentAlignment=Alignment.Center) {
                Magic(tones[item.rank],item.rank,Modifier.matchParentSize())
                if(!forged) Coffer(item.rank,Modifier.size(190.dp).offset(y=34.dp)) {
                    FastOutSlowInEasing.transform(((timeline.value-240f)/690f).coerceIn(0f,1f))
                }
                else { Ambient(4,Modifier.matchParentSize()); ForgeStroke(Modifier.matchParentSize()) }
                Box(Modifier.graphicsLayer {
                    val rise=FastOutSlowInEasing.transform(((timeline.value-570f)/1530f).coerceIn(0f,1f))
                    alpha=rise
                    translationY=-rise*64.dp.toPx()
                    rotationY=360*rise
                    scaleX=.3f+rise
                    scaleY=scaleX
                }) { RuneIcon(item) }
            }
            Text(item.name,color=Parchment,style=MaterialTheme.typography.titleMedium)
            OutlinedButton(done) { Text("Vai all’inventario",color=Gold) }
        }
    }
}
