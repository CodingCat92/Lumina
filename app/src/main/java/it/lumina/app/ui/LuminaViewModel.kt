package it.lumina.app.ui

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

@HiltViewModel class LuminaViewModel @Inject constructor(val repository:LuminaRepository,val gate:TeacherGate,private val factoryReset:it.lumina.app.security.FactoryReset):ViewModel() {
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
    val ready=MutableStateFlow(false)
    val transfer=MutableStateFlow<TransferPlan?>(null)
    private val actionMutex=Mutex()
    private var pendingActions=0
    init {
        action { repository.initialize(); ready.value=true }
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
    fun choose(id:String) { gate.close(); currentSession.value=null; selected.value=id; realm.value=null; adventure.value=null }
    fun begin(version:String,unit:String,review:Boolean=false) { val profile=selected.value ?: return; action { val id=repository.begin(profile,version,unit,review); currentSession.value=repository.dao.session(id) } }
    fun resume(session:SessionRow) { require(session.profileId==selected.value); currentSession.value=session }
    fun submit(response:List<String>,help:Int,elapsed:Long) { val session=currentSession.value ?: return; action { currentSession.value=repository.submit(session.id,session.profileId,response,help,elapsed,session.cursor) } }
    fun skip() { val s=currentSession.value ?: return; action { currentSession.value=repository.skipOptional(s.id,s.profileId) } }
    fun advance() { val s=currentSession.value ?: return; action { currentSession.value=repository.advance(s.id,s.profileId,s.cursor) } }
    fun revealSolution() { val s=currentSession.value ?: return; action { currentSession.value=repository.revealSolution(s.id,s.profileId,s.cursor) } }
    fun retry() { val s=currentSession.value ?: return; action { currentSession.value=repository.retry(s.id,s.profileId,s.cursor) } }
    fun factoryReset(pin:String) { action { factoryReset.execute(pin) } }
    fun resetProfile(id:String) { action {
        repository.resetProfile(id)
        currentSession.value=null; realm.value=null; adventure.value=null
        selected.value=id
    } }
    fun checkpoint(response:List<String>,help:Int,elapsed:Long) { val s=currentSession.value ?: return; viewModelScope.launch { try { repository.checkpoint(s.id,s.profileId,response,help,elapsed,s.cursor) } catch(e:Exception) { error.value="Impossibile salvare la sessione: ${e.message}" } } }
}
