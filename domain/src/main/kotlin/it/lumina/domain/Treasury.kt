package it.lumina.domain

import kotlinx.serialization.Serializable

@Serializable data class Theatre(
    val quality:Int=2, val sky:Int=0, val weather:Int=0, val particles:Boolean=true,
    val films:Boolean=true, val intro:Boolean=true, val economyMode:Boolean=false
)
@Serializable data class Economy(
    val prices:List<Int> = listOf(25,50,100,200,400,750),
    val power:List<Int> = listOf(5,10,20,35,60,100),
    val evolution:Int=10,val ancient:Int=25,val forge:Int=10,
    val forging:Boolean=true,val treasures:Boolean=true,val encounters:Boolean=true,
    val gifts:Boolean=true,val unit:Int=15,val chapter:Int=50,val adventure:Int=150,
    val recovery:Int=10,val review:Int=10,val setBonus:Int=50,
    val hidden:Set<Int> = emptySet(), val award:Int=10
) {
    fun valid()=prices.size==6 && power.size==6 && power.all { it in 1..1000 } &&
        (prices+listOf(forge,unit,chapter,adventure,recovery,review,setBonus,award)).all { it in 0..10000 } &&
        evolution in 2..999 && ancient in (evolution+1)..1000 && hidden.all { it in 0..119 }
    fun stage(level:Int)=if(level>=ancient) 3 else if(level>=evolution) 2 else 1
}
@Serializable data class Relic(val title:String,val story:String="",val rank:Int=2,val stat:Int=0,val icon:Int=3) {
    fun valid()=title.isNotBlank() && rank in 0..5 && stat in 0..3 && icon in 0..15
}
@Serializable data class Vault(
    val owned:Map<Int,Int> = emptyMap(), val worn:Set<Int> = emptySet(),
    val relics:Map<String,Relic> = emptyMap(), val relicKey:String?=null,
    val tickets:List<Int> = emptyList(), val ore:Int=0,
    val stage:Int=0, val skin:Int=0, val spell:Int=0
) {
    /** Validate references before a restored profile can be selected or rendered. */
    fun valid():Boolean {
        if(owned.any { (id,n) -> id !in Treasury.items.indices || n !in 1..5 }) return false
        if(!owned.keys.containsAll(worn)) return false
        val slots=worn.map { Treasury.items[it].slot }
        return slots.distinct().size==slots.size && ore>=0 && tickets.all { it in Treasury.chests.indices } &&
            stage in 0..3 && skin in 0..stage && spell in Treasury.spells.indices &&
            relics.values.all { it.valid() } && (relicKey==null || (relicKey in relics && 5 !in slots))
    }
    /** Never promise more openings than the number of unclaimed, enabled rewards. */
    fun gift(e:Economy,rank:Int):Vault {
        if(!e.gifts || !e.treasures) return this
        val available=Treasury.items.count { it.rank==rank && it.id !in owned && it.id !in e.hidden }
        return if(tickets.count { it==rank }<available) copy(tickets=tickets+rank)
            else copy(ore=ore+1)
    }
    fun reached(e:Economy,level:Int)=maxOf(stage,e.stage(level))
    fun visible(e:Economy,level:Int)=if(skin==0) reached(e,level) else skin.coerceIn(1,reached(e,level))
    fun options(e:Economy,rank:Int)=Treasury.items.filter { it.rank==rank && it.id !in owned && it.id !in e.hidden }.take(3)
    fun stats(e:Economy,gear:Set<Int> = worn):List<Int> {
        val result=MutableList(4) { 0 }
        val pieces=gear.map { Treasury.items[it] }
        for(item in pieces) result[item.stat]+=item.bonus(e,owned.getValue(item.id))
        for(group in pieces.groupBy { it.collection }.values) {
            if(group.size>=2) result[0]+=15
            if(group.size>=3) result[2]+=25
            if(group.size>=4) result[3]+=e.setBonus
        }
        if(pieces.none { it.slot==5 }) relics[relicKey]?.let { result[it.stat]+=e.power[it.rank] }
        return result
    }
    fun wear(id:Int):Vault {
        require(id in owned)
        val slot=Treasury.items[id].slot
        val next=if(id in worn) worn-id else worn.filterNot { Treasury.items[it].slot==slot }.toSet()+id
        return copy(worn=next,relicKey=if(slot==5) null else relicKey)
    }
    fun auto(e:Economy,focus:Int):Vault {
        require(focus in -1..3)
        val bySlot=owned.keys.groupBy { Treasury.items[it].slot }
        fun score(v:Vault):Int {
            val points=v.stats(e)
            return points.sum()+if(focus>=0) points[focus]*50000 else 0
        }
        // Try each set as a starting point, then improve individual slots including course relics.
        return (-1..9).map { seed ->
            var v=copy(worn=bySlot.values.mapNotNull { ids -> ids.filter { Treasury.items[it].collection==seed }
                .maxByOrNull { Treasury.items[it].bonus(e,owned.getValue(it)) } }.toSet(),relicKey=null)
            repeat(2) {
                for(slot in 0..7) {
                    val bare=v.copy(worn=v.worn.filterNot { Treasury.items[it].slot==slot }.toSet(),relicKey=if(slot==5) null else v.relicKey)
                    val candidates=bySlot[slot].orEmpty().map { bare.wear(it) }+
                        if(slot==5) relics.keys.map { bare.copy(relicKey=it) } else emptyList()
                    v=(listOf(v)+candidates).maxBy(::score)
                }
            }
            v
        }.plus(this).maxBy(::score)
    }
}
data class Treasure(val id:Int,val name:String,val rank:Int,val slot:Int,val collection:Int,val stat:Int,val shape:Int) {
    /** Even a low teacher-set power must yield a tangible benefit for each paid step. */
    fun bonus(e:Economy,level:Int):Int {
        val base=e.power[rank]
        return base+maxOf(level-1,base*percent[level-1]/100)
    }
    private companion object { val percent=intArrayOf(0,10,20,35,50) }
}
object Treasury {
    val slots=listOf("Testa","Corpo","Dorso","Collo","Zampe","Reliquia","Cristallo","Aura")
    val stats=listOf("Intelligenza","Impegno","Concentrazione","Crescita")
    val rarity=listOf("Comune","Non comune","Raro","Epico","Leggendario","Mitico")
    val chests=listOf("dell’Avventuriero","Runico","Arcano","Celestiale","degli Antichi","Primordiale")
    val spells=listOf("Scintilla della curiosità","Fiamma della perseveranza","Cristallo della memoria","Occhio della precisione","Radici della crescita","Vortice della conoscenza","Luce dell’autonomia","Tempesta astrale","Risveglio degli antichi","Aurora primordiale")
    val spellPower=listOf(0,50,100,200,350,500,700,1000,1500,2000)
    val names=listOf(listOf("Fenn","Fennar","Aurelion"),listOf("Drako","Drakthor","Vaelthar"),listOf("Nyx","Nythara","Astralis"),listOf("Milo","Sylvan","Eldoryn"),listOf("Nami","Neraya","Thalassia"))
    private val roots=listOf("Corona","Veste","Mantello","Amuleto","Bracciali","Clessidra","Cuore","Velo","Diadema","Corazza","Ali","Sigillo")
    private val places=listOf("delle Radici Antiche","dell’Archivista","dei Re Perduti","delle Nuvole","delle Braci","delle Maree","delle Vette","del Sole Nascente","delle Costellazioni","della Fioritura")
    val lore=listOf("Custodisce il ricordo del primo seme della foresta.","Le rune si accendono quando un libro rivela un segreto.","Dalla pietra caduta riaffiora la voce di un re.","Conserva il vento che sorregge le isole.","Fu temprato nel cuore di una montagna di fuoco.","Racchiude il suono di una città sotto il mare.","Una scheggia della vetta più alta ne rifrange la luce.","Porta il calore della prima alba sulle dune.","Fra i suoi riflessi si legge la rotta delle stelle.","Sboccia quando una nuova idea mette radici.")
    val items=List(120) { id ->
        val set=id%10
        val shape=(id/10+set)%12
        Treasure(id,roots[shape]+" "+places[set],id/20,shape%8,set,(shape+set+id/10/2)%4,shape)
    }
}

