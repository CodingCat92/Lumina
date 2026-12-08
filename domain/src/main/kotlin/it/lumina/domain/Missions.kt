package it.lumina.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Serializable enum class MissionObjective(val label: String) {
    ACTIVITIES("Completa prove"), GRADED("Esercitati con prove valutabili"),
    CORRECT("Rispondi correttamente"), UNITS("Completa tappe"),
    REFLECTIONS("Completa riflessioni"), REVIEWS("Completa ripassi programmati")
}
@Serializable data class MissionDefinition(
    val id:String=newId(), val title:String="", val description:String="",
    val objective:MissionObjective=MissionObjective.GRADED, val target:Int=5,
    val crystals:Int=3, val enabled:Boolean=true
)
data class MissionEvent(val objective:MissionObjective,val id:String,val at:Long)
object MissionEngine {
    fun progress(mission:MissionDefinition, events:List<MissionEvent>, day:LocalDate, zone:ZoneId):Int =
        events.asSequence().filter { it.objective==mission.objective && Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate()==day }
            .distinctBy { it.id }.count().coerceAtMost(mission.target)
    fun rewardKey(adventureId:String,missionId:String,day:LocalDate)="mission:$adventureId:$missionId:$day"
}
object VersionPolicy {
    /** Labels and ordering may change without erasing completed, unchanged learning work. */
    fun compatibleUnits(previous:Adventure,next:Adventure):Set<String> {
        if(previous.id!=next.id) return emptySet()
        val old=previous.units().associateBy { it.id }
        return next.units().filter { unit ->
            val prior=old[unit.id] ?: return@filter false
            prior.activities.map { it.copy(title="") } == unit.activities.map { it.copy(title="") }
        }.map { it.id }.toSet()
    }
}
