package it.lumina.smoke

import it.lumina.domain.*
import kotlinx.serialization.encodeToString

// Synthetic content for a storage and sequencing check. No remote model or credentials.
private fun outline(s: ScriptSpec) = buildString {
    appendLine("@LUMINA 2\n@REGNO Matematica\n@AVVENTURA L’orto")
    for (c in 1..s.chapters) {
        appendLine("@CAPITOLO Orto $c\n@AMBIENTE Giardini della conoscenza\n@NARRAZIONE Visita l’orto $c.")
        for (u in 1..s.units) appendLine("@TAPPA Aiuola $c.$u\n@FINE_TAPPA")
        appendLine("@FINE_CAPITOLO")
    }
    append("@FINE_AVVENTURA\n@FINE_REGNO\n@FINE_LUMINA")
}

private fun step(s: ScriptSpec, title: String, n: Int) = buildString {
    appendLine("@LUMINA 2\n@TAPPA $title")
    repeat(s.readings) { i ->
        appendLine("@LETTURA L’orto $n e il prodotto ($i)")
        appendLine("Ogni vaso contiene $n semi. Per calcolare quanti semi hai in totale, moltiplica il numero di vasi per $n. ".repeat(20))
        appendLine("@CONCETTO Prodotto | Risultato della moltiplicazione\n@FINE_LETTURA")
    }
    for (k in 1..s.quizzes) {
        val p = n*k
        appendLine("@QUIZ Quanto fa $n × $k?\nA) ${p-1}\nB) $p\nC) ${p+1}\nD) ${p+2}")
        appendLine("@SOLUZIONE B\n@SPIEGAZIONE Il prodotto di $n e $k è $p.")
        appendLine("@AIUTO 1 Pensa ai vasi.\n@AIUTO 2 Ogni vaso contiene $n semi.")
        appendLine("@AIUTO 3 Somma $n per $k volte.\n@AIUTO 4 Ottieni $p semi.")
        appendLine("@CONCETTO Prodotto\n@DIFFICOLTA 1\n@FINE_QUIZ")
    }
    append("@FINE_TAPPA\n@FINE_LUMINA")
}

fun main() {
    val spec = ScriptSpec(subject="Matematica", topic="Moltiplicazioni", chapters=12, units=15)
    var plan = AdventurePlan.start(spec).accept(outline(spec))
    val units = requireNotNull(plan.draft).units()
    var largest = 0
    units.forEachIndexed { index, unit ->
        val prompt = plan.prompt()
        check(prompt.contains("@TAPPA ${unit.title}"))
        largest = maxOf(largest, prompt.toByteArray().size)
        val accepted = plan.accept(step(spec, unit.title, index+1))
        plan = LuminaJson.decodeFromString<AdventurePlan>(LuminaJson.encodeToString(accepted))
        check(plan.completed == index + 1)
    }
    check(plan.done && plan.completed == 180)
    val course = requireNotNull(plan.draft)
    check(course.units().map { it.id } == units.map { it.id })
    check(course.activities().count { it.type == ActivityType.TEXT } == 360)
    check(course.activities().count { it.type == ActivityType.SINGLE } == 900)
    check(Validator.adventure(course).isEmpty())
    check(ContentPackage.read(ContentPackage.write(course)) == course)
    println("OK · 180 tappe, 360 letture, 900 quiz, 180 riprese JSON, esportazione e importazione.")
    println("JSON ${LuminaJson.encodeToString(course).toByteArray().size} byte, richiesta tappa più lunga $largest byte.")
}
