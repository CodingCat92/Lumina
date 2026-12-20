package it.lumina.app

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.ui.*
import it.lumina.domain.*
import org.junit.Rule
import org.junit.Test

class GuardianRenderTest {
    @get:Rule val compose=createComposeRule()

    @Test fun sanctuaryShowsDistinctUnlockedPortraits() {
        var who by mutableStateOf(Guardian.FENN)
        val prefs=Preferences(dark=true)
        compose.setContent {
            LuminaTheme(prefs) {
                key(who) { SanctuaryGallery(who,3,3,Vault(),prefs) {} }
            }
        }
        for(g in Guardian.entries) {
            compose.runOnIdle { who=g }
            fun waitArt(stage:Int,minimum:Int) {
                val art=ArtLibrary.guardian(g,stage)
                compose.waitUntil(15000) {
                    compose.onAllNodesWithTag("art-${art.resource}-${art.index}",useUnmergedTree=true).fetchSemanticsNodes().size>=minimum
                }
            }
            waitArt(3,2)
            compose.onNodeWithText("Forma attiva").assertExists()
            if(g==Guardian.FENN) compose.captureVisual("app-santuario")
            compose.onNodeWithText("Confronta le forme").performScrollTo().performClick()
            for(i in 1..3) waitArt(i,2)
            compose.captureVisual("forme-"+g.name.lowercase())
            compose.onNodeWithText("Ritratto singolo").performScrollTo().performClick()
            compose.onNodeWithText("Forma attiva").assertExists()
        }
    }
}
