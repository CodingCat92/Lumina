package it.lumina.app

import androidx.test.platform.app.InstrumentationRegistry
import it.lumina.app.data.AuthorBridge
import it.lumina.app.security.TeacherAuthorization
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class BridgeVaultTest {
    @Test fun connectionIsProtectedByKeystoreAndSession() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val gate = object : TeacherAuthorization {
            var unlocked = true
            override fun authorize(): Long { check(unlocked); return 1L }
            override fun check(capability: Long) { check(authorize() == capability) }
        }
        val origin = "https://scuola.example.invalid"
        val token = UUID.randomUUID().toString()
        val bridge = AuthorBridge(context, gate)
        val file = File(context.noBackupFilesDir, "author-bridge.v1")
        assertFalse(file.exists())
        try {
            bridge.configure(origin, token)
            val stored = file.readBytes().decodeToString()
            assertFalse(stored.contains(token))
            assertFalse(stored.contains(origin))
            val reopened = AuthorBridge(context, gate)
            assertEquals(origin, reopened.origin())
            gate.unlocked = false
            try { reopened.forget(); fail("Locked") } catch (_: IllegalStateException) {}
            try { reopened.origin(); fail("Locked") } catch (_: IllegalStateException) {}
            gate.unlocked = true
            assertEquals(origin, reopened.origin())
        } finally {
            gate.unlocked = true
            bridge.forget()
        }
        assertFalse(file.exists())
        assertEquals("", bridge.origin())
    }
}
