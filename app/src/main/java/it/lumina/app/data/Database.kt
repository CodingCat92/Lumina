package it.lumina.app.data

import androidx.room.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

@Serializable @Entity(tableName="profiles")
data class ProfileRow(@PrimaryKey val id: String, val name: String, val guardian: String, val guardianName: String, val settings: String)
@Serializable @Entity(tableName="adventures")
data class AdventureRow(@PrimaryKey val id: String, val title: String, val draft: String, val archived: Boolean = false, val trashedAt: Long? = null)
@Serializable @Entity(tableName="versions", foreignKeys=[ForeignKey(entity=AdventureRow::class,parentColumns=["id"],childColumns=["adventureId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("adventureId"),Index(value=["adventureId","number"],unique=true)])
data class VersionRow(@PrimaryKey val id: String, val adventureId: String, val number: Int, val content: String, val publishedAt: Long)
@Serializable @Entity(tableName="assignments",primaryKeys=["profileId","adventureId"],foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=VersionRow::class,parentColumns=["id"],childColumns=["versionId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("versionId"),Index("adventureId")])
data class AssignmentRow(val profileId: String,val adventureId: String,val versionId: String)
@Serializable @Entity(tableName="sessions",foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=VersionRow::class,parentColumns=["id"],childColumns=["versionId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("profileId"),Index("versionId")])
data class SessionRow(@PrimaryKey val id: String,val profileId: String,val versionId: String,val unitId: String,val activityIds: String,val cursor: Int=0,val help: Int=0,val elapsedMs: Long=0,val response: String="[]",val submitted: Boolean=false,val feedback: String="",val correct: Boolean?=null,val done: Boolean=false,val reviewKey: String?=null,val duel:String?=null)
@Serializable @Entity(tableName="attempts",foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=VersionRow::class,parentColumns=["id"],childColumns=["versionId"],onDelete=ForeignKey.RESTRICT),ForeignKey(entity=SessionRow::class,parentColumns=["id"],childColumns=["sessionId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId"),Index("versionId"),Index("sessionId"),Index(value=["sessionId","cursor"])])
data class AttemptRow(@PrimaryKey val id: String,val profileId: String,val versionId: String,val sessionId: String,val cursor: Int,val unitId: String,val activityId: String,val concepts: String,val response: String,val correct: Boolean?,val help: Int,val elapsedMs: Long,val at: Long)
@Serializable @Entity(tableName="rewards",primaryKeys=["profileId","eventKey"],foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId")])
data class RewardRow(val profileId: String,val eventKey: String,val intelligence: Int=0,val effort: Int=0,val concentration: Int=0,val growth: Int=0,val crystals: Int=0,val at: Long)
@Serializable @Entity(tableName="progress",primaryKeys=["profileId","versionId","unitId"],foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=VersionRow::class,parentColumns=["id"],childColumns=["versionId"],onDelete=ForeignKey.RESTRICT)],indices=[Index("profileId"),Index("versionId")])
data class ProgressRow(val profileId: String,val versionId: String,val unitId: String,val completed: Boolean,val at: Long)
@Serializable @Entity(tableName="reviews",primaryKeys=["profileId","conceptId"],foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId")])
data class ReviewRow(val profileId: String,val conceptId: String,val intervalIndex: Int,val due: Long)
@Serializable @Entity(tableName="journal",foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId")])
data class JournalRow(@PrimaryKey val id: String,val profileId: String,val title: String,val text: String,val at: Long)
@Serializable @Entity(tableName="unlocks",primaryKeys=["profileId","key"],foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId")])
data class UnlockRow(val profileId: String,val key: String,val at: Long)

@Entity(tableName="games",foreignKeys=[ForeignKey(entity=ProfileRow::class,parentColumns=["id"],childColumns=["profileId"],onDelete=ForeignKey.CASCADE)],indices=[Index("profileId",unique=true)])
data class GameRow(@PrimaryKey val id:String,val profileId:String,val state:String)

@Serializable @Entity(tableName="pictures")
data class PictureRow(@PrimaryKey val id:String, val title:String, val encoded:String)
data class PictureLabel(val id:String, val title:String)

@Dao interface LuminaDao {
    @Query("SELECT id, title FROM pictures ORDER BY title COLLATE NOCASE")
    fun pictureLabels(): Flow<List<PictureLabel>>
    @Query("SELECT * FROM pictures WHERE id=:id") suspend fun picture(id:String):PictureRow?
    @Query("SELECT * FROM pictures") suspend fun pictures():List<PictureRow>
    @Query("SELECT COALESCE(SUM(length(encoded)),0) FROM pictures") suspend fun pictureBackupSize():Long
    @Query("SELECT id FROM pictures") suspend fun pictureIds():List<String>
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun addPicture(row:PictureRow):Long
    @Query("UPDATE pictures SET title=:title WHERE id=:id") suspend fun renamePicture(id:String,title:String)
    @Query("DELETE FROM pictures WHERE id=:id") suspend fun deletePicture(id:String)

    // All callers, including backup and export, see the original JSON. Compression stays in Room.
    fun adventuresFlow() = storedAdventuresFlow().map { rows -> rows.map { it.unpacked() } }.flowOn(Dispatchers.Default)
    fun versionsFlow() = storedVersionsFlow().map { rows -> rows.map { it.unpacked() } }.flowOn(Dispatchers.Default)
    suspend fun adventures() = storedAdventures().map { it.unpacked() }
    suspend fun versions() = storedVersions().map { it.unpacked() }
    suspend fun adventure(id: String) = storedAdventure(id)?.unpacked()
    suspend fun version(id: String) = storedVersion(id)?.unpacked()
    suspend fun adventure(row: AdventureRow) = storedAdventure(row.copy(draft = packCourse(row.draft, row.title)))
    suspend fun version(row: VersionRow) = storedVersion(row.copy(content = packCourse(row.content)))
    @Query("SELECT * FROM games") fun gamesFlow():Flow<List<GameRow>>
    @Query("SELECT * FROM games WHERE id=:id") suspend fun game(id:String):GameRow?
    @Query("SELECT * FROM games WHERE profileId=:profileId") suspend fun gameForProfile(profileId:String):GameRow?
    @Upsert suspend fun game(row:GameRow)
    @Query("DELETE FROM games WHERE id=:id") suspend fun deleteGame(id:String)

    @Query("SELECT * FROM profiles ORDER BY name") fun profilesFlow(): Flow<List<ProfileRow>>
    @Query("SELECT * FROM adventures ORDER BY title") fun storedAdventuresFlow(): Flow<List<AdventureRow>>
    @Query("SELECT * FROM attempts ORDER BY at") fun attemptsFlow(): Flow<List<AttemptRow>>
    @Query("SELECT * FROM rewards") fun rewardsFlow(): Flow<List<RewardRow>>
    @Query("SELECT * FROM progress") fun progressFlow(): Flow<List<ProgressRow>>
    @Query("SELECT * FROM assignments") fun assignmentsFlow(): Flow<List<AssignmentRow>>
    @Query("SELECT * FROM versions") fun storedVersionsFlow(): Flow<List<VersionRow>>
    @Query("SELECT * FROM sessions WHERE done=0 AND (reviewKey IS NULL OR reviewKey NOT LIKE 'game:%')") fun sessionsFlow(): Flow<List<SessionRow>>
    @Query("SELECT * FROM reviews") fun reviewsFlow(): Flow<List<ReviewRow>>
    @Query("SELECT * FROM journal ORDER BY at DESC") fun journalFlow(): Flow<List<JournalRow>>
    @Query("SELECT * FROM unlocks") fun unlocksFlow(): Flow<List<UnlockRow>>
    @Query("SELECT * FROM profiles") suspend fun profiles(): List<ProfileRow>
    @Query("SELECT * FROM adventures") suspend fun storedAdventures(): List<AdventureRow>
    @Query("SELECT * FROM versions") suspend fun storedVersions(): List<VersionRow>
    @Query("SELECT * FROM assignments") suspend fun assignments(): List<AssignmentRow>
    @Query("SELECT * FROM attempts ORDER BY at") suspend fun attempts(): List<AttemptRow>
    @Query("""SELECT t.* FROM attempts t JOIN versions v ON v.id=t.versionId
              JOIN adventures a ON a.id=v.adventureId
              WHERE t.profileId=:profileId AND a.trashedAt IS NULL ORDER BY t.at""")
    suspend fun visibleAttempts(profileId:String):List<AttemptRow>
    @Query("SELECT * FROM rewards") suspend fun rewards(): List<RewardRow>
    @Query("SELECT * FROM progress") suspend fun progress(): List<ProgressRow>
    @Query("SELECT * FROM reviews") suspend fun reviews(): List<ReviewRow>
    @Query("SELECT * FROM sessions") suspend fun sessions(): List<SessionRow>
    @Query("SELECT * FROM journal") suspend fun journal(): List<JournalRow>
    @Query("SELECT * FROM unlocks") suspend fun unlocks(): List<UnlockRow>
    @Query("SELECT * FROM sessions WHERE id=:id") fun observeSession(id:String):Flow<SessionRow?>
    @Query("SELECT * FROM sessions WHERE id=:id") suspend fun session(id:String): SessionRow?
    @Query("SELECT * FROM versions WHERE id=:id") suspend fun storedVersion(id:String): VersionRow?
    @Query("SELECT * FROM adventures WHERE id=:id") suspend fun storedAdventure(id:String): AdventureRow?
    @Upsert suspend fun profile(row:ProfileRow)
    @Upsert suspend fun storedAdventure(row:AdventureRow)
    @Insert suspend fun storedVersion(row:VersionRow)
    @Upsert suspend fun assignment(row:AssignmentRow)
    @Upsert suspend fun session(row:SessionRow)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun attempt(row:AttemptRow): Long
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun reward(row:RewardRow): Long
    @Upsert suspend fun progress(row:ProgressRow)
    @Upsert suspend fun review(row:ReviewRow)
    @Upsert suspend fun journal(row:JournalRow)
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun unlock(row:UnlockRow): Long
    @Query("DELETE FROM sessions WHERE profileId=:profileId AND versionId IN (SELECT id FROM versions WHERE adventureId=:adventureId)") suspend fun clearCourseSessions(profileId:String,adventureId:String)
    @Query("DELETE FROM progress WHERE profileId=:profileId AND versionId IN (SELECT id FROM versions WHERE adventureId=:adventureId)") suspend fun clearCourseProgress(profileId:String,adventureId:String)
    @Query("DELETE FROM reviews WHERE profileId=:profileId AND conceptId IN (:conceptIds)") suspend fun clearReviews(profileId:String,conceptIds:List<String>)
    @Query("DELETE FROM assignments WHERE adventureId=:id") suspend fun deleteAssignments(id:String)
    @Query("DELETE FROM versions WHERE adventureId=:id") suspend fun deleteVersions(id:String)
    @Query("UPDATE adventures SET trashedAt=:at WHERE id=:id AND trashedAt IS NULL")
    suspend fun moveToTrash(id:String,at:Long):Int
    @Query("UPDATE adventures SET trashedAt=NULL WHERE id=:id AND trashedAt IS NOT NULL")
    suspend fun restoreFromTrash(id:String):Int
    @Query("SELECT EXISTS(SELECT 1 FROM versions v JOIN adventures a ON a.id=v.adventureId WHERE v.id=:id AND a.trashedAt IS NULL)")
    suspend fun versionAvailable(id:String):Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM adventures WHERE id=:id AND trashedAt IS NOT NULL)")
    suspend fun inTrash(id:String):Boolean
    @Query("DELETE FROM adventures WHERE id=:id AND trashedAt IS NOT NULL") suspend fun deleteAdventure(id:String):Int
    @Query("DELETE FROM assignments WHERE profileId=:profileId AND adventureId=:adventureId") suspend fun unassign(profileId:String,adventureId:String)
    @Query("DELETE FROM profiles WHERE id=:id") suspend fun deleteProfile(id:String)
    @Query("DELETE FROM journal WHERE id=:id AND profileId=:profileId") suspend fun deleteNote(id:String,profileId:String)
}
@Database(entities=[ProfileRow::class,AdventureRow::class,VersionRow::class,AssignmentRow::class,SessionRow::class,AttemptRow::class,RewardRow::class,ProgressRow::class,ReviewRow::class,JournalRow::class,UnlockRow::class,GameRow::class,PictureRow::class],version=4,exportSchema=true)
abstract class LuminaDatabase : RoomDatabase() { abstract fun dao(): LuminaDao }

/** Retain every retry; submission remains serialized and idempotent while submitted=true. */
val MIGRATION_1_2 = object : androidx.room.migration.Migration(1,2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS games (id TEXT NOT NULL, profileId TEXT NOT NULL, state TEXT NOT NULL, PRIMARY KEY(id), FOREIGN KEY(profileId) REFERENCES profiles(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_games_profileId ON games(profileId)")
        db.execSQL("DROP INDEX IF EXISTS index_attempts_sessionId_cursor")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_attempts_sessionId_cursor ON attempts(sessionId,cursor)")
    }
}

/** A nullable deletion date leaves all existing drafts, published and archived courses intact. */
val MIGRATION_2_3 = object : androidx.room.migration.Migration(2,3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE adventures ADD COLUMN trashedAt INTEGER")
    }
}

/** Immutable image bytes are stored once, outside draft and version JSON and their snapshot flows. */
val MIGRATION_3_4 = object : androidx.room.migration.Migration(3,4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN duel TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS pictures (id TEXT NOT NULL, title TEXT NOT NULL, encoded TEXT NOT NULL, PRIMARY KEY(id))")
    }
}
