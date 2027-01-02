package it.lumina.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*

private enum class Placement(val title: String) {
    ADVENTURE("Finale dell’avventura"), CHAPTER("Finale di capitolo"), UNIT("Tappa a scelta")
}

private fun Adventure.withBoss(place: Placement, chapterId: String?, unitId: String?, value: EncounterConfig?) =
    when (place) {
        Placement.ADVENTURE -> copy(encounter=value)
        Placement.CHAPTER -> copy(chapters=chapters.map { if(it.id==chapterId) it.copy(encounter=value) else it })
        Placement.UNIT -> copy(chapters=chapters.map { c ->
            if (c.id != chapterId) c else c.copy(units=c.units.map { if(it.id==unitId) it.copy(encounter=value) else it })
        })
    }

private fun Adventure.clearBosses() = copy(encounter=null,chapters=chapters.map { c ->
    c.copy(encounter=null,units=c.units.map { it.copy(encounter=null) })
})

@Composable
internal fun BossEditor(draft: Adventure, selectedUnitId: String?, save: (Adventure) -> Unit, dismiss: () -> Unit) {
    // All changes, including "clear all", are local until the teacher saves the draft.
    var course by remember(draft) { mutableStateOf(draft) }
    var chapterId by remember(draft,selectedUnitId) {
        mutableStateOf(draft.chapters.find { c -> c.units.any { it.id==selectedUnitId } }?.id ?: draft.chapters.firstOrNull()?.id)
    }
    var unitId by remember(draft,selectedUnitId) { mutableStateOf(selectedUnitId) }
    val chapter = course.chapters.find { it.id == chapterId }
    val unit = chapter?.units?.find { it.id == unitId } ?: chapter?.units?.firstOrNull()
    val finalUnit = course.chapters.lastOrNull()?.units?.lastOrNull()
    var place by remember(draft,selectedUnitId) {
        mutableStateOf(when {
            selectedUnitId == null || (selectedUnitId == finalUnit?.id && draft.encounter != null) -> Placement.ADVENTURE
            selectedUnitId == chapter?.units?.lastOrNull()?.id && chapter?.encounter != null -> Placement.CHAPTER
            else -> Placement.UNIT
        })
    }
    var confirmClear by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val target = when(place) {
        Placement.ADVENTURE -> finalUnit
        Placement.CHAPTER -> chapter?.units?.lastOrNull()
        Placement.UNIT -> unit
    }
    val config = when(place) {
        Placement.ADVENTURE -> course.encounter
        Placement.CHAPTER -> chapter?.encounter
        Placement.UNIT -> unit?.encounter
    }
    val available = when(place) {
        Placement.ADVENTURE -> true
        Placement.CHAPTER -> chapter != null
        Placement.UNIT -> unit != null
    }
    fun assign(value: EncounterConfig?) {
        course = course.withBoss(place,chapterId,unit?.id,value)
    }
    val total = course.chapters.sumOf { c ->
        c.units.count { it.encounter != null } + if (c.encounter != null) 1 else 0
    } + if (course.encounter != null) 1 else 0
    Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.safeDrawingPadding().padding(10.dp).widthIn(max=1110.dp).fillMaxSize()
            .testTag("boss-editor"),shape=PaperShape) {
            Column(Modifier.manuscript().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wide = maxWidth >= 740.dp*LocalDensity.current.fontScale
                    val form: @Composable () -> Unit = {
                        SectionTitle("Sfide con i boss",total.quantity("sfida impostata","sfide impostate"))
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Placement.entries.forEach { option ->
                                FilterChip(selected=place==option,onClick={ place=option; picking=false },
                                    label={ Text(option.title) },modifier=Modifier.testTag("boss-place-${option.name}"))
                            }
                        }
                        if (place != Placement.ADVENTURE) {
                            ScopeMenu("Capitolo",course.chapters.map { it.title to it.encounter },
                                course.chapters.indexOf(chapter)) { i ->
                                chapterId = course.chapters[i].id
                                unitId = course.chapters[i].units.firstOrNull()?.id
                            }
                        }
                        if (place == Placement.UNIT) {
                            val units = chapter?.units.orEmpty()
                            ScopeMenu("Tappa",units.map { it.title to it.encounter },units.indexOf(unit)) { i ->
                                unitId = units[i].id
                            }
                        }
                        if (available) {
                            val current = config?.boss?.let { bestiary.getOrNull(it) }
                            if (current != null) BossSummary(config.boss)
                            else Text("Nessun boss assegnato qui.",style=MaterialTheme.typography.titleMedium)
                            if (!wide) {
                                OutlinedButton(onClick={ picking=!picking },modifier=Modifier.fillMaxWidth()) {
                                    Text(if (picking) "Chiudi elenco" else if(current==null) "Scegli un boss" else "Cambia boss")
                                }
                                if (picking) BossGallery(bestiary.indices.toList(),config?.boss) { i ->
                                    assign(config?.copy(boss=i) ?: EncounterConfig(i))
                                    picking=false
                                }
                            }
                            if (config != null) {
                                TextButton(onClick={ assign(null) },modifier=Modifier.testTag("boss-none")) {
                                    Text("Nessun boss · rimuovi questa sfida")
                                }
                            }
                            EffectivePreview(course,target,place)
                            if (config != null) BossOptions(config,::assign)
                        }
                        HorizontalDivider()
                        Text("Il finale dell’avventura ha la precedenza su quello del capitolo. Entrambi hanno la precedenza sulla sfida della singola tappa.",
                            style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick={ confirmClear=true },enabled=total>0,modifier=Modifier.testTag("boss-clear")) {
                            Text("Rimuovi tutti i boss dall’avventura",color=MaterialTheme.colorScheme.error)
                        }
                    }
                    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement=Arrangement.spacedBy(10.dp)) { form() }
                        if (wide && available) {
                            Column(Modifier.weight(1.05f).verticalScroll(rememberScrollState()),
                                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                SectionTitle("Scegli un boss")
                                BossGallery(bestiary.indices.toList(),config?.boss) { i ->
                                    assign(config?.copy(boss=i) ?: EncounterConfig(i))
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.End)) {
                    TextButton(onClick=dismiss) { Text("Annulla") }
                    MetalButton(onClick={ save(course) },modifier=Modifier.testTag("boss-save")) { Text("Salva") }
                }
            }
        }
    }
    if (confirmClear) ManuscriptDialog(
        onDismissRequest={ confirmClear=false },
        title={ Text("Rimuovere tutti i boss?") },
        text={ Text("La modifica riguarda le tappe e i finali della bozza. Premi Salva per confermarla.") },
        confirmButton={ TextButton(onClick={ course=course.clearBosses(); confirmClear=false }) { Text("Rimuovi tutti") } },
        dismissButton={ TextButton(onClick={ confirmClear=false }) { Text("Conserva") } }
    )
}

