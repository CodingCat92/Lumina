package it.lumina.app

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.ui.ActivityInput
import it.lumina.app.ui.LuminaTheme
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MatchingBoardTest {
    @get:Rule val compose = createComposeRule()
    private val quiz = Activity(id = "capitali", type = ActivityType.MATCH, prompt = "Abbina.",
        options = listOf(Option(text = "Italia", match = "Roma"), Option(text = "Francia", match = "Parigi")),
        answers = listOf("Roma", "Parigi"))
    private var response by mutableStateOf(emptyList<String>())
    private val callbacks = mutableListOf<Boolean>()

    private fun launch(feedback: Boolean) {
        compose.setContent {
            LuminaTheme(Preferences(reducedMotion = true)) {
                Column {
                    ActivityInput(quiz, response, { response = it }, false,
                        onPair = { callbacks += it }, showPairFeedback = feedback)
                }
            }
        }
    }

    @Test fun eitherSideStartsALinkAndDraggingReassignsIt() {
        launch(true)
        compose.onNodeWithText("Parigi").performClick()
        compose.onNodeWithText("Italia").performClick()
        compose.runOnIdle { assertEquals(listOf("Parigi", ""), response) }
        val from = compose.onNodeWithText("Italia")
        val to = compose.onNodeWithText("Roma")
        val offset = to.fetchSemanticsNode().boundsInRoot.center - from.fetchSemanticsNode().boundsInRoot.center
        from.performTouchInput { swipe(center, center + offset, 400) }
        compose.runOnIdle { assertEquals(listOf("Roma", ""), response) }
        compose.onNodeWithText("Francia").performClick()
        compose.onNodeWithText("Parigi").performClick()
        compose.runOnIdle {
            assertEquals(quiz.answers, response)
            assertEquals(listOf(false, true, true), callbacks)
        }
        compose.onNodeWithText("Ricomincia").performClick()
        compose.runOnIdle { assertTrue(response.isEmpty()) }
    }

    @Test fun multiplayerDoesNotRevealTheSolution() {
        launch(false)
        compose.onNodeWithText("Italia").performClick()
        compose.onNodeWithText("Parigi").performClick()
        compose.onNodeWithText("Coppie collegate · 1/2").assertExists()
        compose.onNodeWithText("Coppie corrette", substring = true).assertDoesNotExist()
        compose.runOnIdle { assertTrue(callbacks.isEmpty()) }
    }
}
