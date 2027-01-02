package it.lumina.app

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import it.lumina.app.data.AttemptRow
import it.lumina.app.data.LuminaDatabase
import it.lumina.app.data.ProfileRow
import it.lumina.app.data.SessionRow
import it.lumina.app.data.StorageModule
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class DatabaseMigrationTest {
    @Test fun versionThreePreservesSavedWorkAndStartsWithoutDuelsOrPictures() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.openOrCreateDatabase("lumina.db", Context.MODE_PRIVATE, null).use { db ->
            createVersionThree(db)
            db.execSQL("""INSERT INTO profiles VALUES ('p', 'Ada', 'FENN', 'Fenn', '{"dark":true}')""")
            db.execSQL("INSERT INTO adventures VALUES ('a', 'Terra', '{}', 0, NULL)")
            db.execSQL("INSERT INTO versions VALUES ('v', 'a', 1, '{}', 100)")
            db.execSQL("""INSERT INTO sessions VALUES
                ('s', 'p', 'v', 'u', '["q1","q2"]', 1, 2, 7000, '["draft"]', 0, '', NULL, 0, NULL)""")
            db.execSQL("""INSERT INTO attempts VALUES
                ('t', 'p', 'v', 's', 0, 'u', 'q1', '["earth"]', '["yes"]', 1, 0, 2500, 200)""")
        }

        // Use the app's builder so this also checks that the migration is registered.
        val db = StorageModule.database(context)
        try {
            val dao = db.dao()
            assertEquals(ProfileRow("p", "Ada", "FENN", "Fenn", """{"dark":true}"""), dao.profiles().single())
            assertEquals(
                SessionRow("s", "p", "v", "u", """["q1","q2"]""", cursor = 1, help = 2,
                    elapsedMs = 7000, response = """["draft"]""", duel = null),
                dao.sessions().single()
            )
            assertEquals(
                AttemptRow("t", "p", "v", "s", 0, "u", "q1", """["earth"]""", """["yes"]""", true, 0, 2500, 200),
                dao.attempts().single()
            )
            assertTrue(dao.pictures().isEmpty())
        } finally {
            db.close()
            context.deleteDatabase("lumina.db")
        }
    }

    private fun createVersionThree(db: SQLiteDatabase) {
        val file = File("schemas/${LuminaDatabase::class.java.name}/3.json")
        val schema = JSONObject(file.readText()).getJSONObject("database")
        val entities = schema.getJSONArray("entities")
        repeat(entities.length()) { i ->
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            fun create(item: JSONObject) {
                db.execSQL(item.getString("createSql").replace("\${TABLE_NAME}", table))
            }
            create(entity)
            entity.optJSONArray("indices")?.let { indices ->
                repeat(indices.length()) { j -> create(indices.getJSONObject(j)) }
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        repeat(setup.length()) { db.execSQL(setup.getString(it)) }
        db.version = schema.getInt("version")
    }
}