@Composable
private fun ScopeMenu(label: String, choices: List<Pair<String,EncounterConfig?>>, at: Int, select: (Int) -> Unit) {
    if (choices.isEmpty()) {
        Text(if (label=="Capitolo") "Aggiungi prima un capitolo." else "Aggiungi una tappa a questo capitolo.")
        return
    }
    var open by remember { mutableStateOf(false) }
    fun title(i: Int) = "$label ${i+1} · ${choices[i].first}"
    Box {
        OutlinedButton(onClick={ open=true },modifier=Modifier.fillMaxWidth()) {
            Text(if(at in choices.indices) title(at)+"  ▾" else "Scegli")
        }
        DropdownMenu(expanded=open,onDismissRequest={ open=false }) {
            choices.forEachIndexed { i, (_,cfg) ->
                val badge = cfg?.boss?.let { bestiary.getOrNull(it)?.name }
                DropdownMenuItem(text={ Text(title(i)+if (badge==null) "" else " · $badge") },
                    onClick={ select(i); open=false })
            }
        }
    }
}

@Composable
private fun EffectivePreview(course: Adventure, target: UnitContent?, place: Placement) {
    val total = target?.activities?.count { it.type in AiAuthoring.quizTypes } ?: 0
    val current = target?.let { course.duelFor(it.id) }
    val chapter = course.chapters.find { c -> c.units.lastOrNull()?.id == target?.id }
    val winner = when {
        course.encounter != null && target?.id == course.chapters.lastOrNull()?.units?.lastOrNull()?.id -> Placement.ADVENTURE
        chapter?.encounter != null -> Placement.CHAPTER
        else -> Placement.UNIT
    }
    val message = when {
        target == null -> "Aggiungi una tappa per vedere l’anteprima."
        current == null -> "Qui non si svolgerà alcuna sfida."
        total == 0 -> "Aggiungi un quiz a questa tappa per attivare la sfida."
        else -> {
            val count = total - current.firstTurn(total)
            val timing = when (count) {
                total -> if(total==1) "Un solo quiz" else "Tutti i $total quiz"
                1 -> "Ultimo quiz"
                else -> "Ultimi $count quiz su $total"
            }
            "${bestiary[current.boss].name} · $timing · ${current.crystals.crystalCount()} in caso di vittoria"
        }
    }
    Surface(shape=MaterialTheme.shapes.medium,color=MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.fillMaxWidth().padding(12.dp).semantics { liveRegion=LiveRegionMode.Polite },
            verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text("Anteprima"+(target?.let { " · ${it.title}" } ?: ""),style=MaterialTheme.typography.titleMedium)
            Text(message)
            if (current != null && winner != place) Text("Si applica la scelta «${winner.title}».",style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BossOptions(config: EncounterConfig, update: (EncounterConfig) -> Unit) {
    Text("Difficoltà",style=MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("Facile","Media","Difficile").forEachIndexed { i,label ->
            FilterChip(selected=config.difficulty==i+1,onClick={ update(config.copy(difficulty=i+1)) },label={ Text(label) })
        }
    }
    Text("Fasi del boss",style=MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        for (i in 1..3) FilterChip(selected=config.phases==i,onClick={ update(config.copy(phases=i)) },
            label={ Text(i.quantity("fase","fasi")) })
    }
    SettingToggle("Tutti i quiz della tappa",config.turns==0) { update(config.copy(turns=if(it) 0 else 3)) }
    if(config.turns != 0) BossNumber("Ultimi quiz",config.turns,1..Int.MAX_VALUE) { update(config.copy(turns=it)) }
    BossNumber("Cristalli per la vittoria",config.crystals,0..100) { update(config.copy(crystals=it)) }
    SettingToggle("Mossa finale ogni tre risposte corrette",config.ultimates) { update(config.copy(ultimates=it)) }
}

@Composable
private fun BossNumber(label: String, number: Int, range: IntRange, update: (Int) -> Unit) {
    var entering by remember { mutableStateOf(false) }
    var digits by remember { mutableStateOf("") }
    OutlinedButton(onClick={ digits=number.toString(); entering=true },modifier=Modifier.fillMaxWidth()) {
        Text("$label · $number")
    }
    if (entering) {
        val n = digits.toIntOrNull()?.takeIf { it in range }
        ManuscriptDialog(onDismissRequest={ entering=false },title={ Text(label) },text={
            OutlinedTextField(value=digits,onValueChange={ if(it.length<=10 && it.all(Char::isDigit)) digits=it },
                singleLine=true,isError=n==null,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),
                label={ Text(if(range.first==0) "Da 0 a 100" else "Almeno 1") })
        },confirmButton={
            TextButton(onClick={ n?.let(update); entering=false },enabled=n!=null) { Text("Conferma") }
        },dismissButton={ TextButton(onClick={ entering=false }) { Text("Annulla") } })
    }
}

@Composable
private fun BossSummary(index: Int) {
    val boss = bestiary[index]
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        if (showStudentArt()) BossPortrait(index,Modifier.size(78.dp).clip(MaterialTheme.shapes.medium))
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(boss.name,style=MaterialTheme.typography.titleMedium)
            Text(boss.attack+" · "+boss.technique.title,color=MaterialTheme.colorScheme.primary)
            Text(boss.technique.effect,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BossGallery(
    indices: List<Int>, chosen: Int? = null, status: ((Int) -> String)? = null, select: (Int) -> Unit
) {
    val illustrated = showStudentArt()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / (136.dp*LocalDensity.current.fontScale)).toInt().coerceIn(1,6)
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            indices.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    group.forEach { index ->
                        val selected = index==chosen
                        val label = status?.invoke(index)
                        val border = if(selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        Surface(onClick={ select(index) },shape=MaterialTheme.shapes.medium,
                            modifier=Modifier.weight(1f).testTag("boss-card-$index").semantics {
                                if (status==null) this.selected=selected
                            },border=BorderStroke(if(selected) 3.dp else 1.dp,border),
                            color=if(selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                            Column {
                                if (illustrated) BossPortrait(index,Modifier.fillMaxWidth().aspectRatio(1.12f)
                                    .alpha(if(label=="Da incontrare") .58f else 1f))
                                Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                    Text(bestiary[index].name,style=MaterialTheme.typography.titleMedium)
                                    Text(label ?: if(selected) "Selezionato" else bestiary[index].technique.title,
                                        style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    repeat(columns-group.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun Bestiary(data: AppData, profile: ProfileRow) {
    val keys = remember(data.unlocks,profile.id) {
        data.unlocks.filter { it.profileId == profile.id }.map { it.key }.toSet()
    }
    fun won(i: Int) = "win:$i" in keys
    fun met(i: Int) = won(i) || "boss:$i" in keys
    fun status(i: Int) = when { won(i) -> "Sconfitto"; met(i) -> "Incontrato"; else -> "Da incontrare" }
    val metCount = bestiary.indices.count(::met)
    val wins = bestiary.indices.count(::won)
    var filter by rememberSaveable(profile.id) { mutableIntStateOf(0) }
    var open by rememberSaveable(profile.id) { mutableStateOf<Int?>(null) }
    val shown = bestiary.indices.filter { when(filter) { 1 -> met(it); 2 -> won(it); else -> true } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp).testTag("bestiary"),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Column(Modifier.widthIn(max=1120.dp).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            SectionTitle("Bestiario","Incontrati $metCount su ${bestiary.size} · Sconfitti $wins")
            LinearProgressIndicator(progress={ metCount.toFloat()/bestiary.size },modifier=Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("Tutti","Incontrati","Sconfitti").forEachIndexed { i,label ->
                    FilterChip(selected=i==filter,onClick={ filter=i },label={ Text(label) })
                }
            }
            if (shown.isEmpty()) Text(if(filter==1) "Incontra un boss durante una sfida per ritrovarlo qui."
                else "Qui troverai i boss che hai sconfitto insieme al tuo Custode.")
            BossGallery(shown,status=::status) { open=it }
        }
    }
    open?.let { index ->
        val boss = bestiary[index]
        ManuscriptDialog(onDismissRequest={ open=null },title={ Text(boss.name) },
            text={
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if (showStudentArt()) BossPortrait(index,Modifier.align(Alignment.CenterHorizontally)
                        .widthIn(max=270.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large))
                    Text(status(index)+" · "+boss.realm,style=MaterialTheme.typography.titleMedium)
                    Text(boss.lore,style=MaterialTheme.typography.bodyLarge)
                    HorizontalDivider()
                    Text(boss.attack+" · "+boss.technique.title,color=MaterialTheme.colorScheme.primary,
                        style=MaterialTheme.typography.titleMedium)
                    Text(boss.technique.effect)
                }
            },confirmButton={ TextButton(onClick={ open=null }) { Text("Torna al bestiario") } })
    }
}
