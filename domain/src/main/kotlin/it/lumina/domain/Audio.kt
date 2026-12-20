package it.lumina.domain

import kotlinx.serialization.Serializable

@Serializable enum class SoundChannel(val title:String) { MUSIC("Musica"), AMBIENCE("Ambienti"), EFFECT("Effetti") }
@Serializable enum class SoundEvent(val title:String,val channel:SoundChannel=SoundChannel.EFFECT) {
    MUSIC("Musica di sottofondo",SoundChannel.MUSIC), AMBIENCE("Ambiente continuo",SoundChannel.AMBIENCE),
    NAVIGATE("Navigazione"), SELECT("Selezione"), PAGE("Pagina e lettura"), OPEN("Portale"), SAVE("Salvataggio"),
    CORRECT("Risposta corretta"), RETRY("Risposta da approfondire"), HINT("Aiuto"), SOLUTION("Soluzione"),
    UNIT("Tappa completata"), CHAPTER("Capitolo completato"), LEVEL("Nuovo livello"), EVOLUTION("Evoluzione"),
    ACHIEVEMENT("Traguardo"), CRYSTAL("Cristalli"), SPELL("Incantesimo"),
    CHEST("Forziere"), FORGE("Forgia"), BATTLE("Grande Sfida"),
    FENN("Firma di Fenn"), DRAKO("Firma di Drako"), NYX("Firma di Nyx"), MILO("Firma di Milo"), NAMI("Firma di Nami")
}
@Serializable data class AudioPreferences(
    val muted:Boolean=true, val music:Float=.45f, val ambience:Float=.35f, val effects:Float=.6f,
    val voice:Float=1f, val focusEffects:Boolean=false
) {
    fun safe()=copy(music=music.safeGain(),ambience=ambience.safeGain(),effects=effects.safeGain(),voice=voice.safeGain())
    companion object {
        fun cinematic()=AudioPreferences(muted=false)
        fun discreet()=AudioPreferences(muted=false,music=.18f,ambience=.15f,effects=.35f,voice=1f)
    }
}
private fun Float.safeGain()=if(isFinite()) coerceIn(0f,1f) else 0f
@Serializable data class SoundTrack(val id:String,val title:String,val channel:SoundChannel,val file:String,
    val seconds:Double,val description:String="",val license:String="",val imported:Boolean=false)
@Serializable data class SoundLibrary(val schema:Int=1,val custom:List<SoundTrack> = emptyList(),val bindings:Map<String,List<String>> = emptyMap())
data class SoundScene(val route:String="adventure",val chapterId:String?=null,val unitId:String?=null,
    val setting:String="",val guardian:Guardian=Guardian.FENN,val studying:Boolean=false,val paused:Boolean=false)
/** Cosmetic routing: does not read or change learning progress. Empty override means intentional silence. */
object SoundRouting {
    val settings=listOf("Foresta incantata","Biblioteca arcana","Rovine dimenticate","Isole celesti","Terre di fuoco","Regno sommerso","Montagne dei cristalli","Deserto delle meraviglie","Cittadella delle stelle","Giardini della conoscenza")
    fun key(scope:String,event:SoundEvent)="$scope|${event.name}"
    fun resolve(event:SoundEvent,scene:SoundScene,library:SoundLibrary):List<String> {
        val scopes=listOfNotNull(scene.unitId?.let { "unit:$it" },scene.chapterId?.let { "chapter:$it" },
            scene.setting.takeIf { it.isNotBlank() }?.let { "environment:$it" },"guardian:${scene.guardian.name}","global")
        scopes.forEach { library.bindings[key(it,event)]?.let { ids -> return ids } }
        return when(event) {
            SoundEvent.MUSIC -> listOf(when {
                scene.studying -> "music_study"
                scene.route=="workshop" -> "music_workshop"
                scene.route=="guardian" -> "music_mystery"
                scene.route=="review" -> "music_challenge"
                scene.route=="achievements" -> "music_triumph"
                else -> "music_lumina"
            })
            SoundEvent.AMBIENCE -> listOf("ambience_${settings.indexOfFirst { it.equals(scene.setting,true) }.takeIf { it>=0 } ?: when(scene.route) { "workshop","grimoire","journal" -> 1; "guardian" -> 8; else -> 9 }}")
            else -> (1..3).map { "${event.name.lowercase()}_$it" }
        }
    }
    fun gain(channel:SoundChannel,prefs:AudioPreferences,focus:Boolean,paused:Boolean=false,speaking:Boolean=false):Float {
        val p=prefs.safe()
        if(p.muted || paused || focus && (channel!=SoundChannel.EFFECT || !p.focusEffects)) return 0f
        val gain=when(channel) { SoundChannel.MUSIC -> p.music; SoundChannel.AMBIENCE -> p.ambience; SoundChannel.EFFECT -> p.effects }
        return gain * if(speaking) .15f else 1f
    }
    fun validate(library:SoundLibrary,catalog:List<SoundTrack>) {
        require(library.schema==1) { "Versione della libreria audio non supportata." }
        val tracks=catalog+library.custom
        require(tracks.map { it.id }.distinct().size==tracks.size) { "Identificativi audio duplicati." }
        library.custom.forEach {
            require(it.imported && it.id.matches(Regex("custom_[a-f0-9]{64}")) && it.file==it.id+".audio") { "Riferimento audio non sicuro." }
            require(it.title.isNotBlank() && it.license.isNotBlank() && it.seconds.isFinite() && it.seconds>0 && it.seconds<=180) { "Metadati audio non validi." }
        }
        library.bindings.forEach { (key,ids) ->
            val event=SoundEvent.entries.find { it.name==key.substringAfterLast('|') }
            require(event!=null && key.substringBeforeLast('|').let { it=="global" || listOf("unit:","chapter:","environment:","guardian:").any(it::startsWith) }) { "Associazione audio non valida." }
            require((event.channel==SoundChannel.EFFECT || ids.size<=1) && ids.distinct().size==ids.size && ids.all { id -> tracks.any { it.id==id && it.channel==event.channel } }) { "Suono mancante o di categoria non compatibile." }
        }
    }
}
