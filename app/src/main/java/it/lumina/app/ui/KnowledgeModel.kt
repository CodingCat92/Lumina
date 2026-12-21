package it.lumina.app.ui

import it.lumina.app.data.AttemptRow
import it.lumina.domain.*

internal enum class BranchKind(val label:String) {
    ROOT("Albero della conoscenza"), REALM("Regno"), JOURNEY("Avventura"), CHAPTER("Capitolo"),
    UNIT("Tappa"), CONCEPT("Concetto"), AWARDS("Traguardi del profilo"), CRYSTAL("Traguardo")
}

internal enum class Bloom(val title:String) {
    SEED("Seme"), SPROUT("Germoglio"), LEAF("Foglia"), FLOWER("Fiore"), FRUIT("Frutto"), CRYSTAL("Cristallo")
}

internal data class ReviewLink(val version:String, val unit:String)

internal data class BranchStats(
    val units:Int=0, val finished:Int=0, val answered:Int=0, val correct:Int=0, val autonomous:Int=0,
    val helped:Int=0, val maxHelp:Int=0, val xp:Int=0, val last:Long?=null, val next:Long?=null
)

internal class Branch(
    val key:String,
    val kind:BranchKind,
    val title:String,
    val stats:BranchStats,
    val children:List<Branch> = emptyList(),
    val definition:String="",
    val mastery:Mastery?=null,
    val review:ReviewLink?=null,
    val locked:Boolean=false,
    val conceptId:String?=null
) {
    val award get()=kind==BranchKind.AWARDS || kind==BranchKind.CRYSTAL
    val bloom = when {
        award -> Bloom.CRYSTAL
        mastery?.state=="Consolidato" -> Bloom.FRUIT
        mastery?.state=="In consolidamento" -> Bloom.FLOWER
        mastery!=null -> Bloom.LEAF
        stats.units>0 && stats.finished==stats.units -> Bloom.FLOWER
        stats.finished>0 -> Bloom.LEAF
        stats.last!=null -> Bloom.SPROUT
        else -> Bloom.SEED
    }
}

internal class KnowledgeIndex(val root:Branch) {
    val byKey=mutableMapOf<String,Branch>()
    private val parents=mutableMapOf<String,Branch>()
    fun parent(branch:Branch)=parents[branch.key]
    fun lineage(branch:Branch)=generateSequence(branch) { parent(it) }.toList().asReversed()
    init {
        fun visit(node:Branch) {
            byKey[node.key]=node
            for(child in node.children) { parents[child.key]=node; visit(child) }
        }
        visit(root)
    }
    val latest=byKey.values.filter { it.kind==BranchKind.UNIT && it.stats.last!=null }.maxByOrNull { it.stats.last!! }
    val discoveries=byKey.values.filter { it.kind==BranchKind.CONCEPT }.distinctBy { it.conceptId }
}

private fun BranchStats.plus(other:BranchStats)=BranchStats(
    units+other.units, finished+other.finished, answered+other.answered, correct+other.correct,
    autonomous+other.autonomous, helped+other.helped, maxOf(maxHelp,other.maxHelp),xp+other.xp,
    listOfNotNull(last,other.last).maxOrNull(), listOfNotNull(next,other.next).minOrNull()
)

private fun String.child(id:String)="$this/${id.length}/$id"

/** Pure projection of a scoped app snapshot. Completion follows the assigned version.
 * Evidence follows persistent activities in the same adventure across compatible edits.
 * A concept may appear on several twigs. Counts above the units never sum concept rows. */
