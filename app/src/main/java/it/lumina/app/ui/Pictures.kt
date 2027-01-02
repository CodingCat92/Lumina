package it.lumina.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.app.data.LuminaRepository
import it.lumina.app.data.PictureLabel
import it.lumina.domain.*

internal val LocalPictureStore = staticCompositionLocalOf<LuminaRepository?> { null }

@Composable
internal fun CoursePictures(pictures: List<CoursePicture>, position: PicturePosition? = null) {
    for (p in pictures) {
        val id = p.asset ?: continue
        if (position != null && p.position != position) continue
        key(id, p.position) {
            Column(Modifier.fillMaxWidth().padding(vertical=6.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                if (p.title.isNotBlank()) Text(p.title,style=MaterialTheme.typography.titleMedium)
                PictureThumbnail(id, p.alt.ifBlank { p.title })
                if (p.caption.isNotBlank()) Text(p.caption,style=MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun IllustratedText(a: Activity) {
    CoursePictures(a.pictures,PicturePosition.ABOVE)
    Text(a.prompt,style=MaterialTheme.typography.titleLarge)
    if (a.body.isNotBlank()) Text(a.body,style=MaterialTheme.typography.bodyLarge)
    CoursePictures(a.pictures,PicturePosition.BELOW)
}

@Composable
private fun pictureBitmap(id: String, large: Boolean): Bitmap? {
    val store=LocalPictureStore.current
    return key(id,large,store) {
        produceState<Bitmap?>(null) { value=store?.loadPicture(id,large) }.value
    }
}

@Composable
private fun PictureThumbnail(id: String, alt: String, compact: Boolean=false) {
    val bitmap=pictureBitmap(id,false)
    var full by remember(id) { mutableStateOf(false) }
    if (bitmap == null) {
        Text(alt,style=MaterialTheme.typography.bodyMedium)
        return
    }
    Image(bitmap.asImageBitmap(),alt,modifier=Modifier.fillMaxWidth()
        .heightIn(min=72.dp,max=if (compact) 128.dp else 300.dp)
        .aspectRatio(bitmap.width.toFloat()/bitmap.height)
        .clickable(onClickLabel="Apri immagine a schermo intero") { full=true },
        contentScale=ContentScale.Fit)
    if (!compact) TextButton(onClick={ full=true }) { Text("Ingrandisci immagine") }
    if (full) Dialog(onDismissRequest={full=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        val detailed=pictureBitmap(id,true) ?: bitmap
        var zoom by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            Box(Modifier.fillMaxWidth().weight(1f).pointerInput(id) {
                detectTransformGestures { centroid,pan,scale,_ ->
                    val next=(zoom*scale).coerceIn(1f,6f)
                    val focus=centroid-Offset(size.width/2f,size.height/2f)
                    val moved=focus+(offset-focus)*(next/zoom)+pan
                    val dx=size.width*(next-1f)/2f
                    val dy=size.height*(next-1f)/2f
                    offset=Offset(moved.x.coerceIn(-dx,dx),moved.y.coerceIn(-dy,dy))
                    zoom=next
                }
            }) {
                Image(detailed.asImageBitmap(),alt,modifier=Modifier.fillMaxSize().graphicsLayer {
                    scaleX=zoom; scaleY=zoom; translationX=offset.x; translationY=offset.y
                },contentScale=ContentScale.Fit)
            }
            Row(Modifier.fillMaxWidth().background(Color.Black).horizontalScroll(rememberScrollState()).padding(8.dp),
                horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(onClick={full=false}) { Text("Chiudi") }
                Button(onClick={zoom=(zoom+1f).coerceAtMost(6f)},enabled=zoom<6) { Text("Ingrandisci") }
                Button(onClick={zoom=1f;offset=Offset.Zero}) { Text("Ripristina") }
            }
        }
    }
}

@Composable
internal fun PictureArchive(vm: LuminaViewModel, busy: Boolean) {
    val labels by vm.repository.pictureLabels.collectAsStateWithLifecycle(emptyList())
    var search by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<PictureLabel?>(null) }
    LazyColumn(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            SectionTitle("Archivio immagini","Importa illustrazioni e mappe, poi aggiungile alle bozze da Percorsi → Modifica → Immagini.")
            Text("PNG, JPG, WebP e HEIC sui dispositivi compatibili. Massimo 24 MiB per file. Lumina salva una copia ottimizzata sul dispositivo. Dopo la scelta reinserisci il PIN.")
            PrimaryButton("Importa immagine",{ vm.transfer.value=TransferPlan("picture") },enabled=!busy)
            if (labels.isNotEmpty()) OutlinedTextField(search,{search=it},label={Text("Cerca per titolo")},modifier=Modifier.fillMaxWidth())
        }
        items(labels.filter { it.title.contains(search,true) },key={ it.id }) { row ->
            LuminaCard(Modifier.fillMaxWidth()) {
                PictureThumbnail(row.id,row.title,true)
                var title by remember(row) { mutableStateOf(row.title) }
                OutlinedTextField(title,{title=it.take(120)},label={Text("Titolo nell’archivio")},modifier=Modifier.fillMaxWidth())
                Row {
                    TextButton(onClick={vm.action { vm.repository.renamePicture(row.id,title) }},
                        enabled=!busy && title.isNotBlank() && title!=row.title) { Text("Rinomina") }
                    TextButton(onClick={ removing=row },enabled=!busy) { Text("Elimina") }
                }
            }
        }
    }
    removing?.let { row ->
        ManuscriptDialog(onDismissRequest={ removing=null },title={Text("Eliminare «${row.title}»?")},
            text={Text("Puoi eliminare la copia locale solo se non è usata in bozze o versioni pubblicate. Il file originale resterà sul dispositivo.")},
            confirmButton={TextButton(onClick={ removing=null; vm.action { vm.repository.deletePicture(row.id) } }) { Text("Elimina") }},
            dismissButton={TextButton(onClick={ removing=null }) { Text("Annulla") }})
    }
}

data class PictureRequest(val course:String="", val owner:String="", val slot:Int=-1, val edited:CoursePicture?=null, val asset:String?=null)

private data class Target(
    val id:String, val name:String, val list:List<CoursePicture>, val places:List<PicturePosition>,
    val quiz:Boolean=false, val change:(List<CoursePicture>)->Adventure
)

private fun Adventure.targets() = buildList {
    val text=listOf(PicturePosition.ABOVE,PicturePosition.BELOW)
    val map=text+PicturePosition.MAP
    fun replaceChapter(c:Chapter) = copy(chapters=chapters.map { if(it.id==c.id) c else it })
    add(Target(id,"Avventura · $title",pictures,map) { copy(pictures=it) })
    chapters.forEachIndexed { ci,c ->
        val label="Capitolo ${ci+1}"
        add(Target(c.id,"$label · ${c.title}",c.pictures,map) { replaceChapter(c.copy(pictures=it)) })
        for (concept in c.concepts) {
            add(Target(concept.id,"$label · Grimorio · ${concept.title}",concept.pictures,listOf(PicturePosition.GRIMOIRE)) { next ->
                replaceChapter(c.copy(concepts=c.concepts.map { if (it.id==concept.id) it.copy(pictures=next) else it }))
            })
        }
        c.units.forEachIndexed { ui,u ->
            val stage="$label · Tappa ${ui+1}"
            fun replaceUnit(next:UnitContent) = replaceChapter(c.copy(units=c.units.map { if(it.id==u.id) next else it }))
            add(Target(u.id,"$stage · ${u.title}",u.pictures,map+PicturePosition.SUMMARY) { replaceUnit(u.copy(pictures=it)) })
            for (a in u.activities) {
                val places=if (a.type==ActivityType.TEXT && a.concepts.isNotEmpty()) text+PicturePosition.GRIMOIRE else text
                add(Target(a.id,"$stage · ${a.type.title} · ${a.title}",a.pictures,places,a.type.graded) { next ->
                    replaceUnit(u.copy(activities=u.activities.map { if (it.id==a.id) it.copy(pictures=next) else it }))
                })
            }
        }
    }
}

@Composable
private fun CopySuggestion(p: CoursePicture) {
    val context=LocalContext.current
    var copied by remember(p) { mutableStateOf(false) }
    Text("${p.kind} · ${p.description}")
    OutlinedButton(onClick={
        copied=runCatching {
            val text=p.prompt()
            require(text.toByteArray().size < 400_000)
            requireNotNull(context.getSystemService(ClipboardManager::class.java))
                .setPrimaryClip(ClipData.newPlainText("Immagine",text))
        }.isSuccess
        if (!copied) android.widget.Toast.makeText(context,"Impossibile copiare il prompt. Controlla la lunghezza.",android.widget.Toast.LENGTH_LONG).show()
    }) { Text(if (copied) "Prompt copiato" else "Copia prompt immagine") }
}

@Composable
internal fun PictureEditor(draft:Adventure, vm:LuminaViewModel, selected:String, busy:Boolean,
                           onChange:(Adventure)->Unit, onDismiss:()->Unit) {
    val request=vm.pictureReturn?.takeIf { it.course==draft.id }
    val labels by vm.repository.pictureLabels.collectAsStateWithLifecycle(emptyList())
    val targets=remember(draft) { draft.targets() }
    var owner by remember { mutableStateOf(request?.owner ?: selected) }
    val target=targets.find { it.id==owner } ?: targets.first()
    var slot by remember { mutableStateOf(request?.slot) }
    var find by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var imageQuery by remember(owner,slot) { mutableStateOf("") }
    val index=slot
    val current=index?.let { target.list.getOrNull(it) }
    var picture by remember(owner,index) { mutableStateOf(current ?: CoursePicture(position=target.places.first())) }
    LaunchedEffect(request) {
        if (request!=null) {
            picture=request.edited ?: picture
            if (request.asset!=null) picture=picture.copy(asset=request.asset)
            vm.pictureReturn=null
        }
    }
    fun save(items:List<CoursePicture>) {
        onChange(target.change(items))
        slot=null
    }
    fun back() {
        when {
            find -> find=false
            slot!=null -> slot=null
            else -> onDismiss()
        }
        query=""
    }
    Dialog(onDismissRequest=::back,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(modifier=Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=::back) { Text(if(index==null && !find) "Chiudi" else "Indietro") }
                    Text("Immagini e mappe",style=MaterialTheme.typography.titleLarge)
                }
                if (find) {
                    OutlinedTextField(query,{query=it},label={Text("Cerca tappa, prova o concetto")},modifier=Modifier.fillMaxWidth())
                    LazyColumn(Modifier.weight(1f)) {
                        items(targets.filter { it.name.contains(query,true) }) { item ->
                            TextButton(onClick={ owner=item.id; find=false; query="" }) {
                                Text(item.name + if (item.list.isEmpty()) "" else " · ${item.list.size} immagini")
                            }
                        }
                    }
                } else if (index==null) {
                    val pending=targets.filter { it.list.any { p -> p.asset==null } }
                    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        item {
                            Text(target.name,style=MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick={find=true}) { Text("Cambia destinazione") }
                            PrimaryButton("Aggiungi immagine",{slot=-1},enabled=!busy)
                            if (PicturePosition.SUMMARY in target.places) Text("Scegli Riepilogo della tappa per mostrare una mappa finale.")
                        }
                        items(target.list.size) { i ->
                            val p=target.list[i]
                            LuminaCard(Modifier.fillMaxWidth()) {
                                if (p.asset!=null) CoursePictures(listOf(p))
                                else Text("Proposta · ${p.title}")
                                Text(p.position.label + if (p.necessary) " · Necessaria al quiz" else "")
                                if (p.description.isNotBlank()) CopySuggestion(p)
                                OutlinedButton(onClick={slot=i},enabled=!busy) { Text(if (p.asset==null) "Assegna immagine" else "Modifica o sostituisci") }
                                if (!p.necessary) TextButton(onClick={ save(target.list.filterIndexed { k,_ -> k!=i }) },enabled=!busy) {
                                    Text(if (p.asset==null) "Ignora proposta" else "Rimuovi dalla bozza")
                                }
                            }
                        }
                        if (pending.isNotEmpty()) item {
                            HorizontalDivider()
                            Text("Proposte da completare",style=MaterialTheme.typography.titleMedium)
                            Text("Restano private. Solo le immagini necessarie a un quiz sono obbligatorie.")
                        }
                        items(pending) { entry ->
                            TextButton(onClick={owner=entry.id;slot=entry.list.indexOfFirst { it.asset==null }}) {
                                Text(entry.name+" · "+entry.list.filter { it.asset==null }.joinToString { it.title })
                            }
                        }
                    }
                } else {
                    val chosen=picture
                    val available=chosen.asset!=null
                    Text(target.name,style=MaterialTheme.typography.titleMedium,maxLines=2)
                    LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        item {
                            if (chosen.description.isNotBlank()) CopySuggestion(chosen)
                            if (available) CoursePictures(listOf(chosen))
                            OutlinedTextField(chosen.title,{picture=chosen.copy(title=it)},Modifier.fillMaxWidth(),label={Text("Titolo")})
                            OutlinedTextField(chosen.caption,{picture=chosen.copy(caption=it)},Modifier.fillMaxWidth(),label={Text("Didascalia")})
                            OutlinedTextField(chosen.alt,{picture=chosen.copy(alt=it)},Modifier.fillMaxWidth(),label={Text("Testo alternativo per chi ascolta")})
                            Text("Posizione",style=MaterialTheme.typography.titleMedium)
                            target.places.forEach { place ->
                                FilterChip(chosen.position==place,{picture=chosen.copy(position=place)},label={Text(place.label)})
                            }
                            if (target.quiz) SettingToggle("Necessaria per rispondere al quiz",chosen.necessary) { picture=chosen.copy(necessary=it) }
                            Text("Archivio immagini",style=MaterialTheme.typography.titleMedium)
                            Text("Dopo l’importazione reinserisci il PIN. Completa qui titolo e didascalia.",style=MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick={
                                vm.transfer.value=TransferPlan("picture",pictureRequest=PictureRequest(draft.id,target.id,index,chosen))
                            },enabled=!busy) { Text("Importa dal dispositivo") }
                        }
                        if (labels.size>3) item {
                            OutlinedTextField(imageQuery,{ imageQuery=it },Modifier.fillMaxWidth(),label={Text("Cerca immagine per titolo")})
                        }
                        items(labels.filter { it.title.contains(imageQuery,true) },key={it.id}) { label ->
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.width(90.dp)) { PictureThumbnail(label.id,label.title,true) }
                                FilterChip(chosen.asset==label.id,{
                                    picture=chosen.copy(asset=label.id,title=chosen.title.ifBlank { label.title })
                                },label={Text(label.title)})
                            }
                        }
                    }
                    val valid=(available && chosen.alt.isNotBlank() && chosen.position in target.places) || (!available && current!=null)
                    if (!valid) Text(if (!available) "Scegli un’immagine nell’archivio." else "Inserisci il testo alternativo e verifica la posizione.")
                    PrimaryButton("Salva nella bozza",{
                        val next=target.list.toMutableList()
                        if (index in next.indices) next[index]=chosen else next.add(chosen)
                        save(next)
                    },enabled=!busy && valid)
                }
            }
        }
    }
}
