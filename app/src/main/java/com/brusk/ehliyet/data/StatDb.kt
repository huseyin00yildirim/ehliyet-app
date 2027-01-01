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

/** Her sorunun ilerleme istatistiği: görülme, yanlış, son sonuç ve favori. */
@Entity
data class QuestionStat(
    @PrimaryKey val id: String,
    val seen: Int = 0,
    val wrong: Int = 0,
    val lastWrong: Boolean = false,
    val favorite: Boolean = false
)

@Dao
interface StatDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(stat: QuestionStat)

    @Query("UPDATE QuestionStat SET seen = seen + 1, wrong = wrong + :w, lastWrong = :lw WHERE id = :id")
    suspend fun bump(id: String, w: Int, lw: Boolean)

    @Query("SELECT id FROM QuestionStat WHERE lastWrong = 1")
    suspend fun wrongIds(): List<String>

    @Query("SELECT id FROM QuestionStat WHERE seen > 0")
    suspend fun solvedIds(): List<String>

    @Query("SELECT id FROM QuestionStat WHERE favorite = 1")
    suspend fun favoriteIds(): List<String>

    @Query("SELECT favorite FROM QuestionStat WHERE id = :id")
    suspend fun isFavorite(id: String): Boolean?

    @Query("UPDATE QuestionStat SET favorite = :fav WHERE id = :id")
    suspend fun setFavorite(id: String, fav: Boolean)

    @Query("DELETE FROM QuestionStat")
    suspend fun clear()
}

@Database(entities = [QuestionStat::class], version = 2, exportSchema = false)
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
        ).fallbackToDestructiveMigration().build().also { db = it }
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

    /** En az bir kez çözülmüş (görülmüş) soru id'leri. */
    suspend fun solvedIds(context: Context): Set<String> =
        withContext(Dispatchers.IO) { db(context).statDao().solvedIds().toSet() }

    /** Favoriye eklenmiş soru id'leri. */
    suspend fun favoriteIds(context: Context): Set<String> =
        withContext(Dispatchers.IO) { db(context).statDao().favoriteIds().toSet() }

    /** Favori durumunu tersine çevirir, yeni durumu döndürür. */
    suspend fun toggleFavorite(context: Context, questionId: String): Boolean =
        withContext(Dispatchers.IO) {
            val dao = db(context).statDao()
            dao.insertIfAbsent(QuestionStat(questionId))
            val now = !(dao.isFavorite(questionId) ?: false)
            dao.setFavorite(questionId, now)
            now
        }

    suspend fun reset(context: Context) =
        withContext(Dispatchers.IO) { db(context).statDao().clear() }
}
