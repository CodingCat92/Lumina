package it.lumina.app.security

import android.app.ActivityManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Android clears Room, DataStore, files, caches and app-owned Keystore entries and stops the app. */
@Singleton class FactoryReset @Inject constructor(
    @param:ApplicationContext private val context:Context,
    private val gate:TeacherGate
) {
    suspend fun execute(pin:String) {
        val capability=gate.confirmDestructiveReset(pin)
        gate.check(capability)
        check(context.getSystemService(ActivityManager::class.java).clearApplicationUserData()) {
            "Android non ha accettato il ripristino. Riprova dalle impostazioni del dispositivo."
        }
    }
}
