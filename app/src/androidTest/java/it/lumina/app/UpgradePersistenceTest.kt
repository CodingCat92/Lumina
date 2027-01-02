package it.lumina.app

import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import it.lumina.app.data.*
import it.lumina.app.security.TeacherGate
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Test
import org.junit.Assert.*

/** Executed in two separate instrumentation processes, with adb install -r between them.
 * Synthetic credentials only inside the test APK, never a production recovery PIN. */
class UpgradePersistenceTest {
    private fun access()=EntryPointAccessors.fromApplication(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext,UpgradeAccess::class.java)
    @Test fun seedBeforeUpdate()=runBlocking {
        val access=access(); val gate=access.gate(); val repo=access.repository()
        assertFalse(gate.configured.first()); gate.setup("584193","584193")
        val profile=repo.createProfile("Aggiornamento test",Guardian.FENN,"Aurora")
        val course=HistoryCourses.adventure("ww1"); val version=repo.publish(course,setOf(profile))
        val session=repo.begin(profile,version,course.units().first().id)
        repo.submit(session,profile,emptyList(),0,1); repo.advance(session,profile)
        repo.submit(session,profile,course.units().first().activities[1].answers,0,500); repo.advance(session,profile)
        repo.checkpoint(session,profile,listOf("Risposta da riprendere"),2,7000)
        // The signed 0.13 installs an item through the same teacher and pupil operations as the UI.
        repo.economy(profile,Economy(prices=listOf(0,50,100,200,400,750)))
        repo.treasure(profile,VaultAction.Pick(0,0))
        repo.treasure(profile,VaultAction.Wear(0))
        repo.changeGuardian(profile,Guardian.NAMI)
        repo.saveNote(profile,"upgrade-note","Il mio appunto","Un collegamento fra eventi")
        repo.unlockUnit(profile,version,course.units().first().id)
        gate.close()
        assertFalse(gate.unlocked.value)
    }
    @Test fun verifyAfterUpdate()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        @Suppress("DEPRECATION") val version=context.packageManager.getPackageInfo(context.packageName,0).versionCode
        assertEquals(BuildConfig.VERSION_CODE,version)
        assertTrue("The installed app must be newer than the seed build", version > 17)
        val access=access(); val gate=access.gate(); val repo=access.repository()
        assertTrue(gate.configured.first()); assertFalse(gate.unlocked.value)
        assertFalse(gate.unlock("584194")); assertTrue(gate.unlock("584193"))
        val profile=repo.dao.profiles().single()
        // The signed 0.13 created this active course with its original assignment.
        val course=repo.dao.adventures().single()
        assertNull(course.trashedAt)
        val assigned=repo.dao.assignments()
        val pending=repo.dao.sessions()
        repo.moveToTrash(course.id)
        assertNotNull(repo.dao.adventure(course.id)?.trashedAt)
        repo.restoreFromTrash(course.id)
        assertEquals(course,repo.dao.adventure(course.id))
        assertEquals(assigned,repo.dao.assignments())
        assertEquals(pending,repo.dao.sessions())
        val prefs=LuminaJson.decodeFromString<Preferences>(profile.settings)
        assertTrue(prefs.audio.muted)
        assertEquals(0,prefs.economy.prices.first())
        assertEquals(mapOf(0 to 1),prefs.vault.owned)
        assertEquals(setOf(0),prefs.vault.worn)
        assertEquals(1,repo.dao.rewards().count { it.eventKey=="chest:0" })
        assertEquals("NAMI",profile.guardian); assertEquals("Aurora",profile.guardianName)
        val session=repo.dao.sessions().single()
        assertEquals(2,session.cursor); assertEquals(2,session.help); assertEquals(7000L,session.elapsedMs)
        assertTrue(session.response.contains("Risposta da riprendere"))
        assertEquals(2,repo.dao.attempts().size)
        assertTrue(repo.dao.rewards().sumOf { it.intelligence }>0)
        assertTrue(repo.dao.progress().single().completed)
        assertEquals("Il mio appunto",repo.dao.journal().single().title)
        assertEquals(session.id,repo.begin(profile.id,session.versionId,session.unitId))
        try { gate.change("584194","584195","584195"); fail("Old PIN required") } catch(_:IllegalArgumentException) {}
        assertTrue(gate.unlock("584193"))
        val sounds=it.lumina.app.audio.SoundRepository(context,gate); sounds.load()
        sounds.assign("global",SoundEvent.MUSIC,listOf("music_mystery"))
        assertTrue(java.io.File(context.filesDir,"sound-library/library.json").exists())
        gate.close()
    }
    @Test fun requestFactoryReset()=runBlocking {
        val gate=access().gate(); assertTrue(gate.unlock("584193"))
        val reset=it.lumina.app.security.FactoryReset(InstrumentationRegistry.getInstrumentation().targetContext,gate)
        try { reset.execute("000000"); fail("Wrong PIN must not reset") } catch(_:IllegalArgumentException) {}
        assertTrue(gate.configured.first())
        reset.execute("584193") // Android stops this instrumentation process as part of data clearing.
    }
    @Test fun verifyFactoryReset()=runBlocking {
        val access=access(); val gate=access.gate(); val repo=access.repository()
        assertFalse(gate.configured.first()); assertFalse(gate.unlocked.value)
        assertFalse(java.io.File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,"sound-library/library.json").exists())
        assertTrue(repo.dao.profiles().isEmpty()); assertTrue(repo.dao.adventures().isEmpty())
        assertTrue(repo.dao.versions().isEmpty()); assertTrue(repo.dao.sessions().isEmpty()); assertTrue(repo.dao.rewards().isEmpty())
        gate.setup("193485","193485"); gate.close(); assertTrue(gate.unlock("193485"))
        assertFalse(gate.unlock("584193"))
    }

}
