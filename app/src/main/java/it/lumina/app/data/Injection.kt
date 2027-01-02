package it.lumina.app.data
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import it.lumina.app.security.TeacherAuthorization
import it.lumina.app.security.TeacherGate
@Module @InstallIn(SingletonComponent::class) object StorageModule {
    @Provides fun authorization(gate:TeacherGate):TeacherAuthorization = gate
    @Provides @Singleton fun database(@ApplicationContext context:Context):LuminaDatabase = Room.databaseBuilder(context,LuminaDatabase::class.java,"lumina.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
}
