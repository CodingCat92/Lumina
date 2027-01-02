package it.lumina.app.data

import it.lumina.domain.*
import kotlinx.serialization.encodeToString

/** Rebuild the shield from the persistent, chronological evidence. A revealed answer
 * neither adds nor heals a wound. Never transfer an error to a different edition. */
internal fun List<AttemptRow>.wounds(profile: String, version: String, unit: UnitContent): Set<String> {
    val eligible = unit.activities.filter { it.type.graded && it.reviewable }.mapTo(hashSetOf()) { it.id }
    val unresolved = mutableSetOf<String>()
    for (record in this) {
        if (record.profileId != profile || record.versionId != version || record.unitId != unit.id) continue
        if (record.help >= 4 || record.activityId !in eligible) continue
        if (record.correct == false) unresolved.add(record.activityId)
        if (record.correct == true) unresolved.remove(record.activityId)
    }
    return unresolved
}

internal fun SessionRow.fight(): DuelState? = duel?.let {
    LuminaJson.decodeFromString<DuelState>(it).takeIf { d ->
        d.config.valid() && d.maxEnemy > 0 && d.enemy in 0..d.maxEnemy &&
            d.maxLife in 1..150 && d.life in 1..d.maxLife
    }
}

internal fun SessionRow.battleTurn(correct: Boolean, quizIndex: Int): SessionRow {
    val battle = fight() ?: return this
    if (quizIndex < battle.start) return this
    // Do not replay a finishing move when a different quiz follows an early win.
    val next=if(battle.won) battle.copy(action=ActionKind.READY,amount=0) else battle.answer(correct)
    return copy(duel=LuminaJson.encodeToString(next))
}
