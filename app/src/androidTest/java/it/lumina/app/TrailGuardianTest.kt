package it.lumina.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import it.lumina.app.ui.*
import it.lumina.domain.Guardian
import it.lumina.domain.Preferences
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class TrailGuardianTest {
    @get:Rule val compose=createComposeRule()

    @Test fun eachGuardianFollowsTheStonePath() {
        val forms = Guardian.entries.flatMap { g -> (1..3).map { g to it } }
        assertEquals(15, forms.map { TrailFrames.sheet(it.first,it.second) }.toSet().size)
        assertEquals(MapRoad.pavilion,MapRoad.stop(1,3),0.01f)
        assertEquals(MapRoad.end,MapRoad.stop(2,3),0.01f)
        var selected by mutableIntStateOf(0)
        compose.setContent {
            val (g,stage) = forms[selected]
            LuminaTheme(Preferences()) {
                PaintedRoad(g,stage,.41f,Modifier.fillMaxSize())
            }
        }
        forms.forEachIndexed { index, (g,stage) ->
            compose.runOnIdle { selected=index }
            val tag="trail-${g.name}-$stage"
            compose.waitUntil(15000) {
                compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(tag,useUnmergedTree=true).assertIsDisplayed()
            if(g==Guardian.FENN && stage==3) compose.captureVisual("app-sentiero-fenn")
            if(g==Guardian.NYX && stage==2) compose.captureVisual("app-sentiero-nyx")
        }
        for(i in 0..500) {
            val d=MapRoad.end*i/500f
            val point=MapRoad.point(d)
            assertTrue(point.x in 0f..MapRoad.WIDTH && point.y in 0f..MapRoad.HEIGHT)
            val direction=MapRoad.facing(d)
            assertTrue(direction in -1f..1f)
            val stride=TrailFrames.index(i*.08f,direction,true)
            val breath=TrailFrames.index(i*.07f,direction,false)
            assertTrue(stride in 0..99 && stride%25 in 0..19)
            assertTrue(breath in 0..99 && breath%25 in 20..24)
        }
    }
}
