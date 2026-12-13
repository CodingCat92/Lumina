package it.lumina.app.security

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import it.lumina.domain.CredentialKdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface TeacherAuthorization {
    fun authorize():Long
    fun check(capability:Long)
}

private val Context.securityStore by preferencesDataStore("teacher_security")
/** A session capability never persists to disk. Every administrative repository method checks it. */
@Singleton class TeacherGate @Inject constructor(@param:ApplicationContext private val context: Context) : TeacherAuthorization {
    private val lock = Mutex()
    private val _unlocked = MutableStateFlow(false)
    val unlocked = _unlocked.asStateFlow()
    private var lastTouch=0L
    private var generation=0L
    private val credential=stringPreferencesKey("credential")
    private val failures=intPreferencesKey("failures")
    private val until=longPreferencesKey("retry_after")
    val configured=context.securityStore.data.map { it[credential] != null }
    fun touch() { if(_unlocked.value) { if(SystemClock.elapsedRealtime()-lastTouch >= 300_000) close() else lastTouch=SystemClock.elapsedRealtime() } }
    fun expire() { if(_unlocked.value && SystemClock.elapsedRealtime()-lastTouch >= 300_000) close() }
    @Synchronized fun close() { _unlocked.value=false; generation++ }
    @Synchronized override fun authorize(): Long { expire(); check(_unlocked.value) { "Officina bloccata. Inserisci il PIN." }; return generation }
    @Synchronized override fun check(capability:Long) { check(authorize()==capability) { "Sessione docente terminata." } }
    private fun open() { generation++; lastTouch=SystemClock.elapsedRealtime(); _unlocked.value=true }
    private fun key(): SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("lumina.teacher.v1",null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("lumina.teacher.v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun seal(bytes:ByteArray): String {
        val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key())
        return Base64.encodeToString(c.iv+c.doFinal(bytes),Base64.NO_WRAP)
    }
    private fun unseal(s:String): ByteArray {
        val bytes=Base64.decode(s,Base64.NO_WRAP); val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
        return c.doFinal(bytes.copyOfRange(12,bytes.size))
    }
    suspend fun setup(pin:String,confirm:String) = withContext(Dispatchers.IO) { lock.withLock {
        require(pin.matches(Regex("[0-9]{6}")) && pin==confirm) { "Inserisci e conferma un PIN di sei cifre." }
        check(context.securityStore.data.first()[credential]==null) { "PIN già configurato." }
        val salt=CredentialKdf.salt(); val chars=pin.toCharArray()
        try { val value=seal(salt+CredentialKdf.derive(chars,salt)); context.securityStore.edit { it[credential]=value } } finally { chars.fill('\u0000') }
        open()
    } }
    suspend fun unlock(pin:String): Boolean = withContext(Dispatchers.IO) { lock.withLock { verifyLocked(pin).also { if(it) open() } } }
    private suspend fun verifyLocked(pin:String): Boolean {
        val data=context.securityStore.data.first(); val now=System.currentTimeMillis()
        val wait=(data[until] ?: 0)-now
        require(wait<=0) { "Attendi ${(wait+999)/1000} secondi prima di riprovare." }
        val saved=unseal(requireNotNull(data[credential]) { "Configura prima il PIN." }); val chars=pin.toCharArray()
        val ok=try { CredentialKdf.verify(chars,saved.copyOfRange(0,32),saved.copyOfRange(32,64)) } finally { chars.fill('\u0000'); saved.fill(0) }
        context.securityStore.edit {
            if(ok) { it[failures]=0; it[until]=0 } else {
                val n=((it[failures] ?: 0)+1).coerceAtMost(20); it[failures]=n
                it[until]=now + if(n<3) 0 else (1000L shl (n-3).coerceAtMost(10)).coerceAtMost(900_000L)
            }
        }
        return ok
    }
    /** A factory reset requires a live teacher session and the current PIN again. */
    suspend fun confirmDestructiveReset(pin:String):Long = withContext(Dispatchers.IO) { lock.withLock {
        val cap=authorize()
        require(verifyLocked(pin)) { "PIN non corretto. Nessun dato eliminato." }
        check(cap)
        cap
    } }
    suspend fun change(old:String,new:String,confirm:String)=withContext(Dispatchers.IO) { lock.withLock {
        val cap=authorize()
        require(new.matches(Regex("[0-9]{6}")) && new==confirm) { "Il nuovo PIN deve avere sei cifre e coincidere con la conferma." }
        require(verifyLocked(old)) { "PIN precedente non corretto." }
        val salt=CredentialKdf.salt(); val chars=new.toCharArray()
        try { val value=seal(salt+CredentialKdf.derive(chars,salt)); check(cap); context.securityStore.edit { it[credential]=value } } finally { chars.fill('\u0000') }
        close()
    } }
}