internal fun knowledgeIndex(data:AppData,profileId:String,now:Long):KnowledgeIndex {
    val rewards=data.rewards.filter { it.profileId==profileId }.associateBy { it.eventKey }
    fun xp(key:String)=rewards[key]?.let { it.intelligence+it.effort+it.concentration+it.growth } ?: 0
    fun earned(id:String)=xp("correct:$id")+xp("focus:$id")+xp("recovered:$id")+xp("reflection:$id")
    val reviewXp=rewards.keys.filter { it.startsWith("review:") }
        .groupBy { it.removePrefix("review:").substringBeforeLast(':') }
        .mapValues { (_,keys) -> keys.sumOf { xp(it) } }
    val reviews=data.reviews.filter { it.profileId==profileId }.associate { it.conceptId to it.due }
    val due=reviews.filterValues { it<=now }.keys
    val versions=data.versions.associate { it.id to it.adventureId }
    val attempts=data.attempts.filter { it.profileId==profileId }.groupBy { versions[it.versionId] }
    val progress=data.progress.filter { it.profileId==profileId && it.completed }.groupBy { it.versionId }

    fun stats(rows:List<AttemptRow>,next:Long?)=BranchStats(
        answered=rows.count { it.correct!=null }, correct=rows.count { it.correct==true },
        autonomous=rows.count { it.correct==true && it.help==0 }, helped=rows.count { it.help>0 },
        maxHelp=rows.maxOfOrNull { it.help } ?: 0, last=rows.maxOfOrNull { it.at },next=next,
        xp=rows.map { it.activityId }.distinct().sumOf { earned(it) }
    )

    fun group(key:String,kind:BranchKind,title:String,children:List<Branch>,bonus:Int=0):Branch {
        val total=children.filterNot { it.award }.fold(BranchStats(xp=bonus)) { acc,n -> acc.plus(n.stats) }
        return Branch(key,kind,title,total,children)
    }

    fun journey(entry:CatalogEntry,parent:String):Branch {
        val a=entry.content
        val version=entry.version.id
        val key=parent.child(version)
        val completed=progress[version].orEmpty().associate { it.unitId to it.at }
        // The editor can move an activity between units without changing its ID.
        // Keep evidence and its one-time reward on the same, currently assigned twig.
        val currentUnit=buildMap {
            for(unit in a.units()) for(activity in unit.activities) put(activity.id,unit.id)
        }
        val rows=attempts[a.id].orEmpty().filter { it.activityId in currentUnit }
        val grouped=rows.groupBy { currentUnit.getValue(it.activityId) }
        val topics=rows.associate { it.id to LuminaJson.decodeFromString<List<String>>(it.concepts) }
        val byConcept=mutableMapOf<String,MutableList<AttemptRow>>()
        rows.forEach { row ->
            topics.getValue(row.id).distinct().forEach { byConcept.getOrPut(it) { mutableListOf() }.add(row) }
        }
        val concepts=a.chapters.flatMap { it.concepts }.associateBy { it.id }
        val estimates=byConcept.mapValues { (id,history) ->
            val evidence=history.mapNotNull { r -> r.correct?.let { Evidence(r.activityId,it,r.help,r.at) } }
            val metrics=stats(history,reviews[id])
            metrics.copy(xp=metrics.xp+(reviewXp[id] ?: 0)) to MemoryEngine.estimate(evidence,a.rules)
        }
        var previous:String?=null
        val chapters=a.chapters.map { chapter ->
            val chapterKey=key.child(chapter.id)
            val units=chapter.units.map { unit ->
                val unitKey=chapterKey.child(unit.id)
                val history=grouped[unit.id].orEmpty()
                val seen=history.flatMap { topics.getValue(it.id) }.distinct().filter { it in concepts }
                val open=previous==null || unit.id in completed || previous in completed
                previous=unit.id
                val candidates=if(open) MemoryEngine.candidates(unit.activities,byConcept.keys,due) else emptyList()
                val link=if(candidates.isNotEmpty()) ReviewLink(version,unit.id) else null
                val leaves=seen.map { id ->
                    val concept=concepts.getValue(id)
                    val (metrics,mastery)=estimates.getValue(id)
                    Branch(unitKey.child(id),BranchKind.CONCEPT,concept.title,metrics,
                        definition=concept.definition,mastery=mastery,conceptId=id,
                        review=link?.takeIf { id in due && candidates.any { it.concepts.contains(id) } })
                }
                val metrics=stats(history,seen.mapNotNull { reviews[it] }.minOrNull())
                val done=completed[unit.id]
                Branch(unitKey,BranchKind.UNIT,unit.title,metrics.copy(
                    units=1,finished=if(done!=null) 1 else 0,
                    last=listOfNotNull(done,metrics.last).maxOrNull(),
                    xp=metrics.xp+xp("unit:${unit.id}")
                ),leaves,review=link,locked=!open)
            }
            group(chapterKey,BranchKind.CHAPTER,chapter.title,units,xp("chapter:${chapter.id}"))
        }
        return group(key,BranchKind.JOURNEY,a.title,chapters,xp("adventure:${a.id}")+
            byConcept.keys.sumOf { reviewXp[it] ?: 0 })
    }

    val realms=data.catalog(profileId).groupBy { it.content.subject }.map { (subject,entries) ->
        val key="realm".child(subject)
        group(key,BranchKind.REALM,subject,entries.map { journey(it,key) })
    }
    val awards=data.unlocks.filter { it.profileId==profileId }.sortedByDescending { it.at }.map {
        Branch("badge".child(it.key),BranchKind.CRYSTAL,it.key,BranchStats(last=it.at),definition=achievementRules[it.key].orEmpty())
    }
    val collection=if(awards.isEmpty()) emptyList() else listOf(
        Branch("awards",BranchKind.AWARDS,"Cristalli dei traguardi",BranchStats(last=awards.first().stats.last),awards)
    )
    return KnowledgeIndex(group("root",BranchKind.ROOT,"Albero della conoscenza",realms+collection))
}
