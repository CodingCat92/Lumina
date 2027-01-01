package it.lumina.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class AdventureWorkTest {
    private val gate = object : TeacherAuthorization {
        @Volatile var session = 1L
        override fun authorize(): Long { check(session != 0L); return session }
        override fun check(capability: Long) { check(authorize() == capability) }
    }
    private lateinit var folder: File
    private lateinit var store: AdventureStore
    private lateinit var runner: AdventureRunner
    private val spec = ScriptSpec(subject = "Scienze", topic = "Acqua", units = 1,
        readings = 1, quizzes = 1, alternatives = 2)
    private val initial = AdventureWork(AdventurePlan.start(spec))
    private val index = """@LUMINA 2
@REGNO Scienze
@AVVENTURA Acqua
@CAPITOLO Il ciclo
@AMBIENTE Ghiacciaio
@NARRAZIONE Saliamo verso la vetta.
@TAPPA Pioggia
@FINE_TAPPA
@FINE_CAPITOLO
@FINE_AVVENTURA
@FINE_REGNO
@FINE_LUMINA"""
    private val step = """@LUMINA 2
@TAPPA Pioggia
@LETTURA Le gocce
La pioggia è acqua liquida.
@CONCETTO Pioggia | Acqua liquida
@FINE_LETTURA
@QUIZ Come cade la pioggia?
A) Liquida
B) Solida
@SOLUZIONE A
@SPIEGAZIONE Cadono gocce liquide.
@AIUTO 1 Acqua
@AIUTO 2 Gocce
@AIUTO 3 Scorre
@AIUTO 4 È liquida
@CONCETTO Pioggia
@DIFFICOLTA 1
@FINE_QUIZ
@FINE_TAPPA
@FINE_LUMINA"""

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        folder = File(context.noBackupFilesDir, newId()).apply { check(mkdirs()) }
        store = AdventureStore(folder, gate)
        runner = AdventureRunner(gate, store)
    }

    @After fun cleanup() { folder.deleteRecursively() }

    private inline fun <reified E : Exception> expect(block: () -> Unit) {
        try {
            block()
            fail("Expected ${E::class.simpleName}")
        } catch (e: Exception) {
            if (e !is E) throw e
        }
    }

    @Test fun manualPreviewNeedsAnUnchangedReplyAndTheSameTeacherSession() = runBlocking {
        val work = AdventureWork(initial.plan.accept(index))
        store.replace(null,work,gate.authorize())
        val invalid = runner.inspect(work,step.removeSuffix("@FINE_LUMINA"))
        assertNull(invalid.preview.next)
        expect<IllegalArgumentException> { runner.confirm(invalid,invalid.original) }
        val text = step.replace("\n@FINE_LUMINA"," @FINE_LUMINA")
        val verified = runner.inspect(work,text)
        assertTrue(verified.preview.next!!.done)
        expect<IllegalArgumentException> { runner.confirm(verified,text+" ") }
        gate.session++
        expect<IllegalStateException> { runner.confirm(verified,text) }
        assertEquals(work,store.load())
        val current = runner.inspect(work,text)
        val saved = runner.confirm(current,text)
        assertEquals(saved,store.load())
        expect<IllegalArgumentException> { runner.confirm(current,text) }
        assertEquals(saved,store.load())
    }

    @Test fun cancellingBatchWhileWaitingResumesAtLastValidatedStep() = runBlocking {
        store.replace(null, initial, gate.authorize())
        val waiting = CompletableDeferred<String>()
        val saved = mutableListOf<AdventureWork>()
        val task = launch {
            runner.run(initial, true, { id, _ ->
                if (id == initial.requestId) index
                else {
                    waiting.complete(id)
                    awaitCancellation()
                }
            }, { saved += it }, { fail("Unexpected rejection") })
        }
        val pendingId = withTimeout(10_000) { waiting.await() }
        task.cancelAndJoin()
        val reopened = AdventureStore(folder, gate)
        val checkpoint = requireNotNull(reopened.load())
        assertEquals(saved.single(), checkpoint)
        assertEquals(pendingId, checkpoint.requestId)
        assertNotEquals(initial.requestId, checkpoint.requestId)
        assertEquals(1, checkpoint.remaining)
        val unitId = requireNotNull(checkpoint.plan.draft).units().single().id
        AdventureRunner(gate, reopened).run(checkpoint, true, { id, prompt ->
            assertEquals(pendingId, id)
            assertTrue(prompt.contains("@TAPPA Pioggia"))
            step
        }, { saved += it }, { fail("Unexpected rejection") })
        val result = requireNotNull(store.load())
        assertEquals(2, saved.size)
        assertEquals(saved.last(), result)
        assertTrue(result.plan.done)
        assertEquals(0, result.remaining)
        assertEquals(unitId, requireNotNull(result.plan.draft).units().single().id)
    }

    @Test fun malformedReplyRotatesTheIdWithoutRetryingOrIncludingUntrustedText() = runBlocking {
        val queued = initial.copy(ticket = true)
        store.replace(null, queued, gate.authorize())
        val invalid = index.replace("@FINE_TAPPA", "@NON_VALIDO PRIVATO_734")
        var count = 0
        val saved = mutableListOf<AdventureWork>()
        val rejected = mutableListOf<String>()
        expect<IllegalArgumentException> {
            runner.run(queued, false, { _, _ -> count++; invalid }, { saved += it }, { rejected += it })
        }
        assertEquals(1, count)
        assertEquals(listOf(invalid), rejected)
        val retry = requireNotNull(AdventureStore(folder, gate).load())
        assertEquals(saved.single(), retry)
        assertEquals(queued.plan, retry.plan)
        assertNotEquals(queued.requestId, retry.requestId)
        assertFalse(retry.ticket)
        assertTrue(retry.correction.isNotBlank())
        assertTrue(retry.prompt().contains(retry.correction))
        assertFalse(retry.prompt().contains("PRIVATO_734"))
        runner.run(retry, false, { id, _ -> assertEquals(retry.requestId, id); index },
            { saved += it }, { fail("Unexpected rejection") })
        val accepted = requireNotNull(store.load())
        assertNotNull(accepted.plan.draft)
        assertEquals("", accepted.correction)
        assertNotEquals(retry.requestId, accepted.requestId)
    }

    @Test fun pendingPollAndNetworkFailureKeepTheTicketAndId() = runBlocking {
        val queued = initial.copy(ticket = true)
        store.replace(null, queued, gate.authorize())
        var calls = 0
        runner.run(queued, false, { _, _ -> calls++; null }, { fail() }, { fail() })
        assertEquals(queued, store.load())
        expect<IOException> {
            runner.run(queued, false, { _, _ -> calls++; throw IOException() }, { fail() }, { fail() })
        }
        expect<IllegalArgumentException> {
            runner.run(queued, true, { _, _ -> fail(); null }, { fail() }, { fail() })
        }
        assertEquals(2, calls)
        assertEquals(queued, store.load())
    }

    @Test fun lockedAndReopenedSessionsCannotAcceptAnOldResponse() = runBlocking {
        val session = gate.authorize()
        store.replace(null, initial, session)
        gate.session = 0L
        expect<IllegalStateException> { store.load() }
        expect<IllegalStateException> { store.replace(initial, null, session) }
        expect<IllegalStateException> {
            runner.run(initial, false, { _, _ -> fail(); null }, { fail() }, { fail() })
        }
        gate.session = 2L
        expect<IllegalStateException> { store.replace(initial, null, session) }
        expect<IllegalStateException> {
            runner.run(initial, false, { _, _ -> gate.session = 3L; index }, { fail() }, { fail() })
        }
        assertEquals(initial, store.load())
    }

    @Test fun staleInstancesCannotOverwriteNewTicketsOrRequestIds() = runBlocking {
        val other = AdventureStore(folder, gate)
        val session = gate.authorize()
        store.replace(null, initial, session)
        val old = requireNotNull(other.load())
        val queued = initial.copy(ticket = true)
        store.replace(initial, queued, session)
        expect<IllegalArgumentException> { other.replace(old, null, session) }
        val renewed = initial.copy(requestId = newId())
        expect<IllegalArgumentException> {
            runner.run(queued, false, { _, _ ->
                other.replace(queued, renewed, session)
                index
            }, { fail() }, { fail() })
        }
        assertEquals(renewed, store.load())
        expect<IllegalArgumentException> { other.replace(old, queued, session) }
        store.replace(renewed, null, session)
        assertNull(other.load())
        expect<IllegalArgumentException> { other.replace(renewed, initial, session) }
    }

    @Test fun roomCompressesLargeDraftsAndVersionsAndReadsLegacyJson() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LuminaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val dao = db.dao()
            val reading = Activity(type = ActivityType.TEXT, body = "L’acqua è liquida.\n".repeat(110_000))
            val chapter = Chapter(units = listOf(UnitContent(activities = listOf(reading))))
            val course = Adventure(title = "Acqua", chapters = listOf(chapter))
            val json = LuminaJson.encodeToString(course)
            assertTrue(json.toByteArray().size > 2 * 1024 * 1024)
            val draft = AdventureRow(course.id, course.title, json)
            val version = VersionRow(newId(), course.id, 1, json, 42L)
            dao.adventure(draft)
            dao.version(version)
            val raw = requireNotNull(dao.storedAdventure(course.id)).draft
            assertTrue(raw.startsWith("lumina-gzip-1:"))
            assertTrue(raw.length < 1_800_000)
            assertTrue(requireNotNull(dao.storedVersion(version.id)).content.startsWith("lumina-gzip-1:"))
            assertEquals(draft, dao.adventure(course.id))
            assertEquals(version, dao.version(version.id))
            assertEquals(listOf(draft), dao.adventures())
            assertEquals(listOf(version), dao.versions())
            assertEquals(listOf(draft), dao.adventuresFlow().first())
            assertEquals(listOf(version), dao.versionsFlow().first())
            expect<IllegalArgumentException> { dao.adventure(draft.copy(title = "x".repeat(1_800_000))) }
            assertEquals(draft, dao.adventure(course.id))
            val legacy = draft.copy(draft = LuminaJson.encodeToString(course.copy(chapters = emptyList())))
            dao.storedAdventure(legacy)
            assertEquals(legacy, dao.adventure(course.id))
            assertEquals(version, dao.version(version.id))
        } finally { db.close() }
    }
}
