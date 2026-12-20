package it.lumina.app.audio

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.*
import java.security.MessageDigest
import java.util.zip.*
import javax.inject.Inject
import javax.inject.Singleton

/** Installation-local audio configuration. Credentials and student answers never enter a sound pack. */
@Singleton class SoundRepository @Inject constructor(@param:ApplicationContext private val context:Context,private val gate:TeacherAuthorization) {
    private val lock=Mutex()
    private val directory get()=File(context.filesDir,"sound-library").apply { mkdirs() }
    private val manifest get()=AtomicFile(File(directory,"library.json"))
    private val _library=MutableStateFlow(SoundLibrary()); val library=_library.asStateFlow()
    private val _catalog=MutableStateFlow<List<SoundTrack>>(emptyList()); val catalog=_catalog.asStateFlow()
    suspend fun load()=withContext(Dispatchers.IO) { lock.withLock {
        _catalog.value=context.assets.open("audio/catalog.json").bufferedReader().use { LuminaJson.decodeFromString<List<SoundTrack>>(it.readText()) }
        if(manifest.baseFile.exists()) {
            val saved=manifest.openRead().bufferedReader().use { LuminaJson.decodeFromString<SoundLibrary>(it.readText()) }
            SoundRouting.validate(saved,_catalog.value); _library.value=saved
        }
    } }
    fun tracks()=catalog.value+library.value.custom
    fun uri(track:SoundTrack):Uri = if(track.imported) Uri.fromFile(File(directory,track.file)) else Uri.parse("asset:///audio/${track.file}")
    private fun commit(next:SoundLibrary,cap:Long) {
        SoundRouting.validate(next,catalog.value); gate.check(cap)
        val out=manifest.startWrite()
        try { out.write(LuminaJson.encodeToString(next).toByteArray()); gate.check(cap); manifest.finishWrite(out); _library.value=next }
        catch(e:Exception) { manifest.failWrite(out); throw e }
    }
    suspend fun assign(scope:String,event:SoundEvent,ids:List<String>?)=withContext(Dispatchers.IO) { lock.withLock {
        val cap=gate.authorize(); val key=SoundRouting.key(scope,event)
        commit(library.value.copy(bindings=if(ids==null) library.value.bindings-key else library.value.bindings+(key to ids)),cap)
    } }
    suspend fun importAudio(uri:Uri,title:String,license:String,channel:SoundChannel)=withContext(Dispatchers.IO) { lock.withLock {
        val cap=gate.authorize(); require(title.isNotBlank() && license.isNotBlank()) { "Indica titolo e provenienza/licenza." }
        val staging=File.createTempFile("incoming-",".audio",context.cacheDir)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> staging.outputStream().use { copyBounded(input,it,20L*1024*1024) } }
            val duration=duration(staging); val hash=digest(staging.readBytes()); val id="custom_$hash"
            require(tracks().none { it.id==id }) { "Questo file è già presente nella libreria." }
            val track=SoundTrack(id,title.trim().take(160),channel,"$id.audio",duration,"File locale importato dal docente",license.trim().take(1000),true)
            gate.check(cap); val target=File(directory,track.file); staging.copyTo(target,overwrite=true)
            try { commit(library.value.copy(custom=library.value.custom+track),cap) } catch(e:Exception) { target.delete(); throw e }
        } finally { staging.delete() }
    } }
    suspend fun remove(id:String)=withContext(Dispatchers.IO) { lock.withLock {
        val cap=gate.authorize(); val track=library.value.custom.first { it.id==id }
        // Removing the final custom selection restores inheritance instead of silently muting the event.
        val next=library.value.copy(custom=library.value.custom.filterNot { it.id==id },bindings=library.value.bindings.mapValues { it.value-id }.filter { (key,ids) -> ids.isNotEmpty() || library.value.bindings[key]?.isEmpty()==true })
        commit(next,cap); File(directory,track.file).delete(); Unit
    } }
    suspend fun exportPack():ByteArray=withContext(Dispatchers.IO) { lock.withLock {
        val cap=gate.authorize(); val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun entry(name:String,bytes:ByteArray) { zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry() }
            entry("library.json",LuminaJson.encodeToString(library.value).toByteArray())
            var total=0L
            library.value.custom.forEach { track -> val bytes=File(directory,track.file).readBytes(); total+=bytes.size; require(total<=80L*1024*1024) { "La libreria supera 80 MB: esporta meno file alla volta." }; entry(track.file,bytes) }
        }
        gate.check(cap); out.toByteArray()
    } }
    suspend fun importPack(bytes:ByteArray)=withContext(Dispatchers.IO) { lock.withLock {
        val cap=gate.authorize(); require(bytes.size<=85*1024*1024) { "Pacchetto audio troppo grande." }
        val entries=mutableMapOf<String,ByteArray>(); var total=0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while(true) {
                val e=zip.nextEntry ?: break
                require(entries.size<1024) { "Il pacchetto contiene troppe voci per un singolo trasferimento (massimo 1024)." }
                require(!e.isDirectory && (e.name=="library.json" || e.name.matches(Regex("custom_[a-f0-9]{64}\\.audio"))) && !entries.containsKey(e.name)) { "Percorso o voce duplicata non valida nel pacchetto." }
                val out=ByteArrayOutputStream(); val count=copyBounded(zip,out,if(e.name=="library.json") 2L*1024*1024 else 20L*1024*1024)
                total+=count; require(total<=82L*1024*1024) { "Pacchetto audio espanso troppo grande." }; entries[e.name]=out.toByteArray()
            }
        }
        val imported=LuminaJson.decodeFromString<SoundLibrary>(requireNotNull(entries.remove("library.json")) { "Manifest audio mancante." }.toString(Charsets.UTF_8))
        SoundRouting.validate(imported,catalog.value)
        require(entries.keys==imported.custom.map { it.file }.toSet()) { "Allegati audio mancanti o inattesi." }
        val staging=File(context.cacheDir,"audio-restore-${newId()}").apply { mkdirs() }
        val created=mutableListOf<File>()
        try {
            imported.custom.forEach { track ->
                val data=entries.getValue(track.file); require("custom_"+digest(data)==track.id) { "Integrità audio non valida." }
                val f=File(staging,track.file); f.writeBytes(data); require(kotlin.math.abs(duration(f)-track.seconds)<1) { "Durata audio non valida." }
            }
            // Merge disjoint associations; conflicts require explicit removal by the teacher first.
            require(imported.bindings.none { (key,value) -> library.value.bindings[key]?.let { it!=value }==true }) { "Associazioni in conflitto. Ripristina prima i valori automatici delle associazioni interessate." }
            require(imported.custom.none { track -> library.value.custom.any { it.id==track.id && it!=track } }) { "Metadati audio in conflitto." }
            val next=SoundLibrary(custom=(library.value.custom+imported.custom).distinctBy { it.id },bindings=library.value.bindings+imported.bindings)
            gate.check(cap)
            imported.custom.filter { track -> library.value.custom.none { it.id==track.id } }.forEach { track -> File(directory,track.file).also { target -> File(staging,track.file).copyTo(target,overwrite=true); created+=target } }
            commit(next,cap)
        } catch(e:Exception) { created.forEach { it.delete() }; throw e } finally { staging.deleteRecursively() }
    } }
    private fun duration(file:File):Double {
        val extractor=MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val formats=(0 until extractor.trackCount).map { extractor.getTrackFormat(it) }
            require(formats.isNotEmpty() && formats.all { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/")==true }) { "Seleziona un file audio, non un video." }
            val seconds=formats.maxOf { if(it.containsKey(MediaFormat.KEY_DURATION)) it.getLong(MediaFormat.KEY_DURATION)/1_000_000.0 else 0.0 }
            require(seconds>0 && seconds<=180) { "Scegli un audio con durata rilevabile, non superiore a 3 minuti." }
            return seconds
        } finally { extractor.release() }
    }
    private fun digest(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun copyBounded(input:InputStream,out:OutputStream,max:Long):Long { var total=0L; val buffer=ByteArray(8192); while(true) { val n=input.read(buffer); if(n<0) break; total+=n; require(total<=max) { "Il file audio supera il limite consentito." }; out.write(buffer,0,n) }; return total }
}
