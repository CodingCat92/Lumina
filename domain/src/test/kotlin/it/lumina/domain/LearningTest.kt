package it.lumina.domain

import org.junit.Test
import kotlin.test.*

class LearningTest {
    private fun short()=Activity(type=ActivityType.SHORT,prompt="Rispondi",answers=listOf("è lava"),normalization=Normalization(true,true,true))
    @Test fun `normalization is configurable and whitespace normalized`() { assertTrue(Evaluator.check(short(),listOf("  E   LAVA! ")).correct!!); assertFalse(Evaluator.check(short().copy(normalization=Normalization(false,false,false)),listOf("E LAVA")).correct!!) }
    @Test fun `multiple choice requires exact set`() { val a=Activity(type=ActivityType.MULTIPLE,answers=listOf("a","b")); assertTrue(Evaluator.check(a,listOf("b","a")).correct!!); assertFalse(Evaluator.check(a,listOf("a")).correct!!); assertFalse(Evaluator.check(a,listOf("a","b","c")).correct!!) }
    @Test fun `ordering respects sequence`() { val a=Activity(type=ActivityType.ORDER,answers=listOf("a","b")); assertFalse(Evaluator.check(a,listOf("b","a")).correct!!) }
    @Test fun `open responses never automatically graded`() { assertNull(Evaluator.check(Activity(type=ActivityType.OPEN),listOf("anything")).correct) }
    @Test fun `informational and reflection activities are not graded`() { listOf(ActivityType.TEXT,ActivityType.REFLECTION).forEach { assertNull(Evaluator.check(Activity(type=it),listOf("anything")).correct) } }
    @Test fun `unseen concepts have no invented score`() { val m=MemoryEngine.estimate(emptyList()); assertNull(m.score); assertEquals("Non ancora valutato",m.state) }
    @Test fun `full solutions are exposure not autonomous evidence`() { val m=MemoryEngine.estimate(List(5) { Evidence("a",true,4,it.toLong()) }); assertNull(m.score); assertEquals(0,m.validEvidence) }
    @Test fun `one repeated exercise cannot consolidate a concept`() { val m=MemoryEngine.estimate(List(8) { Evidence("a",true,0,it.toLong()) }); assertEquals("In consolidamento",m.state) }
    @Test fun `three valid diverse evidences can consolidate`() { val m=MemoryEngine.estimate(List(3) { Evidence("a$it",true,0,it.toLong()) }); assertEquals("Consolidato",m.state); assertEquals(1.0,m.score) }
    @Test fun `recent evidence counts more`() { val early=MemoryEngine.estimate(listOf(Evidence("a",false,0,1),Evidence("b",true,0,2))); val late=MemoryEngine.estimate(listOf(Evidence("a",true,0,1),Evidence("b",false,0,2))); assertTrue(early.score!!>late.score!!) }
    @Test fun `guided answers have lower weight`() { assertEquals(.5,MemoryEngine.estimate(listOf(Evidence("a",true,3,1))).score) }
    @Test fun `initial review is one day away`() { assertEquals(0 to 86_400_000L,MemoryEngine.nextReview(-1,true,0,0,listOf(1,3,7,14,30))) }
    @Test fun `successful reviews advance and difficulties step back`() { assertEquals(2,MemoryEngine.nextReview(1,true,0,0,listOf(1,3,7)).first); assertEquals(0,MemoryEngine.nextReview(1,false,0,0,listOf(1,3,7)).first) }
    @Test fun `review spacing never exceeds configuration`() { assertEquals(2,MemoryEngine.nextReview(2,true,0,0,listOf(1,3,7)).first) }
    @Test fun `review never anticipates unseen concepts`() { val a=Activity(concepts=listOf("seen","unseen")); assertTrue(MemoryEngine.candidates(listOf(a),setOf("seen"),setOf("seen")).isEmpty()) }
    @Test fun `review prioritizes prepared alternatives`() { val a=Activity(id="a",concepts=listOf("c")); val b=a.copy(id="b"); assertEquals("b",MemoryEngine.candidates(listOf(a,b),setOf("c"),setOf("c"),"a").first().id) }
    @Test fun `xp carry over into next level`() { val l=Progression.level(125); assertEquals(2,l.number); assertEquals(25,l.current); assertEquals(150,l.next) }
    @Test fun `level boundaries preserve totals`() { assertEquals(1,Progression.level(99).number); assertEquals(2,Progression.level(100).number); assertEquals(3,Progression.level(250).number); assertEquals(0,Progression.level(250).current) }
    @Test fun `level curve configurable`() { assertEquals(4,Progression.level(300,LearningRules(baseXp=100,stepXp=0)).number) }
    @Test fun `required completion excludes information from accuracy denominator`() { val t=Activity(id="t",type=ActivityType.TEXT); val q=Activity(id="q"); val r=Activity(id="r",type=ActivityType.REFLECTION); val u=UnitContent(activities=listOf(t,q,r)); assertTrue(Progression.canAdvance(u,setOf("t","q","r"),mapOf("q" to Evidence("q",true,0,1)),LearningRules())) }
    @Test fun `shown solution cannot meet mastery threshold`() { val u=UnitContent(activities=listOf(Activity(id="q"))); assertFalse(Progression.canAdvance(u,setOf("q"),mapOf("q" to Evidence("q",true,4,1)),LearningRules(unlock=UnlockMode.MASTERY))) }
    @Test fun `optional activities cannot block progression`() { val u=UnitContent(activities=listOf(Activity(id="q",required=false))); assertTrue(Progression.canAdvance(u,emptySet(),emptyMap(),LearningRules())) }
    @Test fun `open answers can complete without teacher review`() { val u=UnitContent(activities=listOf(Activity(id="o",type=ActivityType.OPEN))); assertTrue(Progression.canAdvance(u,setOf("o"),emptyMap(),LearningRules())) }
    @Test fun `demo is valid and all seven units accessible sequentially`() { val a=Demo.adventure(); assertEquals(7,a.units().size); assertTrue(Validator.adventure(a).isEmpty(),Validator.adventure(a).joinToString()); a.units().forEach { u -> val evidence=u.activities.filter { it.type.graded }.associate { it.id to Evidence(it.id,true,0,1) }; assertTrue(Progression.canAdvance(u,u.activities.map { it.id }.toSet(),evidence,a.rules)) } }
    @Test fun `copy has independent stable identifiers and coherent references`() { val a=Demo.adventure(); val b=a.independentCopy(); assertNotEquals(a.id,b.id); assertTrue(a.activities().map { it.id }.intersect(b.activities().map { it.id }.toSet()).isEmpty()); assertTrue(Validator.adventure(b).isEmpty()) }
    @Test fun `reordering and renaming preserve activity ids`() { val a=Demo.adventure(); val c=a.chapters.first(); val changed=a.copy(title="Nuovo",chapters=listOf(c.copy(units=c.units.reversed()))); assertEquals(a.activities().map { it.id }.toSet(),changed.activities().map { it.id }.toSet()) }
    @Test fun `validator rejects broken answers and duplicate ids`() { val a=Demo.adventure(); val unit=a.units().first(); val bad=a.copy(chapters=listOf(a.chapters.first().copy(units=listOf(unit,unit)))); assertTrue(Validator.adventure(bad).any { it.contains("duplicati") }); assertTrue(Validator.activity(Activity(prompt="x",options=listOf(Option("1","a"),Option("2","b")),answers=listOf("missing"))).isNotEmpty()) }
    @Test fun `validator rejects unsafe learning settings`() { assertTrue(Validator.adventure(Demo.adventure().copy(rules=LearningRules(threshold=Double.NaN))).isNotEmpty()) }
}
