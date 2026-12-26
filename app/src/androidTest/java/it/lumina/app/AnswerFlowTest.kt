package it.lumina.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import it.lumina.app.audio.LuminaAudio
import it.lumina.app.audio.SoundRepository
import it.lumina.app.data.*
import it.lumina.app.security.FactoryReset
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.security.TeacherGate
import it.lumina.app.ui.*
import it.lumina.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** Real Room transactions and ViewModel, isolated from the installed profiles and PIN. */
class AnswerFlowTest {
    private val compose=createComposeRule()
    private lateinit var repo:LuminaRepository
    @get:Rule val lifecycle:RuleChain=RuleChain.outerRule(object:ExternalResource() {
        override fun after() { if(this@AnswerFlowTest::repo.isInitialized) repo.db.close() }
    }).around(compose)

    private fun launch(multiplayer:Boolean=false, multiple:Boolean=false) {
        val context=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        val teacher=object:TeacherAuthorization {
            override fun authorize()=1L
            override fun check(capability:Long) { require(capability==1L) }
        }
        repo=LuminaRepository(Room.inMemoryDatabaseBuilder(context,LuminaDatabase::class.java).build(),teacher)
        val concept=Concept(title="Biografia")
        val reading=Activity(type=ActivityType.TEXT,prompt="Leggi",body="Manzoni nacque a Milano.")
        val quiz=Activity(prompt="Dove nacque Manzoni?",body="Leggi con attenzione prima di scegliere. ".repeat(24),
            options=listOf(Option("m","Milano"),Option("r","Roma")),answers=listOf("m"),
            hints=listOf("Pensa alla Lombardia."),concepts=listOf(concept.id),
            corrective="Rileggi il primo paragrafo.",explanation="La città natale è in Lombardia. ".repeat(15))
        val second=Activity(type=ActivityType.TRUE_FALSE,prompt="Manzoni nacque in Lombardia?",
            options=listOf(Option("v","Vero"),Option("f","Falso")),answers=listOf("v"),concepts=listOf(concept.id))
        val cities=quiz.copy(type=ActivityType.MULTIPLE,prompt="Quali città si trovano in Lombardia?",
            options=quiz.options+Option("b","Bergamo"),answers=listOf("m","b"))
        val unit=UnitContent(title="Alle origini del mondo manzoniano e della letteratura italiana ".repeat(6),
            activities=listOf(reading,if(multiple) cities else quiz,second))
        val course=Adventure(title="Manzoni",subject="Italiano",
            chapters=listOf(Chapter(title="Le origini",concepts=listOf(concept),units=listOf(unit))))
        val prefs=Preferences(textScale=1.5f)
        val session=runBlocking {
            val id=repo.createProfile("Studente",Guardian.FENN,"Fenn")
            repo.preferences(id,prefs)
            val version=repo.publish(course,setOf(id))
            if(multiplayer) {
                repo.startGame(id,version,listOf(unit.id),Guardian.NYX,1)
                null
            } else repo.dao.session(repo.begin(id,version,unit.id))
        }
        compose.setContent {
            val vm=viewModel<LuminaViewModel> {
                val gate=TeacherGate(context)
                val sounds=SoundRepository(context,gate)
                LuminaViewModel(repo,gate,FactoryReset(context,gate),sounds,LuminaAudio(context,sounds)).apply {
                    currentSession.value=session
                }
            }
            val data=snapshot(vm)
            val profile=data.profiles.singleOrNull()
            val active by vm.currentSession.collectAsStateWithLifecycle()
            val games by vm.games.collectAsStateWithLifecycle()
            val busy by vm.busy.collectAsStateWithLifecycle()
            if(profile!=null) CompositionLocalProvider(LocalLuminaAudio provides vm.audio) {
                SoundHost(vm,profile.id,prefs)
                LuminaTheme(prefs) {
                    // Simulate a short landscape window with large text.
                    Box(Modifier.size(560.dp,360.dp)) {
                        if(multiplayer) games.singleOrNull()?.let { GameScreen(it,data,profile,vm,busy) }
                        else active?.let { ActivityScreen(vm,it,data,profile,prefs,busy) }
                    }
                }
            }
        }
    }

