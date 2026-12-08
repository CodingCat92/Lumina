package it.lumina.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import it.lumina.app.security.TeacherGate
import it.lumina.app.ui.LuminaRoot
import javax.inject.Inject

@AndroidEntryPoint class MainActivity:ComponentActivity() {
    @Inject lateinit var gate:TeacherGate
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); enableEdgeToEdge(); setContent { LuminaRoot() } }
    override fun onUserInteraction() { super.onUserInteraction(); gate.touch() }
    override fun onStop() { gate.close(); super.onStop() }
}
