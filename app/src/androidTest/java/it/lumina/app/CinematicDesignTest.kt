package it.lumina.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.graphics.ColorUtils
import androidx.test.platform.app.InstrumentationRegistry
import it.lumina.app.ui.*
import it.lumina.app.data.VersionRow
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CinematicDesignTest {
    @get:Rule val compose=createComposeRule()
    @Test fun backgroundsRespectReadingPreferences() {
        var prefs by mutableStateOf(Preferences(dark = true))
        compose.setContent {
            LuminaTheme(prefs) {
                AppBackdrop { RealmBackdrop(RealmScene.ADVENTURE) }
            }
        }
        val background = compose.onNodeWithTag("backdrop-ADVENTURE", useUnmergedTree = true)
        background.assertExists()
        compose.runOnIdle { prefs = Preferences(focus = true) }
        background.assertDoesNotExist()
        compose.runOnIdle { prefs = Preferences(highContrast = true) }
        background.assertDoesNotExist()
        compose.runOnIdle { prefs = Preferences() }
        background.assertExists()
    }

    @Test fun originalInventoryAndTransparentSeal() {
        val res = InstrumentationRegistry.getInstrumentation().targetContext.resources
        val frames = Treasury.items.map(::treasureArt)
        assertEquals(120, frames.distinct().size)
        val images = frames + (0..5).flatMap { listOf(chestArt(it),chestArt(it,true),ArtRegion(R.drawable.tree_gems,3,2,it)) } +
            (0..9).flatMap { listOf(badgeArt(it),spellArt(it)) } + (0..15).map { ArtRegion(R.drawable.regalia,4,4,it) } +
            listOf(forgeArt,ArtRegion(R.drawable.tree_world)) + (0..3).map { ArtRegion(R.drawable.sprigs,2,2,it) }
        images.forEach { art ->
            val image = ArtBitmaps.load(res, art, 256)
            assertTrue("Empty atlas region $art", image.width>0 && image.height>0)
        }
        val sigil = ArtBitmaps.load(res, ArtLibrary.emblem, 256)
        assertTrue(sigil.hasAlpha())
        assertEquals(0,android.graphics.Color.alpha(sigil.getPixel(0,0)))
        assertTrue(android.graphics.Color.alpha(sigil.getPixel(sigil.width/2,sigil.height/2)) > 200)
    }

    @Test fun portraitsEnvironmentsAndAccessibleReading() {
        val resources=InstrumentationRegistry.getInstrumentation().targetContext.resources
        // Decode the actual shipped regions: every stage, environment and inventory icon.
        val regions=Guardian.entries.flatMap { g -> (1..3).map { ArtLibrary.guardian(g,it) } }+
            ArtLibrary.settings.map(ArtLibrary::setting)+(0..15).map(ArtLibrary::artifact)+listOf(ArtLibrary.world,ArtLibrary.emblem,ArtLibrary.journal,ArtLibrary.workshop)
        regions.forEach { region ->
            val bitmap=ArtBitmaps.load(resources,region,512)
            assertTrue(bitmap.width>0 && bitmap.height>0)
        }
        assertEquals(ArtLibrary.world,ArtLibrary.setting("Il mondo scritto dal docente"))
        var mode by mutableIntStateOf(0)
        var stage by mutableIntStateOf(1)
        var prefs by mutableStateOf(Preferences(readableFont=false))
        var colors:ColorScheme?=null
        compose.setContent { LuminaTheme(prefs) {
            colors=MaterialTheme.colorScheme
            AppBackdrop {
                if (mode == 2) {
                    val course = remember {
                        Adventure(title = "Il sentiero delle scoperte", subject = "Geografia",
                            chapters = listOf("Foresta incantata", "Isole celesti").mapIndexed { i, setting ->
                                Chapter(title = "Capitolo ${i+1}", setting = setting, units = List(10) { j ->
                                    UnitContent(title = "Scoperta ${i*10+j+1}")
                                })
                            })
                    }
                    val version = VersionRow("test",course.id,1,"",0L)
                    MapTrail(listOf(CatalogEntry(version,course)), prefs,
                        completedFor = { setOf(course.units().first().id) }) { _, _ -> }
                } else Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                if(mode==0) {
                    SceneHeader("I Custodi di Lumina","Stadio $stage · Il sapere è un mondo da esplorare")
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Guardian.entries.forEach { guardian -> Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            GuardianArt(guardian,Modifier.fillMaxWidth().height(270.dp),stage)
                            Text(guardian.title,style=MaterialTheme.typography.titleLarge)
                        } }
                    }
                } else if(mode==1) {
                    SceneHeader("La biblioteca delle scoperte","Un viaggio di lettura e conoscenza",ArtLibrary.setting("Biblioteca arcana"))
                    LuminaCard(Modifier.fillMaxWidth()) {
                        Text("Prima osserva, poi scegli",style=MaterialTheme.typography.titleLarge)
                        Text("La conoscenza cresce quando colleghiamo una nuova scoperta alle informazioni che già conosciamo.",style=MaterialTheme.typography.bodyLarge)
                        ActivityInput(Activity(type=ActivityType.SINGLE,options=listOf(Option(id="a",text="Collegare le idee"),Option(id="b",text="Ignorare le informazioni"))),listOf("a"),{},false)
                        PrimaryButton("Continua il viaggio",{})
                    }
                }
            } }
        } }
        for(i in 1..3) {
            compose.runOnIdle { stage=i }
            compose.onNodeWithContentDescription("Fenn, Volpe arcana, stadio $i").assertExists()
            Guardian.entries.forEach { guardian ->
                val art=ArtLibrary.guardian(guardian,i)
                compose.waitUntil(10000) { compose.onAllNodesWithTag("art-${art.resource}-${art.index}",useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty() }
            }
            compose.captureVisual("custodi-stadio-$i")
        }
        compose.runOnIdle { mode=1 }
        compose.captureVisual("lettura-chiara")
        compose.runOnIdle { prefs=Preferences(dark=true) }
        compose.runOnIdle {
            assertTrue(ColorUtils.calculateContrast(colors!!.onSurface.toArgb(),colors!!.surface.toArgb())>=4.5)
            assertTrue(ColorUtils.calculateContrast(colors!!.onPrimary.toArgb(),colors!!.primary.toArgb())>=4.5)
        }
        compose.captureVisual("lettura-scura")
        compose.runOnIdle { prefs=Preferences(highContrast=true,focus=true,readableFont=true,textScale=1.6f) }
        compose.onNodeWithText("Continua il viaggio").performScrollTo().assertIsDisplayed()
        compose.captureVisual("lettura-focus-testo160")
        compose.runOnIdle { mode=2; prefs=Preferences(readableFont=false) }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(3)
        fun waitForScene(setting: String) {
            val art = ArtLibrary.setting(setting)
            val image = hasTestTag("art-${art.resource}-${art.index}") and hasAnyAncestor(hasTestTag("map-panorama"))
            compose.waitUntil(15000) { compose.onAllNodes(image, useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
        }
        waitForScene("Foresta incantata")
        val road=hasTestTag("art-${R.drawable.pilgrim_road}-0") and hasAnyAncestor(hasTestTag("map-panorama"))
        compose.waitUntil(15000) { compose.onAllNodes(road, useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
        list.performScrollToNode(hasContentDescription("Scoperta 3: bloccata"))
        compose.onNodeWithContentDescription("Scoperta 3: bloccata").assertIsNotEnabled()
        list.performScrollToIndex(3)
        compose.onNodeWithContentDescription("Scoperta 1: apri tappa").performScrollTo().assertIsEnabled()
        compose.captureVisual("sentiero-collegato")
        list.performScrollToIndex(14)
        waitForScene("Isole celesti")
        compose.onNodeWithContentDescription("Scoperta 11: bloccata").assertIsNotEnabled()
        compose.captureVisual("sentiero-secondo-capitolo")
        list.performScrollToIndex(3)
        waitForScene("Foresta incantata")
        compose.runOnIdle { prefs = Preferences(focus = true) }
        compose.onNodeWithTag("map-panorama", useUnmergedTree = true).assertDoesNotExist()
    }
}
