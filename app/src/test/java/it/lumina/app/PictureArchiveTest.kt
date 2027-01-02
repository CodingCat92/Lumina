package it.lumina.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=android.app.Application::class)
class PictureArchiveTest {
    @Test fun versionKeepsImageAndDraftPromptsRemainPrivate()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LuminaDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repo=LuminaRepository(db,object:TeacherAuthorization {
                override fun authorize()=1L
                override fun check(capability:Long) { check(capability==1L) }
            })
            val data="sample".toByteArray()
            val id=PictureAssets.id(data)
            val row=PictureRow(id,"Titolo",Base64.getEncoder().encodeToString(data))
            val picture=CoursePicture(asset=id,alt="Vulcano",description="Proposta privata")
            val a=Demo.adventure().copy(pictures=listOf(picture))
            assertTrue(runCatching { repo.publish(a) }.isFailure)
            assertTrue(repo.dao.versions().isEmpty())
            repo.dao.addPicture(row)
            repo.dao.addPicture(row)
            assertEquals(1,repo.dao.pictureIds().size)
            val version=repo.publish(a)
            assertFalse(requireNotNull(repo.dao.version(version)).content.contains("Proposta privata"))
            assertTrue(requireNotNull(repo.dao.adventure(a.id)).draft.contains("Proposta privata"))
            repo.saveDraft(a.copy(pictures=emptyList()))
            assertTrue(runCatching { repo.deletePicture(id) }.isFailure)
            assertEquals(row,repo.dao.picture(id))
        } finally { db.close() }
    }
}
