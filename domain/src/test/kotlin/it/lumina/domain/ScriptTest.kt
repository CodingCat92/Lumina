package it.lumina.domain

import org.junit.Test
import org.junit.Assert.*
import kotlinx.serialization.encodeToString

class ScriptTest {
    private val source="""@LUMINA 2
@REGNO Italiano
@AVVENTURA
Manzoni
@CAPITOLO Alle origini
@AMBIENTE Biblioteca arcana
@NARRAZIONE Si apre un libro.
@TAPPA La vita
@LETTURA Milano
Manzoni nacque a Milano, nel 1785.

Sua madre era Giulia Beccaria.
@CONCETTO Biografia | Storia di una vita.
@FINE_LETTURA
@QUIZ Dove nacque?
A) Roma
B) Milano
@SOLUZIONE B
@AIUTO 1 In Lombardia.
@SPIEGAZIONE Milano.
@CONCETTO Biografia
@FINE_QUIZ
@QUIZ_MULTIPLO Quali dati sono corretti?
A) Milano
B) Firenze
C) 1785
@SOLUZIONE A,C
@FINE_QUIZ
@VERO_FALSO Sua madre era Giulia Beccaria.
@SOLUZIONE VERO
@FINE_QUIZ
@FINE_TAPPA
@FINE_CAPITOLO
@FINE_AVVENTURA
@FINE_REGNO
@FINE_LUMINA"""
    private val spec=ScriptSpec(units=1,readings=1,quizzes=3,length=3)
    private fun read(input:String=source)=LuminaScript.read(input,spec)
    @Test fun allTypesAndConcepts() {
        val d=read()
        val a=d.adventures.single()
        assertTrue(Validator.adventure(a).isEmpty())
        assertEquals(4,a.activities().size)
        assertEquals(a.chapters.single().concepts.single().id,a.activities()[1].concepts.single())
        assertEquals("Storia di una vita.",a.chapters.single().concepts.single().definition)
        assertEquals(2,a.activities()[2].answers.size)
        assertEquals("Vero",a.activities().last().options.first { it.id in a.activities().last().answers }.text)
        assertTrue(a.activities().first().body.contains("\n\n"))
        assertTrue(ScriptReviewEngine.check(d,spec).invalidIds.isEmpty())
        assertTrue(d.notices.isEmpty())
    }
    @Test fun normalizesWithoutDeletingText() {
        val d=read(source.replace("@TAPPA","**@tappa**").replace("@FINE_QUIZ","").replace("A)","a -").replace("B)","B."))
        assertEquals(4,d.adventures.single().activities().size)
        assertTrue(d.notices.size>=2)
        assertTrue(ScriptReviewEngine.check(d,spec).invalidIds.isEmpty())
    }
    @Test fun noPartialSolutionOrAccidentalOverwrite() {
        val d=read(source.replace("A,C","A,E"))
        val before=d.adventures.single().activities()
        assertTrue(before[2].answers.isEmpty())
        val report=ScriptReviewEngine.check(d,spec)
        assertEquals(setOf(before[2].id),report.invalidIds)
        assertEquals(before-before[2],report.validDrafts().single().activities())
        val corrected=ScriptReviewEngine.repair("@QUIZ_MULTIPLO Vero?\n1) Milano\n2) 1785\n3) 1899\n@SOLUZIONE 1,2",before[2])
        val after=d.edit(before[2].id,corrected).adventures.single().activities()
        assertEquals(before.map { it.id },after.map { it.id })
        assertEquals(before-before[2],after-after[2])
        assertEquals(2,after[2].answers.size)
        assertThrows(IllegalArgumentException::class.java) { ScriptReviewEngine.repair(source,before[2]) }
    }
    @Test fun fragmentsDoNotNeedContainers() {
        val a=read().adventures.single()
        val incoming=LuminaScript.read("@VERO_FALSO Milano?\n@SOLUZIONE FALSO\n@CONCETTO Biografia",spec.copy(scope="Quiz")).adventures.single()
        val next=mergeScript(a,incoming,"Quiz",a.chapters.single().id,a.units().single().id,true)
        assertEquals(2,next.activities().size)
        assertEquals(a.activities().first(),next.activities().first())
        assertEquals(a.activities().first().concepts,next.activities().last().concepts)
        assertEquals(1,next.chapters.single().concepts.size)
        assertEquals(4,a.activities().size)
    }
    @Test fun outlineThenChapterThenUnit() {
        val s=spec.copy(scope="Indice")
        val d=LuminaScript.read(source.substringBefore("@LETTURA")+"@FINE_LUMINA",s)
        val a=d.adventures.single()
        assertFalse(ScriptReviewEngine.check(d,s).structural)
        assertTrue(Validator.adventure(a).isNotEmpty())
        val u=LuminaScript.read("@TAPPA La vita\n@LETTURA Milano\nTesto",spec.copy(scope="Tappa")).adventures.single()
        val filled=mergeScript(a,u,"Tappa",a.chapters.single().id,a.units().single().id,true)
        assertEquals(a.units().single().id,filled.units().single().id)
        val c=LuminaScript.read("@CAPITOLO Due\n@TAPPA II\n@LETTURA Altra\nTesto",spec.copy(scope="Capitolo")).adventures.single()
        assertEquals(2,mergeScript(filled,c,"Capitolo",null,null,false).chapters.size)
    }
    @Test fun promptAndMultiplayerChecks() {
        val s=spec.copy(mix=true,single=1,multiple=1,binary=1,multiplayer=true,topic="Letteratura")
        assertTrue(s.prompt().contains("6 quiz"))
        assertTrue(s.prompt().contains("circa 3 parole"))
        assertFalse(s.prompt().contains("UUID"))
        assertTrue(ScriptReviewEngine.check(read(),s).issues.any { it.reason.contains("Due giocatori") })
        val d=read(source.replace("Sua madre era Giulia Beccaria.","Dove nacque?"))
        assertTrue(ScriptReviewEngine.check(d,s).issues.any { it.reason.contains("duplicata") })
    }
    @Test fun rejectsBrokenStructureAndUnsupportedVersion() {
        listOf("@LUMINA 3","@QUIZ Esempio","@REGNO Storia\n@FINE_QUIZ","@REGNO A\n@REGNO B").forEach { raw ->
            assertThrows(IllegalArgumentException::class.java) { read(raw) }
        }
        assertTrue(read(source.substringBeforeLast("@FINE_LUMINA")).notices.isNotEmpty())
    }
    @Test fun courseRelicUsesLocalRules() {
        val raw=source.replace("@CAPITOLO","@RELIQUIA Penna | Dal tavolo dello scrittore | Crescita\n@CAPITOLO")
        val item=read(raw).adventures.single().relic!!
        assertEquals(3,item.stat)
        assertEquals("Penna",item.title)
        assertThrows(IllegalArgumentException::class.java) { read(raw.replace("Crescita","9999")) }
    }
    @Test fun previousFormatStillWorks() {
        val a=read().adventures.single()
        val doc=read(LuminaJson.encodeToString(AiDocument(adventures=listOf(a))))
        assertTrue(doc.legacy)
        assertNotEquals(a.id,doc.adventures.single().id)
    }
    @Test fun downloadableExampleIsPlayable() {
        val s=ScriptSpec(units=2,readings=1,quizzes=2,multiplayer=true)
        val d=LuminaScript.read(requireNotNull(javaClass.getResourceAsStream("/Manzoni.txt")).bufferedReader().use { it.readText() },s)
        val report=ScriptReviewEngine.check(d,s)
        val a=report.validDrafts().single()
        assertTrue(report.invalidIds.isEmpty())
        assertTrue(Validator.adventure(a).isEmpty())
        assertEquals(2,a.units().size)
        a.units().forEach { u ->
            val (x,y)=Multiplayer.split(u,2)
            assertEquals(4,(x+y).distinctBy { it.id }.size)
            assertTrue((x+y).all { it.hints.size==4 && it.explanation.isNotBlank() })
        }
    }

    @Test fun plainOutlineCanBeRecovered() {
        val s=spec.copy(scope="Indice")
        val d=LuminaScript.read("REGNO\nItaliano\nAVVENTURA\nManzoni\nCAPITOLO 1\nLe origini\nTAPPA 1\nLa vita",s)
        assertEquals("La vita",d.adventures.single().units().single().title)
        assertTrue(d.notices.isNotEmpty())
        assertFalse(ScriptReviewEngine.check(d,s).structural)
    }
}
