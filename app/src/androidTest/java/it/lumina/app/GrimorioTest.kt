package it.lumina.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.data.*
import it.lumina.app.ui.*
import it.lumina.domain.*
import org.junit.Rule
import org.junit.Test

class GrimorioTest {
    @get:Rule val compose=createComposeRule()

    @Test fun turnSearchAndReadOnlyDiscoveredPages() {
        val pages=listOf(
            Concept(title="Biografia di Alessandro Manzoni",definition="Alessandro Manzoni nacque a Milano nel 1785. Fu poeta, scrittore e drammaturgo. Il suo romanzo più celebre è I promessi sposi."),
            Concept(title="Il romanzo storico",definition="Il romanzo storico intreccia fatti documentati e vicende inventate. Manzoni racconta la peste di Milano attraverso le esperienze di Renzo e Lucia."),
            Concept(title="La Quarantana",definition="L’edizione definitiva fu pubblicata fra il 1840 e il 1842."),
            Concept(title="La pagina di un altro profilo")
        )
        val quote="Nel 1821 Manzoni iniziò a lavorare alla prima stesura del romanzo, oggi nota come Fermo e Lucia."
        val activities=pages.map { Activity(type=ActivityType.TEXT,body=quote,concepts=listOf(it.id)) }
        val course=Adventure(subject="Italiano",title="Manzoni e il suo tempo",chapters=listOf(
            Chapter(title="Alle origini di un grande scrittore",concepts=pages,units=listOf(
                UnitContent(id="t",title="L’officina del romanzo",activities=activities)))))
        val snapshot=AppData(
            profiles=emptyList(),adventures=emptyList(),versions=listOf(VersionRow("v",course.id,1,LuminaJson.encodeToString(course),0L)),
            assignments=listOf(AssignmentRow("p",course.id,"v")),
            attempts=activities.mapIndexed { i,a ->
                AttemptRow("a$i",if (i==3) "other" else "p","v","s",i,"t",a.id,
                    LuminaJson.encodeToString(a.concepts),"[]",null,0,1000,1234L)
            },
            rewards=emptyList(),progress=emptyList(),sessions=emptyList(),reviews=emptyList(),
            journal=emptyList(),unlocks=emptyList()
        )
        var prefs by mutableStateOf(Preferences(readableFont=false))
        compose.setContent {
            LuminaTheme(prefs) { AppBackdrop { ManuscriptBook(snapshot,"p") } }
        }
        compose.onNodeWithText(pages.first().title).assertIsDisplayed()
        val scene=ArtLibrary.setting("Biblioteca arcana")
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("art-${scene.resource}-${scene.index}",useUnmergedTree=true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.captureVisual("app-grimorio")
        compose.onNodeWithTag("codex-note-0").performScrollTo().performClick()
        compose.onNodeWithText(quote).performScrollTo().assertIsDisplayed()
        compose.captureVisual("app-grimorio-nota")
        compose.onNodeWithText("Sfoglia").performScrollTo().performClick()
        // The layout shows either a single leaf or a facing spread.
        if (compose.onAllNodesWithText(pages[2].title).fetchSemanticsNodes().isEmpty()) {
            compose.onNodeWithText("Sfoglia").performScrollTo().performClick()
        }
        compose.onNodeWithText(pages[2].title).assertExists()
        compose.onNodeWithText("Sfoglia").assertIsNotEnabled()
        compose.onNodeWithText(pages[3].title).assertDoesNotExist()
        compose.runOnIdle { prefs=prefs.copy(dark=true,reducedMotion=true) }
        compose.onNodeWithText("Indietro").performScrollTo().performClick()
        compose.captureVisual("app-grimorio-scuro")
        compose.onNodeWithTag("codex-query").performScrollTo().performTextInput("1842")
        compose.onNodeWithText("Pagina 1 di 1").assertExists()
        compose.onNodeWithText(pages[2].title).assertExists()
        compose.onNodeWithTag("codex-query").performTextReplacement("altro profilo")
        compose.onNodeWithText("Nessuna pagina corrisponde alla ricerca.").assertExists()
        compose.onNodeWithText("Mostra tutte le pagine").performScrollTo().performClick()
        compose.onNodeWithText(pages.first().title).assertExists()
    }
}
