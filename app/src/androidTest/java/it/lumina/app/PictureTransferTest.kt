package it.lumina.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.lumina.app.data.*
import it.lumina.app.security.TeacherAuthorization
import it.lumina.domain.*
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PictureTransferTest {
    @Suppress("DEPRECATION")
    @Test fun importReusePublishShareAndRestore()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,LuminaDatabase::class.java).build()
        val repo=LuminaRepository(db,object:TeacherAuthorization {
            override fun authorize()=1L
            override fun check(capability:Long) { check(capability==1L) }
        })
        val file=File.createTempFile("figura",".png",context.cacheDir)
        try {
            val bitmap=Bitmap.createBitmap(2000,800,Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.BLUE)
            val formats=listOf(Bitmap.CompressFormat.PNG,Bitmap.CompressFormat.JPEG,Bitmap.CompressFormat.WEBP)
            val ids=formats.map { format ->
                file.outputStream().use { assertTrue(bitmap.compress(format,95,it)) }
                val id=repo.importPicture(context.contentResolver,Uri.fromFile(file))
                assertEquals(id,repo.importPicture(context.contentResolver,Uri.fromFile(file)))
                val copy=requireNotNull(repo.loadPicture(id,true))
                assertTrue(copy.width<=1920 && copy.width>copy.height)
                copy.recycle()
                id
            }
            bitmap.recycle()
            val picture=CoursePicture(asset=ids.first(),title="Oceano",alt="Acqua blu")
            val a=Demo.adventure().copy(pictures=listOf(picture))
            repo.publish(a)
            val pack=repo.exportContent(a.id)
            val password="password di prova".toCharArray()
            val backup=repo.backup(password)
            db.clearAllTables()
            val imported=repo.importContent(pack)
            assertNotEquals(a.id,imported)
            assertEquals(listOf(ids.first()),repo.dao.pictureIds())
            db.clearAllTables()
            repo.restore(backup,password)
            assertEquals(ids.toSet(),repo.dao.pictureIds().toSet())
            assertNotNull(repo.loadPicture(ids.first(),true))
        } finally { file.delete(); db.close() }
    }
}
