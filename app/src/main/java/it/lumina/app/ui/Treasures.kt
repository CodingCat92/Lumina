package it.lumina.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*

@Composable internal fun Ribbon(options:List<String>,value:Int,onSelect:(Int)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i,name -> FilterChip(i==value,{ onSelect(i) },label={ Text(name) }) }
    }
}

private fun LazyGridScope.band(content:@Composable ColumnScope.()->Unit) {
    item(span={ GridItemSpan(maxLineSpan) }) {
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)
    }
}

@Composable internal fun Treasures(data:AppData,profile:ProfileRow,vm:LuminaViewModel,start:Int=0,embedded:Boolean=false) {
    val prefs=LocalLuminaPreferences.current
    val e=prefs.economy;val v=prefs.vault;val p=data.points(profile.id)
    var tab by rememberSaveable(profile.id) { mutableIntStateOf(start) }
    var slot by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var set by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var rank by remember(profile.id) { mutableIntStateOf(-1) }
    var focus by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var details by rememberSaveable(profile.id) { mutableIntStateOf(-1) }
    var receipt by rememberSaveable(profile.id) { mutableIntStateOf(-1) }
    var receiptLevel by rememberSaveable(profile.id) { mutableIntStateOf(1) }
    var confirm by remember(profile.id) { mutableStateOf<Pair<VaultAction,String>?>(null) }
    val busy by vm.busy.collectAsState()

    fun act(action:VaultAction) {
        vm.action {
            vm.repository.treasure(profile.id,action)
            // Only a committed purchase or upgrade can trigger the presentation.
            when(action) {
                is VaultAction.Pick -> { receiptLevel=1; receipt=action.id }
                is VaultAction.Upgrade -> { receiptLevel=action.level+1; receipt=action.id }
                else -> vm.audio.event(SoundEvent.SELECT)
            }
        }
    }
    val stars=remember(p,v,e) { StarPower(p,v,e) }
    fun simulate(action:VaultAction) {
        val after=stars.trial(action)
        val changes=Treasury.slots.indices.filter { stars.name(it)!=after.name(it) }.map {
            "${Treasury.slots[it]} · ${stars.name(it) ?: "Libero"} → ${after.name(it) ?: "Libero"}"
        }
        confirm=action to (changes+stars.comparison(after)).joinToString("\n")
    }
    fun inspect(item:Treasure) {
        details=item.id
        vm.audio.event(SoundEvent.PAGE)
    }
    fun askUpgrade(item:Treasure,n:Int) {
        val cost=e.forge*n
        details=-1
        confirm=VaultAction.Upgrade(item.id,n,cost) to
            "${item.name} · Livello ${n+1}\n${cost.crystalCount()} e ${n.fragmentCount()}.\nSaldo successivo · ${(p.crystals-cost).crystalCount()} e ${(v.ore-n).fragmentCount()}."
    }

    BackHandler(enabled=tab==0 && rank>=0 && details<0 && receipt<0 && confirm==null) { rank=-1 }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)) {
        if(!embedded) Ribbon(listOf("Forzieri","Inventario","Equipaggiamento","Forgia","Collezione"),tab) { tab=it;rank=-1 }
        Text("${p.crystals.crystalCount()}  ·  ${v.ore.fragmentCount()}  ·  ${v.owned.size}/${Treasury.items.size} oggetti",style=MaterialTheme.typography.titleMedium)
        key(tab,rank,slot,set) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val minCard=if(LocalDensity.current.fontScale>1.3f) 315.dp else 236.dp
                val count=((maxWidth+14.dp)/(minCard+14.dp)).toInt().coerceIn(1,if(tab==0) 3 else 4)
                LazyVerticalGrid(
                    columns=GridCells.Fixed(count), modifier=Modifier.fillMaxSize(),
                    contentPadding=PaddingValues(vertical=14.dp),
                    horizontalArrangement=Arrangement.spacedBy(14.dp),
                    verticalArrangement=Arrangement.spacedBy(14.dp)
                ) {
                    if(tab==0) {
                        if(!e.treasures) band { Text("Il docente ha disattivato i forzieri per il tuo profilo.") }
                        else if(rank<0) {
                            band {
                                SceneHeader("La Cripta dei Tesori","Guarda i premi e scegli il tuo preferito. I cristalli si spendono solo alla conferma.",ArtLibrary.setting("Rovine dimenticate"))
                            }
                            items(Treasury.chests.size) { i ->
                                val left=Treasury.items.count { it.rank==i && it.id !in v.owned && it.id !in e.hidden }
                                ChestCard(i,left,v.tickets.count { it==i },e.prices[i]) {
                                    rank=i
                                    vm.audio.event(SoundEvent.OPEN)
                                }
                            }
                        } else {
                            val price=if(rank in v.tickets) 0 else e.prices[rank]
                            band {
                                TextButton(onClick={ rank=-1 }) { Text("Tutti i forzieri") }
                                ChestBanner(rank,when {
                                    price-p.crystals==1 -> "Ti manca 1 cristallo. Puoi tornare più avanti."
                                    price>p.crystals -> "Ti mancano ${price-p.crystals} cristalli. Puoi tornare più avanti."
                                    rank in v.tickets -> "Hai un’apertura in regalo. Scegli un premio senza spendere cristalli."
                                    else -> "Scegli un solo premio. Costo totale · ${price.crystalCount()}"
                                })
                            }
                            items(v.options(e,rank),key={ it.id }) { item ->
                                GearCard(item,v,e,{ inspect(item) }) {
                                    MetalButton({ confirm=VaultAction.Pick(item.id,price) to "Ricevi ${item.name} per ${price.crystalCount()}. Saldo successivo · ${p.crystals-price}." },
                                        Modifier.fillMaxWidth(),enabled=!busy && price<=p.crystals) {
                                        Text(if(rank in v.tickets) "Usa apertura regalo" else "Scegli · ${price.crystalCount()}")
                                    }
                                }
                            }
                        }
                    } else if(tab==4) {
                        band {
                            SceneHeader("I dieci set","Due pezzi · +15 Intelligenza. Tre · +25 Concentrazione. Quattro · +${e.setBonus} Crescita e aura.",ArtLibrary.setting(SoundRouting.settings[set]))
                            Ribbon(SoundRouting.settings,set) { set=it }
                            Text("${v.worn.count { Treasury.items[it].collection==set }} pezzi indossati")
                        }
                        items(Treasury.items.filter { it.collection==set },key={ it.id }) { item ->
                            GearCard(item,v,e,{ inspect(item) }) {
                                Text(when(item.id) {
                                    in v.owned -> "Nella collezione"
                                    in e.hidden -> "Non disponibile"
                                    else -> "Da trovare · Forziere ${Treasury.chests[item.rank]}"
                                })
                            }
                        }
                    } else {
                        if(tab==3) band {
                            ForgeBanner()
                            if(!e.forging) Text("La Forgia è disattivata per questo profilo.")
                        }
                        if(tab==2) band {
                            Observatory(profile,p,data.rewards,busy=busy,commit=::act)
                            LuminaCard(Modifier.fillMaxWidth()) {
                                Text("Ottimizza l’equipaggiamento",style=MaterialTheme.typography.titleLarge)
                                Ribbon(listOf("Potere")+Treasury.stats,focus) { focus=it }
                                OutlinedButton({ simulate(VaultAction.Auto(focus-1)) },enabled=!busy && (v.owned.isNotEmpty() || v.relics.isNotEmpty())) { Text("Equipaggia automaticamente") }
                            }
                        }
                        if(tab!=3) v.relics.forEach { (id,relic) -> band {
                            LuminaCard {
                                Artifact(relic.icon,Modifier.size(80.dp))
                                Text(relic.title,style=MaterialTheme.typography.titleLarge); Text(relic.story)
                                Text("Reliquia · +${e.power[relic.rank]} ${Treasury.stats[relic.stat]}")
                                OutlinedButton({ simulate(VaultAction.Link(if(v.relicKey==id) null else id)) },enabled=!busy) { Text(if(v.relicKey==id) "Rimuovi reliquia" else "Usa reliquia") }
                            }
                        } }
                        band { Ribbon(listOf("Tutti")+Treasury.slots,slot) { slot=it } }
                        val entries=Treasury.items.filter { it.id in v.owned && (slot==0 || it.slot==slot-1) && (tab!=2 || it.id in v.worn) }
                        if(entries.isEmpty()) band { Text(if(tab==2) "Seleziona un oggetto nell’inventario per indossarlo." else "Nessun oggetto in questa categoria.") }
                        items(entries,key={ it.id }) { item ->
                            val id=item.id
                            GearCard(item,v,e,{ inspect(item) }) {
                                if(tab==3) {
                                    UpgradeControl(item,v,e,p.crystals,busy) { askUpgrade(item,it) }
                                } else {
                                    val action=VaultAction.Wear(id)
                                    val after=stars.trial(action).totals;val before=stars.totals
                                    Text(Treasury.stats.indices.filter { after[it]!=before[it] }.joinToString(" · ") { "${Treasury.stats[it]} ${before[it]} → ${after[it]}" })
                                    OutlinedButton({ if(item.slot in stars.slots && id !in v.worn) simulate(action) else act(action) },Modifier.fillMaxWidth(),enabled=!busy) { Text(if(id in v.worn) "Rimuovi" else "Indossa") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Treasury.items.getOrNull(details)?.let { item ->
        TreasureShowcase(item,v,e,p.crystals,busy,onUpgrade={ askUpgrade(item,it) },onDismiss={ details=-1 })
    }
    confirm?.let { (a,label) ->
        ManuscriptDialog(onDismissRequest={ confirm=null },title={ Text("Confermi la scelta?") },text={ Text(label,Modifier.verticalScroll(rememberScrollState())) },
            confirmButton={ TextButton({ confirm=null;act(a) },enabled=!busy) { Text("Conferma") } },
            dismissButton={ TextButton({ confirm=null }) { Text("Annulla") } })
    }
    Treasury.items.getOrNull(receipt)?.let { item ->
        RewardFilm(item,receiptLevel,e) {
            receipt=-1
            if(!embedded) tab=1
            slot=0
            rank=-1
        }
    }
}

@Composable private fun ChestCard(rank:Int,left:Int,gifts:Int,cost:Int,show:()->Unit) {
    FramedCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Night),contentAlignment=Alignment.Center) {
            CinematicArt(chestArt(rank),Modifier.matchParentSize())
            TreasureLight(rank,Modifier.matchParentSize())
        }
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("Forziere ${Treasury.chests[rank]}",style=MaterialTheme.typography.titleLarge,minLines=2)
            Text("${Treasury.rarity[rank]} · ${left.quantity("disponibile", "disponibili")}")
            Text(when(gifts) {
                0 -> cost.crystalCount()
                1 -> "Un’apertura in regalo"
                else -> "$gifts aperture in regalo"
            },style=MaterialTheme.typography.titleMedium)
            MetalButton(show,Modifier.fillMaxWidth(),enabled=left>0) { Text("Mostra premi") }
        }
    }
}

@Composable private fun ChestBanner(rank:Int,subtitle:String) {
    val prefs=LocalLuminaPreferences.current
    if(prefs.focus || prefs.highContrast) { SectionTitle("Forziere ${Treasury.chests[rank]}",subtitle); return }
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Night)) {
        CinematicArt(ArtLibrary.setting("Rovine dimenticate"),Modifier.matchParentSize())
        Spacer(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Night,Night.copy(alpha=.78f)))))
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(116.dp).clip(RoundedCornerShape(14.dp))) {
                CinematicArt(chestArt(rank),Modifier.matchParentSize())
                TreasureLight(rank,Modifier.matchParentSize())
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text("Forziere ${Treasury.chests[rank]}",style=MaterialTheme.typography.headlineMedium,color=Gold)
                Text(subtitle,color=Parchment)
            }
        }
    }
}

