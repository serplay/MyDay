package com.losingsanity.serplay.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupData(
    val version: Int,
    val trackers: List<TrackerDto>,
    val categories: List<CategoryDto>,
    val entries: List<EntryDto>,
    val notes: List<NoteDto>,
    val goals: List<GoalDto>,
)

@Serializable data class TrackerDto(val id: Long, val name: String, val emoji: String, val position: Int, val createdAt: Long)
@Serializable data class CategoryDto(val id: Long, val trackerId: Long, val name: String, val color: Long, val position: Int)
@Serializable data class EntryDto(val trackerId: Long, val date: String, val categoryId: Long)
@Serializable data class NoteDto(val trackerId: Long, val date: String, val text: String, val photos: List<String>)
@Serializable data class GoalDto(
    val trackerId: Long,
    val categoryId: Long,
    val title: String,
    val emoji: String,
    val target: Int,
    val year: Int,
    val celebrated: Boolean,
)

class InvalidBackupException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** A backup that has been fully checked and unpacked, ready to replace the current data. */
class StagedBackup internal constructor(internal val data: BackupData, internal val dir: File) {
    val trackerCount: Int get() = data.trackers.size
    fun discard() { dir.deleteRecursively() }
}

/** ZIP backup: `data.json` plus `photos/<file>`. */
class BackupManager(
    private val context: Context,
    private val db: MyDayDatabase,
    private val photos: PhotoStore,
    private val onChanged: suspend () -> Unit = {},
) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun export(output: OutputStream) = withContext(Dispatchers.IO) {
        val data = db.withTransaction {
            val files = dao.allPhotos().groupBy({ it.noteId }, { it.fileName })
            BackupData(
                version = VERSION,
                trackers = dao.allTrackers().map { TrackerDto(it.id, it.name, it.emoji, it.position, it.createdAt) },
                categories = dao.allCategories().map { CategoryDto(it.id, it.trackerId, it.name, it.color, it.position) },
                entries = dao.allEntries().map { EntryDto(it.trackerId, it.date.toString(), it.categoryId) },
                notes = dao.allNotes().map { note ->
                    // A photo whose file is gone must not make the whole backup unrestorable.
                    val existing = files[note.id].orEmpty().filter { photos.file(it).isFile }
                    NoteDto(note.trackerId, note.date.toString(), note.text, existing)
                },
                goals = dao.allGoals().map {
                    GoalDto(it.trackerId, it.categoryId, it.title, it.emoji, it.target, it.year, it.celebrated)
                },
            )
        }
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(json.encodeToString(BackupData.serializer(), data).toByteArray())
            zip.closeEntry()
            data.notes.flatMap { it.photos }.forEach { name ->
                zip.putNextEntry(ZipEntry(PHOTO_PREFIX + name))
                photos.file(name).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Unpacks and validates a backup without touching current data. */
    suspend fun stage(input: InputStream): StagedBackup = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "import-${UUID.randomUUID()}").apply { mkdirs() }
        try {
            StagedBackup(unpack(input, dir), dir)
        } catch (e: InvalidBackupException) {
            dir.deleteRecursively()
            throw e
        } catch (e: Exception) {
            dir.deleteRecursively()
            throw InvalidBackupException("Unreadable backup", e)
        }
    }

    /** Replaces all current data with the staged backup. On failure the current data is kept. */
    suspend fun restore(backup: StagedBackup) = withContext(Dispatchers.IO) {
        val data = backup.data
        // Fresh names, so restored files never collide with those currently in use.
        val names = data.notes.flatMap { it.photos }.associateWith { photos.newName() }
        try {
            names.forEach { (old, new) -> File(backup.dir, old).copyTo(photos.file(new)) }
            val oldFiles = db.withTransaction {
                val old = dao.allPhotoFiles()
                dao.deleteAllTrackers()
                dao.insertTrackers(data.trackers.map { Tracker(it.id, it.name, it.emoji, it.position, it.createdAt) })
                dao.insertCategories(data.categories.map { Category(it.id, it.trackerId, it.name, it.color, it.position) })
                dao.insertEntries(data.entries.map { Entry(it.trackerId, LocalDate.parse(it.date), it.categoryId) })
                data.notes.forEach { note ->
                    val id = dao.insert(DayNote(trackerId = note.trackerId, date = LocalDate.parse(note.date), text = note.text))
                    dao.insertPhotos(note.photos.map { Photo(noteId = id, fileName = names.getValue(it)) })
                }
                dao.insertGoals(
                    data.goals.map {
                        Goal(0, it.trackerId, it.categoryId, it.title, it.emoji, it.target, it.year, it.celebrated)
                    },
                )
                old
            }
            photos.delete(oldFiles)
        } catch (e: Exception) {
            photos.delete(names.values)
            throw e
        } finally {
            backup.discard()
        }
        onChanged()
    }

    private fun unpack(input: InputStream, dir: File): BackupData {
        var data: BackupData? = null
        val unpacked = mutableSetOf<String>()
        var budget = MAX_TOTAL_BYTES
        ZipInputStream(input.buffered()).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val name = entry.name
                if (name == DATA_ENTRY) {
                    if (data != null) invalid("Duplicate data file")
                    val file = File(dir, DATA_ENTRY)
                    budget -= zip.copyLimited(file, minOf(budget, MAX_JSON_BYTES))
                    data = json.decodeFromString(BackupData.serializer(), file.readText())
                } else {
                    val photo = name.removePrefix(PHOTO_PREFIX)
                    // Only plain file names are accepted, so nothing can be written outside dir.
                    if (!name.startsWith(PHOTO_PREFIX) || !PHOTO_NAME.matches(photo)) invalid("Unexpected file: $name")
                    if (!unpacked.add(photo)) invalid("Duplicate photo")
                    val file = File(dir, photo)
                    budget -= zip.copyLimited(file, budget)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, bounds)
                    if (bounds.outWidth <= 0) invalid("Damaged photo")
                }
            }
        }
        val result = data ?: invalid("Missing data file")
        validate(result, unpacked)
        return result
    }

    private fun validate(data: BackupData, files: Set<String>) {
        if (data.version != VERSION) invalid("Unsupported version ${data.version}")
        val trackers = data.trackers.map { it.id }.toSet()
        if (trackers.size != data.trackers.size || trackers.any { it <= 0 }) invalid("Bad tracker ids")
        val owner = data.categories.associate { it.id to it.trackerId }
        if (owner.size != data.categories.size || owner.keys.any { it <= 0 }) invalid("Bad category ids")
        if (owner.values.any { it !in trackers }) invalid("Category without tracker")
        if (data.entries.any { owner[it.categoryId] != it.trackerId }) invalid("Entry without category")
        if (data.entries.toSet().size != data.entries.size) invalid("Duplicate entry")
        if (data.goals.any { owner[it.categoryId] != it.trackerId || it.target <= 0 }) invalid("Bad goal")
        if (data.notes.any { it.trackerId !in trackers }) invalid("Note without tracker")
        if (data.notes.distinctBy { it.trackerId to it.date }.size != data.notes.size) invalid("Duplicate note")
        (data.entries.map { it.date } + data.notes.map { it.date }).toSet().forEach { LocalDate.parse(it) }
        val used = data.notes.flatMap { it.photos }
        if (used.toSet().size != used.size || !files.containsAll(used)) invalid("Missing photo")
    }

    private fun InputStream.copyLimited(target: File, limit: Long): Long {
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        target.outputStream().use { out ->
            while (true) {
                val read = read(buffer)
                if (read < 0) break
                total += read
                if (total > limit) invalid("Backup too large")
                out.write(buffer, 0, read)
            }
        }
        return total
    }

    private fun invalid(message: String): Nothing = throw InvalidBackupException(message)

    private companion object {
        const val VERSION = 1
        const val DATA_ENTRY = "data.json"
        const val PHOTO_PREFIX = "photos/"
        const val MAX_JSON_BYTES = 64L * 1024 * 1024
        const val MAX_TOTAL_BYTES = 4L * 1024 * 1024 * 1024
        val PHOTO_NAME = Regex("[A-Za-z0-9-]{1,64}\\.jpg")
    }
}
