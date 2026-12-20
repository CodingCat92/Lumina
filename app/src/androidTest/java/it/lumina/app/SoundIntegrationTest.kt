package it.lumina.app

import android.content.Context
import android.content.ContextWrapper
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import it.lumina.app.audio.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class SoundIntegrationTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private fun status(mixer:LuminaAudio):LuminaAudio.PlaybackStatus {
        lateinit var result:LuminaAudio.PlaybackStatus
        compose.runOnIdle { result=mixer.playbackStatus() }
        return result
    }
    @Test fun shippedAudioLocalImportAndForegroundMixer()=runBlocking {
        compose.setContent { Text("Verifica audio offline Lumina") }
        val base=InstrumentationRegistry.getInstrumentation().targetContext
        val root=File(base.cacheDir,"sound-test-${newId()}").apply { mkdirs() }
        val context=object:ContextWrapper(base) { override fun getFilesDir()=root }
        val auth=object:TeacherAuthorization { var open=true; override fun authorize():Long { check(open); return 1 }; override fun check(capability:Long) { check(open && capability==1L) } }
        val repo=SoundRepository(context,auth); repo.load()
        assertEquals(88,repo.catalog.value.size)
        // Every distributed file is parsed by Android's actual media stack, not a desktop-only decoder.
        repo.catalog.value.forEach { track ->
            val extractor=MediaExtractor()
            try {
                base.assets.openFd("audio/${track.file}").use { extractor.setDataSource(it.fileDescriptor,it.startOffset,it.length) }
                assertEquals(track.id,1,extractor.trackCount)
                val format=extractor.getTrackFormat(0)
                assertTrue(track.id,format.getString(MediaFormat.KEY_MIME)!!.startsWith("audio/"))
                assertTrue(track.id,format.getLong(MediaFormat.KEY_DURATION)>0)
                extractor.selectTrack(0)
                assertTrue(track.id,extractor.readSampleData(java.nio.ByteBuffer.allocate(65536),0)>0)
            } finally { extractor.release() }
        }
        val input=File(root,"input.ogg"); base.assets.open("audio/correct_1.ogg").use { from -> input.outputStream().use { from.copyTo(it) } }
        repo.importAudio(Uri.fromFile(input),"Suono locale","Campione di prova CC0",SoundChannel.EFFECT)
        val imported=repo.library.value.custom.single()
        repo.assign("unit:verification",SoundEvent.CORRECT,listOf(imported.id))
        val pack=Uri.fromFile(File(root,"pack.zip")); repo.exportPack(pack); repo.remove(imported.id); assertTrue(repo.library.value.custom.isEmpty())
        repo.importPack(pack); assertEquals(imported,repo.library.value.custom.single())
        val reloaded=SoundRepository(context,auth); reloaded.load(); assertEquals(repo.library.value,reloaded.library.value)
        auth.open=false
        try { repo.importAudio(Uri.fromFile(input),"No","CC0",SoundChannel.EFFECT); fail("Teacher required") } catch(_:IllegalStateException) {}
        lateinit var mixer:LuminaAudio
        compose.runOnIdle { mixer=LuminaAudio(context,repo); mixer.configure("test",Preferences(audio=AudioPreferences.cinematic())); mixer.foreground(true) }
        try {
            compose.waitUntil(20000) { status(mixer).let { it.playing>=2 && it.position>200 && it.audible>=2 } }
            compose.runOnIdle { mixer.configure("test",Preferences(focus=true,audio=AudioPreferences.cinematic())) }
            compose.waitUntil(10000) { status(mixer).audible==0 }
            compose.runOnIdle { mixer.configure("test",Preferences(audio=AudioPreferences.cinematic())); mixer.audition(imported) }
            compose.waitUntil(10000) { status(mixer).preview==imported.id && status(mixer).audible==1 }
            compose.runOnIdle { mixer.foreground(false) }
            compose.waitUntil(10000) { status(mixer).playing==0 && status(mixer).preview==null }
            compose.runOnIdle { mixer.foreground(true) }
            compose.waitUntil(10000) { status(mixer).audible>=2 }
            compose.runOnIdle { mixer.configure("test",Preferences(audio=AudioPreferences(muted=true))) }
            compose.waitUntil(10000) { status(mixer).playing==0 }
            assertNull(mixer.message.value)
        } finally { compose.runOnIdle { mixer.release() }; root.deleteRecursively() }
    }
}