    private fun ready(label:String):SemanticsNodeInteraction {
        val enabled=hasText(label) and hasClickAction() and isEnabled()
        compose.waitUntil(20000) { compose.onAllNodes(enabled).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNode(enabled)
    }

    private fun choose(option:String) = ready(option).performScrollTo().assertIsDisplayed().performClick()
    // No performScrollTo here. The primary action must stay visible at every scroll position.
    private fun press(label:String) = ready(label).assertIsDisplayed().performClick()

    @Test fun wrongAnswerRetryAndAdvanceWithLongText() {
        launch()
        press("Ho esplorato questa scoperta")
        press("Continua")
        ready("Roma")
        compose.onNodeWithText("Conferma la risposta").assertIsDisplayed().assertIsNotEnabled()
        choose("Roma")
        press("Conferma la risposta")
        ready("Riprova questa risposta")
        compose.onNodeWithText("Da approfondire").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continua").assertIsDisplayed()
        choose("Riprova questa risposta")
        ready("Milano")
        compose.onNodeWithText("Conferma la risposta").assertIsDisplayed().assertIsNotEnabled()
        choose("Milano")
        press("Conferma la risposta")
        ready("Continua")
        compose.onNodeWithText("Risposta corretta").performScrollTo().assertIsDisplayed()
        press("Continua")
        choose("Falso")
        press("Conferma la risposta")
        ready("Riprova questa risposta")
        runBlocking {
            val saved=repo.dao.sessions().single()
            assertTrue(saved.submitted)
            assertEquals(false,saved.correct)
            assertFalse(saved.done)
        }
        choose("Mostra soluzione")
        compose.waitUntil(20000) { compose.onAllNodesWithText("Soluzione").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Soluzione").performScrollTo().assertIsDisplayed()
        press("Continua")
        ready("Rivedi le risposte")
        ready("Guarda nel cielo")
        runBlocking {
            assertEquals(listOf(false,true,false),repo.dao.attempts().mapNotNull { it.correct })
            assertTrue(repo.dao.progress().single().completed)
            assertTrue(repo.dao.sessions().single().done)
        }
    }

    @Test fun partialSelectionAfterHintIsRecordedAndCanBeRetried() {
        launch(multiple=true)
        press("Ho esplorato questa scoperta")
        press("Continua")
        choose("Chiedi un aiuto")
        choose("Bergamo")
        compose.captureVisual("app-conferma")
        press("Conferma la risposta")
        ready("Riprova questa risposta")
        compose.onNodeWithText("Da approfondire").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continua").assertIsDisplayed()
        compose.captureVisual("app-risposta")
        choose("Riprova questa risposta")
        choose("Milano")
        choose("Bergamo")
        press("Conferma la risposta")
        ready("Continua")
        runBlocking {
            val attempts=repo.dao.attempts().filter { it.correct!=null }
            assertEquals(listOf(false,true),attempts.map { it.correct })
            assertEquals(listOf(1,1),attempts.map { it.help })
            assertEquals(1,repo.dao.rewards().count { it.eventKey.startsWith("recovered:") })
        }
    }

    @Test fun staleOrderingInLegacyFeedbackDoesNotOverwriteTheAnswer() {
        val old=Activity(type=ActivityType.ORDER,options=listOf(Option("1","Primo"),Option("2","Secondo")))
        compose.setContent {
            LuminaTheme(Preferences()) {
                ActivityInput(old,listOf("1","removed"),{ fail("Historical answer changed") },true)
            }
        }
        compose.onNodeWithText("L’ordine salvato",substring=true).assertIsDisplayed()
    }

    @Test fun multiplayerKeepsConfirmationVisibleForBothTurns() {
        launch(multiplayer=true)
        press("Abbiamo letto")
        ready("Roma")
        compose.onNodeWithText("Conferma e passa il tablet").assertIsDisplayed().assertIsNotEnabled()
        choose("Roma")
        press("Conferma e passa il tablet")
        ready("Falso")
        compose.onNodeWithText("Conferma e passa il tablet").assertIsDisplayed().assertIsNotEnabled()
        choose("Falso")
        press("Conferma e passa il tablet")
        ready("Termina e cancella i dati dell’ospite")
        compose.onNodeWithText("Tappa completata da entrambi").performScrollTo().assertIsDisplayed()
        runBlocking {
            assertEquals(listOf(false),repo.dao.attempts().mapNotNull { it.correct })
            assertTrue(repo.dao.progress().single().completed)
        }
    }
}
