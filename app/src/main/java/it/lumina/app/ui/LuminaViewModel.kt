package it.lumina.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.lumina.app.data.*
import it.lumina.app.security.TeacherGate
import it.lumina.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel class LuminaViewModel @Inject constructor(val repository:LuminaRepository,val gate:TeacherGate,private val factoryReset:it.lumina.app.security.FactoryReset, val sounds:it.lumina.app.audio.SoundRepository, val audio:it.lumina.app.audio.LuminaAudio):ViewModel() {
    private val dao=repository.dao
    val games=dao.gamesFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val gameOpen=MutableStateFlow(false)
    val profiles=dao.profilesFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val adventures=dao.adventuresFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val versions=dao.versionsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val assignments=dao.assignmentsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val attempts=dao.attemptsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val rewards=dao.rewardsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val progress=dao.progressFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val sessions=dao.sessionsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val reviews=dao.reviewsFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val journal=dao.journalFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val unlocks=dao.unlocksFlow().stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val configured=gate.configured.stateIn(viewModelScope,SharingStarted.Eagerly,null)
    val error=MutableStateFlow<String?>(null)
    val busy=MutableStateFlow(false)
    val selected=MutableStateFlow<String?>(null)
    val realm=MutableStateFlow<String?>(null)
    val adventure=MutableStateFlow<String?>(null)
    val currentSession=MutableStateFlow<SessionRow?>(null)
    internal var skyRequest by mutableStateOf<Pair<String,Long>?>(null)
    internal var journey by mutableStateOf<Journey?>(null)
    var showIntro by androidx.compose.runtime.mutableStateOf(false)
    val ready=MutableStateFlow(false)
    internal val authoring=AuthoringState()
    internal var pictureReturn by mutableStateOf<PictureRequest?>(null)
    val transfer=MutableStateFlow<TransferPlan?>(null)
    private val actionMutex=Mutex()
    private var pendingActions=0
    init {
        action { repository.initialize(); showIntro=dao.profiles().isNotEmpty(); ready.value=true }
        action { sounds.load(); audio.refresh() }
        viewModelScope.launch { profiles.collect { if(it.none { p -> p.id==selected.value }) selected.value=it.firstOrNull()?.id } }
        viewModelScope.launch { while(isActive) { delay(1000); gate.expire() } }
    }
    fun action(block:suspend ()->Unit) {
        pendingActions++; busy.value=true
        viewModelScope.launch {
            try { actionMutex.withLock { block() } }
            catch(e:CancellationException) { throw e }
            catch(e:Exception) { error.value=e.message ?: "Operazione non riuscita. Riprova." }
            finally { pendingActions--; busy.value=pendingActions>0 }
        }
    }
    override fun onCleared() { audio.release(); super.onCleared() }
    fun choose(id:String) { gate.close(); skyRequest=null; journey=null; currentSession.value=null; selected.value=id; realm.value=null; adventure.value=null }
    fun begin(version:String,unit:String,review:Boolean=false,recovery:Boolean=false) { val profile=selected.value ?: return; action { val id=repository.begin(profile,version,unit,review,recovery); currentSession.value=repository.dao.session(id) } }
    fun resume(session:SessionRow) { require(session.profileId==selected.value); currentSession.value=session }
    private suspend fun totalXp(profile:String)=dao.rewards().filter { it.profileId==profile }.sumOf { it.intelligence+it.effort+it.concentration+it.growth }
    private suspend fun progressSound(profile:String,before:Int,fallback:SoundEvent,newAchievement:Boolean=false) {
        val old=Progression.level(before); val next=Progression.level(totalXp(profile))
        val prefs=LuminaJson.decodeFromString<Preferences>(dao.profiles().first { it.id==profile }.settings)
        val event=when { prefs.vault.reached(prefs.economy,old.number)<prefs.vault.reached(prefs.economy,next.number) -> SoundEvent.EVOLUTION; old.number<next.number -> SoundEvent.LEVEL; newAchievement -> SoundEvent.ACHIEVEMENT; else -> fallback }
        audio.event(event,if(event in listOf(SoundEvent.UNIT,SoundEvent.CHAPTER,SoundEvent.LEVEL,SoundEvent.EVOLUTION,SoundEvent.ACHIEVEMENT)) 3 else 2)
    }
    fun submit(response:List<String>,help:Int,elapsed:Long) { val session=currentSession.value ?: return; action {
        val before=totalXp(session.profileId); val achievements=dao.unlocks().count { it.profileId==session.profileId }
        currentSession.value=repository.submit(session.id,session.profileId,response,help,elapsed,session.cursor)
        if(!session.submitted) progressSound(session.profileId,before,when(currentSession.value?.correct) { true -> SoundEvent.CORRECT; false -> SoundEvent.RETRY; null -> SoundEvent.PAGE },dao.unlocks().count { it.profileId==session.profileId }>achievements)
    } }
    fun skip() { val s=currentSession.value ?: return; action { currentSession.value=repository.skipOptional(s.id,s.profileId) } }
    fun advance() { val s=currentSession.value ?: return; action {
        val before=totalXp(s.profileId); val achievements=dao.unlocks().count { it.profileId==s.profileId }
        currentSession.value=repository.advance(s.id,s.profileId,s.cursor)
        if(!s.done && currentSession.value?.done==true) {
            val course=LuminaJson.decodeFromString<Adventure>(requireNotNull(dao.version(s.versionId)).content)
            val chapter=course.chapters.first { c -> c.units.any { it.id==s.unitId } }
            val completed=dao.progress().filter { it.profileId==s.profileId && it.versionId==s.versionId && it.completed }.map { it.unitId }.toSet()
            progressSound(s.profileId,before,when { s.reviewKey!=null -> SoundEvent.CORRECT; s.unitId !in completed -> SoundEvent.PAGE; chapter.units.all { it.id in completed } -> SoundEvent.CHAPTER; else -> SoundEvent.UNIT },dao.unlocks().count { it.profileId==s.profileId }>achievements)
        } else audio.event(SoundEvent.PAGE)
    } }
    fun revealSolution() { val s=currentSession.value ?: return; action { currentSession.value=repository.revealSolution(s.id,s.profileId,s.cursor); audio.event(SoundEvent.SOLUTION,2) } }
    fun retry() { val s=currentSession.value ?: return; action { currentSession.value=repository.retry(s.id,s.profileId,s.cursor) } }
    fun factoryReset(pin:String) { action { factoryReset.execute(pin) } }
    fun resetProfile(id:String) { action {
        repository.resetProfile(id)
        skyRequest=null; journey=null
        currentSession.value=null; realm.value=null; adventure.value=null
        selected.value=id
    } }
    fun checkpoint(response:List<String>,help:Int,elapsed:Long) { val s=currentSession.value ?: return; viewModelScope.launch { try { repository.checkpoint(s.id,s.profileId,response,help,elapsed,s.cursor) } catch(e:Exception) { error.value="Impossibile salvare la sessione: ${e.message}" } } }
}
