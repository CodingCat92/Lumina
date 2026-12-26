package it.lumina.app.ui

import it.lumina.app.data.*

/** Join the ledger to the transaction that granted each award. Replaying a lesson
 * does not display its old XP, and equipment and crystals never count as growth. */
internal fun sessionGrowth(
    session: SessionRow, chapterId: String, attempts: List<AttemptRow>,
    progress: List<ProgressRow>, rewards: List<RewardRow>
): List<Int> {
    val own = attempts.filter { it.profileId == session.profileId && it.sessionId == session.id }
    val transactions = own.mapTo(mutableSetOf()) { it.activityId to it.at }
    val last = own.maxOfOrNull { it.at }
    val completion = progress.firstOrNull {
        it.profileId == session.profileId && it.versionId == session.versionId &&
            it.unitId == session.unitId && it.completed && last != null && it.at >= last
    }?.at
    val earned = rewards.filter { reward ->
        if (!session.done || reward.profileId != session.profileId || last == null) return@filter false
        when (reward.eventKey) {
            session.reviewKey -> reward.at >= last
            "unit:${session.unitId}", "chapter:$chapterId" -> session.reviewKey == null && reward.at == completion
            else -> reward.eventKey.substringBefore(':') in setOf("correct","focus","recovered","reflection") &&
                (reward.eventKey.substringAfter(':') to reward.at) in transactions
        }
    }
    return elements.indices.map { i -> earned.sumOf { it.parts()[i] } }
}