@Composable private fun GearCard(item:Treasure,v:Vault,e:Economy,inspect:()->Unit,buttons:@Composable ()->Unit) {
    val n=v.owned[item.id]?:1
    FramedCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Night)
            .clickable(onClickLabel="Esamina ${item.name}",onClick=inspect),contentAlignment=Alignment.Center) {
            CinematicArt(treasureArt(item),Modifier.matchParentSize(),item.name,fit=true)
            TreasureLight(item.rank,Modifier.matchParentSize(),item.collection)
        }
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(item.name,style=MaterialTheme.typography.titleLarge,minLines=2)
            Text("${Treasury.rarity[item.rank]} · ${Treasury.slots[item.slot]} · Livello $n")
            Text("+${item.bonus(e,n)} ${Treasury.stats[item.stat]}",style=MaterialTheme.typography.titleMedium)
            TextButton(onClick=inspect) { Text("Esamina") }
            buttons()
        }
    }
}

@Composable internal fun UpgradeControl(item:Treasure,v:Vault,e:Economy,crystals:Int,busy:Boolean,ask:(Int)->Unit) {
    val n=v.owned[item.id] ?: return
    if(n>=5) { Text("Livello massimo"); return }
    val cost=e.forge*n
    Text("Livello ${n+1} · +${item.bonus(e,n+1)} ${Treasury.stats[item.stat]} · ${cost.crystalCount()} e ${n.fragmentCount()}")
    OutlinedButton({ ask(n) },enabled=e.forging && !busy && v.ore>=n && crystals>=cost) { Text("Potenzia") }
}
