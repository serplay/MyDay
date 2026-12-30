package com.losingsanity.serplay.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class CategoryDraft(val id: Long = 0, val name: String, val color: Long)

class TrackerRepository(
    private val db: MyDayDatabase,
    private val photos: PhotoStore,
    /** Called after any change a home screen widget may show. */
    private val onChanged: suspend () -> Unit = {},
) {
    private val dao = db.dao()

    fun trackers(): Flow<List<TrackerRow>> = dao.observeTrackers()
    fun tracker(id: Long): Flow<TrackerRow?> = dao.observeTracker(id)
    suspend fun trackerNow(id: Long): TrackerRow? = dao.tracker(id)

    fun entries(years: IntRange): Flow<List<Entry>> =
        dao.observeEntries(LocalDate.of(years.first, 1, 1), LocalDate.of(years.last, 12, 31))

    fun entries(trackerId: Long, year: Int): Flow<List<Entry>> =
        dao.observeEntries(trackerId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))

    fun allEntries(trackerId: Long): Flow<List<Entry>> = dao.observeAllEntries(trackerId)

    suspend fun createTracker(name: String, emoji: String, categories: List<CategoryDraft>): Long {
        val id = db.withTransaction {
            val trackerId = dao.insert(
                Tracker(
                    name = name,
                    emoji = emoji,
                    position = dao.nextTrackerPosition(),
                    createdAt = System.currentTimeMillis(),
                ),
            )
            categories.forEachIndexed { i, c ->
                dao.insert(Category(trackerId = trackerId, name = c.name, color = c.color, position = i))
            }
            trackerId
        }
        onChanged()
        return id
    }

    /** Saves the edited tracker. Categories missing from [categories] are deleted with their entries. */
    suspend fun updateTracker(id: Long, name: String, emoji: String, categories: List<CategoryDraft>) {
        db.withTransaction {
            val current = dao.tracker(id) ?: return@withTransaction
            dao.update(current.tracker.copy(name = name, emoji = emoji))
            val kept = categories.map { it.id }.toSet()
            current.categories.filter { it.id !in kept }.forEach { dao.deleteCategory(it.id) }
            categories.forEachIndexed { i, c ->
                val row = Category(c.id, id, c.name, c.color, i)
                if (c.id == 0L) dao.insert(row) else dao.update(row)
            }
        }
        onChanged()
    }

    suspend fun addCategory(trackerId: Long, name: String, color: Long) {
        db.withTransaction {
            val next = (dao.tracker(trackerId)?.categories?.maxOfOrNull { it.position } ?: -1) + 1
            dao.insert(Category(trackerId = trackerId, name = name, color = color, position = next))
        }
        onChanged()
    }

    suspend fun updateCategory(category: Category) {
        dao.update(category)
        onChanged()
    }

    suspend fun deleteCategory(id: Long) {
        dao.deleteCategory(id)
        onChanged()
    }

    suspend fun entryCount(categoryId: Long): Int = dao.entryCount(categoryId)

    suspend fun deleteTracker(id: Long) {
        val files = dao.photoFiles(id)
        dao.deleteTracker(id)
        withContext(Dispatchers.IO) { photos.delete(files) }
        onChanged()
    }

    /** Replaces the day's categories and returns the previous ones, so the change can be undone. */
    suspend fun setDay(trackerId: Long, date: LocalDate, categoryIds: Set<Long>): Set<Long> {
        val previous = db.withTransaction {
            val before = dao.categoriesOn(trackerId, date).toSet()
            // Undo may refer to a category that has been deleted since.
            val valid = categoryIds.intersect(dao.categoryIds(trackerId).toSet())
            dao.clearDay(trackerId, date)
            dao.insertEntries(valid.map { Entry(trackerId, date, it) })
            before
        }
        onChanged()
        return previous
    }

    suspend fun day(trackerId: Long, date: LocalDate): Set<Long> = dao.categoriesOn(trackerId, date).toSet()

    /** Adds or removes one category; reads the current state itself, so quick taps never get lost. */
    suspend fun toggle(trackerId: Long, date: LocalDate, categoryId: Long) {
        db.withTransaction {
            val current = dao.categoriesOn(trackerId, date).toSet()
            dao.clearDay(trackerId, date)
            val next = if (categoryId in current) current - categoryId else current + categoryId
            dao.insertEntries(next.map { Entry(trackerId, date, it) })
        }
        onChanged()
    }

    fun notes(trackerId: Long): Flow<List<NoteWithPhotos>> = dao.observeNotes(trackerId)

    suspend fun note(trackerId: Long, date: LocalDate): NoteWithPhotos? = dao.note(trackerId, date)

    /** Saves the note, or removes it when both text and photos are empty. */
    suspend fun saveNote(trackerId: Long, date: LocalDate, text: String, photoFiles: List<String>) {
        val removed = db.withTransaction {
            val existing = dao.note(trackerId, date)
            val oldFiles = existing?.photos.orEmpty().map { it.fileName }
            if (text.isBlank() && photoFiles.isEmpty()) {
                existing?.let { dao.deleteNote(it.note.id) }
            } else {
                val noteId = if (existing == null) {
                    dao.insert(DayNote(trackerId = trackerId, date = date, text = text.trim()))
                } else {
                    dao.update(existing.note.copy(text = text.trim()))
                    dao.deletePhotos(existing.note.id)
                    existing.note.id
                }
                dao.insertPhotos(photoFiles.map { Photo(noteId = noteId, fileName = it) })
            }
            oldFiles - photoFiles.toSet()
        }
        withContext(Dispatchers.IO) { photos.delete(removed) }
    }

    fun goals(trackerId: Long, year: Int): Flow<List<Goal>> = dao.observeGoals(trackerId, year)

    suspend fun saveGoal(goal: Goal) {
        if (goal.id == 0L) dao.insert(goal) else dao.update(goal)
    }

    suspend fun markCelebrated(goalId: Long) = dao.markCelebrated(goalId)

    suspend fun deleteGoal(id: Long) = dao.deleteGoal(id)

    suspend fun cleanUpPhotos() = withContext(Dispatchers.IO) {
        photos.deleteOrphans(dao.allPhotoFiles().toSet())
    }
}
