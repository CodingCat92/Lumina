package it.lumina.domain

/** Local, transient inspection. Counts describe markers, not the validity of their contents. */
class GuidedScan internal constructor(
    private val counts: Map<String, Int>,
    val lastLines: List<String>,
    val corrections: List<String>
) {
    fun count(tag: String) = counts[tag] ?: 0
    val quizzes get() = count("QUIZ") + count("QUIZ_MULTIPLO") + count("VERO_FALSO")

    fun summary(plan: AdventurePlan): String = with(plan.spec) {
        if (plan.draft == null) {
            "Capitoli ${count("CAPITOLO")}/$chapters · Tappe ${count("TAPPA")}/${plan.total}"
        } else {
            "Letture ${count("LETTURA")}/$readings · Quiz ${this@GuidedScan.quizzes}/$total\n" +
                "Soluzioni ${count("SOLUZIONE")}/$total · Aiuti ${count("AIUTO")}/${total * 4L}"
        }
    }
}

/** Only a successful preview has a new checkpoint. The original plan is never mutated. */
class GuidedPreview internal constructor(
    val scan: GuidedScan?,
    val next: AdventurePlan?,
    val problem: String?
)
