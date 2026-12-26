package it.lumina.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.data.ProfileRow
import it.lumina.app.data.RewardRow
import it.lumina.app.ui.*
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ConstellationTest {
    @get:Rule val compose=createComposeRule()

    @Test fun exploreFigureEquipmentAndGrowthWithoutChangingXp() {
        val owner=ProfileRow("p","Clio","FENN","Fenn","")
        val kit=mapOf(62 to 2,63 to 1,40 to 1,42 to 1)
        val points=Points(400,375,200,130,10)
        val rewards=listOf(RewardRow("p","chapter:1",400,375,200,130,10,1000L))
        var prefs by mutableStateOf(Preferences(dark=true,vault=Vault(owned=kit,worn=kit.keys,stage=3)))
        var committed:VaultAction?=null
        compose.setContent {
            LuminaTheme(prefs) { AppBackdrop {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Observatory(owner,points,rewards) {
                        committed=it
                        prefs=prefs.copy(vault=prefs.vault.applyAction(it,prefs.economy,points).next)
                    }
                }
            } }
        }
        fun tap(label:String)=compose.onNodeWithText(label).performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithTag("art-${R.drawable.observatory}-0",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("astro-0").assertContentDescriptionEquals("Potere del Custode · 1233")
        compose.captureVisual("app-costellazione")
        tap("Figura celeste")
        compose.onNodeWithTag("astral-figure").assertContentDescriptionEquals("Volpe celeste con nove code disposte a corona")
        compose.mainClock.advanceTimeBy(2600)
        writeVisual("app-figura",compose.onNodeWithTag("constellation-figure").captureToImage().asAndroidBitmap())
        compose.onNodeWithText("Ingrandisci figura").performClick()
        compose.onNodeWithText("Vista intera").performClick()
        compose.onNodeWithText("Torna agli astri").performClick()
        compose.onNodeWithTag("astro-1").performScrollTo().performClick()
        compose.onNodeWithText("400 + 15 = 415 punti").assertExists()
        compose.onNodeWithTag("astro-5").performScrollTo().performClick()
        compose.onNodeWithTag("star-detail").assertTextEquals(Treasury.items[62].name)
        compose.captureVisual("app-legami")
        tap("Simula rimozione")
        compose.onNodeWithText("Potere · 1233 → 1180",substring=true).assertExists()
        compose.onNodeWithText("Annulla").performClick()
        compose.runOnIdle { assertNull(committed) }
        tap("Simula rimozione")
        compose.onNodeWithText("Conferma").performClick()
        compose.onNodeWithTag("astro-5").assertDoesNotExist()
        compose.onNodeWithTag("astro-0").assertContentDescriptionEquals("Potere del Custode · 1180")
        compose.runOnIdle {
            assertEquals(VaultAction.Wear(62),committed)
            prefs=prefs.copy(highContrast=true,reducedMotion=true,textScale=1.6f)
        }
        compose.onNodeWithTag("star-chart").assertDoesNotExist()
        tap("Ultima crescita")
        compose.onNodeWithTag("star-detail").assertTextEquals("Nord · Etere")
        compose.onNodeWithText("400 + 0 = 400 punti").assertExists()
    }
}
