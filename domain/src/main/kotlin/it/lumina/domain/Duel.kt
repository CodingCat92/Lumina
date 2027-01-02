package it.lumina.domain

import kotlinx.serialization.Serializable

/** Order follows the illustrated atlas. Persisted indices are append-only. */
enum class Technique(val title: String, val effect: String) {
    EMBER("Fuoco", "Il contrattacco si intensifica a ogni fase."),
    WARD("Pietra", "Una corazza protegge il primo tratto della sfida."),
    TIDE("Acqua", "Ogni secondo contrattacco solleva un’onda più forte."),
    STORM("Cielo", "Carica un fulmine ogni tre turni.")
}

data class Boss(val name: String, val realm: String, val technique: Technique, val attack: String, val lore: String)
val bestiary = listOf(
    Boss("Drago delle Ceneri", "Terre di fuoco", Technique.EMBER, "Respiro di lava", "Dorme nel cratere di un vulcano. Conserva sotto l’ala l’ultima brace del primo fuoco."),
    Boss("Bibliotecario Eterno", "Biblioteca arcana", Technique.STORM, "Sigillo delle pagine", "Conosce le storie di ogni libro scomparso. Le sue piume diventano lettere nel vento."),
    Boss("Guardiano delle Radici", "Foresta incantata", Technique.WARD, "Stretta del bosco", "Nel cuore di quercia porta il ricordo di tutti i sentieri della foresta."),
    Boss("Titano delle Rovine", "Rovine dimenticate", Technique.WARD, "Frana di basalto", "Ha il passo delle montagne. Si risveglia quando qualcuno legge le iscrizioni dei templi."),
    Boss("Regina delle Tempeste", "Isole celesti", Technique.STORM, "Corona di fulmini", "Il suo trono naviga fra le nubi. Con un gesto traccia rotte di luce per le isole erranti."),
    Boss("Leviatano Abissale", "Regno sommerso", Technique.TIDE, "Marea profonda", "La sua voce attraversa l’oceano e richiama le correnti intorno a una città sommersa."),
    Boss("Colosso di Cristallo", "Montagne dei cristalli", Technique.WARD, "Schegge di quarzo", "Ogni cristallo del suo corpo custodisce il riflesso di un’alba diversa."),
    Boss("Signore delle Sabbie", "Deserto delle meraviglie", Technique.EMBER, "Vento del deserto", "Custodisce i pozzi delle stelle. Le dune si spostano al ritmo del suo respiro."),
    Boss("Imperatore dell’Eclissi", "Cittadella delle stelle", Technique.STORM, "Ombra orbitale", "Dalla torre più alta governa l’istante in cui il giorno incontra la notte."),
    Boss("Antico Custode del Tempo", "Giardini della conoscenza", Technique.TIDE, "Onda dei secoli", "Coltiva clessidre fra le rose. Ogni granello ricorda una scelta fatta nel passato."),
    Boss("Fenice dell’Alba", "Terre di fuoco", Technique.EMBER, "Ventaglio solare", "Rinasce ogni mattina dal primo raggio di sole e riaccende le lanterne delle vette."),
    Boss("Lupo astrale", "Cittadella delle stelle", Technique.TIDE, "Ululato lunare", "Corre sulla scia delle comete riportando al cielo le stelle cadute.")
)

@Serializable
data class EncounterConfig(
    val boss: Int, val difficulty: Int = 2, val turns: Int = 3,
    val crystals: Int = 3, val ultimates: Boolean = true, val phases: Int = 3
) {
    fun valid() = boss in bestiary.indices && difficulty in 1..3 && turns >= 0 &&
        crystals in 0..100 && phases in 1..3
    fun firstTurn(total: Int) = if (turns == 0) 0 else (total - turns).coerceAtLeast(0)
}

/** A finale follows the last unit even across edits. More specific intermediate fights
 * stay in the draft and resume if the finale is moved or removed. */
