package it.lumina.domain

import kotlinx.serialization.Serializable
@Serializable data class GuestAnswer(val activityId:String,val response:List<String>,val correct:Boolean)
@Serializable data class GameState(
    val versionId:String,val sessionIds:List<String>,val unitIds:List<String>,val guestQuizIds:List<List<String>>,
    val guardian:Guardian,val unitIndex:Int=0,val guestCursor:Int=0,val guestTurn:Boolean=false,
    val answers:List<GuestAnswer> = emptyList(),val draftKey:String="",val draft:List<String> = emptyList()
)
/** Ignore punctuation at the end of a question, preserving operators and decimal separators. */
fun questionKey(prompt: String): String = Evaluator.normalize(prompt, Normalization()).trimEnd { it.isWhitespace() || it in "?!.,;:…" }

object Multiplayer {
    /** A textual duplicate is never distributed as a second question. Semantic review is the teacher's responsibility. */
    fun split(unit:UnitContent,perPlayer:Int):Pair<List<Activity>,List<Activity>> {
        require(perPlayer>0)
        val quizzes=unit.activities.filter { it.type in AiAuthoring.quizTypes }
            .distinctBy { questionKey(it.prompt) }
        require(quizzes.size>=perPlayer*2) { "${unit.title}: servono ${perPlayer*2} domande diverse per $perPlayer quiz a giocatore." }
        val balanced=quizzes.sortedWith(compareBy<Activity> { it.difficulty }.thenBy { it.type.ordinal })
        val selected=balanced.take(perPlayer*2)
        return selected.filterIndexed { i,_ -> i%2==0 } to selected.filterIndexed { i,_ -> i%2==1 }
    }
}
