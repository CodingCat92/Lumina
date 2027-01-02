package it.lumina.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.app.data.AttemptRow
import it.lumina.domain.*
import kotlin.math.*
import kotlinx.coroutines.launch

internal data class MapStop(
    val version: String, val chapter: Chapter, val index: Int, val local: Int,
    val available: Boolean, val state: String, val row: Int
) {
    val unit = chapter.units[local]
    val key = "node-$version-${unit.id}"
    val distance = MapRoad.stop(local,chapter.units.size)
    val symbol get() = when(state) {
        "Bloccata" -> ArtLibrary.artifact(11)
        "Completata" -> ArtRegion(it.lumina.app.R.drawable.regalia,4,4,15)
        "Padroneggiata" -> badgeArt(9)
        "Da consolidare" -> badgeArt(3)
        "In corso" -> badgeArt(8)
        else -> ArtRegion(it.lumina.app.R.drawable.medallions,4,3,0)
    }
}

private data class Entry(val key:String, val title:String, val hint:String, val stop:Int, val pictures:List<CoursePicture> = emptyList())
private class TrailIndex(
    includeBoss:Boolean,
    catalog:List<CatalogEntry>,
    completed:Map<String,Set<String>>,
    attempts:Map<Pair<String,String>,List<AttemptRow>>
) {
    val entries = mutableListOf<Entry>()
    val stops = mutableListOf<MapStop>()
    init {
        entries += Entry("opening","L’atlante di Lumina","Scorri per cambiare tappa",0)
        for ((version, adventure) in catalog) {
            val id=version.id
            val done=completed[id].orEmpty()
            entries+=Entry(id,adventure.title,adventure.subject,stops.size,adventure.pictures)
            var previousDone=true
            var number=0
            adventure.chapters.forEach { chapter ->
                entries+=Entry("map-$id-${chapter.id}",chapter.title,chapter.setting,stops.size,chapter.pictures)
                chapter.units.forEachIndexed { local, unit ->
                    val reached=unit.id in done
                    val available=previousDone || reached
                    val answers=attempts[id to unit.id].orEmpty()
                    val label=when {
                        !available -> "Bloccata"
                        reached -> {
                            val evidence = answers.mapNotNull { a -> a.correct?.let { Evidence(a.activityId,it,a.help,a.at) } }
                            if (MemoryEngine.estimate(evidence,adventure.rules).state=="Consolidato") "Padroneggiata" else "Completata"
                        }
                        answers.any { it.correct==false } -> "Da consolidare"
                        answers.isNotEmpty() -> "In corso"
                        else -> "Disponibile"
                    }
                    val stop=MapStop(id,chapter,number++,local,available,label,entries.size)
                    val arena=if (includeBoss && available && adventure.duelFor(unit.id)!=null) " · Arena" else ""
                    entries+=Entry(stop.key,unit.title,"TAPPA $number · $label$arena",stops.size,if (available) unit.pictures else emptyList())
                    stops+=stop
                    previousDone=reached
                }
            }
        }
    }

    /** Never transport a guardian across assignments or into an unopened unit. */
    fun adjacent(index:Int): Pair<MapStop,MapStop>? {
        val a=stops.getOrNull(index) ?: return null
        val b=stops.getOrNull(index+1) ?: return null
        return if (a.version==b.version && a.available && b.available) a to b else null
    }
}