fun Adventure.duelFor(unitId: String): EncounterConfig? {
    val chapter = chapters.firstOrNull { c -> c.units.any { it.id == unitId } } ?: return null
    val unit = chapter.units.first { it.id == unitId }
    return (encounter?.takeIf { chapters.lastOrNull()?.units?.lastOrNull()?.id == unitId }
        ?: chapter.encounter?.takeIf { chapter.units.lastOrNull()?.id == unitId }
        ?: unit.encounter)?.takeIf { it.valid() }
}

@Serializable enum class ActionKind { READY, STRIKE, ULTIMATE, BOSS, BLOCK, DODGE }

/** Frozen at session start. Reopening the app or changing equipment cannot replay a hit. */
@Serializable
data class DuelState(
    val config: EncounterConfig, val start: Int, val count: Int,
    val maxLife: Int, val maxEnemy: Int, val power: Int, val guard: Int, val precision: Int,
    val life: Int = maxLife, val enemy: Int = maxEnemy, val charge: Int = 0,
    val turn: Int = 0, val wounds: Int = 0, val action: ActionKind = ActionKind.READY, val amount: Int = 0
) {
    val won get() = enemy == 0
    val phase get() = when {
        config.phases == 3 && enemy <= maxEnemy / 5 -> 3
        config.phases >= 2 && enemy <= maxEnemy / 2 -> 2
        else -> 1
    }
    val opponent get() = bestiary[config.boss]

    /** A mistake costs temporary shield energy only. Progression and base rewards never depend on HP. */
    fun answer(correct: Boolean): DuelState {
        if (won) return this
        if (correct) {
            val ultimate = config.ultimates && charge == 2
            val armor = if (opponent.technique == Technique.WARD && phase == 1) 1 else 0
            val critical = if (precision > 0 && (turn + 1) % (6 - precision) == 0) 4 else 0
            val damage = (power + critical + (if (ultimate) 8 else 0) - armor).coerceAtMost(enemy)
            return copy(turn=turn+1, enemy=enemy-damage, amount=damage,
                charge=if (config.ultimates) (charge+1)%3 else 0,
                action=if (ultimate) ActionKind.ULTIMATE else ActionKind.STRIKE)
        }
        val bonus = when (opponent.technique) {
            Technique.EMBER -> phase * 3
            Technique.WARD -> 0
            Technique.TIDE -> if (wounds % 2 == 1) 8 else 0
            Technique.STORM -> if (turn % 3 == 2) 12 else 0
        }
        val incoming = 12 + config.difficulty * 4 + bonus
        val dodge = precision >= 2 && wounds % 4 == 3
        val damage = if (dodge) 0 else (incoming-guard).coerceIn(0,life-1)
        return copy(turn=turn+1, wounds=wounds+1, life=life-damage, amount=damage,
            action=when {
                dodge -> ActionKind.DODGE
                damage < incoming || life-damage == 1 -> ActionKind.BLOCK
                else -> ActionKind.BOSS
            })
    }

    companion object {
        fun start(config: EncounterConfig, total: Int, points: Points, prefs: Preferences, unresolved: Int): DuelState? {
            if (!prefs.economy.encounters || !config.valid() || total <= 0) return null
            val gear = if (prefs.vault.valid() && prefs.economy.valid()) prefs.vault.stats(prefs.economy) else listOf(0,0,0,0)
            val first = config.firstTurn(total)
            val count = total - first
            val life = 100 + ((points.growth+gear[3])/25).coerceIn(0,50)
            val target = (count.toLong() * (4 + 2 * config.difficulty)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            return DuelState(config, first, count, life, target,
                power=11 + ((points.intelligence+gear[0])/100).coerceIn(0,4),
                guard=((points.effort+gear[1])/100).coerceIn(0,6),
                precision=((points.concentration+gear[2])/120).coerceIn(0,3),
                life=life-5*unresolved.coerceIn(0,3))
        }
    }
}
