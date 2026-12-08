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
    }
}
