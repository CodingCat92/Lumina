package it.lumina.domain

/** Check an imported fragment against its actual destination, not just against itself. */
fun mergeDidactic(
    dest: Adventure, incoming: Adventure, scope: String, chapterId: String?, unitId: String?, replace: Boolean
): Adventure {
    val chapter = dest.chapters.find { it.id == chapterId }
    val unit = chapter?.units?.find { it.id == unitId }
    if (replace && scope == "Capitolo" && chapter != null && chapter.units.isNotEmpty() &&
        chapter.units.all { it.activities.isEmpty() }) {
        val added = incoming.chapters.single()
        require(chapter.title == added.title && chapter.units.map { it.title } == added.units.map { it.title }) {
            "$.capitolo · conserva il titolo del capitolo e i titoli delle tappe nell’ordine dell’indice."
        }
    }
    if (replace && scope == "Tappa" && unit != null && unit.activities.isEmpty()) {
        require(incoming.units().single().title == unit.title) { "$.tappa.titolo · conserva il titolo della tappa nell’indice." }
    }
    if (scope == "Quiz" && !replace && unit != null) {
        val existing = unit.activities.filter { it.type in AiAuthoring.quizTypes }.mapTo(hashSetOf()) { questionKey(it.prompt) }
        incoming.activities().forEachIndexed { index, quiz ->
            require(questionKey(quiz.prompt) !in existing) {
                "$.quiz[$index].domanda · la domanda è già nella tappa. Cambiala o scegli di sostituire i quiz."
            }
        }
    }
    val merged = mergeScript(dest, incoming, scope, chapterId, unitId, replace)
    if (replace && scope == "Letture" && unit != null) {
        fun linked(lesson: UnitContent) = lesson.activities.filter { it.type == ActivityType.TEXT }
            .flatMapTo(hashSetOf()) { it.concepts }
        val before = linked(unit)
        val after = linked(merged.units().single { it.id == unit.id })
        val used = unit.activities.filter { it.type in AiAuthoring.quizTypes }.flatMap { it.concepts }
        require(used.none { it in before && it !in after }) {
            "$.letture · un quiz perderebbe la lettura di riferimento. Mantieni i concetti usati o sostituisci l’intera tappa."
        }
    }
    return merged
}
