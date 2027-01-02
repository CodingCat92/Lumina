package it.lumina.domain

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CoursePicturesTest {
    private val suggestion = """@IMMAGINE
@TITOLO Il ciclo dell’acqua
@TIPO Mappa
@POSIZIONE SOTTO
@DESCRIZIONE Mostra i passaggi con frecce.
@FINE_IMMAGINE"""

    private val chapter="""@LUMINA 2
@REGNO Scienze
@AVVENTURA Acqua
$suggestion
@CAPITOLO Il ciclo
@AMBIENTE Ghiacciaio
@NARRAZIONE Saliamo verso la vetta.
@TAPPA Pioggia
@FINE_TAPPA
@FINE_CAPITOLO
@FINE_AVVENTURA
@FINE_REGNO
@FINE_LUMINA"""

    private val step="""@LUMINA 2
@TAPPA Pioggia
@LETTURA Le gocce
@TESTO La pioggia è acqua liquida.
@CONCETTO Pioggia | Acqua liquida
$suggestion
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
${suggestion.replace("SOTTO","RIEPILOGO")}
@FINE_TAPPA
@FINE_LUMINA"""

    private val spec=ScriptSpec(topic="Acqua",units=1,readings=1,quizzes=1,alternatives=2)
    @Test fun proposalsSurviveGuidedStepsButNeverReachStudents() {
        assertFalse(spec.prompt().contains("@IMMAGINE"))
        val plan=AdventurePlan.start(spec.copy(imageOptions=ImageOptions(enabled=true,cover=true)))
        assertTrue(plan.prompt().contains("@IMMAGINE"))
        val next=plan.accept(chapter)
        assertTrue(next.prompt().contains("@POSIZIONE RIEPILOGO"))
        val completed=next.accept(step)
        val restored=LuminaJson.decodeFromString<AdventurePlan>(LuminaJson.encodeToString(completed))
        val course=requireNotNull(restored.draft)
        assertEquals(3,course.allPictures().size)
        assertEquals(PicturePosition.SUMMARY,course.units().single().pictures.single().position)
        assertEquals("La pioggia è acqua liquida.",course.activities().first().body)
        assertEquals("Mappa",course.activities().first().pictures.single().kind)
        assertTrue(course.forStudents().allPictures().isEmpty())
        assertFalse(LuminaJson.encodeToString(course.forStudents()).contains("Mostra i passaggi"))
    }
    @Test fun onlyRequiredQuizSlotsBlockPublication() {
        val required=suggestion.replace("@FINE_IMMAGINE","@NECESSARIA SI\n@FINE_IMMAGINE")
        val plan=AdventurePlan.start(spec).accept(chapter)
        val draft=requireNotNull(plan.accept(step.replace("@FINE_QUIZ","$required\n@FINE_QUIZ")).draft)
        assertTrue(draft.pictureProblems().single().contains("Quiz"))
        assertThrows(IllegalArgumentException::class.java) { draft.forStudents() }
        assertThrows(IllegalArgumentException::class.java) { plan.accept(step.replace(suggestion,required)) }
        assertThrows(IllegalArgumentException::class.java) { plan.accept(step.replace("@FINE_IMMAGINE","")) }
        assertThrows(IllegalArgumentException::class.java) { plan.accept(step.replace("@TIPO","@ID esterno\n@TIPO")) }
    }
    @Test fun packageIncludesOnlyReferencedFilesAndProtectsPrivatePrompts() {
        val data="test bytes".toByteArray()
        val key=PictureAssets.id(data)
        val p=CoursePicture(asset=key,title="Acqua",alt="Gocce",description="Privato")
        val a=Demo.adventure().copy(pictures=listOf(p,p.copy(position=PicturePosition.MAP)))
        val pack=ContentPackage.unpack(ContentPackage.write(a,mapOf(key to data)))
        assertArrayEquals(data,pack.images.getValue(key))
        assertEquals(setOf(key),pack.course.independentCopy().pictureIds())
        assertEquals(2,pack.course.pictures.size)
        assertTrue(pack.course.pictures.all { it.description.isBlank() })
        assertThrows(IllegalArgumentException::class.java) { ContentPackage.write(a) }
        assertThrows(IllegalArgumentException::class.java) { ContentPackage.write(a,mapOf(key to "wrong".toByteArray())) }
        assertThrows(IllegalArgumentException::class.java) { ContentPackage.write(Demo.adventure(),mapOf(key to data)) }
    }
}
