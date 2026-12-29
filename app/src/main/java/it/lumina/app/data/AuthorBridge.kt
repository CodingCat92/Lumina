package it.lumina.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import it.lumina.app.security.TeacherAuthorization
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.DataInputStream
import java.io.File
import java.io.FileNotFoundException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection

/** One explicit teacher action per call. Only the origin is exposed by the saved configuration. */
class AuthorBridge internal constructor(
    private val gate: TeacherAuthorization,
    private val vault: Vault,
    private val connect: (URL) -> HttpsURLConnection
) {
    constructor(context: Context, gate: TeacherAuthorization) :
        this(gate, AndroidVault(context.applicationContext), { it.openConnection() as HttpsURLConnection })

    private class Settings(val origin: String, val token: String)
    private class Failure(message: String) : IllegalStateException(message)
    private enum class Action { GENERATE, ENQUEUE, POLL }

    // Synchronous configuration operations are called on the caller's IO dispatcher.
    fun origin(): String = load(gate.authorize())?.origin.orEmpty()

    fun configure(origin: String, token: String) {
        val cap = gate.authorize()
        val base = parseOrigin(origin.trim())
        require(TOKEN.matches(token) && !token.startsWith("sk-", ignoreCase = true)) {
            "Inserisci il token del dispositivo fornito dal ponte. Non usare la chiave API di OpenAI."
        }
        storage(cap) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, vault.key())
            check(cipher.iv.size == IV_SIZE)
            val plain = "$base\n$token".encodeToByteArray()
            val sealed = try { cipher.iv + cipher.doFinal(plain) } finally { plain.fill(0) }
            gate.check(cap)
            vault.write(sealed)
        }
    }

    fun forget() {
        val cap = gate.authorize()
        storage(cap) { vault.clear() }
    }

    private fun load(cap: Long): Settings? = storage(cap) {
        val bytes = vault.read() ?: return@storage null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, vault.key(), GCMParameterSpec(128, bytes, 0, IV_SIZE))
        val plain = cipher.doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)
        try {
            val split = plain.indexOf(10.toByte())
            val base = plain.decodeToString(0, split)
            val token = plain.decodeToString(split + 1)
            gate.check(cap)
            Settings(base, token)
        } finally { plain.fill(0) }
    }

    private inline fun <T> storage(cap: Long, operation: () -> T): T = synchronized(LOCK) {
        gate.check(cap)
        try { operation() } catch (_: Exception) {
            gate.check(cap)
            throw Failure("Configurazione del ponte non accessibile. Cancella il collegamento e configuralo di nuovo.")
        }
    }

    suspend fun generate(id: String, prompt: String): String =
        request(Action.GENERATE, id, prompt) ?: throw Failure(INVALID)

    suspend fun enqueue(id: String, prompt: String) {
        request(Action.ENQUEUE, id, prompt)
    }

    suspend fun poll(id: String): String? = request(Action.POLL, id)

    private suspend fun request(action: Action, id: String, prompt: String? = null): String? {
        val cap = gate.authorize()
        require(ID.matches(id)) { "Identificativo della richiesta non valido." }
        val text = withContext(Dispatchers.IO) {
            val body = prompt?.let {
                require(it.isNotBlank() && '\u0000' !in it) { "Inserisci una richiesta di testo valida." }
                require(it.length <= PROMPT_LIMIT && validLength(it, PROMPT_LIMIT)) { LARGE_REQUEST }
                buildJsonObject { put("id", id); put("prompt", it) }.toString().encodeToByteArray()
            }
            val settings = load(cap) ?: throw Failure("Configura prima il collegamento al ponte.")
            val path = when (action) {
                Action.GENERATE -> "/v1/generate"
                Action.ENQUEUE -> "/v1/requests"
                Action.POLL -> "/v1/requests/$id"
            }
            try {
                ensureActive()
                val http = connect(URL(settings.origin + path))
                try {
                    suspendCancellableCoroutine<String?> { pending ->
                        pending.invokeOnCancellation { runCatching { http.disconnect() } }
                        pending.resumeWith(runCatching {
                            exchange(http, settings.token, action, id, body) {
                                pending.context.ensureActive()
                                gate.check(cap)
                            }
                        })
                    }
                } finally { http.disconnect() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Failure) {
                throw e
            } catch (_: SocketTimeoutException) {
                throw Failure(TIMEOUT)
            } catch (_: Exception) {
                // Transport and parser exceptions can contain the endpoint or response text.
                ensureActive()
                gate.check(cap)
                throw Failure("Risposta non leggibile. Verifica la rete e l’indirizzo HTTPS del ponte.")
            }
        }
        gate.check(cap)
        return text
    }

    private fun exchange(
        http: HttpsURLConnection, token: String, action: Action, id: String, body: ByteArray?,
        checkSession: () -> Unit
    ): String? = with(http) {
        instanceFollowRedirects = false
        useCaches = false
        connectTimeout = 10_000
        readTimeout = if (action == Action.GENERATE) 150_000 else 25_000
        requestMethod = if (body == null) "GET" else "POST"
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Accept-Encoding", "identity")
        setRequestProperty("Cache-Control", "no-store")
        setRequestProperty("Authorization", "Bearer $token")
        checkSession()
        if (body != null) {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setFixedLengthStreamingMode(body.size)
            outputStream.use { checkSession(); it.write(body) }
        }
        val status = responseCode
        checkSession()
        val pending = action == Action.POLL && status == 202
        if (status != 200 && !pending) throw Failure(statusMessage(status))
        // A JSON escape can take six bytes per byte of text. Bound the envelope and the decoded text.
        val hasText = !pending && action != Action.ENQUEUE
        val limit = if (hasText) 6 * TEXT_LIMIT + 1024 else 1024
        val length = contentLengthLong
        if (length > limit) throw Failure(LARGE_RESPONSE)
        val data = ByteArray((if (length < 0) limit else length.toInt()) + 1)
        var size = 0
        inputStream.use { stream ->
            while (size < data.size) {
                checkSession()
                val n = stream.read(data, size, data.size - size)
                if (n == -1) break
                if (n == 0) throw Failure(INVALID)
                size += n
            }
        }
        if (size > limit) throw Failure(LARGE_RESPONSE)
        if (length >= 0 && size.toLong() != length) throw Failure(INVALID)
        val raw = data.decodeToString(0, size, throwOnInvalidSequence = true)
        val result = Json.parseToJsonElement(raw) as? JsonObject ?: throw Failure(INVALID)
        if (result["id"] != JsonPrimitive(id)) throw Failure(INVALID)
        if (!hasText) return null
        val text = result["text"] as? JsonPrimitive ?: throw Failure(INVALID)
        if (!text.isString || text.content.isBlank() || '\u0000' in text.content) throw Failure(INVALID)
        if (!validLength(text.content, TEXT_LIMIT)) throw Failure(LARGE_RESPONSE)
        text.content.replace(token, "••••")
    }

    internal interface Vault {
        fun key(): SecretKey
        fun read(): ByteArray?
        fun write(sealed: ByteArray)
        fun clear()
    }

    private class AndroidVault(context: Context) : Vault {
        private val file by lazy { AtomicFile(File(context.noBackupFilesDir, "author-bridge.v1")) }
        private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

        override fun key(): SecretKey {
            (store().getKey(ALIAS, null) as? SecretKey)?.let { return it }
            val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply { init(spec) }.generateKey()
        }

        override fun read(): ByteArray? {
            val input = try { file.openRead() } catch (_: FileNotFoundException) { return null }
            return input.use {
                val size = it.channel.size()
                check(size in 28L..4096L)
                ByteArray(size.toInt()).also { bytes -> DataInputStream(input).readFully(bytes) }
            }
        }

        override fun write(sealed: ByteArray) {
            val out = file.startWrite()
            try { out.write(sealed); file.finishWrite(out) }
            catch (e: Exception) { file.failWrite(out); throw e }
        }

        override fun clear() {
            file.delete()
            store().deleteEntry(ALIAS)
            check(!file.baseFile.exists())
        }
    }

    private companion object {
        val LOCK = Any()
        const val ALIAS = "lumina.author.bridge.v1"
        const val IV_SIZE = 12
        val TOKEN = Regex("[A-Za-z0-9._~-]{32,256}")
        val ID = Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
        const val PROMPT_LIMIT = 64_000
        const val TEXT_LIMIT = 512_000
        const val INVALID = "Il ponte ha restituito una risposta non valida per questa richiesta."
        const val LARGE_REQUEST = "Riduci la richiesta a 64.000 byte UTF-8."
        const val LARGE_RESPONSE = "La risposta è troppo grande. Richiedi una versione più breve."
        const val TIMEOUT = "Il ponte non ha risposto in tempo. Riprova tra poco."

        fun parseOrigin(input: String): String {
            val uri = try { URI(input).parseServerAuthority() } catch (_: Exception) { null }
            require(uri != null && input.length <= 512 && uri.scheme.equals("https", true) &&
                !uri.host.isNullOrBlank() && uri.rawUserInfo == null && uri.rawQuery == null &&
                uri.rawFragment == null && (uri.rawPath == "" || uri.rawPath == "/") &&
                (uri.port == -1 || uri.port in 1..65535) && !uri.rawAuthority.endsWith(':') &&
                '%' !in uri.rawAuthority
            ) { "Usa solo l’origine HTTPS del ponte, ad esempio https://ponte.esempio.it" }
            return "https://" + uri.rawAuthority.lowercase()
        }

        fun validLength(text: String, limit: Int): Boolean = try {
            text.encodeToByteArray(throwOnInvalidSequence = true).size <= limit
        } catch (_: java.nio.charset.CharacterCodingException) { false }

        fun statusMessage(status: Int) = when (status) {
            in 300..399 -> "Reindirizzamento bloccato. Verifica l’indirizzo HTTPS del ponte."
            400, 422 -> "Il ponte ha rifiutato la richiesta. Controlla il testo."
            401, 403 -> "Accesso negato. Verifica il token del dispositivo."
            404, 410 -> "Richiesta scaduta o indirizzo del ponte non valido."
            408, 504 -> TIMEOUT
            409 -> "Identificativo già utilizzato. Crea una nuova richiesta."
            413 -> LARGE_REQUEST
            429 -> "Troppe richieste. Attendi prima di riprovare."
            502 -> "Il servizio di generazione ha restituito una risposta non valida."
            503 -> "Servizio non disponibile. Verifica la configurazione del ponte."
            else -> INVALID
        }
    }
}
