package it.lumina.app

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.ui.BattlePanel
import it.lumina.app.ui.BossEditor
import it.lumina.app.ui.LuminaTheme
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DuelUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun removeFinalBossOnlyWhenSaving() {
        val original=Adventure(chapters=listOf(Chapter(units=listOf(UnitContent(activities=listOf(Activity()))))),
            encounter=EncounterConfig(1))
        var saved:Adventure?=null
        compose.setContent {
            LuminaTheme(Preferences(reducedMotion=true)) {
                BossEditor(original,null,{ saved=it },{})
            }
        }
        compose.onNodeWithTag("boss-none").performScrollTo().performClick()
        compose.runOnIdle { assertNull(saved) }
        compose.onNodeWithTag("boss-save").performClick()
        compose.runOnIdle {
            assertNotNull(saved)
            assertNull(saved?.encounter)
            assertEquals(1,original.encounter?.boss)
        }
    }

    @Test fun reducedMotionDoesNotSuppressTheOutcome() {
        val prefs=Preferences(reducedMotion=true)
        val state=requireNotNull(DuelState.start(EncounterConfig(0),3,Points(),prefs,0)).answer(false)
        compose.setContent {
            LuminaTheme(prefs) {
                Column { BattlePanel(state,Guardian.FENN,1,prefs,ended=false,showMove=true) }
            }
        }
        compose.onNodeWithText("Fenn · ${state.life}/100").assertExists()
        compose.onNodeWithText("Respiro di lava",substring=true).assertExists()
        compose.onNodeWithText("Salta animazione").assertDoesNotExist()
    }
}
