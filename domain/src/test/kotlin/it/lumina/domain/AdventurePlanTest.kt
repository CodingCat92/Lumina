package it.lumina.domain

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class AdventurePlanTest {
    private val spec = ScriptSpec(subject = "Scienze", topic = "Acqua", units = 1, readings = 1,
        quizzes = 1, alternatives = 2, length = 100)

    private fun index(s: ScriptSpec = spec) = buildString {
        appendLine("@LUMINA 2\n@REGNO Scienze\n@AVVENTURA Acqua")
        if (s.relic) appendLine("@RELIQUIA Goccia | Nel cielo | Crescita")
        for (c in 1..s.chapters) {
            appendLine("@CAPITOLO Ciclo $c\n@AMBIENTE Ghiacciaio\n@NARRAZIONE Saliamo verso la vetta.")
            for (u in 1..s.units) appendLine("@TAPPA Pioggia $c.$u\n@FINE_TAPPA")
            appendLine("@FINE_CAPITOLO")
        }
        append("@FINE_AVVENTURA\n@FINE_REGNO\n@FINE_LUMINA")
    }

    private val quiz = """@QUIZ Come cade la pioggia?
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
@FINE_QUIZ"""

    private fun unit(title: String = "Pioggia 1.1", questions: String = quiz) = """@LUMINA 2
@TAPPA $title
@LETTURA Le gocce
La pioggia è acqua liquida.
@CONCETTO Pioggia | Acqua liquida
@FINE_LETTURA
$questions
@FINE_TAPPA
@FINE_LUMINA"""

    private fun rejected(plan: AdventurePlan, input: String) {
        val before = LuminaJson.encodeToString(plan)
        val exception = assertThrows(IllegalArgumentException::class.java) { plan.accept(input) }
        assertFalse(exception.message.isNullOrBlank())
        assertEquals(before, LuminaJson.encodeToString(plan))
    }

    @Test fun guidedEncountersAreLocalAndSurviveStepMerges() {
        val settings = spec.copy(chapters = 2, units = 2)
        val outline = index(settings)
        val ordinary = AdventurePlan.start(settings)
        for ((placement, expected) in listOf(
            EncounterPlacement.NONE to listOf(null, null, null, null),
            EncounterPlacement.ADVENTURE to listOf(null, null, null, 0),
            EncounterPlacement.CHAPTER to listOf(null, 0, null, 1),
            EncounterPlacement.UNIT to listOf(0, 1, 2, 3)
        )) {
            val configured = AdventurePlan.start(settings.copy(encounterPlacement = placement))
            assertEquals(ordinary.prompt(), configured.prompt())
            var plan = configured.accept(outline)
            assertEquals(ordinary.accept(outline).prompt(), plan.prompt())
            val original = requireNotNull(plan.draft)
            assertEquals(expected, original.units().map { original.duelFor(it.id)?.boss })
            for (target in original.units()) {
                plan = plan.accept(unit(target.title))
                plan = LuminaJson.decodeFromString<AdventurePlan>(LuminaJson.encodeToString(plan))
            }
            val complete = requireNotNull(plan.draft)
            assertEquals(expected, complete.units().map { complete.duelFor(it.id)?.boss })
        }
        val fixed = settings.copy(encounterPlacement = EncounterPlacement.UNIT, encounterBoss = 5)
        val draft = requireNotNull(AdventurePlan.start(fixed).accept(outline).draft)
        assertTrue(draft.units().all { it.encounter?.boss == 5 })
        assertThrows(IllegalArgumentException::class.java) {
            AdventurePlan.start(fixed.copy(encounterBoss = bestiary.size))
        }
    }

    @Test fun indexThenUnitsResumeAndPublish() {
        val s = spec.copy(chapters = 2, units = 2, reviewEvery = 2, relic = true, lines = true, adventures = 5)
        val start = AdventurePlan.start(s)
        assertNull(start.draft)
        assertTrue(start.prompt().contains("SOLO INDICE"))
        assertTrue(start.prompt().contains("esattamente 1 @AVVENTURA"))
        var plan = start.accept("```text\n${index(s)}\n```")
        assertEquals(4, plan.total)
        val outline = requireNotNull(plan.draft)
        for ((i, target) in outline.units().withIndex()) {
            assertEquals(i, plan.completed)
            assertTrue(plan.label.contains(target.title))
            assertTrue(plan.prompt().contains("@TAPPA ${target.title}"))
            assertTrue(plan.prompt().contains("Tappa di ripasso") == (i % 2 == 1))
            if (i > 0) {
                assertTrue(plan.prompt().contains("La pioggia è acqua liquida."))
                assertFalse(plan.prompt().contains("Come cade la pioggia?"))
                rejected(plan, unit(outline.units()[i-1].title))
            }
            val response = unit(target.title.uppercase().replace(" ", "   "))
            plan = plan.accept("```lumina\n$response\n```")
            plan = LuminaJson.decodeFromString<AdventurePlan>(LuminaJson.encodeToString(plan))
            assertEquals(start.id, plan.id)
        }
        assertTrue(plan.done)
        rejected(plan, unit())
        assertThrows(IllegalArgumentException::class.java) { plan.prompt() }
        val finished = requireNotNull(plan.draft)
        assertEquals(outline.units(), finished.units().map { it.copy(activities = emptyList()) })
        assertEquals(outline.relic, finished.relic)
        assertTrue(finished.chapters.all { it.concepts.size == 1 })
        assertTrue(finished.units().all { it.activities.first().readingTargetLines })
        assertTrue(Validator.adventure(finished).isEmpty())
        assertEquals(finished, ContentPackage.read(ContentPackage.write(finished)))
    }

    @Test fun rejectsBrokenOrMiscountedOutline() {
        val start = AdventurePlan.start(spec)
        listOf(index(spec.copy(chapters = 2)), index(spec.copy(units = 2)), index(spec.copy(relic = true)),
            index().replace("@FINE_TAPPA", ""), index().replace("@LUMINA 2", ""),
            index().replace("@FINE_LUMINA", ""), index().replace("@FINE_CAPITOLO", "@SCONOSCIUTO"),
            index().replace("@FINE_TAPPA", "@LETTURA Uno\nDue\n@FINE_LETTURA\n@FINE_TAPPA"),
            index().replace("@REGNO Scienze", ""), unit(), "{}").forEach { rejected(start, it) }
        rejected(AdventurePlan.start(spec.copy(relic = true)), index())
        val s = spec.copy(chapters = 2, units = 2)
        val unequal = index(s).replace("@TAPPA Pioggia 1.2\n@FINE_TAPPA", "")
            .replace("@TAPPA Pioggia 2.2", "@TAPPA Extra\n@FINE_TAPPA\n@TAPPA Pioggia 2.2")
        rejected(AdventurePlan.start(s), unequal)
    }

    @Test fun guidedStepRecognizesJoinedClosingsAndInvisibleSeparators() {
        val plan = AdventurePlan.start(spec).accept(index())
        val tail = "@FINE_QUIZ\n@FINE_TAPPA\n@FINE_LUMINA"
        val clean = unit()
        for (sep in listOf(" ", "", "\r\n", "\r", "\u2028", "\u2029", "\u200B", "\uFEFF", "\u00A0")) {
            val pasted = clean.replace(tail, tail.replace("\n", sep))
            assertTrue(plan.accept(pasted).done)
        }
        assertTrue(plan.accept(clean.replace("\n@FINE_LUMINA", " @FINE_LUMINA")).done)
        assertTrue(plan.accept(clean.replace("\n@FINE_LUMINA", "\n\u200B@FINE_LUMINA")).done)
    }

    @Test fun guidedStepNeverGuessesMissingData() {
        val plan = AdventurePlan.start(spec).accept(index())
        val flat = unit().replace("\n", " ")
        assertTrue(plan.accept(flat).done)
        val cut = unit().removeSuffix("@FINE_LUMINA")
        val missing = assertThrows(IllegalArgumentException::class.java) { plan.accept(cut) }
        assertTrue(missing.message.orEmpty().contains("Manca @FINE_LUMINA"))
        listOf(cut, flat.replace("@SOLUZIONE A", ""), cut + "@FINE_LUMINA_ALTRO", unit() + "\n@FINE_LUMINA",
            unit().replace("@FINE_TAPPA", ""), unit().replace("@FINE_QUIZ", ""),
            unit().replace("@AIUTO 3 Scorre", "").replace("\n@FINE_LUMINA", " @FINE_LUMINA"),
            cut.replace("Le gocce", "Le gocce @FINE_LUMINA")).forEach { rejected(plan, it) }
    }

    @Test fun previewReportsObservedCountsAndUsesOnlyTheValidatedClosingSequence() {
        val start = AdventurePlan.start(spec)
        val indexPreview = start.preview(index())
        assertEquals("Capitoli 1/1 · Tappe 1/1", indexPreview.scan!!.summary(start))
        val plan = requireNotNull(indexPreview.next)
        val clean = unit()
        val normal = plan.preview(clean)
        assertTrue(normal.scan!!.corrections.isEmpty())
        assertTrue(plan.preview(clean.replace("\n","\r\n")).scan!!.corrections.isEmpty())
        val joined = clean.replace("\n@FINE_TAPPA\n", "\u2060@FINE_TAPPA\u200B")
            .replace("@LUMINA 2", "\u200B@LUMINA\u00A02")
            .replace("\n", "\u0085")
            .replace("La pioggia", "La\u00A0pioggia")
        val verified = plan.preview(joined)
        assertNull(verified.problem)
        val scan = requireNotNull(verified.scan)
        assertEquals("Letture 1/1 · Quiz 1/1\nSoluzioni 1/1 · Aiuti 4/4", scan.summary(plan))
        assertEquals(listOf("@FINE_QUIZ", "@FINE_TAPPA", "@FINE_LUMINA"), scan.lastLines)
        assertTrue(scan.corrections.any { "Chiusure" in it })
        assertTrue(scan.corrections.any { "Unicode" in it })
        val next = requireNotNull(verified.next)
        assertTrue(next.done)
        assertEquals("La\u00A0pioggia è acqua liquida.",next.draft!!.activities().first().body)
        assertEquals(0,plan.completed)
        assertTrue(plan.draft!!.activities().isEmpty())
    }

    @Test fun previewDoesNotConfuseBrokenFormattingWithMissingOrDuplicatedData() {
        val plan = AdventurePlan.start(spec).accept(index())
        fun rejectedPreview(text: String, vararg reasons: String): GuidedScan {
            val p = plan.preview(text)
            assertNull(p.next)
            reasons.forEach { assertTrue(p.problem, p.problem.orEmpty().contains(it)) }
            return requireNotNull(p.scan)
        }
        val clean = unit()
        val line = clean.lines().size-1
        val cut = clean.substringBeforeLast("\n")
        rejectedPreview(cut, "Manca @FINE_LUMINA", "@FINE_TAPPA", "riga $line")
        rejectedPreview(clean.replace("\n"," ").replace("@AIUTO 3 Scorre", ""), "Quiz 1", "@AIUTO 3")
        rejectedPreview(clean + "\n@FINE_LUMINA", "duplicato")
        rejectedPreview(clean + "@FINE_LUMINA", "duplicato")
        rejectedPreview(cut + " @FINE_LUMINA @FINE_LUMINA", "duplicato")
        rejectedPreview(cut.replace("\n@FINE_TAPPA"," @FINE_TAPPA"), "Manca @FINE_LUMINA", "@FINE_TAPPA", "riga $line")
        rejectedPreview(clean.replace("@FINE_TAPPA",""), "atteso @FINE_TAPPA")
        rejectedPreview(clean.replace("@FINE_QUIZ",""), "atteso @FINE_QUIZ")
        rejectedPreview(clean.replace("@FINE_TAPPA\n@FINE_LUMINA","@FINE_LUMINA @FINE_TAPPA"), "ordine")
        val rejected = rejectedPreview(clean.replace("@AIUTO 3 Scorre","")
            .replace("\n@FINE_LUMINA"," @FINE_LUMINA"), "Quiz 1", "@AIUTO 3")
        assertEquals(3,rejected.count("AIUTO"))
        assertTrue(plan.preview(clean).next!!.done)
        assertFalse(plan.done)
    }

    @Test fun everyLostBreakIsRepairedWithoutRewritingTheAnswer() {
        val plan = AdventurePlan.start(spec).accept(index())
        val script = unit()
        val flat = script.replace("\n", " ")
        val variants = script.indices.filter { script[it] == '\n' }.map { script.replaceRange(it, it+1, " ") } +
            listOf(flat, "“$flat”", "```text $flat ```", flat.replace(" @", "\u200b@"), flat.replace(" @", "\u00A0@"),
                flat.replace(" A)", " A.").replace(" B)", " B:").replace("@DIFFICOLTA", "@DIFFICOLTÀ"),
                flat.replace(" A)", " 1)").replace(" B)", " 2)").replace("@SOLUZIONE A", "@SOLUZIONE 1"),
                flat.replace("1 Acqua @AIUTO 2 Gocce", "2 Gocce @AIUTO 1 Acqua"),
                flat.replace("@FINE_LETTURA @QUIZ", "@FINE_LETTURA@QUIZ").replace(" @FINE_TAPPA", "@FINE_TAPPA"))
        for (text in variants) {
            val result = plan.preview(text)
            assertNull(text + " · " + result.problem, result.problem)
            val (reading, q) = result.next!!.draft!!.activities()
            assertEquals("Le gocce", reading.title)
            assertEquals("La pioggia è acqua liquida.", reading.body)
            assertEquals("Come cade la pioggia?", q.prompt)
            assertEquals(listOf("Liquida", "Solida"), q.options.map { it.text })
            assertEquals(q.options[0].id, q.answers.single())
            assertEquals(listOf("Acqua","Gocce","Scorre","È liquida"), q.hints)
        }
        assertFalse(plan.done)
        assertTrue(plan.preview(flat).scan!!.corrections.isNotEmpty())
    }

    @Test fun explicitReadingMarkerDoesNotDependOnCapitalizationOrPunctuation() {
        val plan = AdventurePlan.start(spec).accept(index())
        assertTrue(plan.prompt().contains("@TESTO"))
        val passage = "H₂O · acqua e vapore\nLeggi A) e B) e scrivi a studio@quiz.it."
        val script = unit().replace("La pioggia è acqua liquida.", "@TESTO $passage")
        for (separator in listOf("\n", " ")) {
            val result = plan.accept(script.replace("\n", separator))
            val reading = result.draft!!.activities().first()
            assertEquals("Le gocce", reading.title)
            assertEquals(passage.replace("\n", separator), reading.body)
        }
        rejected(plan, script.replace(passage, ""))
        rejected(plan, script.replace("@TESTO", "@TESTO Uno @TESTO"))
        rejected(plan, script.replace("@QUIZ", "@TESTO"))
        rejected(plan, unit().replace("La pioggia è acqua liquida.", ""))
    }

    @Test fun optionBoundariesIgnoreSubtractionAndSentencesEndingWithNumbers() {
        val plan = AdventurePlan.start(spec).accept(index())
        val script = unit().replace("Come cade la pioggia?", "Quanto fa 9 - 5?")
            .replace("A) Liquida", "A) Il risultato è 4.")
            .replace("B) Solida", "B) Il risultato è 5.")
        val q = plan.accept(script.replace("\n", " ")).draft!!.activities().last()
        assertEquals("Quanto fa 9 - 5?", q.prompt)
        assertEquals(listOf("Il risultato è 4.", "Il risultato è 5."), q.options.map { it.text })
    }

    @Test fun malformedFlattenedStepsNeverAdvance() {
        val plan = AdventurePlan.start(spec).accept(index())
        val flat = unit().replace("\n", " ")
        for (bad in listOf(
            flat.replace("B) Solida", "A) Solida"), flat.replace("B) Solida", ""),
            flat.replace("@SOLUZIONE A", "@SOLUZIONE X"), flat.replace("@FINE_QUIZ", ""),
            flat.replace("@FINE_TAPPA", ""), flat.replace("@FINE_LUMINA", ""),
            flat.replace("@AIUTO 3", "@AIUTO 2"), flat.replace("Pioggia 1.1", "Altra tappa"),
            flat + " @FINE_LUMINA", flat + " commento", flat.replace("@FINE_TAPPA @FINE_LUMINA", "@FINE_LUMINA @FINE_TAPPA")
        )) rejected(plan, bad)
        assertTrue(plan.accept(flat).done)
    }

    @Test fun rejectsIncompleteQuizWithoutAdvancing() {
        val plan = AdventurePlan.start(spec).accept(index())
        listOf(unit("Altra"), unit(questions = "$quiz\n$quiz"), unit(questions = ""),
            unit().replace("@SOLUZIONE A", "@SOLUZIONE Z"), unit().replace("@FINE_QUIZ", ""),
            unit().replace("@AIUTO 2 Gocce", ""), unit().replace("@SPIEGAZIONE Cadono gocce liquide.", ""),
            unit().replace("B) Solida", "B) Solida\nC) Gassosa"), unit().replace("B) Solida", "B) Liquida"),
            unit().replace("@QUIZ ", "@QUIZ_MULTIPLO "), unit().replace("@FINE_LETTURA", "@FINE_LETTURA\n@LETTURA Altro\nTesto\n@FINE_LETTURA"),
            unit().replace("@FINE_LUMINA", ""), index()).forEach { rejected(plan, it) }
        assertTrue(plan.accept(unit()).done)
    }

    @Test fun exactMultiplayerMixAndPairDifficulty() {
        val s = spec.copy(multiplayer = true, mix = true, single = 1, multiple = 1, binary = 1)
        val plan = AdventurePlan.start(s).accept(index(s))
        val multiple = quiz.replace("@QUIZ ", "@QUIZ_MULTIPLO ").replace("Come", "Dove").replace("SOLUZIONE A", "SOLUZIONE A,B")
        val binary = "@VERO_FALSO Piove.\n@SOLUZIONE VERO\n@SPIEGAZIONE" + quiz.substringAfter("@SPIEGAZIONE")
        val paired = listOf(quiz, multiple, binary).joinToString("\n") { "$it\n" + it.replace("pioggia", "neve").replace("Piove.", "Nevica.") }
        rejected(plan, unit(questions = paired.replaceFirst("DIFFICOLTA 1", "DIFFICOLTA 2")))
        rejected(plan, unit(questions = paired.replaceFirst("SOLUZIONE A,B", "SOLUZIONE A,Z")))
        rejected(plan, unit(questions = paired.replaceFirst("SOLUZIONE A,B", "SOLUZIONE A,A")))
        rejected(plan, unit(questions = paired.replace("QUIZ_MULTIPLO", "QUIZ").replace("SOLUZIONE A,B", "SOLUZIONE A")))
        rejected(plan, unit(questions = paired.replace("neve", "pioggia")))
        val finished = requireNotNull(plan.accept(unit(questions = paired)).draft)
        val (first, second) = Multiplayer.split(finished.units().single(), 3)
        assertEquals(3, first.map { it.type }.distinct().size)
        assertEquals(first.map { it.type }, second.map { it.type })
    }

    @Test fun longReadingsStayInDraftButPromptAndCountsAreBounded() {
        val s = spec.copy(units = 2)
        val longReading = "è".repeat(90_000) + " FINE TESTO"
        val plan = AdventurePlan.start(s).accept(index(s)).accept(unit().replace("La pioggia è acqua liquida.", longReading))
        assertEquals(longReading, plan.draft!!.activities().first().body)
        assertTrue(plan.prompt().toByteArray().size < 64_000)
        assertFalse(plan.prompt().contains("FINE TESTO"))
        listOf(spec.copy(scope = "Regno"), spec.copy(units = 0), spec.copy(quizzes = 0),
            spec.copy(chapters = 100_000, units = 100_000), spec.copy(topic = "è".repeat(33_000))).forEach {
            assertThrows(IllegalArgumentException::class.java) { AdventurePlan.start(it) }
        }
    }
}
