package com.losingsanity.serplay.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Database(
    entities = [Tracker::class, Category::class, Entry::class, DayNote::class, Photo::class, Goal::class],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class MyDayDatabase : RoomDatabase() {
    abstract fun dao(): MyDayDao
}

@Dao
interface MyDayDao {
    // Trackers and categories
    @Transaction
    @Query("SELECT * FROM Tracker ORDER BY position, id")
    fun observeTrackers(): Flow<List<TrackerRow>>

    @Transaction
    @Query("SELECT * FROM Tracker WHERE id = :id")
    fun observeTracker(id: Long): Flow<TrackerRow?>

    @Transaction
    @Query("SELECT * FROM Tracker WHERE id = :id")
    suspend fun tracker(id: Long): TrackerRow?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM Tracker")
    suspend fun nextTrackerPosition(): Int

    @Insert suspend fun insert(tracker: Tracker): Long
    @Insert suspend fun insert(category: Category): Long
    @Update suspend fun update(tracker: Tracker)
    @Update suspend fun update(category: Category)

    @Query("DELETE FROM Tracker WHERE id = :id")
    suspend fun deleteTracker(id: Long)

    @Query("DELETE FROM Category WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Query("SELECT COUNT(*) FROM Entry WHERE categoryId = :categoryId")
    suspend fun entryCount(categoryId: Long): Int

    // Entries
    @Query("SELECT * FROM Entry WHERE date BETWEEN :from AND :to")
    fun observeEntries(from: LocalDate, to: LocalDate): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE trackerId = :trackerId AND date BETWEEN :from AND :to")
    fun observeEntries(trackerId: Long, from: LocalDate, to: LocalDate): Flow<List<Entry>>

    @Query("SELECT * FROM Entry WHERE trackerId = :trackerId")
    fun observeAllEntries(trackerId: Long): Flow<List<Entry>>

    @Query("SELECT categoryId FROM Entry WHERE trackerId = :trackerId AND date = :date")
    suspend fun categoriesOn(trackerId: Long, date: LocalDate): List<Long>

    @Query("SELECT id FROM Category WHERE trackerId = :trackerId")
    suspend fun categoryIds(trackerId: Long): List<Long>

    @Query("DELETE FROM Entry WHERE trackerId = :trackerId AND date = :date")
    suspend fun clearDay(trackerId: Long, date: LocalDate)

    @Insert suspend fun insertEntries(entries: List<Entry>)

    // Notes and photos
    @Transaction
    @Query("SELECT * FROM DayNote WHERE trackerId = :trackerId ORDER BY date DESC")
    fun observeNotes(trackerId: Long): Flow<List<NoteWithPhotos>>

    @Transaction
    @Query("SELECT * FROM DayNote WHERE trackerId = :trackerId AND date = :date")
    suspend fun note(trackerId: Long, date: LocalDate): NoteWithPhotos?

    @Insert suspend fun insert(note: DayNote): Long
    @Update suspend fun update(note: DayNote)

    @Query("DELETE FROM DayNote WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Insert suspend fun insertPhotos(photos: List<Photo>)

    @Query("DELETE FROM Photo WHERE noteId = :noteId")
    suspend fun deletePhotos(noteId: Long)

    @Query("SELECT p.fileName FROM Photo p JOIN DayNote n ON p.noteId = n.id WHERE n.trackerId = :trackerId")
    suspend fun photoFiles(trackerId: Long): List<String>

    @Query("SELECT fileName FROM Photo")
    suspend fun allPhotoFiles(): List<String>

    // Goals
    @Query("SELECT * FROM Goal WHERE trackerId = :trackerId AND year = :year ORDER BY id")
    fun observeGoals(trackerId: Long, year: Int): Flow<List<Goal>>

    @Insert suspend fun insert(goal: Goal): Long
    @Update suspend fun update(goal: Goal)

    @Query("UPDATE Goal SET celebrated = 1 WHERE id = :id")
    suspend fun markCelebrated(id: Long)

    @Query("DELETE FROM Goal WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    // Backup
    @Query("SELECT * FROM Tracker") suspend fun allTrackers(): List<Tracker>
    @Query("SELECT * FROM Category") suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM Entry") suspend fun allEntries(): List<Entry>
    @Query("SELECT * FROM DayNote") suspend fun allNotes(): List<DayNote>
    @Query("SELECT * FROM Photo") suspend fun allPhotos(): List<Photo>
    @Query("SELECT * FROM Goal") suspend fun allGoals(): List<Goal>

    @Insert suspend fun insertTrackers(items: List<Tracker>)
    @Insert suspend fun insertCategories(items: List<Category>)
    @Insert suspend fun insertNotes(items: List<DayNote>)
    @Insert suspend fun insertGoals(items: List<Goal>)

    @Query("DELETE FROM Tracker") suspend fun deleteAllTrackers()
}
