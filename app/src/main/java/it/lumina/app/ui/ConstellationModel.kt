package it.lumina.app.ui

import it.lumina.app.data.RewardRow
import it.lumina.domain.*

internal data class Element(val name:String,val direction:String,val quality:String,val art:Int,val story:String)
internal val elements = listOf(
    Element("Etere","Nord","Potere arcano",7,"Ogni risposta corretta può accendere un nuovo lampo di Etere."),
    Element("Fuoco","Est","Forza interiore",1,"Completare tappe, capitoli e ripassi alimenta la fiamma."),
    Element("Acqua","Sud","Precisione magica",5,"I ripassi e le prove di concentrazione nutrono questa corrente, anche senza timer."),
    Element("Terra","Ovest","Energia vitale",4,"Quando superi un errore o completi un capitolo, la quercia cresce.")
)

internal data class GrowthStar(val at:Long,val event:String,val gain:Int,val total:Int)
internal fun RewardRow.parts()=listOf(intelligence,effort,concentration,growth)

/** Only the player's positive XP events become stars. Purchases never move the milestones. */
internal fun growthStars(rewards:List<RewardRow>,owner:String,element:Int):List<GrowthStar>{
    var total=0
    return rewards.asSequence().filter { it.profileId==owner && it.parts()[element]>0 }
        .sortedWith(compareBy<RewardRow>{ it.at }.thenBy { it.eventKey }).map {
            val label=when(it.eventKey.substringBefore(':')) {
                "unit"->"Tappa"; "chapter"->"Capitolo"; "review"->"Ripasso"
                "recovered"->"Errore superato"; "reflection"->"Riflessione"
                "correct"->"Risposta corretta"; "focus"->"Concentrazione"
                else->"Avanzamento"
            }
            val gain=it.parts()[element]
            total+=gain
            GrowthStar(it.at,label,gain,total)
        }.toList().asReversed()
}

/** Gear links are based on slots, never inventory order. An active set lights all its
 * participating pieces. Stats and simulated swaps always use the domain calculation. */
internal class StarPower(val points:Points,val vault:Vault,val economy:Economy) {
    val base=listOf(points.intelligence,points.effort,points.concentration,points.growth)
    val bonus=vault.stats(economy)
    val totals=base.mapIndexed { i,n -> n+bonus[i] }
    val power=points.xp+bonus.sum()
    val pieces=vault.worn.map { Treasury.items[it] }.associateBy { it.slot }
    val relic=vault.relics[vault.relicKey]?.takeIf { 5 !in pieces }
    val slots=Treasury.slots.indices.filter { pieces.containsKey(it) || it==5 && relic!=null }
    fun name(slot:Int)=pieces[slot]?.name ?: if(slot==5) relic?.title else null
    fun direct(slot:Int)=pieces[slot]?.let { it.stat to it.bonus(economy,vault.owned.getValue(it.id)) }
        ?: if(slot==5) relic?.let { it.stat to economy.power[it.rank] } else null
    val groups=pieces.values.groupBy { it.collection }
    fun setBonuses(group:Int):Map<Int,Int> {
        val n=groups[group].orEmpty().size
        return buildMap {
            if(n>=2) put(0,15)
            if(n>=3) put(2,25)
            if(n>=4 && economy.setBonus>0) put(3,economy.setBonus)
        }
    }
    fun links(slot:Int,element:Int):Boolean {
        if(direct(slot)?.first==element) return true
        val group=pieces[slot]?.collection ?: return false
        return element in setBonuses(group)
    }
    fun trial(action:VaultAction):StarPower {
        val next=vault.applyAction(action,economy,points).next
        return StarPower(points,next,economy)
    }
    fun comparison(after:StarPower)=buildList {
        for(i in elements.indices) if(totals[i]!=after.totals[i]) add("${elements[i].quality} · ${totals[i]} → ${after.totals[i]}")
        add("Potere · $power → ${after.power}")
    }.joinToString("\n")
}
