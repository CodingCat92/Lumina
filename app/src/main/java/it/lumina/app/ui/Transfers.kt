package it.lumina.app.ui

import android.net.Uri
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

class TransferPlan(val kind:String,val entityId:String="",val password:CharArray=charArrayOf(),val requestId:String=newId(),val audioTitle:String="",val audioLicense:String="",val audioChannel:SoundChannel=SoundChannel.MUSIC) { fun clear() { password.fill('\u0000') } }
fun InputStream.boundedBytes(max:Int):ByteArray { val out=ByteArrayOutputStream(); val buffer=ByteArray(8192); var total=0; while(true) { val n=read(buffer); if(n<0) break; total+=n; require(total<=max) { "Il file supera il limite consentito." }; out.write(buffer,0,n) }; return out.toByteArray() }

/** Registered outside the protected route: picker callbacks survive workshop auto-lock. */
@Composable fun TransferHost(vm:LuminaViewModel) {
    val plan by vm.transfer.collectAsStateWithLifecycle(); val unlocked by vm.gate.unlocked.collectAsStateWithLifecycle()
    val context=LocalContext.current
    var uri by remember { mutableStateOf<Uri?>(null) }; var launched by remember { mutableStateOf<String?>(null) }
    fun receive(result:Uri?) { if(result==null) { vm.transfer.value?.clear(); vm.transfer.value=null } else uri=result }
    val create=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream"),::receive)
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(),::receive)
    LaunchedEffect(plan?.requestId) {
        val p=plan ?: return@LaunchedEffect
        if(launched==p.requestId) return@LaunchedEffect
        vm.gate.authorize(); launched=p.requestId; vm.gate.close()
        when(p.kind) {
            "script","studio" -> open.launch(arrayOf("text/plain","application/json","text/*"))
            "audio" -> open.launch(arrayOf("audio/*"))
            "sound-import" -> open.launch(arrayOf("*/*"))
            "sound-export" -> create.launch("lumina-suoni.luminasound")
            "import","restore" -> open.launch(arrayOf("application/octet-stream","application/zip","application/json","*/*"))
            "content" -> create.launch("percorso.lumina")
            "backup" -> create.launch("lumina-backup.luminab")
            "csv" -> create.launch("lumina-report.csv")
            "pdf" -> create.launch("lumina-report.pdf")
        }
    }
    LaunchedEffect(uri,unlocked) {
        val target=uri ?: return@LaunchedEffect; val p=plan ?: return@LaunchedEffect
        if(!unlocked) return@LaunchedEffect
        uri=null
        vm.action {
            try {
                val cap=vm.gate.authorize()
                if(p.kind=="script" || p.kind=="studio") {
                    val text=withContext(Dispatchers.IO) {
                        val bytes=requireNotNull(context.contentResolver.openInputStream(target)).use {
                            it.boundedBytes(LuminaScript.LIMIT*4)
                        }
                        val value=try { bytes.decodeToString(throwOnInvalidSequence=true) }
                        catch (_:java.nio.charset.CharacterCodingException) { error("Salva il file di testo in UTF-8.") }
                        require(value.length<=LuminaScript.LIMIT && value.isNotBlank() && '\u0000' !in value) { "Seleziona un testo UTF-8 non vuoto di massimo due milioni di caratteri." }
                        value
                    }
                    vm.gate.check(cap)
                    if (p.kind == "studio") {
                        vm.authoring.sharedText=text
                        vm.authoring.openStudio=true
                    } else vm.authoring.receive(text)
                    return@action
                }
                if(p.kind=="audio") { vm.sounds.importAudio(target,p.audioTitle,p.audioLicense,p.audioChannel) }
                else if(p.kind=="sound-import") vm.sounds.importPack(target)
                else if(p.kind=="sound-export") vm.sounds.exportPack(target)
                else if(p.kind=="import" || p.kind=="restore") {
                    val bytes=withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openInputStream(target)).use { it.boundedBytes(if(p.kind=="import") ContentPackage.MAX_BYTES else 32*1024*1024) } }
                    vm.gate.check(cap)
                    if(p.kind=="import") vm.repository.importContent(bytes) else vm.repository.restore(bytes,p.password)
                } else {
                    val bytes=when(p.kind) {
                        "content" -> vm.repository.exportContent(p.entityId)
                        "backup" -> vm.repository.backup(p.password)
                        "csv" -> vm.repository.reportCsv(p.entityId).toByteArray()
                        "pdf" -> makePdf(vm.repository.reportCsv(p.entityId))
                        else -> error("Operazione non supportata.")
                    }
                    vm.gate.check(cap)
                    withContext(Dispatchers.IO) { requireNotNull(context.contentResolver.openOutputStream(target,"wt")).use { it.write(bytes) } }
                }
                vm.audio.event(SoundEvent.SAVE,2)
                vm.error.value="Operazione completata. Il PIN di questa installazione non è stato modificato."
            } finally { p.clear(); vm.transfer.value=null }
        }
    }
}
private fun makePdf(csv:String):ByteArray {
    val pdf=PdfDocument(); val paint=Paint().apply { textSize=10f; isAntiAlias=true }; val lines=csv.lines().flatMap { it.chunked(92) }
    lines.chunked(55).forEachIndexed { index,pageLines -> val page=pdf.startPage(PdfDocument.PageInfo.Builder(842,595,index+1).create()); page.canvas.drawText("Lumina · Report didattico · pagina ${index+1}",24f,24f,paint); pageLines.forEachIndexed { i,line -> page.canvas.drawText(line,24f,44f+i*9.5f,paint) }; pdf.finishPage(page) }
    return ByteArrayOutputStream().use { out -> pdf.writeTo(out); pdf.close(); out.toByteArray() }
}
@Composable fun TransfersPanel(data:AppData,vm:LuminaViewModel) {
    var adventure by remember { mutableStateOf(data.adventures.firstOrNull()?.id ?: "") }; var profile by remember { mutableStateOf(data.profiles.firstOrNull()?.id ?: "") }; var password by remember { mutableStateOf("") }
    fun start(kind:String,id:String="") { vm.gate.authorize(); vm.transfer.value=TransferPlan(kind,id,if(kind=="backup" || kind=="restore") password.toCharArray() else charArrayOf()); password="" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Trasferisci le tue scoperte",style=MaterialTheme.typography.titleLarge)
        Text("Dopo la scelta del file, reinserisci il PIN: il selettore Android porta l’app in background e blocca l’Officina.")
        Text("Pacchetti didattici",style=MaterialTheme.typography.titleMedium)
        data.adventures.forEach { a -> FilterChip(adventure==a.id,{ adventure=a.id },label={ Text(a.title) }) }
        MetalButton(onClick={ start("content",adventure) },enabled=adventure.isNotBlank()) { Text("Esporta percorso .lumina") }
        OutlinedButton(onClick={ start("import") }) { Text("Importa come nuova avventura") }
        Text("I pacchetti di questa versione contengono attività testuali, concetti e regole. Gli allegati multimediali non sono ancora supportati.")
        HorizontalDivider()
        Text("Backup completo cifrato",style=MaterialTheme.typography.titleMedium)
        Text("Usa una passphrase di almeno 12 caratteri, diversa dal PIN, e conservala separatamente. Il backup include profili, risposte, diario e volumi personali. Esporta separatamente la libreria sonora dall’Officina → Suoni e musica; non include il PIN o le chiavi del dispositivo.")
        OutlinedTextField(password,{ password=it },Modifier.fillMaxWidth(),label={ Text("Passphrase del backup") },visualTransformation=PasswordVisualTransformation())
        MetalButton(onClick={ start("backup") },enabled=password.length>=12) { Text("Salva backup cifrato") }
        OutlinedButton(onClick={ start("restore") },enabled=password.length>=12) { Text("Ripristina da backup") }
        Text("Il ripristino aggiunge i dati su un’installazione nuova già configurata con un proprio PIN. I conflitti vengono rifiutati, senza sovrascrivere progressi esistenti.")
        HorizontalDivider()
        Text("Esporta report",style=MaterialTheme.typography.titleMedium)
        data.profiles.forEach { p -> FilterChip(profile==p.id,{ profile=p.id },label={ Text(p.name) }) }
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { MetalButton(onClick={ start("csv",profile) },enabled=profile.isNotBlank()) { Text("CSV") }; OutlinedButton(onClick={ start("pdf",profile) },enabled=profile.isNotBlank()) { Text("PDF") } }
        Text("I report esportati contengono dati dell’alunno in chiaro. Scegli una destinazione riservata e condividili solo con persone autorizzate.",style=MaterialTheme.typography.bodySmall)
    }
}
