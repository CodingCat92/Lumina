package it.lumina.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.data.*
import it.lumina.app.ui.*
import it.lumina.domain.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KnowledgeTreeTest {
    @get:Rule val compose=createComposeRule()

    @Test fun exploreBranchesReviewAndReadWithoutMotion() {
        val concepts=listOf("La bussola","La rosa dei venti","La longitudine").map { Concept(title=it) }
        val topics=concepts.map { it.id }
        val activities=listOf(
            Activity(type=ActivityType.TEXT,concepts=topics),
            Activity(concepts=topics.take(2)),
            Activity(concepts=topics.take(1))
        )
        val course=Adventure(subject="Geografia",title="In viaggio per mare",chapters=listOf(
            Chapter(title="Oltre l’orizzonte",concepts=concepts,units=listOf(
                UnitContent(id="t",title="Orientarsi in mare",activities=activities),
                UnitContent(title="Le rotte oceaniche")))))
        val books=listOf(course,course.copy(id="2",subject="Italiano"),course.copy(id="3",subject="Matematica"))
        val versions=books.map { VersionRow(it.id,it.id,1,LuminaJson.encodeToString(it),0L) }
        val now=System.currentTimeMillis()
        val snapshot=AppData(
            profiles=emptyList(),adventures=emptyList(),versions=versions,
            assignments=versions.map { AssignmentRow("p",it.adventureId,it.id) },
            attempts=listOf(0,1,2,2).mapIndexed { i,k ->
                val activity=activities[k]
                AttemptRow("a$i","p",course.id,"s",i,"t",activity.id,LuminaJson.encodeToString(activity.concepts),
                    "[]",if(k==0) null else true,0,1000,now-2000+i)
            },
            rewards=listOf(RewardRow("p","unit:t",effort=25,at=now)),
            progress=listOf(ProgressRow("p",course.id,"t",true,now)),
            sessions=emptyList(),reviews=listOf(ReviewRow("p",topics.first(),0,now-10)),
            journal=emptyList(),unlocks=listOf(UnlockRow("p","La prima scintilla",now))
        )
        var review:Pair<String,String>?=null
        var prefs by mutableStateOf(Preferences(dark=true))
        compose.setContent {
            LuminaTheme(prefs) { AppBackdrop {
                KnowledgeExpedition(snapshot,"p") { version,unit -> review=version to unit }
            } }
        }
        fun waitTag(tag:String) {
            compose.waitUntil(15000) { compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
        }
        waitTag("art-${R.drawable.tree_world}-0")
        waitTag("art-${R.drawable.tree_gems}-5")
        compose.onNodeWithText("1 tappa completata su 6 · 17%").assertExists()
        compose.onNodeWithText("3 concetti scoperti · 1 frutto dorato").assertExists()
        compose.captureVisual("app-albero")
        compose.onNodeWithTag("tree-node-0").performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("Geografia")
        compose.onNodeWithContentDescription("Allontana").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Avvicina").assertIsEnabled().performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("Geografia")
        compose.onNodeWithContentDescription("Ramo successivo").performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("Italiano")
        compose.onNodeWithText("Vista completa").performClick()
        compose.onNodeWithText("Ultima scoperta").performScrollTo().performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("Orientarsi in mare")
        waitTag("art-${R.drawable.tree_gems}-4")
        compose.captureVisual("app-ramo")
        compose.onNodeWithTag("tree-node-0").performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("La bussola")
        compose.onNodeWithText("Ripassa la tappa").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(course.id to "t",review)
            prefs=prefs.copy(highContrast=true,reducedMotion=true)
        }
        compose.onNodeWithTag("tree-scene").assertDoesNotExist()
        compose.onNodeWithTag("branch-title").assertTextEquals("La bussola")
        compose.onNodeWithText("Vista completa").performScrollTo().performClick()
        compose.onNodeWithTag("branch-title").assertTextEquals("Albero della conoscenza")
    }
}
