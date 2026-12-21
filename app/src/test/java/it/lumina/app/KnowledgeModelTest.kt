package it.lumina.app

import it.lumina.app.data.*
import it.lumina.app.ui.*
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Test

class KnowledgeModelTest {
    private val topics=listOf(Concept("x","Aria"),Concept("y","Cielo"),Concept("z","Luce"))
    private val unit=UnitContent("t","L’atmosfera",listOf(
        Activity("q",concepts=listOf("x","y")),Activity("r",concepts=listOf("x")),
        Activity("s",concepts=listOf("z"))))
    private val course=Adventure("a","Il pianeta","Geografia",listOf(
        Chapter("c","Gli elementi",concepts=topics,units=listOf(
            unit, UnitContent("t2","Il clima"),
            UnitContent("t3","Le nuvole",listOf(Activity("o",concepts=listOf("x"))))))))
    private fun attempt(id:String,activity:Int,help:Int,at:Long,version:String="v",profile:String="p"):AttemptRow {
        val a=unit.activities[activity]
        return AttemptRow(id,profile,version,"s",0,unit.id,a.id,LuminaJson.encodeToString(a.concepts),
            "[]",true,help,1400L,at)
    }
    private fun snapshot()=AppData(
        profiles=emptyList(),adventures=emptyList(),versions=listOf(
            VersionRow("v","a",2,LuminaJson.encodeToString(course),0L),
            VersionRow("old","a",1,LuminaJson.encodeToString(course),0L)),
        assignments=listOf(AssignmentRow("p","a","v")),
        attempts=listOf(attempt("a1",0,0,1,"old"),attempt("a2",1,1,2),attempt("a3",1,0,3),
            attempt("a4",2,0,50,profile="someone-else")),
        rewards=listOf(RewardRow("p","correct:q",intelligence=10,at=1),RewardRow("p","unit:t",effort=25,at=4),
            RewardRow("p","review:x:1",concentration=15,at=5),RewardRow("someone-else","correct:r",growth=100,at=5)),
        progress=listOf(ProgressRow("p","v","t",true,4),ProgressRow("p","old","t2",true,6)),
        sessions=emptyList(),reviews=listOf(ReviewRow("p","x",1,50)),
        journal=emptyList(),unlocks=listOf(UnlockRow("someone-else","La prima scintilla",28))
    )

    @Test fun projectedEvidenceKeepsVersionsSeparateAndCountsSharedTopicsOnce() {
        val tree=knowledgeIndex(snapshot(),"p",49)
        val root=tree.root
        assertEquals(3,root.stats.units)
        assertEquals(1,root.stats.finished)
        assertEquals(3,root.stats.answered)
        assertEquals(2,root.stats.autonomous)
        assertEquals(1,root.stats.maxHelp)
        assertEquals(50,root.stats.xp)
        assertEquals("L’atmosfera",tree.latest!!.title)
        assertEquals(listOf("Aria","Cielo"),tree.discoveries.map { it.title })
        val air=tree.discoveries.first()
        assertEquals(Bloom.FRUIT,air.bloom)
        assertEquals(6,tree.lineage(air).size)
        assertNull(air.review)
        assertEquals(1,root.children.size)
        assertEquals(0,knowledgeIndex(snapshot(),"unassigned",0).root.stats.answered)
    }
    @Test fun onlyAvailableUnitsWithEligibleActivitiesCanStartDueReviews() {
        val tree=knowledgeIndex(snapshot(),"p",50)
        val nodes=tree.byKey.values.filter { it.kind==BranchKind.UNIT }
        assertEquals(ReviewLink("v","t"),nodes[0].review)
        assertEquals(ReviewLink("v","t"),tree.discoveries[0].review)
        assertNull(tree.discoveries[1].review)
        assertTrue(nodes.last().locked)
        assertNull(nodes.last().review)
        val empty=snapshot().copy(attempts=emptyList(),progress=emptyList())
        val fresh=knowledgeIndex(empty,"p",100)
        assertNull(fresh.latest)
        assertTrue(fresh.discoveries.isEmpty())
        assertTrue(fresh.byKey.values.none { it.review!=null })
    }
    @Test fun viewingSolutionCannotTurnSproutIntoFruit() {
        val original=snapshot()
        val tree=knowledgeIndex(original.copy(attempts=listOf(attempt("last",0,4,50))),"p",100)
        val first=tree.discoveries.first()
        assertNull(first.mastery!!.score)
        assertEquals(Bloom.LEAF,first.bloom)
    }
    @Test fun movingAnActivityKeepsEarlierEvidenceAndCountsItsRewardOnlyOnce() {
        val original=snapshot()
        val chapter=course.chapters.single()
        val updated=course.copy(chapters=listOf(chapter.copy(units=listOf(
            unit.copy(activities=unit.activities.drop(1)),
            chapter.units[1].copy(activities=unit.activities.take(1))
        ))))
        val current=original.versions.first().copy(content=LuminaJson.encodeToString(updated))
        val again=attempt("after",0,0,9).copy(unitId="t2")
        val tree=knowledgeIndex(original.copy(versions=listOf(current,original.versions.last()),
            attempts=original.attempts+again),"p",50)
        val units=tree.byKey.values.filter { it.kind==BranchKind.UNIT }
        assertEquals(2,units.first().stats.answered)
        assertEquals(2,units.last().stats.answered)
        assertEquals(25,units.first().stats.xp)
        assertEquals(10,units.last().stats.xp)
        assertEquals(50,tree.root.stats.xp)
        assertEquals("Il clima", tree.latest!!.title)
    }
}
