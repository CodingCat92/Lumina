package it.lumina.app.audio

import android.content.*
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import it.lumina.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Foreground-only mixer. One effect voice prevents stacked feedback; two voices per bed crossfade. */
@Singleton class LuminaAudio @Inject constructor(@param:ApplicationContext private val context:Context,private val repository:SoundRepository) {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val manager=context.getSystemService(AudioManager::class.java)
    private val _preview=MutableStateFlow<String?>(null); val preview=_preview.asStateFlow()
    private val _message=MutableStateFlow<String?>(null); val message=_message.asStateFlow()
    private val _interrupted=MutableStateFlow(false); val interrupted=_interrupted.asStateFlow()
    private var transientLoss=false; private var foreground=false; private var hasFocus=false; private var duck=1f; private var speaking=false
    private var preferences=Preferences(); private var profileId:String?=null; private var scene=SoundScene()
    private val history=mutableMapOf<String,String>(); private val debounce=mutableMapOf<SoundEvent,Long>()
    private var music:Bed?=null; private var ambience:Bed?=null; private var effect:ExoPlayer?=null; private var audition:ExoPlayer?=null
    private var effectPriority=0; private var effectUntil=0L
    private val focusRequest=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_GAME).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setOnAudioFocusChangeListener({ change ->
            when(change) {
                AudioManager.AUDIOFOCUS_GAIN -> { hasFocus=true; transientLoss=false; duck=1f; refresh() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { duck=.18f; applyVolumes() }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { transientLoss=true; hasFocus=false; pauseAll() }
                AudioManager.AUDIOFOCUS_LOSS -> { hasFocus=false; _interrupted.value=true; stopPreview(); pauseAll() }
            }
        },Handler(Looper.getMainLooper())).build()
    private val noisy=object:BroadcastReceiver() { override fun onReceive(c:Context?,i:Intent?) { _interrupted.value=true; stopPreview(); pauseAll(); abandonFocus(); _message.value="Audio sospeso dopo lo scollegamento delle cuffie. Riattivalo quando vuoi." } }
    init { ContextCompat.registerReceiver(context,noisy,IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),ContextCompat.RECEIVER_NOT_EXPORTED) }
    private fun player()=ExoPlayer.Builder(context).build().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_GAME).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),false)
        addListener(object:Player.Listener { override fun onPlayerError(error:PlaybackException) { _message.value="Questo audio non può essere riprodotto sul dispositivo. Puoi continuare senza suoni."; playWhenReady=false } })
    }
    private inner class Bed(val channel:SoundChannel) {
        val voices=listOf(player(),player()); val amounts=floatArrayOf(0f,0f); var current=-1; var id:String?=null; var fade:Job?=null
        fun select(track:SoundTrack?) {
            if(id==track?.id) { voices.forEachIndexed { i,p -> p.playWhenReady=allowed() && amounts[i]>0 }; return }
            fade?.cancel(); val old=current; val next=if(current==0) 1 else 0; id=track?.id
            if(track!=null) { current=next; voices[next].apply { stop(); volume=0f; setMediaItem(MediaItem.fromUri(repository.uri(track))); repeatMode=Player.REPEAT_MODE_ONE; prepare(); playWhenReady=allowed() }; amounts[next]=0f }
            val oldAmount=if(old>=0) amounts[old] else 0f
            fade=scope.launch {
                repeat(31) { step ->
                    val f=step/30f
                    if(old>=0) amounts[old]=oldAmount*(1-f)
                    if(track!=null) amounts[next]=f
                    applyVolumes(); delay(50)
                }
                if(old>=0 && (track==null || old!=next)) { voices[old].stop(); amounts[old]=0f }
            }
        }
        fun volume() { voices.forEachIndexed { i,p -> p.volume=(amounts[i]*gain(channel)*if(_preview.value!=null) 0f else 1f).coerceIn(0f,1f) } }
        fun stop() { fade?.cancel(); voices.forEach { it.stop() }; amounts.fill(0f); id=null }
        fun release() { fade?.cancel(); voices.forEach { it.release() } }
    }
    fun configure(id:String?,prefs:Preferences) {
        if(profileId!=id) { stopAll(); profileId=id; history.clear(); debounce.clear(); _interrupted.value=false }
        preferences=prefs.copy(audio=prefs.audio.safe()); refresh()
    }
    fun scene(next:SoundScene) { if(scene!=next) { scene=next; refresh() } }
    fun foreground(value:Boolean) {
        foreground=value
        if(value) { transientLoss=false; refresh() } else { stopPreview(); pauseAll(); abandonFocus(); speaking=false }
    }
    fun resumeAudio() { _interrupted.value=false; transientLoss=false; refresh() }
    fun speech(value:Boolean) { speaking=value; applyVolumes() }
    data class PlaybackStatus(val playing:Int,val audible:Int,val position:Long,val preview:String?)
    fun playbackStatus():PlaybackStatus {
        val players=music?.voices.orEmpty()+ambience?.voices.orEmpty()+listOfNotNull(effect,audition)
        return PlaybackStatus(players.count { it.isPlaying },players.count { it.isPlaying && it.volume>0f },players.maxOfOrNull { it.currentPosition } ?: 0L,_preview.value)
    }
    fun clearMessage() { _message.value=null }
    private fun allowed()=foreground && hasFocus && !preferences.audio.muted && !_interrupted.value && !scene.paused
    private fun gain(channel:SoundChannel):Float {
        if(!allowed()) return 0f
        val total=SoundChannel.entries.sumOf { SoundRouting.gain(it,preferences.audio,preferences.focus,scene.paused,false).toDouble() }.toFloat().coerceAtLeast(1f)
        return SoundRouting.gain(channel,preferences.audio,preferences.focus,scene.paused,speaking)*duck*.9f/total
    }
    private fun requestFocus():Boolean {
        if(hasFocus) return true
        if(!foreground || transientLoss || preferences.audio.muted || _interrupted.value || scene.paused) return false
        hasFocus=manager.requestAudioFocus(focusRequest)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }
    private fun abandonFocus() { manager.abandonAudioFocusRequest(focusRequest); hasFocus=false; transientLoss=false }
    fun refresh() {
        if(!foreground || preferences.audio.muted || _interrupted.value || scene.paused) { stopPreview(); pauseAll(); abandonFocus(); return }
        if(repository.catalog.value.isEmpty()) return
        if(!requestFocus()) return
        fun bedTrack(event:SoundEvent)=SoundRouting.resolve(event,scene,repository.library.value).firstOrNull()?.let { id -> repository.tracks().find { it.id==id } }
        if(SoundRouting.gain(SoundChannel.MUSIC,preferences.audio,preferences.focus)>0) { if(music==null) music=Bed(SoundChannel.MUSIC); music?.select(bedTrack(SoundEvent.MUSIC)) } else music?.stop()
        if(SoundRouting.gain(SoundChannel.AMBIENCE,preferences.audio,preferences.focus)>0) { if(ambience==null) ambience=Bed(SoundChannel.AMBIENCE); ambience?.select(bedTrack(SoundEvent.AMBIENCE)) } else ambience?.stop()
        applyVolumes()
    }
    fun event(event:SoundEvent,priority:Int=1) {
        if(preferences.focus && event !in listOf(SoundEvent.CORRECT,SoundEvent.RETRY,SoundEvent.HINT,SoundEvent.SOLUTION,SoundEvent.UNIT,SoundEvent.CHAPTER)) return
        if(event.channel!=SoundChannel.EFFECT || !requestFocus() || gain(SoundChannel.EFFECT)<=0 || _preview.value!=null) return
        val now=SystemClock.elapsedRealtime()
        if(now-(debounce[event] ?: -1000)<240 || priority<effectPriority && now<effectUntil) return
        val ids=SoundRouting.resolve(event,scene,repository.library.value); val candidates=ids.filter { id -> repository.tracks().any { it.id==id } }
        val id=(candidates.filterNot { it==history[event.name] }.ifEmpty { candidates }).randomOrNull() ?: return
        val track=repository.tracks().first { it.id==id }; history[event.name]=id; debounce[event]=now
        if(effect==null) effect=player()
        effectPriority=priority; effectUntil=now+(track.seconds*1000).toLong()
        effect?.apply { volume=gain(SoundChannel.EFFECT); setMediaItem(MediaItem.fromUri(repository.uri(track))); prepare(); play() }
    }
    fun audition(track:SoundTrack) {
        if(!requestFocus()) { _message.value="Attiva l’audio per ascoltare l’anteprima."; return }
        stopPreview(); if(audition==null) audition=player().apply { addListener(object:Player.Listener {
            override fun onPlaybackStateChanged(state:Int) { if(state==Player.STATE_ENDED) stopPreview() }
            override fun onPlayerError(error:PlaybackException) { stopPreview() }
        }) }
        _preview.value=track.id; effect?.stop()
        audition?.apply { setMediaItem(MediaItem.fromUri(repository.uri(track))); volume=.65f*duck; prepare(); play() }; applyVolumes()
    }
    fun stopPreview() { audition?.stop(); _preview.value=null; applyVolumes() }
    private fun applyVolumes() { music?.volume(); ambience?.volume(); effect?.volume=gain(SoundChannel.EFFECT); audition?.volume=if(allowed()) .65f*duck else 0f }
    private fun pauseAll() { music?.voices?.forEach { it.pause() }; ambience?.voices?.forEach { it.pause() }; effect?.stop(); audition?.pause() }
    private fun stopAll() { effectPriority=0; effectUntil=0; music?.stop(); ambience?.stop(); effect?.stop(); stopPreview() }
    /** Release native decoders when the last UI owner goes away; configuration stays in private storage. */
    fun release() { foreground=false; stopAll(); abandonFocus(); music?.release(); ambience?.release(); effect?.release(); audition?.release(); music=null; ambience=null; effect=null; audition=null }
}
