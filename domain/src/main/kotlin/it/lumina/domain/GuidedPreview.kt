package it.lumina.domain

/** Local, transient inspection. Counts describe markers, not the validity of their contents. */
class GuidedScan internal constructor(
    private val counts: Map<String, Int>,
    val lastLines: List<String>,
    val corrections: List<String>
) {
    fun count(tag: String) = counts[tag] ?: 0
    val quizzes get() = count("QUIZ") + count("QUIZ_MULTIPLO") + count("VERO_FALSO") + count("ABBINAMENTO")

    fun summary(plan: AdventurePlan): String = with(plan.spec) {
        if (plan.draft == null) {
            "Capitoli ${count("CAPITOLO")}/$chapters · Tappe ${count("TAPPA")}/${plan.total}"
        } else {
            val boards = count("ABBINAMENTO")
            val expected = if (mix) matching * multiplier else boards
            val matches = if (boards == 0 && expected == 0) "" else
                "\nAbbinamenti $boards" + (if (mix) "/$expected" else "") + " · Coppie ${count("COPPIA")}/${expected.toLong() * matchPairs}"
            "Letture ${count("LETTURA")}/$readings · Quiz ${this@GuidedScan.quizzes}/$total\n" +
                "Soluzioni ${count("SOLUZIONE") + count("FINE_ABBINAMENTO")}/$total · Aiuti ${count("AIUTO")}/${total * 4L}" + matches
        }
    }
}

/** Only a successful preview has a new checkpoint. The original plan is never mutated. */
class GuidedPreview internal constructor(
    val scan: GuidedScan?,
    val next: AdventurePlan?,
    val problem: String?
)
