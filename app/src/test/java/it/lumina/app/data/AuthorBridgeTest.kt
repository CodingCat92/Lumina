package it.lumina.app.data

import it.lumina.app.security.TeacherAuthorization
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.security.cert.Certificate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import javax.net.ssl.HttpsURLConnection

class AuthorBridgeTest {
    private val base = "https://ponte.example:8443"
    private val token = "aBcd._~-".repeat(4)
    private val id = "13f6cafb-3cc2-44b5-bfff-c3cad6168621"
    private val ack = """{"id":"$id"}"""
    private val success = """{"id":"$id","text":"Bozza"}"""
    private val gate = object : TeacherAuthorization {
        var generation = 1L
        override fun authorize(): Long { check(generation > 0); return generation }
        override fun check(capability: Long) { check(authorize() == capability) }
    }
    private val vault = object : AuthorBridge.Vault {
        val secret = KeyGenerator.getInstance("AES").generateKey()
        var bytes: ByteArray? = null
        override fun key() = secret
        override fun read() = bytes
        override fun write(sealed: ByteArray) { bytes = sealed }
        override fun clear() { bytes = null }
    }

    private class Fake(url: URL) : HttpsURLConnection(url) {
        var status = 200
        var response = ByteArray(0)
        var length = -1L
        var onReceive: () -> Unit = {}
        val closed = CountDownLatch(1)
        val sent = ByteArrayOutputStream()
        override fun connect() = Unit
        override fun disconnect() = closed.countDown()
        override fun usingProxy() = false
        override fun getCipherSuite() = "fake"
        override fun getLocalCertificates(): Array<Certificate>? = null
        override fun getServerCertificates() = emptyArray<Certificate>()
        override fun getOutputStream() = sent
        override fun getInputStream() = response.inputStream()
        override fun getContentLengthLong() = length
        override fun getResponseCode(): Int { onReceive(); return status }
    }

    private val calls = mutableListOf<Fake>()
    private var setup: Fake.() -> Unit = { response = success.encodeToByteArray() }
    private fun bridge() = AuthorBridge(gate, vault) { url ->
        Fake(url).apply(setup).also { calls += it }
    }
    private val client = bridge().apply { configure("$base/", token) }

    @Test fun connectionIsAuthenticatedEncryptedAndRemovable() {
        val bytes = vault.bytes!!.copyOf()
        assertFalse(bytes.decodeToString().contains(token))
        assertFalse(bytes.decodeToString().contains(base))
        assertEquals(base, bridge().origin())
        client.configure(base, token)
        assertFalse(vault.bytes!!.contentEquals(bytes))
        vault.bytes!![0] = (vault.bytes!![0] + 1).toByte()
        assertThrows(IllegalStateException::class.java) { client.origin() }
        client.forget()
        assertNull(vault.bytes)
        assertEquals("", bridge().origin())
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        assertTrue(calls.isEmpty())
    }

    @Test fun invalidSettingsCannotRedirectCredentialsOrOverwriteTheConnection() {
        for (invalid in listOf("http://x.test", "https:///x", "https://user@x.test", "$base/a",
            "$base?foo", "$base#", "https://x.test:0", "https://x.test:65536", "https://x.test\\@evil")) {
            assertThrows(IllegalArgumentException::class.java) { client.configure(invalid, token) }
        }
        for (invalid in listOf("sk-$token", "abc", "$token\n", "a".repeat(257))) {
            assertThrows(IllegalArgumentException::class.java) { client.configure(base, invalid) }
        }
        assertEquals(base, client.origin())
    }

