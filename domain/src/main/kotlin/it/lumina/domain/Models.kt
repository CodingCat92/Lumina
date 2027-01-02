@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package it.lumina.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()
@Serializable enum class ActivityType(val title: String, val graded: Boolean = true) {
    TEXT("Microtesto", false), SINGLE("Scelta singola"), MULTIPLE("Scelta multipla"),
    TRUE_FALSE("Vero o falso"), COMPLETION("Completamento"), SHORT("Risposta breve"),
    OPEN("Risposta aperta", false), MATCH("Abbinamento"), ORDER("Ordinamento"),
    REFLECTION("Specchio della conoscenza", false)
}
@Serializable enum class TimerMode { FREE, STOPWATCH, CHALLENGE, COUNTDOWN }
@Serializable data class Normalization(val ignoreCase: Boolean = true, val ignorePunctuation: Boolean = false, val ignoreAccents: Boolean = false)
@Serializable data class Option(val id: String = newId(), val text: String = "", val match: String = "")
@Serializable data class Activity(
    val id: String = newId(), val title: String = "Nuova prova", val type: ActivityType = ActivityType.SINGLE,
    val prompt: String = "", val body: String = "", val options: List<Option> = emptyList(),
    val answers: List<String> = emptyList(), val hints: List<String> = emptyList(),
    val positive: String = "Hai trovato la strada!", val corrective: String = "Proviamo a ragionare insieme.",
    val explanation: String = "", val concepts: List<String> = emptyList(), val required: Boolean = true,
    val reviewable: Boolean = true, val difficulty: Int = 1,
    val readingTarget: Int = 0, val readingTargetLines: Boolean = false,
    val normalization: Normalization = Normalization(), val timer: TimerMode = TimerMode.FREE, val seconds: Int = 60,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pictures: List<CoursePicture> = emptyList()
)
@Serializable data class UnitContent(val id: String = newId(), val title: String = "Nuova tappa", val activities: List<Activity> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pictures: List<CoursePicture> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val encounter: EncounterConfig? = null
)
@Serializable data class Concept(val id: String = newId(), val title: String = "", val definition: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pictures: List<CoursePicture> = emptyList()
)
@Serializable data class Chapter(
    val id: String = newId(), val title: String = "Nuovo capitolo", val setting: String = "Foresta incantata",
    val narrative: String = "", val concepts: List<Concept> = emptyList(), val units: List<UnitContent> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pictures: List<CoursePicture> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val encounter: EncounterConfig? = null
)
@Serializable enum class UnlockMode { COMPLETION, MASTERY }
@Serializable data class LearningRules(
    val unlock: UnlockMode = UnlockMode.COMPLETION, val threshold: Double = .7,
    val reviewDays: List<Int> = listOf(1,3,7,14,30), val recentWeight: Double = 1.15,
    val evidenceWindow: Int = 10, val baseXp: Int = 100, val stepXp: Int = 50,
    val noviceUntil: Int = 9, val explorerUntil: Int = 24,
    val correctPoints: Int = 10, val unitPoints: Int = 25, val reflectionPoints: Int = 20,
    val chapterEffort: Int = 100, val chapterGrowth: Int = 50, val timedPoints: Int = 5,
    val unitCrystals: Int = 5
)
@Serializable data class Adventure(
    val id: String = newId(), val title: String = "", val subject: String = "",
    val chapters: List<Chapter> = emptyList(), val rules: LearningRules = LearningRules(),
    val missions: List<MissionDefinition> = emptyList(), val relic:Relic?=null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pictures: List<CoursePicture> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val encounter: EncounterConfig? = null
) { fun units() = chapters.flatMap { it.units }; fun activities() = units().flatMap { it.activities } }
@Serializable enum class Guardian(val title: String, val creature: String, val motto: String) {
    FENN("Fenn", "Volpe arcana", "Ogni domanda può aprire una nuova strada."),
    DRAKO("Drako", "Drago dei cristalli", "Un passo alla volta, anche i misteri più grandi si svelano."),
    NYX("Nyx", "Gufo delle stelle", "Prenditi il tempo per osservare."),
    MILO("Milo", "Spirito della foresta", "Crescere richiede cura, e ogni tentativo conta."),
    NAMI("Nami", "Spirito delle acque", "Proviamo a guardare da un'altra prospettiva!")
}
@Serializable data class Preferences(
    val textScale: Float = 1f, val dark: Boolean = false, val highContrast: Boolean = false,
    val reducedMotion: Boolean = false, val focus: Boolean = false, val timerDisabled: Boolean = true,
    val readableFont: Boolean = true, val tts: Boolean = false, val speechRate: Float = .9f, val guardianSelectionRequired: Boolean = false,
    val audio: AudioPreferences = AudioPreferences(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val noFlashes:Boolean=false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val battleSpeed:Float=1f,
    val theatre:Theatre=Theatre(),val economy:Economy=Economy(),val vault:Vault=Vault()
)
@Serializable data class Evidence(val activityId: String, val correct: Boolean, val help: Int, val at: Long)
@Serializable data class Mastery(val score: Double?, val state: String, val validEvidence: Int, val independent: Int)
@Serializable data class Points(val intelligence: Int = 0, val effort: Int = 0, val concentration: Int = 0, val growth: Int = 0, val crystals: Int = 0) {
    val xp get() = intelligence + effort + concentration + growth
    operator fun plus(other: Points) = Points(intelligence+other.intelligence,effort+other.effort,concentration+other.concentration,growth+other.growth,crystals+other.crystals)
}
@Serializable data class Level(val number: Int, val current: Int, val next: Int, val stage: String)
@Serializable data class CheckResult(val correct: Boolean?, val feedback: String)
@Serializable data class PackageManifest(val schema: Int = 2, val kind: String = "content", val adventure: Adventure)
