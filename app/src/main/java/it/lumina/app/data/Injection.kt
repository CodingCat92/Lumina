package it.lumina.app.data
import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
@Module @InstallIn(SingletonComponent::class) object StorageModule {
    @Provides @Singleton fun database(@ApplicationContext context:Context):LuminaDatabase = Room.databaseBuilder(context,LuminaDatabase::class.java,"lumina.db").build()
}
