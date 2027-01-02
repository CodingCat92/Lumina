package it.lumina.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import it.lumina.app.data.AdventureRunner
import it.lumina.app.data.AdventureStore
import it.lumina.app.data.AdventureWork
import it.lumina.app.data.PendingStep
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.ui.AuthoringState
import it.lumina.app.ui.StepPreviewDialog
import it.lumina.app.ui.readAuthoringText
import it.lumina.domain.ActivityType
import it.lumina.domain.AdventurePlan
import it.lumina.domain.ScriptSpec
import it.lumina.domain.newId
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GuidedImportTest {
    @get:Rule val compose = createComposeRule()

    private val gate = object : TeacherAuthorization {
        override fun authorize() = 1L
        override fun check(capability: Long) { check(capability == authorize()) }
    }

    private val index = buildString {
        appendLine("@LUMINA 2\n@REGNO Scienze\n@AVVENTURA Sistema Solare")
        for (planet in listOf("Mercurio", "Venere")) {
            appendLine("@CAPITOLO $planet\n@AMBIENTE Cittadella delle stelle")
            appendLine("@NARRAZIONE Osserviamo il pianeta dalla Terra.")
            appendLine("@TAPPA L’orbita di $planet\n@FINE_TAPPA\n@FINE_CAPITOLO")
        }
        append("@FINE_AVVENTURA\n@FINE_REGNO\n@FINE_LUMINA")
    }

    private fun step(planet: String, days: Int) = buildString {
        appendLine("@LUMINA 2\n@TAPPA L’orbita di $planet")
        appendLine("@LETTURA Un anno su $planet")
        appendLine("Il periodo orbitale di $planet è circa $days giorni terrestri.")
        appendLine("@CONCETTO Orbita | Traiettoria intorno al Sole\n@FINE_LETTURA")
        for (n in 1..20) {
            appendLine("@QUIZ Quanti giorni terrestri dura all’incirca un viaggio di $n orbite su $planet?")
            appendLine("A) ${days * n}\nB) ${days * (n + 1)}\n@SOLUZIONE A")
            appendLine("@SPIEGAZIONE Il periodo si ripete $n volte.")
            appendLine("@AIUTO 1 Cerca la durata di un anno su $planet.")
            appendLine("@AIUTO 2 Conta $n periodi.")
            appendLine("@AIUTO 3 Moltiplica per $days.")
            appendLine("@AIUTO 4 Il prodotto è ${days * n} giorni.")
            appendLine("@CONCETTO Orbita\n@DIFFICOLTA 1\n@FINE_QUIZ")
        }
        append("@FINE_TAPPA\n@FINE_LUMINA")
    }

    private fun withProject(test: suspend (AdventureStore, File) -> Unit) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(context.noBackupFilesDir, newId()).apply { check(mkdir()) }
        try {
            val spec = ScriptSpec(subject = "Scienze", topic = "Sistema Solare", chapters = 2,
                units = 1, readings = 1, quizzes = 20, alternatives = 2)
            val initial = AdventureWork(AdventurePlan.start(spec).accept(index))
            val store = AdventureStore(folder, gate)
            store.replace(null, initial, gate.authorize())
            test(store, folder)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test fun flattenedPasteShowsCorrectionsAndWaitsForConfirmation() = withProject { store, _ ->
        val runner = AdventureRunner(gate, store)
        val initial = requireNotNull(store.load())
        val state = AuthoringState()
        val pasted = step("Mercurio", 88).replace("\n", " ")
        val incomplete = pasted.replaceFirst("@AIUTO 3 Moltiplica per 88. ", "")
        state.studioInput = incomplete
        val invalid = runner.inspect(initial, state.studioInput)
        val pending = mutableStateOf<PendingStep?>(invalid)
        var confirmed: PendingStep? = null
        compose.setContent {
            pending.value?.let { step ->
                StepPreviewDialog(step, confirm = { confirmed = step }, dismiss = { pending.value = null })
            }
        }
        compose.onNodeWithTag("studio-error").assert(hasText("@AIUTO 3", substring = true))
        compose.onNodeWithTag("studio-counts").assert(hasText("Aiuti 79/80", substring = true))
        compose.onNodeWithText("Aggiungi al progetto").assertDoesNotExist()
        compose.onNodeWithText("Correggi il testo").performClick()
        compose.onNodeWithTag("studio-error").assertDoesNotExist()
        assertNull(invalid.preview.next)
        assertTrue(invalid.original == incomplete && state.studioInput == incomplete)
        assertEquals(initial, store.load())

        state.studioInput = pasted
        val reviewed = runner.inspect(initial, state.studioInput)
        assertNull(reviewed.preview.problem)
        compose.runOnIdle { pending.value = reviewed }
        val scan = requireNotNull(reviewed.preview.scan)
        assertTrue(scan.corrections.isNotEmpty())
        scan.corrections.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithTag("studio-counts")
            .assertTextEquals("Letture 1/1 · Quiz 20/20\nSoluzioni 20/20 · Aiuti 80/80")
        compose.onNodeWithText("Torna al testo").performClick()
        compose.onNodeWithText("Aggiungi al progetto").assertDoesNotExist()
        assertNull(confirmed)
        assertTrue(reviewed.original == pasted && state.studioInput == pasted)
        assertEquals(initial, store.load())

        compose.runOnIdle { pending.value = reviewed }
        compose.onNodeWithText("Aggiungi al progetto").performClick()
        val selected = compose.runOnIdle { requireNotNull(confirmed) }
        val saved = runner.confirm(selected, state.studioInput)
        assertEquals(1, saved.plan.completed)
        assertEquals(saved, store.load())
    }

    @Test fun pastedTextAndUtf8FileAdvanceOnlyOncePerValidatedChapter() =
        withProject { store, folder ->
            checkStep(store, step("Mercurio", 88), " ") { it }
            val file = File(folder, "Venere.txt")
            checkStep(store, step("Venere", 225), "\u200B\u2060") { input ->
                file.writeText(input.replace("\n", "\u2028"), Charsets.UTF_8)
                file.inputStream().use { it.readAuthoringText() }
            }

            val finished = requireNotNull(AdventureStore(folder, gate).load()).plan
            assertTrue(finished.done)
            val units = requireNotNull(finished.draft).units()
            assertEquals(2, units.size)
            for (unit in units) {
                assertEquals(21, unit.activities.size)
                assertEquals(1, unit.activities.count { it.type == ActivityType.TEXT })
                val quizzes = unit.activities.filter { it.type == ActivityType.SINGLE }
                assertEquals(20, quizzes.size)
                assertEquals(20, quizzes.count { it.answers == listOf(it.options.first().id) })
                assertEquals(80, quizzes.sumOf { it.hints.count(String::isNotBlank) })
            }
        }

    private suspend fun checkStep(store: AdventureStore, clean: String, gap: String, read: (String) -> String) {
        val runner = AdventureRunner(gate, store)
        val state = AuthoringState()
        val tail = "@FINE_QUIZ\n@FINE_TAPPA\n@FINE_LUMINA"
        val joined = clean.replace(tail, tail.replace("\n", gap))
        val start = requireNotNull(store.load())
        var current = start
        suspend fun reject(input: String, vararg expected: String) {
            val source = read(input)
            val before = current
            state.studioInput = source
            val check = runner.inspect(before, state.studioInput)
            assertNull(check.preview.next)
            assertNotNull(check.preview.problem)
            assertTrue(check.original == source && state.studioInput == source)
            assertTrue(store.load() == before)
            // Verify that the automatic channel also surfaces the unmodified response.
            state.studioInput = ""
            val reason = try {
                runner.run(before, false, { _, _ -> source }, { current = it }, { state.studioInput = it })
                error("Risposta non valida accettata")
            } catch (e: IllegalArgumentException) {
                e.message.orEmpty()
            }
            for (term in expected) assertTrue("Diagnosi senza $term", reason.contains(term, ignoreCase = true))
            assertTrue("Testo da correggere alterato", state.studioInput == source)
            assertTrue(current.plan == start.plan)
            assertTrue(store.load() == current)
        }
        val hint = joined.lineSequence().first { it.startsWith("@AIUTO 3 ") }
        reject(joined.replaceFirst("$hint\n", ""), "aiuti")
        reject("$clean\n@FINE_LUMINA", "@FINE_LUMINA", "duplicato")
        reject(clean.replaceFirst("$hint\n", "").replace("\n", " "), "aiuti")
        reject(clean.removeSuffix("@FINE_LUMINA"), "Manca @FINE_LUMINA", "riga", "@FINE_TAPPA")

        val pending = current
        state.studioInput = read(joined)
        val reviewed = runner.inspect(pending, state.studioInput)
        assertTrue(store.load() == pending)
        val scan = requireNotNull(reviewed.preview.scan)
        assertEquals(20, scan.quizzes)
        assertEquals(80, scan.count("AIUTO"))
        assertEquals(tail.lines(), scan.lastLines)
        assertTrue(scan.corrections.isNotEmpty())
        val updates = mutableListOf<AdventureWork>()
        suspend fun deliver() { updates += runner.confirm(reviewed, state.studioInput) }
        deliver()
        val saved = updates.single()
        assertEquals(start.plan.completed + 1, saved.plan.completed)
        assertTrue(store.load() == saved)
        try {
            deliver()
            fail("Risposta obsoleta accettata due volte")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("progetto è cambiato"))
        }
        assertEquals(1, updates.size)
        assertTrue(store.load() == saved)
    }
}
