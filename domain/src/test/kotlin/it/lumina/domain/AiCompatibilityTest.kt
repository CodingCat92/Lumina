package it.lumina.domain

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class AiCompatibilityTest {
    // Reduced regression fixture reproducing the submitted Manzoni schema, not a fact-check of its prose.
    private val source="""{"format":"lumina-authoring-1","adventures":[{"title":"Manzoni","subject":"Italiano","chapters":[{"title":"Le origini","concepts":["Alessandro Manzoni","Provvidenza"],"units":[{"title":"Il ritratto","activities":[{"type":"TEXT","prompt":"La vita","body":"Manzoni nacque a Milano.\nNel 1785.","concepts":["Biografia","Illuminismo"]},{"type":"SINGLE","title":"La città natale","prompt":"In quale città nacque Manzoni?","options":[{"id":"q01a","text":"Firenze"},{"id":"q01b","text":"Milano"}],"answers":["q01b"],"concepts":["Biografia"]}]}]},{"title":"Il romanzo","concepts":["Provvidenza"],"units":[{"title":"La conclusione","activities":[{"type":"TEXT","prompt":"Leggi","body":"Un testo molto lungo.","concepts":["Provvidenza"]},{"type":"TRUE_FALSE","prompt":"La Provvidenza cancella ogni responsabilità?","options":[{"id":"vero","text":"Vero"},{"id":"falso","text":"Falso"}],"answers":["falso"],"concepts":["Provvidenza","Responsabilità"]}]}]}]}]}"""
    @Test fun `Manzoni names missing catalog entries and repeated chapter names become valid references`() {
        val result=AiAuthoring.inspect(source); val a=result.adventures.single()
        assertTrue(Validator.adventure(a).isEmpty())
        val concepts=a.chapters.flatMap { it.concepts }
        assertEquals(1,concepts.count { it.title=="Provvidenza" })
        assertTrue(concepts.any { it.title=="Biografia" && it.definition.isEmpty() })
        assertTrue(result.warnings.isNotEmpty())
        assertTrue(a.activities().first().body.contains('\n'))
        assertEquals(listOf("q01b"),a.activities()[1].answers)
        assertEquals(4,a.activities().size)
        assertEquals(a,ContentPackage.read(ContentPackage.write(a)))
    }
    @Test fun `escaped Markdown arrays outside strings are accepted`() {
        val escaped=source.replace("[","\\[").replace("]","\\]")
        val result=AiAuthoring.inspect(escaped)
        assertEquals(2,result.adventures.single().units().size)
        assertTrue(result.warnings.any { it.contains("Markdown") })
    }
    @Test fun `quoted escapes brackets and doubled newline remain unchanged`() {
        val sample="""{"body":"\\[test\\] \\n \"citazione\"","values":\[1\]}"""
        assertEquals("""{"body":"\\[test\\] \\n \"citazione\"","values":[1]}""",AiCompatibility.brackets(sample))
    }
    @Test fun `unclosed document reports actionable failure`() {
        val e=assertThrows(IllegalArgumentException::class.java) { AiAuthoring.inspect(source.dropLast(4)) }
        assertTrue(e.message!!.contains("Nessun contenuto è stato salvato"))
    }
    @Test fun `canonical data keeps explicit concept definitions and unknown ids are rejected`() {
        val c=Concept(id="c",title="Biografia",definition="La vita dello scrittore")
        val a=Adventure(title="Manzoni",subject="Italiano",chapters=listOf(Chapter(concepts=listOf(c),units=listOf(UnitContent(activities=listOf(Activity(type=ActivityType.TEXT,prompt="Leggi",concepts=listOf("c"))))))))
        val result=AiAuthoring.inspect(LuminaJson.encodeToString(AiDocument(adventures=listOf(a))))
        assertEquals(c.definition,result.adventures.single().chapters.single().concepts.single().definition)
        val bad=LuminaJson.encodeToString(AiDocument(adventures=listOf(a))).replace("\"concepts\":[\"c\"]","\"concepts\":[\"missing-id\"]")
        assertThrows(IllegalArgumentException::class.java) { AiAuthoring.inspect(bad) }
    }
    @Test fun `invalid correct answer is not repaired or discarded`() {
        assertThrows(IllegalArgumentException::class.java) { AiAuthoring.inspect(source.replace("\"answers\":[\"q01b\"]","\"answers\":[\"missing\"]")) }
    }
    @Test fun `prompt includes strict schema and an example with valid concept ids`() {
        val prompt=AiAuthoring.prompt("Avventura","Manzoni","Terza media",2,5,1,5,100,true,"")
        assertTrue(prompt.contains("CONTRATTO OBBLIGATORIO DI OUTPUT"))
        val schema=LuminaJson.parseToJsonElement(AiAuthoring.outputSchema()).toString()
        assertTrue(schema.contains("additionalProperties")); assertFalse(schema.contains("OPEN"))
        val example=prompt.substringAfter("conserva la struttura)\n")
        val result=AiAuthoring.inspect(example)
        assertTrue(result.warnings.isEmpty()); assertEquals(1,result.adventures.single().chapters.single().concepts.size)
    }

}
