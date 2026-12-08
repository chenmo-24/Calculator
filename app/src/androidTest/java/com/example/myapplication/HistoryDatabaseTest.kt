package com.example.myapplication

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapplication.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryDatabaseTest {
    private lateinit var db: HistoryDatabase
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            HistoryDatabase::class.java).build()
    }
    @After fun close() { db.close() }
    @Test fun insertAndRead() = runBlocking {
        db.historyDao().insertAndTrim(HistoryEntry(expression = "2+3", result = "5"))
        assertEquals("5", db.historyDao().observeAll().first().single().result)
    }
    @Test fun newestFirst() = runBlocking {
        db.historyDao().insertAndTrim(HistoryEntry(expression = "1+1", result = "2"))
        db.historyDao().insertAndTrim(HistoryEntry(expression = "2+2", result = "4"))
        assertEquals(listOf("4", "2"), db.historyDao().observeAll().first().map { it.result })
    }
    @Test fun retainsOnlyOneHundred() = runBlocking {
        repeat(105) { db.historyDao().insertAndTrim(HistoryEntry(expression = "$it", result = "$it")) }
        val entries = db.historyDao().observeAll().first()
        assertEquals(100, entries.size)
        assertEquals("104", entries.first().result)
        assertEquals("5", entries.last().result)
    }
    @Test fun clear() = runBlocking {
        db.historyDao().insertAndTrim(HistoryEntry(expression = "2+3", result = "5"))
        db.historyDao().clear()
        assertTrue(db.historyDao().observeAll().first().isEmpty())
    }
    @Test fun deletesOnlyRequestedIds() = runBlocking {
        val dao = db.historyDao()
        repeat(4) { value -> dao.insertAndTrim(HistoryEntry(expression = "$value", result = "$value")) }
        val entries = dao.observeAll().first()

        dao.deleteByIds(listOf(entries[1].id))
        assertEquals(listOf("3", "1", "0"), dao.observeAll().first().map { it.result })

        dao.deleteByIds(listOf(entries[0].id, entries[3].id))
        assertEquals(listOf("1"), dao.observeAll().first().map { it.result })
    }
}
