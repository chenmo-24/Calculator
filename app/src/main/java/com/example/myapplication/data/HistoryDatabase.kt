package com.example.myapplication.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "calculations")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expression: String,
    val result: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM calculations ORDER BY id DESC LIMIT 100")
    fun observeAll(): Flow<List<HistoryEntry>>

    @Insert suspend fun insert(entry: HistoryEntry)

    @Query("DELETE FROM calculations WHERE id NOT IN (SELECT id FROM calculations ORDER BY id DESC LIMIT 100)")
    suspend fun trim()

    @Transaction suspend fun insertAndTrim(entry: HistoryEntry) { insert(entry); trim() }

    @Query("DELETE FROM calculations WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM calculations") suspend fun clear()
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = true)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile private var instance: HistoryDatabase? = null
        fun get(context: Context): HistoryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,
                HistoryDatabase::class.java, "calculator-history.db").build().also { instance = it }
        }
    }
}
