package com.brusk.ehliyet.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Her sorunun ilerleme istatistiği: kaç kez görüldü, kaç kez yanlış, son sonuç yanlış mı. */
@Entity
data class QuestionStat(
    @PrimaryKey val id: String,
    val seen: Int = 0,
    val wrong: Int = 0,
    val lastWrong: Boolean = false
)

@Dao
interface StatDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(stat: QuestionStat)

    @Query("UPDATE QuestionStat SET seen = seen + 1, wrong = wrong + :w, lastWrong = :lw WHERE id = :id")
    suspend fun bump(id: String, w: Int, lw: Boolean)

    @Query("SELECT id FROM QuestionStat WHERE lastWrong = 1")
    suspend fun wrongIds(): List<String>

    @Query("DELETE FROM QuestionStat")
    suspend fun clear()
}

@Database(entities = [QuestionStat::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun statDao(): StatDao
}

/** İlerleme kaydı için tek giriş noktası (uygulama geneli singleton). */
object Stats {
    @Volatile
    private var db: AppDb? = null

    private fun db(context: Context): AppDb = db ?: synchronized(this) {
        db ?: Room.databaseBuilder(
            context.applicationContext, AppDb::class.java, "ehliyet.db"
        ).build().also { db = it }
    }

    /** Bir soru cevaplandığında çağrılır: görülmeyi ve (yanlışsa) yanlış sayısını işler. */
    suspend fun record(context: Context, questionId: String, correct: Boolean) =
        withContext(Dispatchers.IO) {
            val dao = db(context).statDao()
            dao.insertIfAbsent(QuestionStat(questionId))
            dao.bump(questionId, if (correct) 0 else 1, !correct)
        }

    /** Son denemede YANLIŞ yapılan soru id'leri. */
    suspend fun wrongIds(context: Context): Set<String> =
        withContext(Dispatchers.IO) { db(context).statDao().wrongIds().toSet() }

    suspend fun reset(context: Context) =
        withContext(Dispatchers.IO) { db(context).statDao().clear() }
}
