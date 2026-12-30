package it.lumina.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.ui.AppData
import it.lumina.app.ui.visible
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class TrashTest {
    private val gate = object : TeacherAuthorization {
        var open = true
        override fun authorize(): Long { check(open); return 1L }
        override fun check(capability: Long) { check(open && capability == 1L) }
    }
    private lateinit var db: LuminaDatabase
    private lateinit var repo: LuminaRepository
    private val dao get() = repo.dao
    private lateinit var first: String
    private lateinit var second: String

    @Before fun setup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        repo = LuminaRepository(db, gate)
        first = repo.createProfile("Alba", Guardian.FENN, "Fenn")
        second = repo.createProfile("Luna", Guardian.NYX, "Nyx")
    }

    @After fun close() { db.close() }

    // Same visible name in different courses ensures cleanup uses persistent IDs.
    private fun exampleCourse(): Adventure {
        val concept = Concept(title = "Doppio")
        val questions = (1..2).map { n ->
            val answer = Option(text = (2 * n).toString())
            Activity(prompt = "Qual è il doppio di $n?", concepts = listOf(concept.id),
                options = listOf(answer, Option(text = n.toString())), answers = listOf(answer.id))
        }
        val text = Activity(type = ActivityType.TEXT, prompt = "Leggi", body = "Il doppio di uno è due e di due è quattro.")
        val unit = UnitContent(title = "I numeri", activities = listOf(text) + questions)
        return Adventure(title = "Numeri", subject = "Matematica",
            chapters = listOf(Chapter(concepts = listOf(concept), units = listOf(unit))))
    }

    private suspend fun snapshot() = AppData(
        dao.profiles(), dao.adventures(), dao.versions(), dao.assignments(), dao.attempts(),
        dao.rewards(), dao.progress(), dao.sessions(), dao.reviews(), dao.journal(), dao.unlocks()
    ).visible()

    private suspend fun refused(block: suspend () -> Unit) {
        try {
            block()
            fail("Operation should be rejected")
        } catch (_: IllegalArgumentException) {
            // Invalid transition or stale content.
        } catch (_: IllegalStateException) {
            // Locked teacher session or inaccessible adventure.
        }
    }

    private suspend fun finish(profile: String, version: String, course: Adventure) {
        val session = repo.begin(profile, version, course.units().single().id)
        for (activity in course.activities()) {
            repo.submit(session, profile, activity.answers, 0, 1000)
            repo.advance(session, profile)
        }
        assertTrue(requireNotNull(dao.session(session)).done)
    }

    @Test fun onlyUnlockedTeachersCanMoveRestoreAndPurgeDrafts() = runBlocking {
        val draft = Adventure(title = "Bozza incompleta")
        repo.saveDraft(draft)
        val saved = requireNotNull(dao.adventure(draft.id))
        gate.open = false
        refused { repo.moveToTrash(draft.id) }
        assertEquals(saved, dao.adventure(draft.id))
        gate.open = true
        refused { repo.deleteCourse(draft.id) }
        repo.moveToTrash(draft.id)
        val trashed = requireNotNull(dao.adventure(draft.id))
        assertNotNull(trashed.trashedAt)
        gate.open = false
        refused { repo.restoreFromTrash(draft.id) }
        refused { repo.deleteCourse(draft.id) }
        assertEquals(trashed, dao.adventure(draft.id))
        gate.open = true
        repo.restoreFromTrash(draft.id)
        assertEquals(saved, dao.adventure(draft.id))
        refused { repo.deleteCourse(draft.id) }
        repo.moveToTrash(draft.id)
        repo.deleteCourse(draft.id)
        assertNull(dao.adventure(draft.id))
    }

    @Test fun archiveAndTrashAreIndependentAndStaleEditorsCannotRepublish() = runBlocking {
        val course = exampleCourse()
        val version = repo.publish(course, setOf(first))
        repo.archive(course.id)
        val archived = requireNotNull(dao.adventure(course.id))
        assertTrue(archived.archived)
        assertNull(archived.trashedAt)
        refused { repo.deleteCourse(course.id) }
        repo.moveToTrash(course.id)
        val trashed = requireNotNull(dao.adventure(course.id))
        assertNotNull(trashed.trashedAt)
        refused { repo.saveDraft(course.copy(title = "Modifica tardiva")) }
        refused { repo.publish(course, setOf(second)) }
        refused { repo.saveAuthoring(listOf(course), archived) }
        refused { repo.begin(first, version, course.units().single().id) }
        assertEquals(trashed, dao.adventure(course.id))
        assertEquals(listOf(version), dao.versions().map { it.id })
        assertEquals(listOf(first), dao.assignments().map { it.profileId })
        repo.restoreFromTrash(course.id)
        assertEquals(archived, dao.adventure(course.id))
    }

    @Test fun backupKeepsTrashAndRestoresProfileVersionsProgressAndPendingAnswers() = runBlocking {
        val course = exampleCourse()
        val unit = course.units().single().id
        val old = repo.publish(course, setOf(first, second))
        val current = repo.publish(course.copy(title = "Nuova edizione"), setOf(second))
        finish(first, old, course)
        val session = repo.begin(second, current, unit)
        repo.submit(session, second, emptyList(), 0, 100)
        repo.advance(session, second)
        repo.checkpoint(session, second, course.activities()[1].answers, 2, 4500)
        val saved = requireNotNull(dao.session(session))
        val assignments = dao.assignments().toSet()
        val attempts = dao.attempts().toSet()
        val progress = dao.progress().toSet()
        val rewards = dao.rewards().toSet()
        repo.moveToTrash(course.id)
        val trashed = requireNotNull(dao.adventure(course.id))
        assertNotNull(trashed.trashedAt)
        val hidden = snapshot()
        assertEquals(listOf(trashed), hidden.trashed)
        assertTrue(hidden.adventures.isEmpty())
        assertTrue(hidden.assigned(first).isEmpty())
        assertTrue(hidden.assigned(second).isEmpty())
        assertTrue(hidden.sessions.isEmpty())
        assertTrue(hidden.attempts.isEmpty() && hidden.progress.isEmpty() && hidden.reviews.isEmpty())
        refused { repo.checkpoint(session, second, emptyList(), 3, 5000) }
        refused { repo.submit(session, second, course.activities()[1].answers, 0, 1000) }
        refused { repo.advance(session, second) }
        refused { repo.assign(second, old) }
        refused { repo.resetCourse(second, course.id) }
        assertFalse(repo.reportCsv(first).contains(old))
        assertEquals(rewards, hidden.rewards.toSet())
        val password = newId()
        val bytes = repo.backup(password.toCharArray())
        db.clearAllTables()
        repo.restore(bytes, password.toCharArray())
        assertEquals(trashed, dao.adventure(course.id))
        refused { repo.begin(second, current, unit) }
        repo.restoreFromTrash(course.id)
        assertEquals(trashed.copy(trashedAt = null), dao.adventure(course.id))
        val active = snapshot()
        assertTrue(active.trashed.isEmpty())
        assertTrue(repo.reportCsv(first).contains(old))
        assertEquals(old, active.assigned(first).single().id)
        assertEquals(current, active.assigned(second).single().id)
        assertEquals(assignments, dao.assignments().toSet())
        assertEquals(session, repo.begin(second, current, unit))
        assertEquals(saved, dao.session(session))
        assertEquals(attempts, dao.attempts().toSet())
        assertEquals(progress, dao.progress().toSet())
        assertEquals(rewards, dao.rewards().toSet())
    }

    @Test fun purgeClearsOnlySelectedVersionsAndGamesAndPreservesEarnedRewards() = runBlocking {
        val course = exampleCourse()
        val other = exampleCourse()
        val old = repo.publish(course, setOf(first, second))
        val current = repo.publish(course, setOf(second))
        val kept = repo.publish(other, setOf(first))
        finish(first, old, course)
        finish(second, current, course)
        finish(first, kept, other)
        val game = repo.startGame(second, current, listOf(course.units().single().id), Guardian.MILO, 1)
        val keptGame = repo.startGame(first, kept, listOf(other.units().single().id), Guardian.DRAKO, 1)
        repo.saveNote(first, "diario", "Scoperte", "Ho imparato il doppio.")
        val rewards = dao.rewards().toSet()
        assertTrue(rewards.any { it.intelligence > 0 })
        assertTrue(rewards.any { it.crystals > 0 })
        val sessions = dao.sessions().filter { it.versionId == kept }.toSet()
        val attempts = dao.attempts().filter { it.versionId == kept }.toSet()
        val progress = dao.progress().filter { it.versionId == kept }.toSet()
        repo.moveToTrash(course.id)
        assertEquals(kept, snapshot().assigned(first).single().id)
        repo.deleteCourse(course.id)
        assertTrue(snapshot().trashed.isEmpty())
        assertEquals(listOf(other.id), dao.adventures().map { it.id })
        assertEquals(listOf(kept), dao.versions().map { it.id })
        assertEquals(listOf(kept), dao.assignments().map { it.versionId })
        assertEquals(attempts, dao.attempts().toSet())
        assertEquals(sessions, dao.sessions().toSet())
        assertEquals(progress, dao.progress().toSet())
        assertEquals(other.chapters.single().concepts.single().id, dao.reviews().single().conceptId)
        assertNull(dao.game(game))
        assertNotNull(dao.game(keptGame))
        assertEquals(rewards, dao.rewards().toSet())
        assertEquals(setOf(first, second), dao.profiles().map { it.id }.toSet())
        assertEquals("diario", dao.journal().single().id)
    }
}
