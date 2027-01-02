package it.lumina.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.math.pow

object Evaluator {
    fun normalize(input: String, rule: Normalization): String {
        var s = input.trim().replace(Regex("\\s+"), " ")
        if (rule.ignoreCase) s = s.lowercase(Locale.ROOT)
        if (rule.ignoreAccents) s = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        if (rule.ignorePunctuation) s = s.replace(Regex("[\\p{P}\\p{S}]"), "").trim().replace(Regex("\\s+"), " ")
        return s
    }
    fun check(a: Activity, response: List<String>): CheckResult {
        if (!a.type.graded) return CheckResult(null, if(a.type == ActivityType.OPEN) "Risposta salvata: il docente potrà leggerla." else "Un altro passo nel tuo viaggio.")
        val correct = when(a.type) {
            ActivityType.SHORT, ActivityType.COMPLETION -> response.size == 1 && a.answers.any { normalize(it, a.normalization) == normalize(response.first(), a.normalization) }
            ActivityType.ORDER, ActivityType.MATCH -> response == a.answers
            else -> response.isNotEmpty() && response.toSet() == a.answers.toSet()
        }
        val feedback = listOfNotNull(
            if (a.type == ActivityType.MATCH) "Coppie corrette · ${a.answers.indices.count { a.answers[it] == response.getOrNull(it) }}/${a.answers.size}" else null,
            if (correct) a.positive else a.corrective,
            a.explanation
        ).filter(String::isNotBlank).joinToString("\n")
        return CheckResult(correct, feedback)
    }
}

object MemoryEngine {
    /** Full-solution exposures are retained in storage, excluded from mastery evidence. */
    fun estimate(evidence: List<Evidence>, rules: LearningRules = LearningRules()): Mastery {
        val valid = evidence.sortedBy { it.at }.filter { it.help < 4 }.takeLast(rules.evidenceWindow)
        if(valid.isEmpty()) return Mastery(null,"Non ancora valutato",0,0)
        var sum = 0.0; var weights = 0.0
        valid.forEachIndexed { index, e ->
            val weight = rules.recentWeight.pow(index) * if(e.help == 0) 1.25 else 1.0
            val value = if(!e.correct) 0.0 else listOf(1.0,.85,.7,.5)[e.help.coerceIn(0,3)]
            sum += weight * value; weights += weight
        }
        val score = sum / weights
        val enough = valid.size >= 3 && valid.map { it.activityId }.distinct().size > 1
        val state = when {
            score >= .8 && enough -> "Consolidato"
            score >= .6 -> "In consolidamento"
            score >= .4 -> "In apprendimento"
            else -> "Da rinforzare"
        }
        return Mastery(score,state,valid.size,valid.count { it.correct && it.help == 0 })
    }
    fun nextReview(previousIndex: Int, success: Boolean, help: Int, now: Long, days: List<Int>): Pair<Int,Long> {
        require(days.isNotEmpty() && days.all { it > 0 })
        val index = if(success && help == 0) (previousIndex+1).coerceIn(0,days.lastIndex) else (previousIndex-1).coerceIn(0,days.lastIndex)
        return index to now + days[index] * 86_400_000L
    }
    /** Reviews can only use encountered concepts and explicitly prepared, graded activities. */
    fun candidates(activities: List<Activity>, encountered: Set<String>, due: Set<String>, lastActivity: String? = null): List<Activity> =
        activities.filter { it.reviewable && it.type.graded && it.concepts.isNotEmpty() && it.concepts.all(encountered::contains) && it.concepts.any(due::contains) }
            .sortedWith(compareBy<Activity> { it.id == lastActivity }.thenBy { it.id })
}

