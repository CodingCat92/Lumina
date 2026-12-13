package it.lumina.domain

/** Human-readable answers: never expose internal option IDs as solutions. */
object AnswerReview {
    fun response(activity:Activity,values:List<String>):String = when(activity.type) {
        ActivityType.MATCH -> activity.options.mapIndexed { i,o -> "${o.text} → ${values.getOrNull(i).orEmpty().ifBlank { "Non indicata" }}" }.joinToString("\n")
        ActivityType.ORDER -> values.mapIndexed { i,id -> "${i+1}. ${activity.options.find { it.id==id }?.text ?: id}" }.joinToString("\n")
        else -> values.joinToString(" · ") { value -> activity.options.find { it.id==value }?.text ?: value }
    }
    fun solution(activity:Activity):String = if(activity.type.graded) response(activity,activity.answers)
        else "Questa attività non ha una soluzione unica da valutare automaticamente."
}
