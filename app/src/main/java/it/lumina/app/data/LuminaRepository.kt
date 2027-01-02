package it.lumina.app.data

import androidx.room.withTransaction
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable data class BackupData(val schema:Int=1,val profiles:List<ProfileRow>,val adventures:List<AdventureRow>,val versions:List<VersionRow>,val assignments:List<AssignmentRow>,val sessions:List<SessionRow>,val attempts:List<AttemptRow>,val rewards:List<RewardRow>,val progress:List<ProgressRow>,val reviews:List<ReviewRow>,val journal:List<JournalRow>,val unlocks:List<UnlockRow>,val pictures:List<PictureRow> = emptyList())

@Singleton class LuminaRepository @Inject constructor(val db:LuminaDatabase,private val gate:TeacherAuthorization) {
    val dao=db.dao()
    private val sessionMutex=Mutex()
    /** Fresh installations are deliberately empty. Examples are explicit teacher actions. */
    suspend fun initialize() = withContext(Dispatchers.IO) { db.openHelper.writableDatabase; Unit }
    suspend fun addExample():String {
        gate.authorize()
        val example=Demo.adventure().independentCopy().copy(title=Demo.adventure().title)
        saveDraft(example)
        return example.id
    }
    suspend fun addHistory(key:String):String {
        gate.authorize()
        val original=HistoryCourses.adventure(key)
        val copy=original.independentCopy().copy(title=original.title)
        saveDraft(copy)
        return copy.id
    }
    /** Cosmetic choice only: all learning records remain attached to the same profile ID. */
    suspend fun changeGuardian(profileId:String,guardian:Guardian) {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            val p=requireNotNull(dao.profiles().find { it.id==profileId })
            val name=if(p.guardianName==Guardian.valueOf(p.guardian).title) guardian.title else p.guardianName
            dao.profile(p.copy(guardian=guardian.name,guardianName=name))
        }
    }
    /** Atomic profile restart: preserve identity, accessibility and assignments; erase learner data. */
    suspend fun resetProfile(profileId:String) = sessionMutex.withLock {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            val p=requireNotNull(dao.profiles().find { it.id==profileId })
            val assigned=dao.assignments().filter { it.profileId==profileId }
            val prefs=LuminaJson.decodeFromString<Preferences>(p.settings)
            dao.deleteProfile(profileId)
            dao.profile(p.copy(guardian=Guardian.FENN.name,guardianName=Guardian.FENN.title,
                settings=LuminaJson.encodeToString(prefs.copy(guardianSelectionRequired=true,vault=Vault()))))
            assigned.forEach { dao.assignment(it) }
        }
    }
    suspend fun chooseInitialGuardian(profileId:String,guardian:Guardian) {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            val p=requireNotNull(dao.profiles().find { it.id==profileId })
            val prefs=LuminaJson.decodeFromString<Preferences>(p.settings)
            require(prefs.guardianSelectionRequired)
            dao.profile(p.copy(guardian=guardian.name,guardianName=guardian.title,
                settings=LuminaJson.encodeToString(prefs.copy(guardianSelectionRequired=false))))
        }
    }
    /** New immutable version for already installed courses, without deleting their history. */
    suspend fun useCompletion(id:String):String {
        gate.authorize()
        val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.adventure(id)).draft)
        return publish(a.copy(rules=a.rules.copy(unlock=UnlockMode.COMPLETION)))
    }
    /** Check the parent inside the same transaction as the write, even for an old editor or session. */
    private suspend fun requireOutsideTrash(id:String) {
        check(!dao.inTrash(id)) { "L’avventura è nel Cestino. Ripristinala prima di continuare." }
    }

    private suspend fun requireAvailableVersion(id:String) {
        check(dao.versionAvailable(id)) { "Questa avventura non è disponibile." }
    }

    private suspend fun activeSession(id:String):SessionRow {
        val session=requireNotNull(dao.session(id)) { "Sessione non disponibile." }
        requireAvailableVersion(session.versionId)
        return session
    }

    private suspend fun activeGame(row:GameRow):GameState {
        val state=LuminaJson.decodeFromString<GameState>(row.state)
        requireAvailableVersion(state.versionId)
        return state
    }

    // Archiving and trashing are independent. Retain the previous state and all assignments.
    suspend fun moveToTrash(id:String) = changeTrashState(id, restore=false)
    suspend fun restoreFromTrash(id:String) = changeTrashState(id, restore=true)

    private suspend fun changeTrashState(id:String, restore:Boolean) {
        val cap=gate.authorize()
        sessionMutex.withLock {
            db.withTransaction {
                gate.check(cap)
                val updated=if (restore) dao.restoreFromTrash(id) else dao.moveToTrash(id,System.currentTimeMillis())
                check(updated==1) { "L’avventura è già stata spostata o eliminata." }
                gate.check(cap)
            }
        }
    }

    private suspend fun clearCourse(profiles:List<String>,adventureId:String) {
        val versions=dao.versions()
        val target=versions.filter { it.adventureId==adventureId }
        if (target.isEmpty()) return
        val ids=target.map { it.id }.toSet()
        fun concepts(version:VersionRow) = LuminaJson.decodeFromString<Adventure>(version.content)
            .chapters.flatMap { c -> c.concepts.map { it.id } }
        // A legacy copy can share concept identifiers. Never delete another course’s schedule.
        val removed=target.flatMap(::concepts).toMutableSet()
        for (version in versions) {
            if (removed.isEmpty()) break
            if (version.id !in ids) removed.removeAll(concepts(version).toSet())
        }
        val chunks=removed.chunked(900) // Older SQLite builds allow 999 bound parameters.
        profiles.forEach { profileId ->
            dao.gameForProfile(profileId)?.let { game ->
                if (LuminaJson.decodeFromString<GameState>(game.state).versionId in ids) dao.deleteGame(game.id)
            }
            dao.clearCourseSessions(profileId,adventureId)
            dao.clearCourseProgress(profileId,adventureId)
            chunks.forEach { dao.clearReviews(profileId,it) }
        }
    }

    suspend fun resetCourse(profileId:String,adventureId:String) = sessionMutex.withLock {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            requireOutsideTrash(adventureId)
            clearCourse(listOf(profileId),adventureId)
            gate.check(cap)
        }
    }

    /** Irreversible, and only valid after a separate trip to the trash. Keep rewards and journals. */
    suspend fun deleteCourse(adventureId:String) {
        val cap=gate.authorize()
        sessionMutex.withLock {
            db.withTransaction {
                gate.check(cap)
                check(dao.inTrash(adventureId)) { "Puoi eliminare definitivamente solo dal Cestino." }
                clearCourse(dao.profiles().map { it.id },adventureId)
                dao.deleteAssignments(adventureId)
                dao.deleteVersions(adventureId)
                check(dao.deleteAdventure(adventureId)==1) { "L’avventura non è più nel Cestino." }
                gate.check(cap)
            }
        }
    }
    suspend fun createProfile(name:String,guardian:Guardian,guardianName:String):String {
        val cap=gate.authorize(); require(name.isNotBlank()) { "Inserisci un nome o pseudonimo." }
        val id=newId()
        db.withTransaction {
            gate.check(cap)
            dao.profile(ProfileRow(id,name.trim(),guardian.name,guardianName.ifBlank { guardian.title },LuminaJson.encodeToString(Preferences())))

        }; return id
    }
    suspend fun editProfile(profile:ProfileRow) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); require(profile.name.isNotBlank()); dao.profile(profile.copy(settings=dao.profiles().first { it.id==profile.id }.settings)) } }
    suspend fun removeProfile(id:String) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); require(dao.profiles().size>1) { "Conserva almeno un profilo." }; dao.deleteProfile(id) } }
    suspend fun preferences(id:String,settings:Preferences) { db.withTransaction { val p=dao.profiles().first { it.id==id }; val current=LuminaJson.decodeFromString<Preferences>(p.settings)
        writeSettings(p,settings.copy(economy=current.economy,vault=current.vault,guardianSelectionRequired=current.guardianSelectionRequired)) } }
    private suspend fun writeSettings(p:ProfileRow,prefs:Preferences) {
        dao.profile(p.copy(settings=LuminaJson.encodeToString(prefs)))
    }
    private suspend fun total(id:String)=dao.rewards().filter { it.profileId==id }.fold(Points()) { sum,r ->
        sum+Points(r.intelligence,r.effort,r.concentration,r.growth,r.crystals)
    }
    suspend fun economy(id:String,e:Economy) {
        val cap=gate.authorize()
        require(e.valid()) { "Controlla i valori e l’ordine dei livelli evolutivi." }
        db.withTransaction {
            val p=dao.profiles().first { it.id==id }
            val prefs=LuminaJson.decodeFromString<Preferences>(p.settings)
            val earned=prefs.vault.reached(prefs.economy,Progression.level(total(id).xp).number)
            gate.check(cap)
            writeSettings(p,prefs.copy(economy=e,vault=prefs.vault.copy(stage=earned)))
        }
    }
    suspend fun treasure(id:String,action:VaultAction) {
        db.withTransaction {
            val p=dao.profiles().first { it.id==id }
            val prefs=LuminaJson.decodeFromString<Preferences>(p.settings)
            require(!prefs.guardianSelectionRequired)
            val change=prefs.vault.applyAction(action,prefs.economy,total(id))
            if(change.key.isNotEmpty()) check(dao.reward(RewardRow(id,change.key,crystals=-change.cost,at=System.currentTimeMillis()))!=-1L)
            writeSettings(p,prefs.copy(vault=change.next))
        }
    }
    private suspend fun badge(profile:String,title:String,now:Long) {
        if(dao.unlock(UnlockRow(profile,title,now))!=-1L) {
            val settings=LuminaJson.decodeFromString<Preferences>(dao.profiles().first { it.id==profile }.settings)
            reward(profile,"badge:"+title,Points(crystals=settings.economy.award),now)
        }
    }
    suspend fun saveDraft(a:Adventure) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); requireOutsideTrash(a.id); dao.adventure(AdventureRow(a.id,a.title,LuminaJson.encodeToString(a),dao.adventure(a.id)?.archived ?: false)) } }
    /** One PIN-protected transaction for the whole import. Never overwrite a changed target. */
    suspend fun saveAuthoring(drafts:List<Adventure>, expected:AdventureRow?=null) {
        val cap=gate.authorize()
        require(drafts.isNotEmpty() && drafts.distinctBy { it.id }.size==drafts.size)
        if(expected!=null) require(drafts.single().id==expected.id)
        db.withTransaction {
            drafts.forEach { a ->
                gate.check(cap)
                requireOutsideTrash(a.id)
                require(dao.adventure(a.id)==expected) { "La bozza è cambiata. Controlla la destinazione e ripeti l’anteprima." }
                val row=AdventureRow(a.id,a.title,LuminaJson.encodeToString(a),expected?.archived ?: false)
                dao.adventure(row)
            }
            gate.check(cap)
        }
    }
    suspend fun archive(id:String) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); requireOutsideTrash(id); val row=requireNotNull(dao.adventure(id)); dao.adventure(row.copy(archived=!row.archived)) } }
    /** Publication and distribution are a single transaction; drafts never leak to students. */
    suspend fun publish(a:Adventure,profileIds:Set<String>?=null):String {
        val cap=gate.authorize(); require(Validator.adventure(a).isEmpty()) { Validator.adventure(a).joinToString("\n") }
        return db.withTransaction {
            gate.check(cap)
            requireOutsideTrash(a.id)
            val recipients=profileIds ?: dao.assignments().filter { it.adventureId==a.id }.map { it.profileId }.toSet()
            require(recipients.all { id -> dao.profiles().any { it.id==id } }) { "Profilo non disponibile." }
            dao.adventure(AdventureRow(a.id,a.title,LuminaJson.encodeToString(a)))
            val number=(dao.versions().filter { it.adventureId==a.id }.maxOfOrNull { it.number } ?: 0)+1
            val student = a.forStudents()
            if (student.pictureIds().isNotEmpty()) require(dao.pictureIds().containsAll(student.pictureIds())) {
                "Immagine mancante. Sostituiscila prima di pubblicare."
            }
            val version=VersionRow(newId(),a.id,number,LuminaJson.encodeToString(student),System.currentTimeMillis())
            dao.version(version)
            recipients.forEach { assignInTransaction(it,version) }
            version.id
        }
    }
    private suspend fun carryProgress(profileId:String,from:VersionRow,to:VersionRow) {
        val compatible=VersionPolicy.compatibleUnits(LuminaJson.decodeFromString(from.content),LuminaJson.decodeFromString(to.content))
        dao.progress().filter { it.profileId==profileId && it.versionId==from.id && it.completed && it.unitId in compatible }
            .forEach { dao.progress(it.copy(versionId=to.id)) }
    }
    private suspend fun assignInTransaction(profileId:String,version:VersionRow) {
        val old=dao.assignments().firstOrNull { it.profileId==profileId && it.adventureId==version.adventureId }
        old?.let { assignment -> dao.version(assignment.versionId)?.let { carryProgress(profileId,it,version) } }
        dao.assignment(AssignmentRow(profileId,version.adventureId,version.id))
    }
    suspend fun assign(profileId:String,versionId:String) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); requireAvailableVersion(versionId); assignInTransaction(profileId,requireNotNull(dao.version(versionId))) } }
    suspend fun unassign(profileId:String,adventureId:String) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); requireOutsideTrash(adventureId); dao.unassign(profileId,adventureId) } }
    suspend fun unlockUnit(profileId:String,versionId:String,unitId:String) { val cap=gate.authorize(); db.withTransaction { gate.check(cap); requireAvailableVersion(versionId); dao.progress(ProgressRow(profileId,versionId,unitId,true,System.currentTimeMillis())) } }
    private suspend fun prepareDuel(profileId:String, versionId:String, course:Adventure,
                                    unitId:String, quizCount:Int, team:Boolean=false):String? {
        val config=course.duelFor(unitId) ?: return null
        val prefs=LuminaJson.decodeFromString<Preferences>(dao.profiles().first { it.id==profileId }.settings)
        val missing=dao.attempts().wounds(profileId,versionId,course.units().first { it.id==unitId }).size
        // Both players get the same number of turns in the arena.
        val battle=DuelState.start(if(team) config.copy(turns=config.turns.coerceAtMost(quizCount)*2) else config,
            if(team) quizCount*2 else quizCount,total(profileId),prefs,missing) ?: return null
        return LuminaJson.encodeToString(battle)
    }

    /** Called under the same Room transaction as the answer. No extra reward for retries. */
    private suspend fun recordBoss(session:SessionRow, now:Long):Boolean {
        val battle=session.fight() ?: return false
        if (battle.turn==0 || battle.action==ActionKind.READY) return false
        val boss=battle.config.boss
        dao.unlock(UnlockRow(session.profileId,"boss:$boss",now))
        if(!battle.won) return false
        dao.unlock(UnlockRow(session.profileId,"win:$boss",now))
        return reward(session.profileId,"victory:${session.unitId}:$boss",Points(crystals=battle.config.crystals),now)
    }
    suspend fun begin(profileId:String,versionId:String,unitId:String,review:Boolean=false,recovery:Boolean=false):String = sessionMutex.withLock {
        db.withTransaction {
            requireAvailableVersion(versionId)
            require(dao.assignments().any { it.profileId==profileId && it.versionId==versionId }) { "Percorso non assegnato." }
            val version=requireNotNull(dao.version(versionId)); val a=LuminaJson.decodeFromString<Adventure>(version.content)
            val unit=a.units().first { it.id==unitId }; val now=System.currentTimeMillis()
            val index=a.units().indexOf(unit)
            val complete=dao.progress().filter { it.profileId==profileId && it.versionId==versionId && it.completed }.map { it.unitId }.toSet()
            require(index==0 || unitId in complete || a.units()[index-1].id in complete) { "Questa tappa è ancora bloccata." }
            val previous=dao.sessions().lastOrNull { it.profileId==profileId && it.versionId==versionId && it.unitId==unitId && !it.done && when {
                recovery -> it.reviewKey?.startsWith("heal:")==true
                review -> it.reviewKey?.startsWith("review:")==true
                else -> it.reviewKey==null
            } }
            if(previous!=null) return@withTransaction previous.id
            var reviewKey:String?=null
            val activities=if(recovery) {
                val missing=dao.attempts().wounds(profileId,versionId,unit)
                reviewKey="heal:$unitId"
                unit.activities.filter { it.type.graded && it.id in missing }.also {
                    require(it.isNotEmpty()) { "Lo scudo è già risanato." }
                }
            } else if(review) {
                val attempts=dao.visibleAttempts(profileId)
                val encountered=attempts.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
                val due=dao.reviews().filter { it.profileId==profileId && it.due<=now }
                val candidates=MemoryEngine.candidates(unit.activities,encountered,due.map { it.conceptId }.toSet(),attempts.lastOrNull()?.activityId)
                require(candidates.isNotEmpty()) { "Non ci sono prove disponibili per questo ripasso." }
                val concept=due.first { d -> candidates.any { d.conceptId in it.concepts } }
                reviewKey="review:${concept.conceptId}:${concept.due}"
                candidates.take(3)
            } else {
                val attempts=dao.attempts().filter { it.profileId==profileId && it.versionId==versionId && it.unitId==unitId }
                val latest=attempts.associateBy { it.activityId }
                val missing=unit.activities.filter { activity -> latest[activity.id]?.let { it.correct==false || (activity.type.graded && it.help==4) } ?: true }
                // A failed tappa resumes only the concepts needing support, keeping successful work.
                if(unitId !in complete && latest.isNotEmpty() && missing.isNotEmpty()) missing else unit.activities
            }
            val row=SessionRow(newId(),profileId,versionId,unitId,LuminaJson.encodeToString(activities.map { it.id }),reviewKey=reviewKey,
                duel=if(reviewKey==null) prepareDuel(profileId,versionId,a,unitId,activities.count { it.type in AiAuthoring.quizTypes }) else null)
            dao.session(row); row.id
        }
    }
    suspend fun checkpoint(id:String,profileId:String,response:List<String>,help:Int,elapsed:Long,expectedCursor:Int?=null) = sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId)
            if(expectedCursor!=null && s.cursor!=expectedCursor) return@withTransaction
            if(!s.submitted && !s.done) dao.session(s.copy(response=LuminaJson.encodeToString(response),help=maxOf(s.help,help.coerceIn(0,4)),elapsedMs=maxOf(s.elapsedMs,elapsed)))
        }
    }
    suspend fun submit(id:String,profileId:String,response:List<String>,help:Int,elapsed:Long,expectedCursor:Int?=null):SessionRow=sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId)
            if(s.submitted || s.done || (expectedCursor!=null && s.cursor!=expectedCursor)) return@withTransaction s
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(s.versionId)).content)
            val ids=LuminaJson.decodeFromString<List<String>>(s.activityIds)
            val activity=a.activities().first { it.id==ids[s.cursor] }
            require(activity.type==ActivityType.TEXT || response.isNotEmpty() && response.any { it.isNotBlank() }) { "Completa la risposta prima di continuare." }
            val result=Evaluator.check(activity,response); val now=System.currentTimeMillis(); val usedHelp=maxOf(s.help,help.coerceIn(0,4)); val duration=maxOf(s.elapsedMs,elapsed)
            val attempt=AttemptRow(newId(),profileId,s.versionId,s.id,s.cursor,s.unitId,activity.id,LuminaJson.encodeToString(activity.concepts),LuminaJson.encodeToString(response),result.correct,usedHelp,duration,now)
            if(dao.attempt(attempt)!=-1L) {
                val r=a.rules
                if(result.correct==true && usedHelp<4) reward(profileId,"correct:${activity.id}",Points(intelligence=r.correctPoints),now)
                if(result.correct==true && usedHelp<4) {
                    val settings=LuminaJson.decodeFromString<Preferences>(dao.profiles().first { it.id==profileId }.settings)
                    if(settings.timerDisabled || activity.timer==TimerMode.CHALLENGE && duration<=activity.seconds*1000L) reward(profileId,"focus:${activity.id}",Points(concentration=r.timedPoints),now)
                    val recovered=dao.attempts().any { it.profileId==profileId && it.activityId==activity.id && it.correct==false }
                    if(recovered) { reward(profileId,"recovered:${activity.id}",Points(growth=15,crystals=settings.economy.recovery),now); badge(profileId,"Il coraggio di riprovare",now) }
                }
                if(activity.type==ActivityType.REFLECTION) reward(profileId,"reflection:${activity.id}",Points(growth=r.reflectionPoints),now)
                activity.concepts.forEach { concept ->
                    if(result.correct!=null) {
                        val previous=dao.reviews().firstOrNull { it.profileId==profileId && it.conceptId==concept }
                        // Practice before the due date cannot inflate spacing intervals.
                        if(previous==null || previous.due<=now || result.correct==false) {
                            val next=MemoryEngine.nextReview(previous?.intervalIndex ?: -1,result.correct==true,usedHelp,now,r.reviewDays)
                            dao.review(ReviewRow(profileId,concept,next.first,next.second))
                        }
                    }
                }
                val autonomous=dao.attempts().count { it.profileId==profileId && it.correct==true && it.help==0 }
                if(autonomous>=10) badge(profileId,"Mente brillante",now)
            }
            updateMissions(profileId,a.id,now)
            val updated=s.copy(response=LuminaJson.encodeToString(response),help=usedHelp,elapsedMs=duration,submitted=true,feedback=result.feedback,correct=result.correct)
            val next=if(updated.duel==null || result.correct==null || activity.type !in AiAuthoring.quizTypes) updated else {
                val quizIds=a.activities().filter { it.type in AiAuthoring.quizTypes }.map { it.id }.toSet()
                val index=ids.take(s.cursor).count { it in quizIds }
                updated.battleTurn(result.correct==true,if(s.reviewKey?.startsWith("game:")==true) 2*index else index)
            }
            val stored=if(next.duel!=s.duel && recordBoss(next,now)) {
                val crystals=next.fight()!!.config.crystals
                if(crystals>0) next.copy(feedback=next.feedback+"\nPrima vittoria · +$crystals cristalli") else next
            } else next
            dao.session(stored); stored
        }
    }
    suspend fun revealSolution(id:String,profileId:String,expectedCursor:Int):SessionRow = sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId && !s.done && s.cursor==expectedCursor)
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(s.versionId)).content)
            val ids=LuminaJson.decodeFromString<List<String>>(s.activityIds)
            require(a.activities().first { it.id==ids[s.cursor] }.type.graded)
            // Preserve the original attempt; any retry after exposure carries help level 4.
            s.copy(help=4).also { dao.session(it) }
        }
    }
    suspend fun retry(id:String,profileId:String,expectedCursor:Int):SessionRow = sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId && !s.done && s.cursor==expectedCursor)
            require(s.submitted && s.correct==false) { "Puoi riprovare dopo una risposta errata." }
            s.copy(submitted=false,response="[]",correct=null,feedback="").also { dao.session(it) }
        }
    }
    suspend fun advance(id:String,profileId:String,expectedCursor:Int?=null):SessionRow=sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId)
            if(expectedCursor!=null && s.cursor!=expectedCursor) return@withTransaction s
            require(s.submitted)
            if(s.done) return@withTransaction s
            val ids=LuminaJson.decodeFromString<List<String>>(s.activityIds)
            if(s.cursor+1<ids.size) return@withTransaction s.copy(cursor=s.cursor+1,help=0,elapsedMs=0,response="[]",submitted=false,feedback="",correct=null).also { dao.session(it) }
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(s.versionId)).content)
            val now=System.currentTimeMillis(); val unit=a.units().first { it.id==s.unitId }
            val attempts=dao.attempts().filter { it.profileId==profileId && it.versionId==s.versionId && it.unitId==s.unitId }
            val latest=attempts.associateBy { it.activityId }
            val canAdvance=Progression.canAdvance(if(s.reviewKey?.startsWith("game:")==true) unit.copy(activities=unit.activities.filter { it.id in ids }) else unit,latest.keys,latest.filterValues { it.correct!=null }.mapValues { (_,e) -> Evidence(e.activityId,e.correct==true,e.help,e.at) },a.rules.copy(unlock=UnlockMode.COMPLETION))
            val player=dao.profiles().first { it.id==profileId }
            val prefs=LuminaJson.decodeFromString<Preferences>(player.settings)
            val e=prefs.economy
            var vault=prefs.vault
            if(s.reviewKey!=null && !s.reviewKey.startsWith("game:")) {
                if(!s.reviewKey.startsWith("heal:") && reward(profileId,s.reviewKey,Points(effort=15,concentration=15,crystals=e.review),now))
                    vault=vault.copy(ore=vault.ore+1)
                if(dao.rewards().count { it.profileId==profileId && it.eventKey.startsWith("review:") }>=5) badge(profileId,"Custode della memoria",now)
            } else if(canAdvance) {
                dao.progress(ProgressRow(profileId,s.versionId,s.unitId,true,now))
                if(reward(profileId,"unit:${unit.id}",Points(effort=a.rules.unitPoints,crystals=e.unit),now))
                    vault=vault.copy(ore=vault.ore+2)
                badge(profileId,"La prima scintilla",now)
                val chapter=a.chapters.first { c -> c.units.any { it.id==unit.id } }
                val completed=dao.progress().filter { it.profileId==profileId && it.versionId==s.versionId && it.completed }.map { it.unitId }.toSet()
                if(chapter.units.all { it.id in completed }) {
                    if(reward(profileId,"chapter:${chapter.id}",Points(effort=a.rules.chapterEffort,growth=a.rules.chapterGrowth,crystals=e.chapter),now))
                        vault=vault.gift(e,1)
                    if(a.units().all { it.id in completed } && reward(profileId,"adventure:${a.id}",Points(crystals=e.adventure),now)) {
                        vault=vault.gift(e,3)
                        a.relic?.takeIf { it.valid() }?.let { vault=vault.copy(relics=vault.relics+(a.id to it)) }
                    }
                    badge(profileId,"Apprendista arcano",now)
                }
            }
            if(vault!=prefs.vault) writeSettings(player,prefs.copy(vault=vault))
            val current=dao.assignments().firstOrNull { it.profileId==profileId && it.adventureId==a.id }
            if(current!=null && current.versionId!=s.versionId) carryProgress(profileId,requireNotNull(dao.version(s.versionId)),requireNotNull(dao.version(current.versionId)))
            updateMissions(profileId,a.id,now)
            val summary=buildList {
                add(when {
                    s.reviewKey!=null && !s.reviewKey.startsWith("game:") -> "Ripasso completato. La memoria cresce con te."
                    canAdvance -> "Tappa completata! La prossima scoperta ti aspetta."
                    else -> "Hai fatto progressi. Riprendendo la tappa troverai soltanto le prove da consolidare."
                })
                // Report only grants made in this transaction, even if an old unit is replayed.
                val fragments=vault.ore-prefs.vault.ore
                if(fragments>0) add(if(fragments==1) "Hai ottenuto un frammento per la Forgia."
                    else "Hai ottenuto $fragments frammenti per la Forgia.")
                for(rank in vault.tickets.drop(prefs.vault.tickets.size))
                    add("Apertura in regalo · Forziere "+Treasury.chests[rank])
                if(a.id !in prefs.vault.relics) vault.relics[a.id]?.let { add("Nuova reliquia · "+it.title) }
            }
            s.copy(done=true,feedback=summary.joinToString("\n")).also { dao.session(it) }
        }
    }
    suspend fun skipOptional(id:String,profileId:String):SessionRow=sessionMutex.withLock {
        db.withTransaction {
            val s=activeSession(id); require(s.profileId==profileId && !s.submitted && !s.done)
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(s.versionId)).content)
            val ids=LuminaJson.decodeFromString<List<String>>(s.activityIds)
            require(!a.activities().first { it.id==ids[s.cursor] }.required) { "Questa prova è obbligatoria." }
            s.copy(submitted=true,feedback="Prova facoltativa saltata. Potrai tornarci quando vuoi.").also { dao.session(it) }
        }
    }
    suspend fun startGame(profileId:String,versionId:String,unitIds:List<String>,guardian:Guardian,count:Int,cooperative:Boolean=false):String = sessionMutex.withLock {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            dao.gameForProfile(profileId)?.let { existing ->
                val game=LuminaJson.decodeFromString<GameState>(existing.state)
                check(dao.versionAvailable(game.versionId)) {
                    "Il profilo ha una partita sospesa nel Cestino. Ripristina la relativa avventura per riprenderla o concluderla."
                }
                throw IllegalArgumentException("Termina prima la sessione multiplayer esistente.")
            }
            requireAvailableVersion(versionId)
            require(dao.assignments().any { it.profileId==profileId && it.versionId==versionId })
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(versionId)).content)
            val units=unitIds.map { id -> a.units().first { it.id==id } }; require(units.isNotEmpty())
            val indices=units.map { a.units().indexOf(it) }
            require(indices.zipWithNext().all { (x,y) -> y==x+1 }) { "Seleziona tappe consecutive nell’ordine del percorso." }
            val completed=dao.progress().filter { it.profileId==profileId && it.versionId==versionId && it.completed }.map { it.unitId }
            require(indices.first()==0 || a.units()[indices.first()-1].id in completed || units.first().id in completed) { "La prima tappa non è ancora accessibile." }
            val splits=units.map { Multiplayer.split(it,count) }
            if (cooperative) {
                require(units.any { a.duelFor(it.id)!=null }) { "Scegli una tappa con un Boss." }
                val prefs=LuminaJson.decodeFromString<Preferences>(dao.profiles().first { it.id==profileId }.settings)
                require(prefs.economy.encounters) { "Attiva i Boss per il profilo in Economia e Custodi." }
            }
            fun normalized(activities:List<Activity>)=activities.map { questionKey(it) }.toSet()
            require(normalized(splits.flatMap { it.first }).intersect(normalized(splits.flatMap { it.second })).isEmpty()) { "Una domanda si ripete tra i due giocatori in tappe differenti. Modifica le domande prima di avviare." }
            val id=newId()
            val sessions=units.mapIndexed { i,u ->
                val activities=u.activities.filter { it.type==ActivityType.TEXT }+splits[i].first
                val row=SessionRow(newId(),profileId,versionId,u.id,LuminaJson.encodeToString(activities.map { it.id }),reviewKey="game:$id",
                    duel=if(cooperative) prepareDuel(profileId,versionId,a,u.id,count,true) else null)
                dao.session(row); row.id
            }
            val state=GameState(versionId,sessions,unitIds,splits.map { it.second.map { q -> q.id } },guardian,cooperative=cooperative)
            dao.game(GameRow(id,profileId,LuminaJson.encodeToString(state))); id
        }
    }
    suspend fun gameCheckpoint(gameId:String,profileId:String,key:String,response:List<String>) = sessionMutex.withLock {
        db.withTransaction {
            val row=dao.game(gameId) ?: return@withTransaction
            require(row.profileId==profileId)
            val state=activeGame(row)
            dao.game(row.copy(state=LuminaJson.encodeToString(state.copy(draftKey=key,draft=response))))
        }
    }
    suspend fun guestAnswer(gameId:String,profileId:String,response:List<String>) = sessionMutex.withLock {
        db.withTransaction {
            val row=requireNotNull(dao.game(gameId)); require(row.profileId==profileId)
            val state=activeGame(row); require(dao.attempts().count { it.sessionId==state.sessionIds[state.unitIndex] && it.correct!=null }>state.guestCursor)
            val quizId=state.guestQuizIds[state.unitIndex][state.guestCursor]
            val a=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(state.versionId)).content).activities().first { it.id==quizId }
            require(response.isNotEmpty())
            val answer=GuestAnswer(quizId,response,Evaluator.check(a,response).correct==true)
            if (state.cooperative) {
                val playerSession=requireNotNull(dao.session(state.sessionIds[state.unitIndex]))
                val next=playerSession.battleTurn(answer.correct,state.guestCursor*2+1)
                if(next!=playerSession) {
                    dao.session(next)
                    recordBoss(next,System.currentTimeMillis())
                }
            }
            dao.game(row.copy(state=LuminaJson.encodeToString(state.copy(guestCursor=state.guestCursor+1,guestTurn=false,answers=state.answers+answer))))
        }
    }
    suspend fun gameTurn(gameId:String,profileId:String) = sessionMutex.withLock {
        db.withTransaction {
            val row=requireNotNull(dao.game(gameId)); require(row.profileId==profileId)
            val state=activeGame(row)
            require(state.guestCursor<state.guestQuizIds[state.unitIndex].size)
            dao.game(row.copy(state=LuminaJson.encodeToString(state.copy(guestTurn=true))))
        }
    }
    suspend fun nextGameUnit(gameId:String,profileId:String) = sessionMutex.withLock {
        db.withTransaction {
            val row=requireNotNull(dao.game(gameId)); require(row.profileId==profileId)
            val state=activeGame(row)
            require(requireNotNull(dao.session(state.sessionIds[state.unitIndex])).done && state.guestCursor==state.guestQuizIds[state.unitIndex].size)
            require(state.unitIndex+1<state.unitIds.size)
            dao.game(row.copy(state=LuminaJson.encodeToString(state.copy(unitIndex=state.unitIndex+1,guestCursor=0,guestTurn=false))))
        }
    }
    suspend fun endGame(gameId:String,profileId:String) {
        db.withTransaction { val row=requireNotNull(dao.game(gameId)); require(row.profileId==profileId); activeGame(row); dao.deleteGame(gameId) }
    }
    private suspend fun updateMissions(profileId:String,adventureId:String,now:Long) {
        val assignment=dao.assignments().firstOrNull { it.profileId==profileId && it.adventureId==adventureId } ?: return
        val adventure=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(assignment.versionId)).content)
        if(adventure.missions.none { it.enabled }) return
        val events=missionEvents(profileId,adventureId,dao.versions(),dao.attempts(),dao.progress(),dao.rewards())
        val zone=java.time.ZoneId.systemDefault(); val day=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        adventure.missions.filter { it.enabled }.forEach { mission ->
            if(MissionEngine.progress(mission,events,day,zone)>=mission.target)
                reward(profileId,MissionEngine.rewardKey(adventure.id,mission.id,day),Points(crystals=mission.crystals),now)
        }
    }
    private suspend fun reward(profile:String,key:String,points:Points,now:Long) = dao.reward(RewardRow(profile,key,points.intelligence,points.effort,points.concentration,points.growth,points.crystals,now))!=-1L
    suspend fun saveNote(profileId:String,id:String,title:String,text:String) { require(dao.profiles().any { it.id==profileId }); dao.journal(JournalRow(id,profileId,title,text,System.currentTimeMillis())) }
    suspend fun deleteNote(profileId:String,id:String) = dao.deleteNote(id,profileId)
    val pictureLabels = dao.pictureLabels()
    suspend fun loadPicture(id:String,large:Boolean) = withContext(Dispatchers.IO) { dao.picture(id)?.bitmap(large) }
    suspend fun importPicture(resolver:android.content.ContentResolver,uri:android.net.Uri):String {
        val cap=gate.authorize()
        val image=withContext(Dispatchers.IO) { readPicture(resolver,uri) }
        db.withTransaction { gate.check(cap); dao.addPicture(image) }
        return image.id
    }
    suspend fun renamePicture(id:String,title:String) {
        val cap=gate.authorize()
        require(title.isNotBlank())
        db.withTransaction { gate.check(cap); dao.renamePicture(id,title.trim().take(120)) }
    }
    suspend fun deletePicture(id:String) {
        val cap=gate.authorize()
        db.withTransaction {
            gate.check(cap)
            fun used(json:String) = id in LuminaJson.decodeFromString<Adventure>(json).pictureIds()
            require(dao.adventures().none { used(it.draft) } && dao.versions().none { used(it.content) }) {
                "Immagine ancora usata in una bozza, nel Cestino o in una versione pubblicata. Le versioni pubblicate conservano i loro file."
            }
            gate.check(cap)
            dao.deletePicture(id)
        }
    }
    suspend fun exportContent(id:String):ByteArray {
        val cap=gate.authorize()
        val row=requireNotNull(dao.adventure(id))
        require(row.trashedAt==null)
        val a=LuminaJson.decodeFromString<Adventure>(row.draft)
        val bytes=withContext(Dispatchers.IO) {
            var total=0
            val images=a.pictureIds().associateWith { key ->
                val data=requireNotNull(dao.picture(key)) { "Immagine mancante." }.bytes()
                total+=data.size
                require(total<=ContentPackage.MAX_PACKAGE) { "Il percorso supera 24 MiB. Riduci le immagini." }
                data
            }
            ContentPackage.write(a, images)
        }
        gate.check(cap)
        return bytes
    }
    suspend fun importContent(bytes:ByteArray):String {
        val cap=gate.authorize()
        val (a,images)=withContext(Dispatchers.Default) {
            val pack=ContentPackage.unpack(bytes)
            val titles=pack.course.allPictures().associate { it.asset to it.title }
            pack.course.independentCopy() to pack.images.map { (id,data) ->
                PictureRow(id,titles[id].orEmpty().take(120).ifBlank { "Immagine" },
                    java.util.Base64.getEncoder().encodeToString(data)).checked()
            }
        }
        db.withTransaction {
            gate.check(cap)
            images.forEach { dao.addPicture(it) }
            gate.check(cap)
            dao.adventure(AdventureRow(a.id,a.title,LuminaJson.encodeToString(a)))
        }
        return a.id
    }
    suspend fun backup(password:CharArray):ByteArray {
        val cap=gate.authorize()
        val snapshot=db.withTransaction {
            gate.check(cap)
            require(dao.pictureBackupSize()<32L*1024*1024) { "L’archivio immagini supera lo spazio del backup. Elimina i file inutilizzati e riprova." }
            BackupData(profiles=dao.profiles(),adventures=dao.adventures(),versions=dao.versions(),assignments=dao.assignments(),sessions=dao.sessions(),attempts=dao.attempts(),rewards=dao.rewards(),progress=dao.progress(),reviews=dao.reviews(),journal=dao.journal(),unlocks=dao.unlocks(),pictures=dao.pictures()) }
        val result=withContext(Dispatchers.Default) { val raw=LuminaJson.encodeToString(snapshot).toByteArray()
            require(raw.size<=32*1024*1024-68) { "Il backup supera 32 MiB. Elimina le immagini inutilizzate e riprova." }
            EncryptedBackup.encrypt(raw,password) }; gate.check(cap); return result
    }
    suspend fun restore(bytes:ByteArray,password:CharArray) {
        val cap=gate.authorize()
        val data=withContext(Dispatchers.Default) { LuminaJson.decodeFromString<BackupData>(EncryptedBackup.decrypt(bytes,password).toString(Charsets.UTF_8)) }
        require(data.schema==1) { "Versione del backup non supportata." }
        withContext(Dispatchers.IO) {
            data.pictures.forEach { it.checked() }
            val available=data.pictures.map { it.id }.toSet()
            require(available.size==data.pictures.size) { "Immagini duplicate nel backup." }
            for(json in data.versions.map { it.content } + data.adventures.map { it.draft }) {
                require(available.containsAll(LuminaJson.decodeFromString<Adventure>(json).pictureIds())) { "Immagine mancante nel backup." }
            }
        }
        data.profiles.forEach { row ->
            val p=LuminaJson.decodeFromString<Preferences>(row.settings)
            require(Guardian.entries.any { it.name==row.guardian } && p.vault.valid() && p.economy.valid() &&
                p.theatre.quality in 0..3 && p.theatre.sky in 0..4 && p.theatre.weather in 0..5) {
                "Il backup contiene impostazioni o un inventario del Custode non validi. Nessun dato importato."
            }
        }
        data.versions.forEach { require(Validator.adventure(LuminaJson.decodeFromString<Adventure>(it.content), historical=true).isEmpty()) }
        data.sessions.filter { it.duel!=null }.forEach { require(it.fight()!=null) { "Dati dello scontro non validi nel backup." } }
        db.withTransaction {
            gate.check(cap)
            // Merge only disjoint profiles and adventures: no silent overwrite of local history.
            require(data.profiles.none { p -> dao.profiles().any { it.id==p.id } } && data.adventures.none { a -> dao.adventures().any { it.id==a.id && (it.id!="demo-earth" || it.trashedAt!=null || a.trashedAt!=null) } }) { "Conflitto con dati locali. Ripristina su una nuova installazione configurata." }
            data.pictures.forEach { dao.addPicture(it) }
            data.profiles.forEach { dao.profile(it) }; data.adventures.forEach { dao.adventure(it) }
            val knownVersions=dao.versions().map { it.id }.toSet()
            data.versions.filterNot { it.id in knownVersions }.forEach { dao.version(it) }
            data.assignments.forEach { dao.assignment(it) }; data.sessions.forEach { dao.session(it) }
            data.attempts.forEach { dao.attempt(it) }; data.rewards.forEach { dao.reward(it) }; data.progress.forEach { dao.progress(it) }
            data.reviews.forEach { dao.review(it) }; data.journal.forEach { dao.journal(it) }; data.unlocks.forEach { dao.unlock(it) }
        }
    }
    suspend fun reportCsv(profileId:String):String {
        val cap=gate.authorize(); val rows=dao.visibleAttempts(profileId); gate.check(cap)
        fun cell(s:String)="\""+s.replace("\"","\"\"").let { if(it.startsWith("=") || it.startsWith("+") || it.startsWith("-") || it.startsWith("@")) "'"+it else it }+"\""
        return "attivita;versione;data;corretta;aiuto;millisecondi;risposta\n"+rows.joinToString("\n") { listOf(it.activityId,it.versionId,java.time.Instant.ofEpochMilli(it.at).toString(),it.correct?.toString() ?: "revisione manuale / non valutabile",it.help.toString(),it.elapsedMs.toString(),it.response).joinToString(";",transform=::cell) }
    }
}