object Progression {
    fun level(xp: Int, rules: LearningRules = LearningRules()): Level {
        require(xp >= 0 && rules.baseXp > 0 && rules.stepXp >= 0)
        // Binary search avoids linear work for very large ledgers or custom flat curves.
        fun totalFor(completedLevels:Long):Long = rules.baseXp.toLong()*completedLevels + rules.stepXp.toLong()*completedLevels*(completedLevels-1)/2
        var low=0L; var high=minOf(xp.toLong()/rules.baseXp,Int.MAX_VALUE.toLong()-1)
        while(low<high) { val mid=(low+high+1)/2; val total=rules.baseXp.toDouble()*mid + rules.stepXp.toDouble()*mid*(mid-1)/2; if(total<=xp) low=mid else high=mid-1 }
        val level=(low+1).toInt(); val remaining=xp.toLong()-totalFor(low)
        return Level(level, remaining.toInt(), (rules.baseXp.toLong()+rules.stepXp.toLong()*(level-1)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            when { level <= rules.noviceUntil -> "Novizio"; level <= rules.explorerUntil -> "Esploratore"; else -> "Custode" })
    }
    fun canAdvance(unit: UnitContent, completed: Set<String>, evidence: Map<String,Evidence>, rules: LearningRules): Boolean {
        val required = unit.activities.filter { it.required }
        if(!required.all { it.id in completed }) return false
        if(rules.unlock == UnlockMode.COMPLETION) return true
        val scored = required.filter { it.type.graded }
        if(scored.isEmpty()) return true
        val mastered = scored.count { evidence[it.id]?.let { e -> e.correct && e.help < 4 } == true }
        return mastered.toDouble()/scored.size >= rules.threshold
    }
}

object Validator {
    fun activity(a: Activity, historical: Boolean = false): List<String> = buildList {
        if(a.prompt.isBlank()) add("Inserisci la consegna.")
        if(a.timer != TimerMode.FREE && a.seconds !in 1..86400) add("Durata non valida.")
        if(a.hints.size > 4) add("Sono previsti al massimo quattro aiuti.")
        if(a.type.graded && a.answers.isEmpty()) add("Inserisci almeno una soluzione.")
        if(a.type in listOf(ActivityType.SINGLE,ActivityType.TRUE_FALSE,ActivityType.MULTIPLE,ActivityType.ORDER)) {
            if(a.options.size < 2) add("Inserisci almeno due opzioni.")
            if(a.options.any { it.text.isBlank() }) add("Le opzioni non possono essere vuote.")
            if(!a.answers.all { id -> a.options.any { it.id == id } }) add("Una soluzione non corrisponde a un'opzione.")
            if(a.type != ActivityType.MULTIPLE && a.type != ActivityType.ORDER && a.answers.size != 1) add("Seleziona una sola soluzione.")
            if(a.type == ActivityType.ORDER && (a.answers.size != a.options.size || a.answers.toSet() != a.options.map { it.id }.toSet())) add("L'ordine deve includere ogni tessera una volta.")
        }
        if (a.type == ActivityType.MATCH) {
            if (a.options.size < 2) add("Inserisci almeno due coppie.")
            if (a.options.any { it.match.isBlank() || it.text.isBlank() } || a.answers != a.options.map { it.match })
                add("Ogni coppia deve avere entrambi i termini e una soluzione coerente.")
            fun repeated(items: List<String>) = items.filter(String::isNotBlank)
                .groupingBy { Evaluator.normalize(it, Normalization()) }.eachCount().any { it.value > 1 }
            if (!historical && (repeated(a.options.map { it.text }) || repeated(a.options.map { it.match })))
                add("Usa termini distinti in ciascuna colonna. Ogni tessera deve avere un solo abbinamento.")
        }
        if(a.options.map { it.id }.distinct().size != a.options.size) add("Identificativi opzioni duplicati.")
    }
    fun adventure(a: Adventure, historical: Boolean = false): List<String> = buildList {
        val encounters = listOf(a.encounter) + a.chapters.map { it.encounter } + a.units().map { it.encounter }
        if (encounters.filterNotNull().any { !it.valid() }) add("Controlla il Boss e i parametri dello scontro.")
        a.units().filter { a.duelFor(it.id)!=null && it.activities.none { q -> q.type in AiAuthoring.quizTypes } }
            .forEach { add("${it.title} · aggiungi almeno un quiz o rimuovi il Boss.") }
        if(a.title.isBlank() || a.subject.isBlank()) add("Regno e avventura richiedono un nome.")
        if(a.chapters.isEmpty() || a.units().isEmpty()) add("Aggiungi almeno un capitolo e una tappa.")
        val ids = listOf(a.id) + a.chapters.map { it.id } + a.units().map { it.id } + a.activities().map { it.id } + a.chapters.flatMap { it.concepts }.map { it.id }
        if(ids.distinct().size != ids.size) add("Identificativi duplicati nel percorso.")
        a.chapters.forEach { c ->
            if(c.title.isBlank() || c.units.isEmpty()) add("Capitolo senza nome o tappe.")
            c.units.forEach { u ->
                if(u.title.isBlank() || u.activities.isEmpty()) add("${u.title}: aggiungi nome e attività.")
                u.activities.forEach { activity ->
                    addAll(activity(activity,historical).map { "${u.title} / ${activity.title}: $it" })
                    if(!activity.concepts.all { id -> a.chapters.flatMap { it.concepts }.any { it.id == id } }) add("${activity.title}: nucleo concettuale mancante.")
                }
            }
        }
        if(a.relic?.valid()==false) add("Controlla la reliquia di fine avventura.")
        if(a.missions.map { it.id }.distinct().size!=a.missions.size) add("Identificativi missioni duplicati.")
        a.missions.forEach { mission ->
            if(mission.title.isBlank()) add("Assegna un titolo a ogni missione.")
            if(mission.target<1 || mission.crystals !in 0..10000) add("${mission.title}: obiettivo o ricompensa non validi.")
        }
        val r = a.rules
        if(r.threshold !in 0.0..1.0 || !r.threshold.isFinite()) add("La soglia deve essere tra 0 e 100%.")
        if(r.noviceUntil < 1 || r.explorerUntil <= r.noviceUntil || r.baseXp < 1 || r.stepXp < 0 || r.reviewDays.isEmpty() || r.reviewDays.any { it < 1 } || r.evidenceWindow < 3 || !r.recentWeight.isFinite() || r.recentWeight !in 1.0..2.0) add("Parametri didattici non validi.")
        if(listOf(r.correctPoints,r.unitPoints,r.reflectionPoints,r.chapterEffort,r.chapterGrowth,r.timedPoints,r.unitCrystals).any { it !in 0..10000 }) add("Ricompense fuori intervallo 0–10000.")
    }
}

/** Copies are independent; references within the copied adventure are remapped. */
fun Adventure.independentCopy(): Adventure {
    val conceptIds = chapters.flatMap { it.concepts }.associate { it.id to newId() }
    return copy(id=newId(), title="$title (copia)", missions=missions.map { it.copy(id=newId()) }, chapters=chapters.map { c -> c.copy(id=newId(), concepts=c.concepts.map { it.copy(id=conceptIds.getValue(it.id)) }, units=c.units.map { u -> u.copy(id=newId(), activities=u.activities.map { a -> a.copy(id=newId(), concepts=a.concepts.map(conceptIds::getValue)) }) }) })
}
