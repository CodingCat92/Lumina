package it.lumina.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.ui.AuthoringState
import it.lumina.app.ui.readAuthoringText
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class DidacticFileTest {
    private val source = """{"formato":"lumina-didattica-1","ambito":"Avventura","materia":"Storia",
        "avventure":[{"titolo":"L’antichità","capitoli":[{"titolo":"Le fonti","ambiente":"Rovine dimenticate",
        "narrazione":"Leggi gli indizi.","tappe":[{"titolo":"Le tracce","letture":[{"titolo":"La lettera",
        "testo":"Una lettera è una fonte scritta.","concetto":"Fonti","definizione":"Tracce del passato."}],
        "quiz":[{"tipo":"VERO_FALSO","domanda":"Una lettera è una fonte scritta?","opzioni":["Vero","Falso"],
        "soluzioni":[1],"spiegazione":"Contiene testo.","aiuti":["Pensa.","Leggi.","Cerca la firma.","È un testo."],
        "concetto":"Fonti","difficolta":1}]}]}]}]}"""
    private val spec = ScriptSpec(units = 1, readings = 1, quizzes = 1)

    @Test fun utf8FileToDraftRequiresAnOpenWorkshop() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val gate = object : TeacherAuthorization {
            var open = false
            override fun authorize(): Long { check(open); return 42L }
            override fun check(capability: Long) { check(open && capability == 42L) }
        }
        val db = Room.inMemoryDatabaseBuilder(ctx, LuminaDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = LuminaRepository(db, gate)
            val file = ctx.cacheDir.resolve("percorso.json")
            file.writeText("\uFEFF$source")
            val state = AuthoringState()
            state.configure(spec)
            state.receive(file.inputStream().use { it.readAuthoringText() })
            assertTrue(state.strictJson && state.fileReady && state.fileInput)
            val drafts = DidacticJson.check(state.input, state.spec).validDrafts()
            assertTrue(repo.dao.adventures().isEmpty())
            try { repo.saveAuthoring(drafts); fail("Serve il PIN docente") } catch (_: IllegalStateException) {}
            assertTrue(repo.dao.adventures().isEmpty())
            gate.open = true
            repo.saveAuthoring(drafts)
            assertEquals("L’antichità", repo.dao.adventures().single().title)
            assertEquals(drafts.single(), LuminaJson.decodeFromString<Adventure>(repo.dao.adventures().single().draft))
            assertTrue(repo.dao.versions().isEmpty() && repo.dao.assignments().isEmpty())
            val version = repo.publish(drafts.single())
            assertEquals(version, repo.dao.versions().single().id)
        } finally { db.close() }
    }

    @Test fun fileAndOptionChangesCannotReuseAnOlderPreview() {
        val state = AuthoringState()
        state.configure(spec)
        state.update(source)
        val report = DidacticJson.check(source, spec)
        state.report = report
        state.receive("broken")
        assertEquals(source, state.input)
        state.loadFile(requireNotNull(state.pendingFile))
        assertNull(state.report)
        assertThrows(IllegalArgumentException::class.java) { DidacticJson.check(state.input, spec) }
        state.update(source)
        state.report = report
        state.compareQuantities(false)
        assertNull(state.report)
        state.report = report
        state.format(false)
        assertNull(state.report)
    }

    @Test fun recoveryKeepsItsOutlineAcrossFilesAndDropsStalePreviews() {
        val state = AuthoringState()
        state.configure(spec)
        state.format(false)
        state.compareQuantities(false)
        val index = "@LUMINA 2 @REGNO Storia @AVVENTURA L’antichità @CAPITOLO Le fonti @AMBIENTE Rovine dimenticate @NARRAZIONE Leggi gli indizi. @TAPPA Le tracce @FINE_TAPPA @FINE_CAPITOLO @FINE_AVVENTURA @FINE_REGNO @FINE_LUMINA"
        state.update(index)
        state.detected = OutlineRecovery.detect(index, state.spec)
        val base = requireNotNull(state.detected)
        state.complete(outline = base)
        assertTrue(state.matchCounts && state.strictJson && state.input.isEmpty())
        val unit = kotlinx.serialization.json.Json.parseToJsonElement(source)
            .jsonObject.getValue("avventure").jsonArray.single().jsonObject
            .getValue("capitoli").jsonArray.single().jsonObject.getValue("tappe").jsonArray.single()
        state.receive("""{"formato":"lumina-didattica-1","ambito":"Tappa","tappa":$unit}""")
        val plan = CourseCompletion(requireNotNull(state.importedOutline),state.spec)
        val (review,draft) = plan.check(state.input)
        state.completedDraft=draft
        state.report=review
        assertEquals(base.units().single().id,draft.units().single().id)
        state.stepByStep(true)
        assertNull(state.report)
        assertNull(state.completedDraft)
        assertEquals(base,state.importedOutline)
        state.complete(savedId=base.id)
        assertNull(state.importedOutline)
        assertEquals(base.id,state.target)
        state.chooseScope("Avventura")
        assertNull(state.target)
    }

    @Test fun invalidBytesCannotSilentlyChangeTheLesson() {
        val malformed = byteArrayOf(0x7b, 0xC3.toByte(), 0x7d)
        assertThrows(IllegalStateException::class.java) { ByteArrayInputStream(malformed).readAuthoringText() }
        for (text in listOf("", "   ", "a\u0000b", "x".repeat(LuminaScript.LIMIT + 1))) {
            assertThrows(IllegalArgumentException::class.java) { text.byteInputStream().readAuthoringText() }
        }
    }
}
