package it.lumina.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherGate
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.ui.AppData
import it.lumina.app.ui.catalog
import it.lumina.app.ui.scoped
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
    private val auth=object:TeacherAuthorization {
        var allowed=false
        override fun authorize():Long { check(allowed); return 1L }
        override fun check(capability:Long) { check(allowed && capability==1L) }
    }
    @Before fun setup()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        db=Room.inMemoryDatabaseBuilder(context,LuminaDatabase::class.java).allowMainThreadQueries().build()
        gate=TeacherGate(context); repo=LuminaRepository(db,auth); repo.initialize()
        val demo=Demo.adventure(); val json=LuminaJson.encodeToString(demo)
        db.dao().adventure(AdventureRow(demo.id,demo.title,json)); db.dao().version(VersionRow("demo-version",demo.id,1,json,1))
        listOf("a","b").forEach { id -> db.dao().profile(ProfileRow(id,id,"FENN","Fenn",LuminaJson.encodeToString(Preferences()))); db.dao().assignment(AssignmentRow(id,"demo-earth",db.dao().versions().first().id)) }
    }
    @Test fun campaignGiftsOnceAndEncryptedBackup()=runBlocking {
        auth.allowed=true
        val a=course().copy(relic=Relic("La penna","Un ricordo di viaggio"))
        val version=repo.publish(a,setOf("a"))
        suspend fun finish():String {
            val session=repo.begin("a",version,a.units().single().id)
            repo.submit(session,"a",emptyList(),0,1)
            return repo.advance(session,"a").feedback
        }
        val summary=finish()
        assertTrue(summary.contains("Forziere Runico"))
        assertTrue(summary.contains("Forziere Celestiale"))
        assertTrue(summary.contains("La penna"))
        val before=snapshot().points("a")
        repo.resetCourse("a",a.id)
        assertFalse(finish().contains("Forziere"))
        assertEquals(before,snapshot().points("a"))
        val settings=LuminaJson.decodeFromString<Preferences>(snapshot().profiles.first { it.id=="a" }.settings)
        assertEquals(listOf(1,3),settings.vault.tickets)
        assertEquals(2,settings.vault.ore)
        assertEquals(a.relic,settings.vault.relics[a.id])
        repo.treasure("a",VaultAction.Pick(20,0))
        repo.treasure("a",VaultAction.Upgrade(20,1,10))
        repo.treasure("a",VaultAction.Wear(20))
        assertEquals(before.crystals-10,snapshot().points("a").crystals)
        val password=newId()
        val bytes=repo.backup(password.toCharArray())
        db.clearAllTables()
        repo.restore(bytes,password.toCharArray())
        val restored=LuminaJson.decodeFromString<Preferences>(snapshot().profiles.first { it.id=="a" }.settings)
        assertEquals(2,restored.vault.owned[20])
        assertEquals(setOf(20),restored.vault.worn)
        assertEquals(before.crystals-10,snapshot().points("a").crystals)
        assertEquals(before.xp,snapshot().points("a").xp)
    }

    @Test fun invalidInventoryCannotEnterThroughRestore()=runBlocking {
        auth.allowed=true
        val profile=db.dao().profiles().first()
        val invalid=Preferences(vault=Vault(worn=setOf(0)))
        db.dao().profile(profile.copy(settings=LuminaJson.encodeToString(invalid)))
        val password=newId()
        val bytes=repo.backup(password.toCharArray())
        db.clearAllTables()
        try {
            repo.restore(bytes,password.toCharArray())
            fail("Missing item should invalidate the inventory")
        } catch(e:IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("inventario"))
        }
        assertTrue(db.dao().profiles().isEmpty())
        assertTrue(db.dao().adventures().isEmpty())
    }

    @Test fun purchasesAreAtomicAndIsolated()=runBlocking {
        suspend fun prefs()=LuminaJson.decodeFromString<Preferences>(db.dao().profiles().first { it.id=="a" }.settings)
        val old=prefs()
        try { repo.economy("a",Economy());fail("Locked") } catch(_:IllegalStateException) {}
        val action=VaultAction.Pick(0,25)
        try { repo.treasure("a",action);fail("Overdraft") } catch(_:IllegalArgumentException) {}
        db.dao().reward(RewardRow("a","test",crystals=25,at=1))
        repo.treasure("a",action)
        try { repo.treasure("a",action);fail("Duplicate") } catch(_:IllegalArgumentException) {}
        repo.treasure("a",VaultAction.Wear(0))
        repo.preferences("a",old.copy(economy=Economy(forge=0),dark=true))
        assertEquals(10,prefs().economy.forge)
        assertEquals(setOf(0),prefs().vault.worn)
        assertEquals(0,db.dao().rewards().sumOf { it.crystals })
        assertEquals(1,db.dao().rewards().count { it.eventKey=="chest:0" })
        assertTrue(db.dao().rewards().all { it.profileId=="a" })
        auth.allowed=true
        repo.changeGuardian("a",Guardian.NAMI)
        assertEquals(setOf(0),prefs().vault.worn)
        repo.resetProfile("a")
        assertTrue(prefs().vault.owned.isEmpty())
        assertTrue(db.dao().rewards().isEmpty())
    }
    @After fun close() { db.close() }
    @Test fun scriptImportChecksAuthorizationAndRollsBackConflicts()=runBlocking {
        val existing=db.dao().adventures().single()
        val path=LuminaJson.decodeFromString<Adventure>(existing.draft)
        val fresh=path.independentCopy()
        try { repo.saveAuthoring(listOf(fresh)); fail("Locked") } catch(_:IllegalStateException) {}
        auth.allowed=true
        try { repo.saveAuthoring(listOf(fresh,path)); fail("Collision") } catch(_:IllegalArgumentException) {}
        assertNull(db.dao().adventure(fresh.id))
        repo.saveAuthoring(listOf(path.copy(title="Modifica")),existing)
        try { repo.saveAuthoring(listOf(path),existing); fail("Stale draft") } catch(_:IllegalArgumentException) {}
        assertEquals("Modifica",db.dao().adventure(existing.id)?.title)
        assertEquals(existing.draft,db.dao().versions().single().content)
    }
    @Test fun `fresh initialization never installs a default discipline`()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        val empty=Room.inMemoryDatabaseBuilder(context,LuminaDatabase::class.java).build()
        try { val fresh=LuminaRepository(empty,auth); fresh.initialize(); fresh.initialize(); assertTrue(empty.dao().adventures().isEmpty()); assertTrue(empty.dao().versions().isEmpty()) } finally { empty.close() }
    }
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
    @Test fun `shown solution still permits completion without awarding correctness points`()=runBlocking {
        val v=db.dao().versions().first(); val a=LuminaJson.decodeFromString<Adventure>(v.content); val u=a.units().first(); val id=repo.begin("a",v.id,u.id)
        u.activities.forEach { activity -> repo.submit(id,"a",if(activity.type==ActivityType.REFLECTION) listOf("Rifletto","Una scoperta") else activity.answers,if(activity.type.graded) 4 else 0,2000); repo.advance(id,"a") }
        assertTrue(db.dao().progress().any { it.completed }); assertEquals(0,db.dao().rewards().sumOf { it.intelligence })
    }
    @Test fun `stale checkpoint cannot write into next activity`()=runBlocking {
        val id=repo.begin("a",db.dao().versions().first().id,"demo-unit-0")
        repo.submit(id,"a",emptyList(),0,1); repo.advance(id,"a")
        repo.checkpoint(id,"a",listOf("old answer"),4,9999,expectedCursor=0)
        val current=db.dao().session(id)!!
        assertEquals(1,current.cursor); assertEquals("[]",current.response); assertEquals(0,current.help)
    }

    private fun duelCourse():Adventure {
        val template=course()
        val chapter=template.chapters.single()
        val u=chapter.units.single()
        fun quiz(label:String)=Activity(prompt=label,options=listOf(Option("a","Sì"),Option("b","No")),answers=listOf("a"))
        return template.copy(encounter=EncounterConfig(3,turns=1,crystals=4),chapters=listOf(
            chapter.copy(units=listOf(u.copy(activities=u.activities+quiz("Prima")+quiz("Seconda"))))))
    }

    @Test fun duelAndImmediateHealingArePersistentIndependentAndIdempotent()=runBlocking {
        auth.allowed=true
        val path=duelCourse()
        val version=repo.publish(path,setOf("a","b"))
        auth.allowed=false
        val u=path.units().single()
        val id=repo.begin("a",version,u.id)
        repo.submit(id,"a",emptyList(),0,1)
        repo.advance(id,"a")
        assertEquals(0,repo.submit(id,"a",listOf("a"),0,2).fight()!!.turn)
        repo.advance(id,"a")
        val before=snapshot().points("a")
        val missed=repo.submit(id,"a",listOf("b"),0,2)
        assertTrue(missed.fight()!!.life<100)
        assertEquals(missed,repo.submit(id,"a",listOf("a"),0,2))
        assertEquals(before,snapshot().points("a"))
        assertEquals(id,repo.begin("a",version,u.id))
        assertEquals(missed,db.dao().session(id))
        assertTrue(repo.advance(id,"a").done)
        assertTrue(db.dao().progress().any { it.profileId=="a" && it.unitId==u.id && it.completed })
        assertTrue(db.dao().attempts().wounds("b",version,u).isEmpty())
        val recovery=repo.begin("a",version,u.id,recovery=true)
        assertNull(db.dao().session(recovery)!!.duel)
        assertEquals(listOf(u.activities.last().id),LuminaJson.decodeFromString<List<String>>(db.dao().session(recovery)!!.activityIds))
        repo.submit(recovery,"a",listOf("a"),0,2)
        repo.advance(recovery,"a")
        assertTrue(db.dao().attempts().wounds("a",version,u).isEmpty())
        repeat(2) {
            val next=repo.begin("a",version,u.id)
            val restored=requireNotNull(db.dao().session(next)!!.fight())
            // The chapter bonus and the successful recovery raise the guardian’s life ceiling.
            assertEquals(100+snapshot().points("a").growth/25,restored.maxLife)
            assertEquals(restored.maxLife,restored.life)
            for(q in u.activities) {
                repo.submit(next,"a",q.answers,0,1)
                repo.advance(next,"a")
            }
            assertTrue(db.dao().session(next)!!.fight()!!.won)
        }
        assertEquals(4,db.dao().rewards().single { it.eventKey.startsWith("victory:") }.crystals)
        assertTrue(db.dao().unlocks().any { it.profileId=="a" && it.key=="win:3" })
    }

    @Test fun lastGuestAnswerCompletesTeamBattleWithoutSavingGuestEvidence()=runBlocking {
        auth.allowed=true
        val path=duelCourse()
        val version=repo.publish(path,setOf("a"))
        val id=repo.startGame("a",version,listOf(path.units().single().id),Guardian.NYX,1,cooperative=true)
        val state=LuminaJson.decodeFromString<GameState>(db.dao().game(id)!!.state)
        auth.allowed=false
        val session=state.sessionIds.single()
        repo.submit(session,"a",emptyList(),0,1)
        repo.advance(session,"a")
        repo.submit(session,"a",listOf("a"),0,2)
        assertFalse(repo.advance(session,"a").fight()!!.won)
        repo.guestAnswer(id,"a",listOf("a"))
        assertTrue(db.dao().session(session)!!.fight()!!.won)
        repo.endGame(id,"a")
        assertNull(db.dao().game(id))
        assertEquals(1,db.dao().attempts().count { it.sessionId==session && it.correct!=null })
        assertTrue(db.dao().rewards().any { it.profileId=="a" && it.eventKey.startsWith("victory:") })
    }

    @Test fun recoveryRespectsReviewOptOutAndRevealedAnswers()=runBlocking {
        auth.allowed=true
        val path=duelCourse()
        val c=path.chapters.first()
        val u=c.units.single()
        val edited=u.copy(activities=u.activities.mapIndexed { i,q -> if(i==1) q.copy(reviewable=false) else q })
        val version=repo.publish(path.copy(chapters=listOf(c.copy(units=listOf(edited)))),setOf("a"))
        val id=repo.begin("a",version,u.id)
        repo.submit(id,"a",emptyList(),0,1)
        repo.advance(id,"a")
        repo.submit(id,"a",listOf("b"),0,2)
        repo.advance(id,"a")
        repo.submit(id,"a",listOf("b"),4,2)
        repo.advance(id,"a")
        assertTrue(db.dao().attempts().wounds("a",version,edited).isEmpty())
        assertTrue(runCatching { repo.begin("a",version,u.id,recovery=true) }.isFailure)
        assertTrue(db.dao().progress().any { it.versionId==version && it.completed })
    }

    private fun course()=Adventure(title="Parole in viaggio",subject="Lingue",chapters=listOf(Chapter(title="Incontri",units=listOf(UnitContent(title="Saluti",activities=listOf(Activity(type=ActivityType.TEXT,prompt="Scopri un saluto",body="Bonjour!")))))))
    private suspend fun snapshot()=AppData(db.dao().profiles(),db.dao().adventures(),db.dao().versions(),db.dao().assignments(),db.dao().attempts(),db.dao().rewards(),db.dao().progress(),db.dao().sessions(),db.dao().reviews(),db.dao().journal(),db.dao().unlocks())
    @Test fun `example is opt in and remains an unassigned draft`()=runBlocking {
        auth.allowed=true; val id=repo.addExample()
        assertNotNull(db.dao().adventure(id)); assertTrue(db.dao().versions().none { it.adventureId==id }); assertTrue(db.dao().assignments().none { it.adventureId==id })
    }
    @Test fun `new profiles have no implicit assignments`()=runBlocking {
        auth.allowed=true; val id=repo.createProfile("Nuovo",Guardian.NYX,"Nyx")
        assertTrue(db.dao().assignments().none { it.profileId==id })
    }
    @Test fun `publication exposes named content in recipient catalog only`()=runBlocking {
        auth.allowed=true; val a=course(); repo.saveDraft(a)
        assertTrue(snapshot().catalog("a").none { it.content.id==a.id })
        val version=repo.publish(a,setOf("a")); val state=snapshot()
        assertEquals("Lingue",state.catalog("a").first { it.version.id==version }.content.subject)
        assertTrue(state.catalog("b").none { it.content.id==a.id })
        val scoped=state.scoped("a",setOf(a.id)); assertEquals(listOf(a.title),scoped.catalog("a").map { it.content.title }); assertTrue(scoped.catalog("b").isEmpty())
    }
    @Test fun `rename updates selected profiles while preserving prior version for others`()=runBlocking {
        auth.allowed=true; val a=course(); val old=repo.publish(a,setOf("a","b"))
        val new=repo.publish(a.copy(title="Nuova avventura",subject="Francese"),setOf("a"))
        assertEquals(new,db.dao().assignments().first { it.profileId=="a" && it.adventureId==a.id }.versionId)
        assertEquals(old,db.dao().assignments().first { it.profileId=="b" && it.adventureId==a.id }.versionId)
        assertEquals("Francese",snapshot().catalog("a").first { it.content.id==a.id }.content.subject)
    }
    @Test fun `default republish updates existing recipients and retains completed work`()=runBlocking {
        auth.allowed=true; val a=course(); val old=repo.publish(a,setOf("a")); val unit=a.units().first()
        val session=repo.begin("a",old,unit.id); repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        val before=db.dao().rewards(); val next=repo.publish(a.copy(title="Rinominata"))
        assertTrue(db.dao().progress().any { it.versionId==next && it.completed }); assertEquals(before,db.dao().rewards()); assertEquals(old,db.dao().attempts().single().versionId)
    }
    @Test fun `changed learning content retains history without asserting completion`()=runBlocking {
        auth.allowed=true; val a=course(); val old=repo.publish(a,setOf("a")); val unit=a.units().first()
        val session=repo.begin("a",old,unit.id); repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        val next=repo.publish(a.copy(chapters=a.chapters.map { c -> c.copy(units=c.units.map { u -> u.copy(activities=u.activities.map { it.copy(body="Un nuovo contenuto") }) }) }))
        assertTrue(db.dao().progress().any { it.versionId==old }); assertTrue(db.dao().progress().none { it.versionId==next }); assertEquals(1,db.dao().attempts().size)
    }
    @Test fun `in flight session keeps original content and carries compatible completion`()=runBlocking {
        auth.allowed=true; val a=course(); val old=repo.publish(a,setOf("a")); val session=repo.begin("a",old,a.units().first().id)
        val next=repo.publish(a.copy(title="Rinominata")); repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        assertEquals(old,db.dao().session(session)!!.versionId); assertTrue(db.dao().progress().any { it.versionId==next && it.completed })
    }
    @Test fun `hiding an adventure preserves history and other profile access`()=runBlocking {
        auth.allowed=true; val a=course(); val version=repo.publish(a,setOf("a","b")); val session=repo.begin("a",version,a.units().first().id)
        repo.submit(session,"a",emptyList(),0,1); repo.unassign("a",a.id)
        assertTrue(snapshot().catalog("a").none { it.content.id==a.id }); assertTrue(snapshot().catalog("b").any { it.content.id==a.id }); assertEquals(1,db.dao().attempts().size)
    }
    @Test fun `editable mission rewards once per day per profile and adventure`()=runBlocking {
        auth.allowed=true; val mission=MissionDefinition(title="La mia missione",objective=MissionObjective.ACTIVITIES,target=1,crystals=17)
        val a=course().copy(missions=listOf(mission)); val v=repo.publish(a,setOf("a","b")); val session=repo.begin("a",v,a.units().first().id)
        repo.submit(session,"a",emptyList(),0,1); repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        val next=repo.publish(a.copy(missions=listOf(mission.copy(title="Missione rinominata",crystals=99))))
        val repeat=repo.begin("a",next,a.units().first().id); repo.submit(repeat,"a",emptyList(),0,1)
        val rewards=db.dao().rewards().filter { it.eventKey.startsWith("mission:") }
        assertEquals(1,rewards.size); assertEquals(17,rewards.single().crystals); assertEquals("a",rewards.single().profileId)
        assertTrue(missionEvents("b",a.id,db.dao().versions(),db.dao().attempts(),db.dao().progress(),db.dao().rewards()).isEmpty())
        assertTrue(missionEvents("a","demo-earth",db.dao().versions(),db.dao().attempts(),db.dao().progress(),db.dao().rewards()).isEmpty())
    }
    @Test fun `disabled missions cannot award crystals`()=runBlocking {
        auth.allowed=true; val a=course().copy(missions=listOf(MissionDefinition(title="Sospesa",objective=MissionObjective.ACTIVITIES,target=1,enabled=false)))
        val v=repo.publish(a,setOf("a")); val session=repo.begin("a",v,a.units().first().id); repo.submit(session,"a",emptyList(),0,1)
        assertTrue(db.dao().rewards().none { it.eventKey.startsWith("mission:") })
    }
    @Test fun `invalid publication rolls back catalog changes`()=runBlocking {
        auth.allowed=true; val a=course(); val old=repo.publish(a,setOf("a"))
        try { repo.publish(a.copy(subject="")); fail("Missing realm") } catch(_:IllegalArgumentException) {}
        assertEquals(old,db.dao().assignments().first { it.adventureId==a.id }.versionId)
    }

    @Test fun `guardian change preserves profile history balances and active session`()=runBlocking {
        val v=db.dao().versions().first(); val session=repo.begin("a",v.id,"demo-unit-0")
        repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        repo.submit(session,"a",listOf("demo-0-option-0"),0,1)
        val rewards=db.dao().rewards(); val attempts=db.dao().attempts(); val saved=db.dao().session(session)
        auth.allowed=true; repo.changeGuardian("a",Guardian.NAMI)
        assertEquals("NAMI",db.dao().profiles().first { it.id=="a" }.guardian)
        assertEquals("FENN",db.dao().profiles().first { it.id=="b" }.guardian)
        assertEquals(saved,db.dao().session(session)); assertEquals(rewards,db.dao().rewards()); assertEquals(attempts,db.dao().attempts())
    }
    @Test fun `history courses enter workshop as independent editable drafts`()=runBlocking {
        auth.allowed=true
        val first=repo.addHistory("ww1"); val second=repo.addHistory("ww2")
        assertNotEquals(first,second)
        listOf(first,second).forEach { id -> assertEquals("Storia",LuminaJson.decodeFromString<Adventure>(db.dao().adventure(id)!!.draft).subject); assertTrue(db.dao().assignments().none { it.adventureId==id }) }
    }

    @Test fun `profile reset is protected isolated and preserves assignments`()=runBlocking {
        val version=db.dao().versions().first(); val session=repo.begin("a",version.id,"demo-unit-0")
        repo.submit(session,"a",emptyList(),0,1)
        db.dao().reward(RewardRow("a","test",intelligence=10,at=1)); db.dao().reward(RewardRow("b","other",intelligence=20,at=1))
        try { repo.resetProfile("a"); fail("Locked") } catch(_:IllegalStateException) {}
        auth.allowed=true; repo.resetProfile("a")
        assertTrue(db.dao().attempts().isEmpty()); assertTrue(db.dao().sessions().isEmpty())
        assertEquals(listOf("b"),db.dao().rewards().map { it.profileId }); assertEquals(2,db.dao().assignments().size)
        val p=db.dao().profiles().first { it.id=="a" }; assertTrue(LuminaJson.decodeFromString<Preferences>(p.settings).guardianSelectionRequired)
        auth.allowed=false
        try { repo.chooseInitialGuardian("a",Guardian.NYX); fail("Locked") } catch(_:IllegalStateException) {}
        auth.allowed=true; repo.chooseInitialGuardian("a",Guardian.NYX)
        assertEquals("NYX",db.dao().profiles().first { it.id=="a" }.guardian)
    }
    @Test fun `course restart preserves rewards and deletion preserves other profiles`()=runBlocking {
        val v=db.dao().versions().first(); val session=repo.begin("a",v.id,"demo-unit-0"); repo.submit(session,"a",emptyList(),0,1)
        db.dao().reward(RewardRow("a","kept",intelligence=10,at=1))
        auth.allowed=true; repo.resetCourse("a",v.adventureId)
        assertTrue(db.dao().attempts().isEmpty()); assertEquals(1,db.dao().rewards().size)
        repo.moveToTrash(v.adventureId)
        repo.deleteCourse(v.adventureId)
        assertTrue(db.dao().versions().isEmpty()); assertTrue(db.dao().assignments().isEmpty()); assertEquals(2,db.dao().profiles().size)
    }
    @Test fun `retry retains error and solution exposure prevents autonomous rewards`()=runBlocking {
        val v=db.dao().versions().first(); val session=repo.begin("a",v.id,"demo-unit-0")
        repo.submit(session,"a",emptyList(),0,1); repo.advance(session,"a")
        repo.submit(session,"a",listOf("wrong"),0,1)
        repo.revealSolution(session,"a",1); repo.retry(session,"a",1)
        repo.submit(session,"a",listOf("demo-0-option-0"),0,2)
        val attempts=db.dao().attempts().filter { it.cursor==1 }
        assertEquals(2,attempts.size); assertEquals(false,attempts.first().correct); assertEquals(4,attempts.last().help)
        assertEquals(0,db.dao().rewards().sumOf { it.intelligence })
    }
    @Test fun `guest answers stay temporary and never enter learner attempts`()=runBlocking {
        auth.allowed=true
        val questions=List(4) { n -> Activity(prompt="Domanda $n",options=listOf(Option(id="yes$n",text="Sì"),Option(id="no$n",text="No")),answers=listOf("yes$n")) }
        val a=Adventure(title="Partita",subject="Materia",chapters=listOf(Chapter(units=listOf(UnitContent(activities=questions)))))
        val v=repo.publish(a,setOf("a")); val id=repo.startGame("a",v,a.units().map { it.id },Guardian.NYX,2)
        val game=LuminaJson.decodeFromString<GameState>(db.dao().game(id)!!.state); val session=game.sessionIds.single()
        val ownIds=LuminaJson.decodeFromString<List<String>>(db.dao().session(session)!!.activityIds)
        ownIds.forEachIndexed { index,q ->
            repo.submit(session,"a",a.activities().first { it.id==q }.answers,0,1); repo.advance(session,"a")
            val guestId=game.guestQuizIds.single()[index]; repo.guestAnswer(id,"a",a.activities().first { it.id==guestId }.answers)
        }
        assertEquals(2,db.dao().attempts().count { it.sessionId==session }); assertTrue(db.dao().progress().any { it.versionId==v && it.completed })
        assertEquals(2,LuminaJson.decodeFromString<GameState>(db.dao().game(id)!!.state).answers.size)
        repo.endGame(id,"a"); assertNull(db.dao().game(id)); assertEquals(2,db.dao().attempts().count { it.sessionId==session })
    }

}
