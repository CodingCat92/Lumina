package it.lumina.app

import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

/** Run against a clean app installation. Synthetic PINs exist only for this test execution. */
class OnboardingTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun onboardingPinPersistenceAndWorkshopLock() {
        val pin=(100000..899999).random().toString(); val wrong=(pin.toInt()+1).toString()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Crea il tuo mondo").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crea il tuo mondo").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Crea il PIN docente").performScrollTo().performTextInput(pin)
        compose.onNodeWithText("Conferma il PIN").performScrollTo().performTextInput(wrong)
        compose.onNodeWithText("Crea il tuo mondo").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Conferma il PIN").performScrollTo().performTextReplacement(pin)
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.onNodeWithText("Crea il tuo mondo").performScrollTo().performClick()
        compose.waitUntil(60000) { compose.onAllNodesWithText("Nome dell’esploratore").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Nome dell’esploratore").performScrollTo().performTextInput("Esploratore test")
        compose.onNodeWithText("Inizia l’avventura").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bentornato, Esploratore test").fetchSemanticsNodes().isNotEmpty() }
        val screenshot=compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(compose.activity.getExternalFilesDir(null),"tablet-adventure.png")).use { screenshot.compress(Bitmap.CompressFormat.PNG,100,it) }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bentornato, Esploratore test").fetchSemanticsNodes().isNotEmpty() }
        navigate("Custode")
        compose.onNodeWithText("Cambia Custode").performScrollTo().performClick()
        compose.onNodeWithText("Nami · Spirito delle acque").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Nami").fetchSemanticsNodes().isNotEmpty() }
        navigate("Avventura")
        compose.onAllNodesWithText("Officina del docente").onFirst().performClick()
        compose.onNodeWithText("PIN docente").performTextInput(wrong)
        compose.onNodeWithText("Apri l’Officina").performClick()
        compose.waitUntil(60000) { compose.onAllNodesWithText("PIN non corretto. Riprova con calma.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ho capito").performClick()
        compose.onNodeWithText("PIN docente").performTextInput(pin)
        compose.onNodeWithText("Apri l’Officina").performClick()
        compose.waitUntil(60000) { compose.onAllNodesWithText("Crea un’avventura da zero").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Blocca").performClick()
        compose.onNodeWithText("Apri l’Officina").assertExists()
        compose.onNodeWithText("PIN docente").performTextInput(pin)
        compose.onNodeWithText("Apri l’Officina").performClick()
        compose.waitUntil(60000) { compose.onAllNodesWithText("Crea un’avventura da zero").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Crea un’avventura da zero").performScrollTo().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithTag("realm-name").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("realm-name").performScrollTo().performTextInput("Lingue")
        compose.onNodeWithTag("adventure-name").performScrollTo().performTextInput("Parole in viaggio")
        compose.onNodeWithText("Aggiungi capitolo").performScrollTo().performClick()
        selectPaneIfPresent("Struttura")
        compose.onNodeWithTag("chapter-name").performScrollTo().performTextReplacement("Incontri")
        compose.onNodeWithText("Aggiungi tappa").performScrollTo().performClick()
        compose.onNodeWithTag("unit-name").performScrollTo().performTextReplacement("Saluti")
        compose.onNodeWithText("Aggiungi una prova").performScrollTo().performClick()
        compose.onNodeWithText("Microtesto").performClick()
        compose.onNodeWithTag("activity-prompt").performScrollTo().performTextInput("Scopri come salutare")
        compose.onNodeWithText("Contenuto / spiegazione iniziale").performScrollTo().performTextInput("Bonjour significa buongiorno.")
        compose.onNodeWithText("Missioni").performScrollTo().performClick()
        compose.onNodeWithText("Aggiungi missione").performScrollTo().performClick()
        compose.onNodeWithTag("mission-title").performScrollTo().performTextInput("Il saluto del giorno")
        compose.onNodeWithText("Esercitati con prove valutabili").performScrollTo().performClick()
        compose.onNodeWithText("Completa prove").performClick()
        compose.onNodeWithTag("mission-target").performScrollTo().performTextReplacement("1")
        compose.onNodeWithText("Torna al percorso").performClick()
        compose.waitUntil(30000) { compose.onAllNodes(hasText("Pubblica") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Pubblica").performScrollTo().performClick()
        compose.onNodeWithText("Pubblica e aggiorna").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Ho capito").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ho capito").performClick()
        navigate("Avventura")
        compose.onNodeWithText("Regno: Lingue").assertExists()
        compose.onNodeWithText("Avventura: Parole in viaggio").assertExists()
        compose.onNode(hasText("Saluti") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Cambia Custode").performClick()
        compose.onNodeWithText("Drako · Drago dei cristalli").performScrollTo().performClick()
        compose.onNodeWithText("Una pausa per respirare").assertExists()
        compose.onNodeWithContentDescription("Salva ed esci").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Un viaggio da riprendere").fetchSemanticsNodes().isNotEmpty() }
        navigate("Mappa del mondo")
        compose.onNodeWithText("Avventura: Parole in viaggio").assertExists()
        compose.onNodeWithText("Incontri",substring=true).assertExists()
        navigate("Allenamento")
        compose.onNodeWithText("Il saluto del giorno").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Regno: Lingue").assertExists()
        navigate("Officina del docente")
        compose.onNodeWithText("Apri l’Officina").assertExists()
    }
    private fun selectPaneIfPresent(title:String) {
        if(compose.onAllNodes(hasText(title) and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
            compose.onNode(hasText(title) and hasClickAction()).performClick()
    }
    private fun navigate(title:String) {
        compose.onNode(hasText(title) and hasClickAction()).performClick()
    }
}
