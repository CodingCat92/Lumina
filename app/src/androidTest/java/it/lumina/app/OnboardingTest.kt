package it.lumina.app

import androidx.compose.ui.test.*
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.lifecycle.ViewModelProvider
import it.lumina.app.ui.LuminaViewModel
import it.lumina.app.ui.TransferPlan
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import it.lumina.app.ui.RealmScene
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
        waitForLandscape(RealmScene.ADVENTURE)
        compose.captureVisual("app-avventura")
        compose.activityRule.scenario.onActivity { it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        compose.waitUntil(30000) { compose.activity.resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT && compose.onAllNodesWithText("Altro").fetchSemanticsNodes().isNotEmpty() }
        waitForLandscape(RealmScene.ADVENTURE)
        compose.onNodeWithTag("backdrop-MENU",useUnmergedTree=true).assertDoesNotExist()
        compose.captureVisual("app-avventura-verticale")
        compose.activityRule.scenario.onActivity { it.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        compose.waitUntil(30000) { compose.activity.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE && compose.onAllNodesWithText("Officina del docente").fetchSemanticsNodes().isNotEmpty() }
        waitForLandscape(RealmScene.MENU)
        waitForLandscape(RealmScene.ADVENTURE)
        compose.captureVisual("avventura-orizzontale")
        val screenshot=compose.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(compose.activity.getExternalFilesDir(null),"tablet-adventure.png")).use { screenshot.compress(Bitmap.CompressFormat.PNG,100,it) }
        compose.activityRule.scenario.recreate()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bentornato, Esploratore test").fetchSemanticsNodes().isNotEmpty() }
        navigate("Custode")
        compose.captureVisual("app-custode")
        compose.onNodeWithText("Apri il Santuario").performScrollTo().performClick()
        compose.onNodeWithTag("sanctuary").assertIsDisplayed()
        compose.onNodeWithText("Dal livello 10").assertExists()
        compose.onNodeWithText("Ingrandisci").performScrollTo().performClick()
        compose.onNodeWithText("Ripristina vista").performScrollTo().performClick()
        compose.onNodeWithText("Braci solari").performScrollTo().performClick()
        compose.onNodeWithText("Esci dal santuario").performClick()
        navigate("Tesori")
        compose.onNodeWithText("La Cripta dei Tesori").assertIsDisplayed()
        compose.captureVisual("app-tesori")
        compose.onAllNodesWithText("Mostra premi").onFirst().performScrollTo().performClick()
        compose.onNodeWithText("Tutti i forzieri").assertIsDisplayed()
        compose.onAllNodesWithText("Scegli · 25 cristalli").onFirst().assertIsNotEnabled()
        compose.captureVisual("app-forziere")
        compose.onNodeWithText("Cambia Custode").assertDoesNotExist()
        navigate("Avventura")
        compose.onAllNodesWithText("Officina del docente").onFirst().performScrollTo().performClick()
        waitForLandscape(RealmScene.WORKSHOP)
        waitForLandscape(RealmScene.MENU)
        compose.captureVisual("officina-pin")
        enterWorkshopPin(wrong)
        compose.waitUntil(60000) { compose.onAllNodesWithText("PIN non corretto. Riprova con calma.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Ho capito").performClick()
        enterWorkshopPin(pin)
        compose.waitUntil(60000) { compose.onAllNodesWithText("Crea un’avventura da zero").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("backdrop-WORKSHOP",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("Blocca").performClick()
        compose.onNodeWithText("Apri l’Officina").assertExists()
        enterWorkshopPin(pin)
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
        // Opening a unit waits for a Room transaction outside the Compose test clock.
        compose.waitUntil(30000) {
            compose.onAllNodesWithContentDescription("Salva ed esci").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Cambia Custode").assertDoesNotExist()
        compose.onNodeWithContentDescription("Salva ed esci").assertIsDisplayed().performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Un viaggio da riprendere").fetchSemanticsNodes().isNotEmpty() }
        navigate("Mappa del mondo")
        compose.onNodeWithText("Avventura: Parole in viaggio").assertExists()
        compose.onNode(hasText("Incontri") and hasAnyAncestor(hasTestTag("map-panorama")),useUnmergedTree=true).assertIsDisplayed()
        compose.captureVisual("app-mappa")
        navigate("Allenamento")
        compose.onNodeWithText("Il saluto del giorno").performScrollTo().assertIsDisplayed()
        compose.captureVisual("app-missioni")
        compose.onNodeWithText("Regno: Lingue").assertExists()
        collectAndEquipTreasure()
        navigate("Officina del docente")
        compose.onNodeWithText("Apri l’Officina").assertExists()
        enterWorkshopPin(pin)
        compose.waitUntil(60000) { compose.onAllNodesWithText("ChatGPT").fetchSemanticsNodes().isNotEmpty() }
        compose.captureVisual("app-officina")
        compose.onNodeWithText("ChatGPT").performScrollTo().performClick()
        compose.onNodeWithText("Importa o incolla").performClick()
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement("{non valido}")
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Importazione da correggere").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Torna al testo").performClick()
        compose.onNodeWithText("Salva come bozza").assertDoesNotExist()
        compose.onNodeWithText("Apri file .json").assertExists()
        compose.onNodeWithText("Salva schema JSON").performScrollTo().assertIsEnabled()
        // A valid external document with a different number of questions must not be
        // accepted until the teacher changes the requested quantities or disables comparison.
        val json="""{"formato":"lumina-didattica-1","ambito":"Avventura","materia":"Storia","avventure":[
            {"titolo":"I segni del passato","capitoli":[{"titolo":"Le fonti","ambiente":"Biblioteca arcana",
            "narrazione":"Entra nella biblioteca delle fonti.","tappe":[{"titolo":"La pergamena",
            "letture":[{"titolo":"Le lettere","testo":"Una lettera è una fonte scritta.","concetto":"Fonti","definizione":"Tracce del passato."}],
            "quiz":[{"tipo":"VERO_FALSO","domanda":"Una lettera è una fonte scritta?","opzioni":["Vero","Falso"],"soluzioni":[1],
            "spiegazione":"Contiene un testo.","aiuti":["Pensa a una lettera.","Che cosa leggi?","Guarda la firma.","È un testo scritto."],
            "concetto":"Fonti","difficolta":1}]}]}]}]}"""
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement(json)
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Torna al testo").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Torna al testo").performClick()
        compose.onNodeWithText("Copia richiesta di correzione").assertExists()
        compose.onNodeWithTag("json-match-counts").performScrollTo().performClick()
        compose.onNodeWithTag("json-match-counts").assertIsOff()
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Apri anteprima").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Apri anteprima").performClick()
        compose.onNodeWithText("Esci").performClick()
        compose.onNodeWithText("JSON verificato · lumina-didattica-1").performScrollTo().assertIsDisplayed()
        compose.captureVisual("app-testo-json")
        submit("Salva come bozza")
        compose.onNodeWithText("Conferma").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bozza salvata.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        submit("Formati precedenti")
        compose.onNodeWithText("Formati precedenti").assertIsSelected()
        compose.onNodeWithText("Apri file .txt o .json").assertExists()
        val document="""{"format":"lumina-authoring-1","adventures":[{"title":"Manzoni importato","subject":"Italiano","chapters":[{"title":"La vita","concepts":["Manzoni"],"units":[{"title":"Le origini","activities":[{"type":"TEXT","prompt":"Leggi","body":"Manzoni nacque a Milano.","concepts":["Biografia"]},{"type":"SINGLE","prompt":"Dove nacque?","options":[{"id":"m","text":"Milano"},{"id":"r","text":"Roma"}],"answers":["m"],"concepts":["Biografia"]}]}]}]}]}"""
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement(document.replace("Manzoni nacque a Milano.","Manzoni nacque a Milano. ".repeat(600)))
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Documento pronto per l’anteprima").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Apri anteprima").performClick()
        compose.onNodeWithText("Esci").performClick()
        submit("Salva come bozza")
        compose.onNodeWithText("Conferma").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bozza salvata.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        val script="""@LUMINA 2
@REGNO Italiano
@AVVENTURA Biografie
@CAPITOLO Gli autori
@TAPPA Le origini
@LETTURA Milano
Alessandro Manzoni nacque a Milano.
@FINE_LETTURA
@QUIZ Dove nacque Manzoni?
A) Milano
B) Roma
@SOLUZIONE E
@FINE_QUIZ
@FINE_TAPPA
@FINE_CAPITOLO
@FINE_AVVENTURA
@FINE_REGNO
@FINE_LUMINA"""
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement(script)
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Apri controlli").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Apri controlli").performClick()
        compose.onNodeWithText("Centro di validazione").assertIsDisplayed()
        compose.onNodeWithText("Torna all’importazione").performClick()
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement(script.replace("@SOLUZIONE E","@SOLUZIONE A"))
        submit("Controlla e mostra anteprima")
        compose.waitUntil(30000) { compose.onAllNodesWithText("Documento pronto per l’anteprima").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Apri anteprima").performClick()
        compose.onNodeWithText("Esci").performClick()
        submit("Salva come bozza")
        compose.onNodeWithText("Conferma").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithText("Bozza salvata.",substring=true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Suoni e musica").performScrollTo().performClick()
        compose.onNodeWithText("Cerca titolo, atmosfera o evento").performScrollTo().performTextInput("Lumina ·")
        val panel=compose.onNodeWithTag("sound-panel")
        val theme="Lumina · Il sapere è un mondo da esplorare"
        // LazyColumn only composes visible rows, especially with the keyboard open.
        panel.performScrollToNode(hasText(theme))
        compose.onNodeWithText(theme).assertIsDisplayed()
        compose.captureVisual("app-suoni")
        panel.performScrollToNode(hasText("Associazioni"))
        compose.onNodeWithText("Associazioni").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Associazioni").assertIsSelected()
        panel.performScrollToNode(hasText("Silenzia questo evento"))
        compose.onNodeWithText("Silenzia questo evento").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Silenzio").fetchSemanticsNodes().isNotEmpty() }
        panel.performScrollToNode(hasText("Ripristina selezione automatica") and isEnabled())
        compose.onNodeWithText("Ripristina selezione automatica").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("Selezione automatica").fetchSemanticsNodes().isNotEmpty() }
        createAdventureWithChatGpt()
        recoverOutline()
    }

    private fun recoverOutline() {
        navigate("ChatGPT")
        compose.onNodeWithText("Importa o incolla").performClick()
        submit("JSON rigoroso")
        val index="@LUMINA 2 @REGNO Italiano @AVVENTURA Giovanni Verga e il Verismo " +
            "@CAPITOLO Vita e stile @AMBIENTE Biblioteca arcana @NARRAZIONE Trova gli indizi. " +
            "@TAPPA La vita @FINE_TAPPA @TAPPA Il Verismo @FINE_TAPPA @TAPPA Lo stile @FINE_TAPPA @FINE_CAPITOLO " +
            "@CAPITOLO Le opere @AMBIENTE Rovine dimenticate @NARRAZIONE Raccogli gli indizi. " +
            "@TAPPA Rosso Malpelo @FINE_TAPPA @TAPPA I Malavoglia @FINE_TAPPA @TAPPA Mastro-don Gesualdo @FINE_TAPPA " +
            "@FINE_CAPITOLO @FINE_AVVENTURA @FINE_REGNO @FINE_LUMINA"
        compose.onNodeWithText("Incolla il risultato strutturato dell’AI").performScrollTo().performTextReplacement(index)
        submit("Controlla e mostra anteprima")
        awaitNode(hasText("Avventura incompleta")).assertIsDisplayed()
        compose.onAllNodesWithText("Aiuti · 0/120", substring=true).assertAny(hasText("Tappe complete · 0/6",substring=true))
        submit("Genera prompt di completamento")
        awaitNode(hasText("Prompt di completamento copiato.",substring=true)).performScrollTo().assertIsDisplayed()
        submit("Conserva l’indice in Percorsi")
        compose.onNodeWithText("Conferma").performClick()
        awaitNode(hasText("Struttura salvata come bozza.",substring=true)).performScrollTo().assertIsDisplayed()
        awaitNode(hasText("Giovanni Verga e il Verismo")).performScrollTo().assertIsSelected()
    }

    private fun awaitNode(matcher:SemanticsMatcher):SemanticsNodeInteraction {
        compose.waitUntil(30000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        return compose.onNode(matcher)
    }
    private fun submit(button:String) {
        // The keyboard may resize the editor between scrolling and pressing the button.
        awaitNode(hasText(button) and hasClickAction() and isEnabled()).performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }

    // AlertDialog keeps its action row outside the scrollable body.
    private fun dialogAction(label: String) {
        awaitNode(hasText(label) and hasClickAction() and isEnabled())
            .assertIsDisplayed().performClick()
    }

    /** Exercise manual responses with the default chapter, three stops and five quizzes per stop. */
    private fun createAdventureWithChatGpt() {
        fun paste(step:String,reply:String,position:Int=-1) {
            // Wait for this specific checkpoint, as each response reuses the same text field.
            awaitNode(hasText(step))
            fun input() = awaitNode(hasTestTag("studio-input")).performScrollTo()
            val verify = "Verifica e mostra anteprima"
            val tail = "@FINE_QUIZ\n@FINE_TAPPA\n@FINE_LUMINA"
            when (position) {
                0 -> {
                    val cut = reply.removeSuffix("@FINE_LUMINA")
                    input().performTextReplacement(cut)
                    submit(verify)
                    awaitNode(hasTestTag("studio-error")).assert(hasText("Manca @FINE_LUMINA",substring=true))
                    compose.onNodeWithText("Aggiungi al progetto").assertDoesNotExist()
                    dialogAction("Correggi il testo")
                    awaitNode(hasText(step))
                    input().assert(hasText(cut))
                    val joined = reply.replace(tail, tail.replace("\n"," "))
                    input().performTextClearance()
                    compose.runOnIdle {
                        compose.activity.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("Lumina test",joined))
                    }
                    input().performClick()
                    input().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.PasteText)
                    awaitNode(hasTestTag("studio-input") and hasText(joined))
                }
                1 -> {
                    // Simulate the document picker's result. The real TransferHost reads the URI.
                    val file = File(compose.activity.cacheDir,"risposta-guidata.txt")
                    try {
                        file.writeText(reply.replace(tail,tail.replace("\n","\u200B")).replace("\n","\u2028"))
                        compose.runOnIdle {
                            val vm = ViewModelProvider(compose.activity)[LuminaViewModel::class.java]
                            vm.transfer.value = TransferPlan("studio").apply {
                                launched = true
                                selection = Uri.fromFile(file)
                            }
                        }
                        dialogAction("Usa per questo passaggio")
                    } finally { file.delete() }
                }
                else -> input().performTextReplacement(reply)
            }
            submit(verify)
            if (position >= 0) {
                awaitNode(hasTestTag("studio-counts")).assertTextEquals("Letture 2/2 · Quiz 5/5\nSoluzioni 5/5 · Aiuti 20/20")
                awaitNode(hasTestTag("studio-tail")).assertTextEquals(tail)
                if (position <= 1) awaitNode(hasText("Chiusure finali separate su righe distinte."))
                if (position == 0) {
                    writeVisual("app-anteprima-tappa",compose.onNode(isDialog()).captureToImage().asAndroidBitmap())
                    dialogAction("Torna al testo")
                    awaitNode(hasText(step))
                    submit(verify)
                }
            }
            dialogAction("Aggiungi al progetto")
        }
        val title="Il giardino delle tabelline"
        val numbers=2..4
        navigate("ChatGPT")
        compose.onNodeWithText("ChatGPT").assertIsSelected()
        awaitNode(hasTestTag("studio-topic")).performScrollTo().performTextReplacement("Le tabelline del 2, 3 e 4")
        submit("Prepara il progetto")
        paste("Indice dell’avventura",buildString {
            appendLine("@LUMINA 2\n@REGNO Matematica\n@AVVENTURA $title")
            appendLine("@CAPITOLO I semi magici\n@AMBIENTE Giardini della conoscenza")
            appendLine("@NARRAZIONE Ogni vaso custodisce un piccolo gruppo di semi.")
            for(n in numbers) appendLine("@TAPPA La tabellina del $n\n@FINE_TAPPA")
            append("@FINE_CAPITOLO\n@FINE_AVVENTURA\n@FINE_REGNO\n@FINE_LUMINA")
        })
        awaitNode(hasTestTag("studio-completeness")).assertTextEquals("Tappe 0/3 · Letture 0/6 · Quiz 0/15 · Aiuti 0/60")
        awaitNode(hasTestTag("studio-copy-step")).assertTextEquals("Copia prompt per la tappa 1 di 3")
        for((i,n) in numbers.withIndex()) {
            val step="Capitolo 1 · Tappa ${i+1} · La tabellina del $n"
            if(i==1) {
                awaitNode(hasText(step))
                awaitNode(hasTestTag("studio-input"))
                // Leaving the tab disposes its controller. Reopening must resume the saved step.
                navigate("Percorsi")
                compose.onNodeWithText("Percorsi").assertIsSelected()
                navigate("ChatGPT")
                awaitNode(hasText(step))
                awaitNode(hasTestTag("studio-input"))
                compose.onNodeWithText("Avventure con ChatGPT").performScrollTo().assertIsDisplayed()
                val art=it.lumina.app.ui.ArtLibrary.workshop
                val image=hasTestTag("art-${art.resource}-${art.index}") and hasAnyAncestor(hasTestTag("adventure-studio"))
                compose.waitUntil(15000) { compose.onAllNodes(image,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
                compose.captureVisual("app-chatgpt")
            }
            paste(step,buildString {
                appendLine("@LUMINA 2\n@TAPPA La tabellina del $n")
                appendLine("@LETTURA Nei vasi\nOgni vaso contiene $n semi. Per trovare il totale moltiplica $n per il numero dei vasi.")
                appendLine("@CONCETTO Prodotto | Risultato della moltiplicazione\n@FINE_LETTURA")
                appendLine("@LETTURA Conta i semi\nCon uno, due, tre, quattro e cinque vasi ottieni ${(1..5).joinToString { (it*n).toString() }} semi.")
                appendLine("@CONCETTO Prodotto\n@FINE_LETTURA")
                for(k in 1..5) {
                    val product=n*k
                    appendLine("@QUIZ Quanto fa $n × $k?\nA) ${product-1}\nB) $product\nC) ${product+1}\nD) ${product+2}")
                    appendLine("@SOLUZIONE B\n@SPIEGAZIONE Il prodotto di $n e $k è $product.")
                    appendLine("@AIUTO 1 Pensa ai vasi.\n@AIUTO 2 Ogni vaso contiene $n semi.")
                    appendLine("@AIUTO 3 Somma $n per $k volte.\n@AIUTO 4 Ottieni $product semi.")
                    appendLine("@CONCETTO Prodotto\n@DIFFICOLTA 1\n@FINE_QUIZ")
                }
                append("@FINE_TAPPA\n@FINE_LUMINA")
            },i)
        }
        awaitNode(hasText("Avventura completa"))
        awaitNode(hasText("Salva come bozza") and isEnabled())
        navigate("Indice e anteprima")
        navigate("1 · I semi magici")
        navigate("Anteprima · La tabellina del 4")
        compose.onNodeWithText("Anteprima · 1/7").assertExists()
        compose.onNodeWithText("Esci").performClick()
        submit("Salva come bozza")
        compose.onNodeWithText("Conferma").performClick()
        awaitNode(hasText("Bozza salvata in Percorsi.",substring=true))
        awaitNode(hasTestTag("studio-topic"))
        navigate("Percorsi")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
        compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()

        // Target only the newly created course, even when other drafts share the same actions.
        val card=hasTestTag("workshop-course") and hasAnyDescendant(hasText(title))
        fun moveToTrash() {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
            awaitNode(hasText("Sposta nel cestino") and hasAnyAncestor(card) and isEnabled())
                .performScrollTo().performClick()
            awaitNode(hasTestTag("trash-confirm-move")).performClick()
            compose.waitUntil(15000) { compose.onAllNodes(card).fetchSemanticsNodes().isEmpty() }
            navigate("Cestino")
            awaitNode(hasTestTag("trash-list")).performScrollToNode(hasText(title))
            awaitNode(hasText(title)).performScrollTo().assertIsDisplayed()
        }
        moveToTrash()
        awaitNode(hasText("Elimina definitivamente") and isEnabled()).performScrollTo().performClick()
        awaitNode(hasTestTag("trash-confirm-delete")).assertExists()
        compose.onNodeWithText("Annulla").performClick()
        awaitNode(hasText("Ripristina") and isEnabled()).performScrollTo().performClick()
        awaitNode(hasTestTag("trash-confirm-restore")).performClick()
        awaitNode(hasText("Il cestino è vuoto")).performScrollTo().assertIsDisplayed()
        navigate("Torna ai percorsi")
        moveToTrash()
        awaitNode(hasText("Elimina definitivamente") and isEnabled()).performScrollTo().assertIsDisplayed()
        compose.captureVisual("app-cestino")
        compose.onNodeWithText("Elimina definitivamente").performClick()
        awaitNode(hasTestTag("trash-confirm-delete")).performClick()
        awaitNode(hasText("Il cestino è vuoto")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(title).assertDoesNotExist()
    }
    private fun collectAndEquipTreasure() {
        fun ready(label:String):SemanticsNodeInteraction {
            val node=hasText(label) and hasClickAction() and isEnabled()
            compose.waitUntil(20000) { compose.onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
            return compose.onAllNodes(node).onFirst()
        }
        fun awaitArt(art:it.lumina.app.ui.ArtRegion,dialog:String?=null) {
            val image=hasTestTag("art-${art.resource}-${art.index}")
            val matcher=if(dialog==null) image else image and hasAnyAncestor(hasTestTag(dialog))
            compose.waitUntil(15000) { compose.onAllNodes(matcher,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
        }
        val crown=it.lumina.app.ui.treasureArt(it.lumina.domain.Treasury.items.first())
        navigate("Avventura")
        ready("Riprendi").performScrollTo().performClick()
        ready("Ho esplorato questa scoperta").performClick()
        ready("Continua").performClick()
        val back=ready("Torna al sentiero")
        compose.onNodeWithText("Apertura in regalo · Forziere Runico",substring=true).performScrollTo().assertIsDisplayed()
        compose.captureVisual("app-premi")
        back.performScrollTo().performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithText("Saluti").fetchSemanticsNodes().isNotEmpty() }
        navigate("Tesori")
        ready("Mostra premi").performScrollTo().performClick()
        ready("Scegli · 25 cristalli").performScrollTo().performClick()
        ready("Conferma").performClick()
        val collect=ready("Vai all’inventario")
        awaitArt(crown,"treasure-receipt")
        writeVisual("app-ricompensa",compose.onNodeWithTag("treasure-receipt").captureToImage().asAndroidBitmap())
        collect.performScrollTo().performClick()
        ready("Indossa").performScrollTo().performClick()
        ready("Rimuovi").assertExists()
        compose.captureVisual("app-inventario")
        ready("Esamina").performScrollTo().performClick()
        awaitArt(crown,"treasure-detail")
        compose.onNodeWithText("Se lo rimuovi").assertExists()
        writeVisual("app-oggetto",compose.onNodeWithTag("treasure-detail").captureToImage().asAndroidBitmap())
        ready("Ingrandisci").performClick()
        ready("Ripristina vista").performClick()
        ready("Apri la Forgia").performScrollTo().performClick()
        awaitArt(it.lumina.app.ui.forgeArt,"treasure-detail")
        ready("Torna al confronto").performScrollTo().performClick()
        ready("Chiudi").performClick()
        ready("Forgia").performScrollTo().performClick()
        awaitArt(it.lumina.app.ui.forgeArt)
        compose.captureVisual("app-forgia")
        ready("Potenzia").performScrollTo().performClick()
        ready("Conferma").performClick()
        ready("Vai all’inventario").performScrollTo().performClick()
        compose.onNodeWithText("Comune · Testa · Livello 2").assertExists()
    }
    private fun waitForLandscape(scene: RealmScene) {
        val image = hasTestTag("art-${scene.art.resource}-${scene.art.index}") and
            hasAnyAncestor(hasTestTag("backdrop-${scene.name}"))
        compose.waitUntil(15000) {
            compose.onAllNodes(image, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNode(image, useUnmergedTree = true).assertIsDisplayed()
    }
    private fun selectPaneIfPresent(title:String) {
        if(compose.onAllNodes(hasText(title) and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
            compose.onNode(hasText(title) and hasClickAction()).performClick()
    }
    private fun enterWorkshopPin(value:String) {
        compose.onNodeWithText("PIN docente").performScrollTo().performTextReplacement(value)
        // The soft keyboard can resize the card after focus moves to the PIN field.
        compose.onNodeWithText("Apri l’Officina").performScrollTo().assertIsEnabled()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    private fun navigate(title:String) {
        compose.onNode(hasText(title) and hasClickAction()).performScrollTo().performClick()
    }
}
