package it.lumina.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherGate
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk=[28],application=android.app.Application::class)
class RepositoryTest {
    private lateinit var db:LuminaDatabase
    private lateinit var repo:LuminaRepository
    private lateinit var gate:TeacherGate
    @Before fun setup()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        db=Room.inMemoryDatabaseBuilder(context,LuminaDatabase::class.java).allowMainThreadQueries().build()
        gate=TeacherGate(context); repo=LuminaRepository(db,gate); repo.seed()
        listOf("a","b").forEach { id -> db.dao().profile(ProfileRow(id,id,"FENN","Fenn",LuminaJson.encodeToString(Preferences()))); db.dao().assignment(AssignmentRow(id,"demo-earth",db.dao().versions().first().id)) }
    }
    @After fun close() { db.close() }
    @Test fun `seed is idempotent`()=runBlocking { repo.seed(); assertEquals(1,db.dao().versions().size); assertEquals(1,db.dao().adventures().size) }
    @Test fun `locked workshop blocks internal administrative operations`()=runBlocking { try { repo.saveDraft(Adventure()); fail("Expected authorization failure") } catch(_:IllegalStateException) {} ; try { repo.createProfile("x",Guardian.FENN,"x"); fail("Expected authorization failure") } catch(_:IllegalStateException) {} }
    @Test fun `locked gate cannot issue a capability`() { try { gate.authorize(); fail("Expected authorization failure") } catch(_:IllegalStateException) {} }
    @Test fun `session persists and resumes its version and response`()=runBlocking {
        val v=db.dao().versions().first(); val id=repo.begin("a",v.id,"demo-unit-0"); repo.checkpoint(id,"a",listOf("draft"),2,7000)
        assertEquals(id,repo.begin("a",v.id,"demo-unit-0")); assertEquals(7000L,db.dao().session(id)!!.elapsedMs); assertEquals(2,db.dao().session(id)!!.help); assertEquals(v.id,db.dao().session(id)!!.versionId)
    }
    @Test fun `locked unit cannot be entered through repository`()=runBlocking { try { repo.begin("a",db.dao().versions().first().id,"demo-unit-3"); fail("Must remain locked") } catch(_:IllegalArgumentException) {} }
    @Test fun `another profile cannot submit into a session`()=runBlocking { val id=repo.begin("a",db.dao().versions().first().id,"demo-unit-0"); try { repo.submit(id,"b",emptyList(),0,1); fail("Must reject foreign profile") } catch(_:IllegalArgumentException) {}; assertTrue(db.dao().attempts().isEmpty()) }
    @Test fun `duplicate submission does not duplicate attempt or reward`()=runBlocking {
        val id=repo.begin("a",db.dao().versions().first().id,"demo-unit-0")
        repo.submit(id,"a",emptyList(),0,500); repo.advance(id,"a")
        repo.submit(id,"a",listOf("demo-0-option-0"),0,1000); repo.submit(id,"a",listOf("demo-0-option-0"),0,1000)
        assertEquals(2,db.dao().attempts().size); assertEquals(1,db.dao().rewards().count { it.eventKey=="correct:demo-0-quiz" }); assertTrue(db.dao().rewards().all { it.profileId=="a" })
    }
    @Test fun `reward ledger enforces unique event per profile`()=runBlocking {
        val r=RewardRow("a","same",intelligence=10,at=1)
        assertTrue(db.dao().reward(r)!=-1L); assertEquals(-1L,db.dao().reward(r)); assertTrue(db.dao().reward(r.copy(profileId="b"))!=-1L); assertEquals(2,db.dao().rewards().size)
    }
    @Test fun `deleting profile cascades only its own records`()=runBlocking {
        db.dao().reward(RewardRow("a","r",at=1)); db.dao().reward(RewardRow("b","r",at=1)); db.dao().deleteProfile("a"); assertEquals(listOf("b"),db.dao().rewards().map { it.profileId }); assertEquals(1,db.dao().assignments().size)
    }
    @Test fun `successful tappa unlocks next without erasing cumulative xp`()=runBlocking {
        val v=db.dao().versions().first(); val a=LuminaJson.decodeFromString<Adventure>(v.content); val u=a.units().first(); val id=repo.begin("a",v.id,u.id)
        u.activities.forEach { activity -> val response=if(activity.type==ActivityType.REFLECTION) listOf("Sto costruendo le idee","Ho scoperto gli strati") else activity.answers; repo.submit(id,"a",response,0,2000); repo.advance(id,"a") }
        assertTrue(db.dao().session(id)!!.done); assertTrue(db.dao().progress().any { it.unitId==u.id && it.completed }); assertNotNull(repo.begin("a",v.id,a.units()[1].id)); assertTrue(db.dao().rewards().sumOf { it.intelligence+it.effort+it.growth }>0)
    }
    @Test fun `shown solution leads to focused recovery instead of whole tappa`()=runBlocking {
        val v=db.dao().versions().first(); val a=LuminaJson.decodeFromString<Adventure>(v.content); val u=a.units().first(); val id=repo.begin("a",v.id,u.id)
        u.activities.forEach { activity -> repo.submit(id,"a",if(activity.type==ActivityType.REFLECTION) listOf("Rifletto","Una scoperta") else activity.answers,if(activity.type.graded) 4 else 0,2000); repo.advance(id,"a") }
        assertTrue(db.dao().progress().isEmpty()); val recovery=repo.begin("a",v.id,u.id); val ids=LuminaJson.decodeFromString<List<String>>(db.dao().session(recovery)!!.activityIds); assertEquals(u.activities.count { it.type.graded },ids.size)
    }
    @Test fun `stale checkpoint cannot write into next activity`()=runBlocking {
        val id=repo.begin("a",db.dao().versions().first().id,"demo-unit-0")
        repo.submit(id,"a",emptyList(),0,1); repo.advance(id,"a")
        repo.checkpoint(id,"a",listOf("old answer"),4,9999,expectedCursor=0)
        val current=db.dao().session(id)!!
        assertEquals(1,current.cursor); assertEquals("[]",current.response); assertEquals(0,current.help)
    }

}
