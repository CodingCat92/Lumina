package it.lumina.app
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import it.lumina.app.data.LuminaRepository
import it.lumina.app.security.TeacherGate

/** Debug-only access to the ordinary repositories for instrumentation tests. */
@EntryPoint @InstallIn(SingletonComponent::class)
interface UpgradeAccess { fun repository():LuminaRepository; fun gate():TeacherGate }

