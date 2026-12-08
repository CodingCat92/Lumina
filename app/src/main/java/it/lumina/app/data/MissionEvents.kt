package it.lumina.app.data

import it.lumina.domain.*

/** Shared projection for the reward transaction and the student UI, scoped to one adventure. */
fun missionEvents(profileId:String,adventureId:String,versions:List<VersionRow>,attempts:List<AttemptRow>,progress:List<ProgressRow>,rewards:List<RewardRow>):List<MissionEvent> {
    val contents=versions.filter { it.adventureId==adventureId }.associate { it.id to LuminaJson.decodeFromString<Adventure>(it.content) }
    val activities=contents.mapValues { (_,a) -> a.activities().associateBy { it.id } }
    val concepts=contents.values.flatMap { it.chapters }.flatMap { it.concepts }.map { it.id }.toSet()
    return buildList {
        attempts.filter { it.profileId==profileId && it.versionId in contents }.forEach { attempt ->
            add(MissionEvent(MissionObjective.ACTIVITIES,attempt.id,attempt.at))
            if(attempt.correct!=null) add(MissionEvent(MissionObjective.GRADED,attempt.id,attempt.at))
            if(attempt.correct==true && attempt.help<4) add(MissionEvent(MissionObjective.CORRECT,attempt.id,attempt.at))
            if(activities[attempt.versionId]?.get(attempt.activityId)?.type==ActivityType.REFLECTION)
                add(MissionEvent(MissionObjective.REFLECTIONS,attempt.id,attempt.at))
        }
        progress.filter { it.profileId==profileId && it.versionId in contents && it.completed }
            .forEach { add(MissionEvent(MissionObjective.UNITS,it.unitId,it.at)) }
        rewards.filter { it.profileId==profileId && concepts.any { c -> it.eventKey.startsWith("review:$c:") } }
            .forEach { add(MissionEvent(MissionObjective.REVIEWS,it.eventKey,it.at)) }
    }
}