    @Test fun directGenerationAndActionUseOnlyTheirExplicitEndpoints() = runBlocking {
        val prompt = "Città\n\"Prova\""
        assertEquals("Bozza", client.generate(id, prompt))
        setup = { response = ack.encodeToByteArray() }
        client.enqueue(id, prompt)
        setup = { status = 202; response = ack.encodeToByteArray() }
        assertNull(client.poll(id))
        setup = { response = success.encodeToByteArray() }
        assertEquals("Bozza", client.poll(id))
        assertEquals(listOf("/v1/generate", "/v1/requests", "/v1/requests/$id", "/v1/requests/$id"),
            calls.map { it.url.path })
        assertEquals(150_000, calls.first().readTimeout)
        calls.forEachIndexed { index, http ->
            assertEquals(if (index < 2) "POST" else "GET", http.requestMethod)
            assertEquals(base + http.url.path, http.url.toString())
            assertEquals("Bearer $token", http.getRequestProperty("Authorization"))
            assertFalse(http.instanceFollowRedirects)
            assertFalse(http.useCaches)
            assertEquals(0L, http.closed.count)
            if (index < 2) {
                val expected = buildJsonObject { put("id", id); put("prompt", prompt) }
                assertEquals(expected, Json.parseToJsonElement(http.sent.toString("UTF-8")))
            } else assertEquals(0, http.sent.size())
        }
    }

    @Test fun idsAndUtf8ByteLimitsAreCheckedBeforeDispatchAndAfterDecoding() {
        for (invalid in listOf(id.uppercase(), "../$id", "")) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { client.poll(invalid) } }
        }
        for (invalid in listOf(" ", "à".repeat(32_001), "\uD800", "A\u0000B")) {
            assertThrows(IllegalArgumentException::class.java) { runBlocking { client.enqueue(id, invalid) } }
        }
        assertTrue(calls.isEmpty())
        val max = "à".repeat(256_000)
        setup = { response = success.replace("Bozza", max).encodeToByteArray() }
        assertEquals(max, runBlocking { client.generate(id, "à".repeat(32_000)) })
        setup = { response = success.replace("Bozza", max + "x").encodeToByteArray() }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        setup = { length = Long.MAX_VALUE }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        setup = { response = ByteArray(3_100_000) }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
    }

    @Test fun invalidRepliesRedirectsAndExceptionsNeverLeakSecrets() {
        for (raw in listOf(success.replace(id, "other"), ack, success.replace("\"Bozza\"", "true"), token)) {
            setup = { response = raw.encodeToByteArray() }
            val error = assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
            assertFalse(error.stackTraceToString().contains(token))
        }
        for (code in listOf(202, 302, 401, 413, 429, 500)) {
            setup = { status = code; response = token.encodeToByteArray() }
            val error = assertThrows(IllegalStateException::class.java) { runBlocking { client.generate(id, "x") } }
            assertFalse(error.stackTraceToString().contains(token))
        }
        setup = { onReceive = { throw IOException(token) } }
        val error = assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        assertFalse(error.stackTraceToString().contains(token))
        setup = { response = success.replace("Bozza", token).encodeToByteArray() }
        assertEquals("••••", runBlocking { client.poll(id) })
    }

    @Test fun lockedOrReopenedTeacherSessionCannotUseTheBridge() {
        gate.generation = 0
        assertThrows(IllegalStateException::class.java) { client.origin() }
        assertThrows(IllegalStateException::class.java) { client.configure(base, token) }
        assertThrows(IllegalStateException::class.java) { client.forget() }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.generate(id, "x") } }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.enqueue(id, "x") } }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        assertTrue(calls.isEmpty())
        gate.generation = 1
        setup = { response = success.encodeToByteArray(); onReceive = { gate.generation++ } }
        assertThrows(IllegalStateException::class.java) { runBlocking { client.poll(id) } }
        assertEquals(0L, calls.single().closed.count)
    }

    @Test fun cancellingWhileWaitingDisconnectsTheRequest() = runBlocking {
        val started = CountDownLatch(1)
        setup = { onReceive = { started.countDown(); check(closed.await(5, TimeUnit.SECONDS)) } }
        val job = launch(Dispatchers.IO) { client.generate(id, "x") }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        job.cancel()
        assertTrue(calls.single().closed.await(2, TimeUnit.SECONDS))
        job.join()
    }
}