@Composable
internal fun MapTrail(
    catalog: List<CatalogEntry>,
    prefs: Preferences,
    completedFor: (String) -> Set<String>,
    journey: Journey?=null,
    guardian: Guardian=journey?.who ?: Guardian.FENN,
    stage: Int=journey?.stage ?: 1,
    attempts: Map<Pair<String,String>,List<AttemptRow>> = emptyMap(),
    onOpen: (String,String) -> Unit
) {
    val completed=catalog.associate { it.version.id to completedFor(it.version.id) }
    val trail=remember(catalog,completed,attempts,prefs.economy.encounters) { TrailIndex(prefs.economy.encounters,catalog,completed,attempts) }
    if (trail.stops.isEmpty()) {
        LuminaCard(Modifier.fillMaxWidth().padding(24.dp)) {
            Text("La mappa prenderà forma con i Regni e le Avventure creati nell’Officina.")
            Text("Non ci sono percorsi pubblicati per questo profilo.")
        }
        return
    }
    val landing=remember(trail,journey) { trail.stops.indexOfFirst { it.key==journey?.to } }
    val state=rememberLazyListState(initialFirstVisibleItemIndex=trail.stops[max(0,landing)].row)
    val scroll by remember(state) { derivedStateOf { state.firstVisibleItemIndex } }
    val selected=trail.entries.getOrNull(scroll)?.stop?.coerceIn(trail.stops.indices) ?: 0
    val current=trail.stops[selected]
    val pair=trail.adjacent(selected) ?: trail.adjacent(selected-1)
    var ride by remember(trail) { mutableStateOf<Pair<MapStop,MapStop>?>(null) }
    val progress=remember { Animatable(0f) }
    val illustrated = !prefs.focus && !prefs.highContrast && LocalDensity.current.fontScale<1.6f
    LaunchedEffect(trail,journey) {
        if (landing<0) return@LaunchedEffect
        val incoming=trail.adjacent(landing-1)?.takeIf { it.first.key==journey?.from }
        if (incoming!=null && prefs.animate && illustrated) ride=incoming
        else state.scrollToItem(trail.stops[landing].row)
    }
    LaunchedEffect(ride,illustrated,prefs.animate) {
        val (from,to)=ride ?: return@LaunchedEffect
        progress.snapTo(0f)
        if(illustrated && prefs.animate) {
            state.scrollToItem(from.row)
            val crossing = from.chapter.id!=to.chapter.id
            val duration=if(crossing) 2650 else MapRoad.duration(to.distance-from.distance)
            progress.animateTo(1f, tween(duration,easing=LinearEasing))
        }
        state.scrollToItem(to.row)
        ride=null
        progress.snapTo(0f)
    }
    val scope=rememberCoroutineScope()
    val open:(MapStop)->Unit = { if (it.available && ride==null) onOpen(it.version,it.unit.id) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val panorama=illustrated && maxHeight>=256.dp
        val vertical=!panorama || maxHeight>maxWidth
        val sceneHeight=minOf(maxWidth*.88f,maxHeight*.68f)
        // Let the last stop reach the leading edge and become the active landmark.
        val bottom=if(panorama) (maxHeight-sceneHeight-72.dp).coerceAtLeast(12.dp) else 12.dp
        val stripHeight=maxHeight*.36f
        val viewportWidth=maxWidth
        Column(Modifier.fillMaxSize()) {
            if(panorama) {
                val window=remember(trail,selected) {
                    val count=current.chapter.units.size
                    val start=(selected-current.local)
                    val at=(selected-1).coerceIn(start,start+(count-3).coerceAtLeast(0))
                    trail.stops.subList(at,at+min(count,3))
                }
                MapPanorama(
                    current,window,ride,guardian,stage,progress,prefs,open,
                    modifier=if (vertical) Modifier.fillMaxWidth().height(sceneHeight)
                    else Modifier.weight(1f).fillMaxWidth()
                ) {
                    if(ride!=null) {
                        Button(onClick={
                            val dest=ride?.second
                            ride=null
                            if(dest!=null) scope.launch { state.scrollToItem(dest.row) }
                        }) { Text("Salta") }
                    } else if(pair!=null) {
                        MetalButton(onClick={ ride=pair }) {
                            Text(if(pair.first==current) "Segui il sentiero" else "Rivedi il viaggio")
                        }
                    }
                }
            }
            val itemWidth=(viewportWidth-20.dp).coerceIn(1.dp,260.dp)
            val clickable=ride==null
            val rows:LazyListScope.()->Unit = {
                items(trail.entries,key={it.key}) { entry ->
                    val stop=trail.stops.getOrNull(entry.stop)
                    val heading=entry.key!=stop?.key
                    val m=if(vertical) Modifier.fillMaxWidth() else Modifier.width(itemWidth)
                    if(heading || stop==null) {
                        FramedCard(m) {
                            Column(Modifier.padding(10.dp)) {
                                MapPictures(entry.pictures)
                                Text(entry.hint,style=MaterialTheme.typography.labelLarge)
                                Text(entry.title,style=MaterialTheme.typography.titleMedium)
                            }
                        }
                    } else {
                        val action=if(stop.available) "apri tappa" else "bloccata"
                        FramedCard(onClick={open(stop)},enabled=clickable && stop.available,
                            modifier=m.semantics { contentDescription="${entry.title}: $action" }) {
                            Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                if(panorama) CinematicArt(stop.symbol,Modifier.size(42.dp))
                                Column(Modifier.weight(1f)) {
                                    MapPictures(entry.pictures)
                                    Text(entry.hint,style=MaterialTheme.typography.labelLarge)
                                    Text(entry.title,style=MaterialTheme.typography.titleMedium,maxLines=if(vertical) Int.MAX_VALUE else 2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            if(vertical) LazyColumn(Modifier.fillMaxSize(),state,
                contentPadding=PaddingValues(start=12.dp,end=12.dp,top=12.dp,bottom=bottom),verticalArrangement=Arrangement.spacedBy(10.dp),
                userScrollEnabled=clickable,content=rows)
            else LazyRow(Modifier.fillMaxWidth().heightIn(max=stripHeight),
                state,contentPadding=PaddingValues(start=10.dp,end=(viewportWidth-itemWidth-10.dp).coerceAtLeast(0.dp),top=8.dp,bottom=8.dp),
                horizontalArrangement=Arrangement.spacedBy(10.dp),userScrollEnabled=clickable,content=rows)
        }
    }
}

@Composable
private fun MapPictures(pictures:List<CoursePicture>) {
    if(pictures.none { it.position==PicturePosition.MAP }) return
    var show by remember { mutableStateOf(false) }
    TextButton(onClick={show=true}) { Text("Apri mappa illustrata") }
    if(show) ManuscriptDialog(onDismissRequest={show=false},title={Text("Mappa illustrata")},
        text={Column(Modifier.verticalScroll(rememberScrollState())) { CoursePictures(pictures,PicturePosition.MAP) }},
        confirmButton={TextButton(onClick={show=false}) { Text("Chiudi") }})
}
