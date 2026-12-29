package it.lumina.app

import android.os.Bundle
import android.content.Intent
import androidx.activity.viewModels
import it.lumina.app.ui.LuminaViewModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import it.lumina.app.security.TeacherGate
import it.lumina.app.ui.LuminaRoot
import javax.inject.Inject

@AndroidEntryPoint class MainActivity:ComponentActivity() {
    @Inject lateinit var gate:TeacherGate
    private val vm: LuminaViewModel by viewModels()
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receive(intent)
        enableEdgeToEdge()
        setContent { LuminaRoot(vm) }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    // Treat shares as untrusted text. Never follow links, read attached URIs or run imports here.
    private fun receive(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_SEND || incoming.type != "text/plain") return
        gate.close()
        val text = runCatching { incoming.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()
        if (text.isNullOrBlank() || text.length > 512000 || '\u0000' in text) {
            vm.error.value = "Condividi testo semplice oppure apri il file dall’Officina."
            return
        }
        vm.authoring.sharedText = text
        vm.authoring.openStudio = true
    }
    override fun onUserInteraction() { super.onUserInteraction(); gate.touch() }
    override fun onStop() { gate.close(); super.onStop() }
}
