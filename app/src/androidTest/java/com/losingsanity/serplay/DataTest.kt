package com.losingsanity.serplay

import android.content.Context
import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.losingsanity.serplay.data.BackupManager
import com.losingsanity.serplay.data.CategoryDraft
import com.losingsanity.serplay.data.Goal
import com.losingsanity.serplay.data.InvalidBackupException
import com.losingsanity.serplay.data.MyDayDatabase
import com.losingsanity.serplay.data.PhotoStore
import com.losingsanity.serplay.data.TrackerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class DataTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: MyDayDatabase
    private lateinit var photos: PhotoStore
    private lateinit var repo: TrackerRepository
    private lateinit var backup: BackupManager
    private val day = LocalDate.of(2026, 2, 28)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, MyDayDatabase::class.java).build()
        photos = PhotoStore(context)
        repo = TrackerRepository(db, photos)
        backup = BackupManager(context, db, photos)
    }

    @After fun tearDown() = db.close()

    private suspend fun tracker(name: String = "test"): Pair<Long, List<Long>> {
        val id = repo.createTracker(name, "⭐", listOf(CategoryDraft(name = "a", color = 0xFF7DB586), CategoryDraft(name = "b", color = 0xFFFF4560)))
        return id to repo.trackerNow(id)!!.categories.map { it.id }
    }

    private suspend fun photo(width: Int = 40, height: Int = 20): String {
        val source = File(context.cacheDir, "source.png")
        source.outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return photos.import(source.toUri())
    }

    @Test fun setDayReturnsPreviousStateForUndo() = runBlocking {
        val (id, c) = tracker()
        assertEquals(emptySet<Long>(), repo.setDay(id, day, setOf(c[0])))
        assertEquals(setOf(c[0]), repo.setDay(id, day, c.toSet()))
        assertEquals(2, repo.entries(id, 2026).first().size)
        assertEquals(c.toSet(), repo.setDay(id, day, setOf(c[0])))
        repo.toggle(id, day, c[1])
        repo.toggle(id, day, c[0])
        assertEquals(setOf(c[1]), repo.day(id, day))
        assertTrue(repo.entries(id, 2025).first().isEmpty())
    }

    @Test fun undoIgnoresDeletedCategory() = runBlocking {
        val (id, c) = tracker()
        repo.deleteCategory(c[0])
        repo.setDay(id, day, c.toSet())
        assertEquals(setOf(c[1]), repo.day(id, day))
    }

    @Test fun deletingTrackerRemovesEverything() = runBlocking {
        val (id, c) = tracker()
        val file = photo()
        repo.setDay(id, day, c.toSet())
        repo.saveNote(id, day, "note", listOf(file))
        repo.saveGoal(Goal(trackerId = id, categoryId = c[0], title = "g", emoji = "", target = 3, year = 2026))
        assertTrue(photos.file(file).isFile)
        repo.deleteTracker(id)
        val dao = db.dao()
        assertTrue(dao.allCategories().isEmpty() && dao.allEntries().isEmpty() && dao.allNotes().isEmpty())
        assertTrue(dao.allPhotos().isEmpty() && dao.allGoals().isEmpty())
        assertFalse(photos.file(file).exists())
    }

    @Test fun editingKeepsEntriesOfRemainingCategories() = runBlocking {
        val (id, c) = tracker()
        repo.setDay(id, day, c.toSet())
        repo.updateTracker(id, "new", "", listOf(CategoryDraft(c[1], "renamed", 1), CategoryDraft(name = "c", color = 2)))
        assertEquals(setOf(c[1]), repo.day(id, day))
        assertEquals(listOf("renamed", "c"), repo.trackerNow(id)!!.categories.map { it.name })
    }

    @Test fun notesAreReplacedAndEmptyOnesRemoved() = runBlocking {
        val (id, _) = tracker()
        val (first, second) = photo() to photo()
        repo.saveNote(id, day, "one", listOf(first))
        repo.saveNote(id, day, "two", listOf(second))
        val note = repo.note(id, day)!!
        assertEquals("two", note.note.text)
        assertEquals(listOf(second), note.photos.map { it.fileName })
        assertFalse(photos.file(first).exists())
        repo.saveNote(id, day, " ", emptyList())
        assertNull(repo.note(id, day))
        assertFalse(photos.file(second).exists())
    }

    @Test fun largePhotosAreScaledDown() = runBlocking {
        val name = photo(5000, 1000)
        val size = android.graphics.BitmapFactory.decodeFile(photos.file(name).path)
        assertEquals(2048, size.width)
        photos.delete(listOf(name))
    }

    @Test fun backupRoundTripRestoresEverything() = runBlocking {
        val (id, c) = tracker("sny ąęł 🌙")
        val file = photo()
        val bytes = photos.file(file).readBytes()
        repo.setDay(id, day, c.toSet())
        repo.saveNote(id, day, "zażółć", listOf(file))
        repo.saveGoal(Goal(trackerId = id, categoryId = c[0], title = "g", emoji = "🏃", target = 3, year = 2026, celebrated = true))
        val zip = ByteArrayOutputStream().also { backup.export(it) }.toByteArray()

        repo.deleteTracker(id)
        tracker("replaced by the import")
        val staged = backup.stage(zip.inputStream())
        assertEquals(1, staged.trackerCount)
        backup.restore(staged)

        assertEquals(listOf("sny ąęł 🌙"), repo.trackers().first().map { it.tracker.name })
        assertEquals(c.toSet(), repo.day(id, day))
        val note = repo.note(id, day)!!
        assertEquals("zażółć", note.note.text)
        val restored = photos.file(note.photos.single().fileName)
        assertTrue(bytes.contentEquals(restored.readBytes()))
        assertTrue(repo.goals(id, 2026).first().single().celebrated)
        repo.deleteTracker(id)
    }

    @Test fun badBackupsAreRejectedAndChangeNothing() = runBlocking {
        val (id, c) = tracker()
        repo.setDay(id, day, setOf(c[0]))
        val good = ByteArrayOutputStream().also { backup.export(it) }.toByteArray()
        val json = ZipInputStream(good.inputStream()).use { it.nextEntry; it.readBytes().decodeToString() }
        val bad = mapOf(
            "not a zip" to "hello".toByteArray(),
            "empty" to ByteArray(0),
            "truncated" to good.copyOf(good.size / 2),
            "path traversal" to zip("data.json" to json, "photos/../../evil.jpg" to "x"),
            "absolute path" to zip("data.json" to json, "/evil.jpg" to "x"),
            "unknown version" to zip("data.json" to json.replace("\"version\":1", "\"version\":9")),
            "orphan entry" to zip("data.json" to json.replace("\"categoryId\":${c[0]}", "\"categoryId\":999")),
            "bad date" to zip("data.json" to json.replace("2026-02-28", "2026-02-30")),
            "fake photo" to zip("data.json" to json, "photos/a.jpg" to "x"),
        )
        bad.forEach { (name, bytes) ->
            val error = runCatching { backup.stage(bytes.inputStream()) }.exceptionOrNull()
            assertTrue("$name gave $error", error is InvalidBackupException)
        }
        assertEquals(setOf(c[0]), repo.day(id, day))
        assertTrue(context.cacheDir.listFiles().orEmpty().none { it.name.startsWith("import-") })
        assertFalse(File(context.filesDir.parentFile, "evil.jpg").exists())
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()
}