sealed interface VaultAction {
    data class Pick(val id:Int,val quoted:Int):VaultAction
    data class Upgrade(val id:Int,val level:Int,val quoted:Int):VaultAction
    data class Wear(val id:Int):VaultAction
    data class Link(val key:String?):VaultAction
    data class Auto(val focus:Int):VaultAction
    data class Skin(val stage:Int):VaultAction
    data class Spell(val index:Int):VaultAction
}
data class VaultChange(val next:Vault,val cost:Int=0,val key:String="")

fun Vault.applyAction(action:VaultAction,e:Economy,points:Points):VaultChange {
    val level=Progression.level(points.xp).number
    fun pay(next:Vault,price:Int,key:String):VaultChange {
        require(price>=0 && points.crystals>=price) { "Cristalli insufficienti." }
        return VaultChange(next,price,key)
    }
    return when(action) {
        is VaultAction.Pick -> {
            val item=Treasury.items[action.id]
            require(e.treasures && item in options(e,item.rank)) { "Premio non disponibile. Riapri il forziere." }
            val free=item.rank in tickets
            val price=if(free) 0 else e.prices[item.rank]
            require(action.quoted==price) { "Costo cambiato. Controlla di nuovo il forziere." }
            pay(copy(owned=owned+(item.id to 1),tickets=if(free) tickets-item.rank else tickets),price,"chest:${item.id}")
        }
        is VaultAction.Upgrade -> {
            val n=action.level
            require(e.forging && owned[action.id]==n && n in 1..4 && ore>=n) { "Controlla il livello e i frammenti della Forgia." }
            require(action.quoted==n*e.forge) { "Costo cambiato. Controlla di nuovo la Forgia." }
            pay(copy(owned=owned+(action.id to n+1),ore=ore-n),e.forge*n,"forge:${action.id}:$n")
        }
        is VaultAction.Wear -> VaultChange(wear(action.id))
        is VaultAction.Auto -> VaultChange(auto(e,action.focus))
        is VaultAction.Link -> {
            require(action.key==null || action.key in relics)
            VaultChange(copy(relicKey=action.key,worn=worn.filterNot { Treasury.items[it].slot==5 }.toSet()))
        }
        is VaultAction.Skin -> {
            val unlocked=reached(e,level)
            require(action.stage in 0..unlocked)
            VaultChange(copy(stage=unlocked,skin=action.stage))
        }
        is VaultAction.Spell -> {
            require(points.xp+stats(e).sum()>=Treasury.spellPower[action.index])
            VaultChange(copy(spell=action.index))
        }
    }
}
