package it.lumina.app

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.audio.SoundRepository
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.*
import java.util.zip.*

@RunWith(RobolectricTestRunner::class) @Config(sdk=[28],application=android.app.Application::class)
class SoundRepositoryTest {
    private lateinit var context:Context
    private val auth=object:TeacherAuthorization {
        var open=true
        override fun authorize():Long { check(open); return 1L }
        override fun check(capability:Long) { check(open && capability==1L) }
    }
    private val pack get()=android.net.Uri.fromFile(File(context.filesDir,"test.zip"))
    @Before fun setup() {
        val base=ApplicationProvider.getApplicationContext<Context>(); val root=File(base.cacheDir,"audio-${newId()}").apply { mkdirs() }
        context=object:ContextWrapper(base) { override fun getFilesDir()=root }
        auth.open=true
    }
    @After fun cleanup() { context.filesDir.deleteRecursively() }
    @Test fun catalogueAndOverridesPersistWithoutChangingBundledAssets()=runBlocking {
        val r=SoundRepository(context,auth); r.load(); assertEquals(88,r.catalog.value.size)
        r.assign("global",SoundEvent.MUSIC,listOf("music_mystery")); r.assign("unit:test",SoundEvent.CORRECT,emptyList())
        val restored=SoundRepository(context,auth); restored.load(); assertEquals(r.library.value,restored.library.value)
        assertEquals(88,restored.catalog.value.size)
    }
    @Test fun lockedWorkshopRejectsAllAdministrativeEntryPoints()=runBlocking {
        val r=SoundRepository(context,auth); r.load(); auth.open=false
        try { r.assign("global",SoundEvent.MUSIC,emptyList()); fail() } catch(_:IllegalStateException) {}
        try { r.exportPack(pack); fail() } catch(_:IllegalStateException) {}
        try { r.importPack(pack); fail() } catch(_:IllegalStateException) {}
        try { r.remove("missing"); fail() } catch(_:IllegalStateException) {}
        assertTrue(r.library.value.bindings.isEmpty())
    }
    @Test fun packRoundTripAndConflictsPreserveExistingChoices()=runBlocking {
        val r=SoundRepository(context,auth); r.load(); r.assign("global",SoundEvent.MUSIC,listOf("music_workshop"))
        r.exportPack(pack); r.assign("global",SoundEvent.MUSIC,null); r.importPack(pack)
        assertEquals(listOf("music_workshop"),r.library.value.bindings["global|MUSIC"])
        r.assign("global",SoundEvent.MUSIC,listOf("music_study"))
        try { r.importPack(pack); fail() } catch(_:IllegalArgumentException) {}
        assertEquals(listOf("music_study"),r.library.value.bindings["global|MUSIC"])
    }
    @Test fun traversalAndMissingAudioCannotPartiallyChangeLibrary()=runBlocking {
        val r=SoundRepository(context,auth); r.load()
        val out=ByteArrayOutputStream(); ZipOutputStream(out).use { it.putNextEntry(ZipEntry("../library.json")); it.write("{}".toByteArray()); it.closeEntry() }
        File(context.filesDir,"test.zip").writeBytes(out.toByteArray())
        try { r.importPack(pack); fail() } catch(_:IllegalArgumentException) {}
        assertEquals(SoundLibrary(),r.library.value)
    }
    @Test fun invalidAssignmentsDoNotOverwriteSavedConfiguration()=runBlocking {
        val r=SoundRepository(context,auth); r.load(); r.assign("global",SoundEvent.MUSIC,listOf("music_lumina"))
        try { r.assign("global",SoundEvent.MUSIC,listOf("correct_1")); fail() } catch(_:IllegalArgumentException) {}
        val reread=SoundRepository(context,auth); reread.load()
        assertEquals(listOf("music_lumina"),reread.library.value.bindings["global|MUSIC"])
    }
}
