package com.losingsanity.serplay.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter
import java.time.LocalDate

@Entity
data class Tracker(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val position: Int,
    val createdAt: Long,
)

@Entity(
    foreignKeys = [ForeignKey(Tracker::class, ["id"], ["trackerId"], onDelete = CASCADE)],
    indices = [Index("trackerId")],
)
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackerId: Long,
    val name: String,
    /** ARGB, e.g. 0xFF7DB586. */
    val color: Long,
    val position: Int,
)

/** One category on one day. Several rows for the same day mean a split cell. */
@Entity(
    primaryKeys = ["trackerId", "date", "categoryId"],
    foreignKeys = [
        ForeignKey(Tracker::class, ["id"], ["trackerId"], onDelete = CASCADE),
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = CASCADE),
    ],
    indices = [Index("categoryId"), Index("date")],
)
data class Entry(val trackerId: Long, val date: LocalDate, val categoryId: Long)

@Entity(
    foreignKeys = [ForeignKey(Tracker::class, ["id"], ["trackerId"], onDelete = CASCADE)],
    indices = [Index("trackerId", "date", unique = true)],
)
data class DayNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackerId: Long,
    val date: LocalDate,
    val text: String,
)

@Entity(
    foreignKeys = [ForeignKey(DayNote::class, ["id"], ["noteId"], onDelete = CASCADE)],
    indices = [Index("noteId")],
)
data class Photo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val fileName: String,
)

@Entity(
    foreignKeys = [
        ForeignKey(Tracker::class, ["id"], ["trackerId"], onDelete = CASCADE),
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = CASCADE),
    ],
    indices = [Index("trackerId"), Index("categoryId")],
)
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackerId: Long,
    val categoryId: Long,
    val title: String,
    val emoji: String,
    val target: Int,
    val year: Int,
    /** True once the confetti for this goal has been shown. */
    val celebrated: Boolean = false,
)

data class TrackerRow(
    @Embedded val tracker: Tracker,
    @Relation(parentColumn = "id", entityColumn = "trackerId") val unsorted: List<Category>,
) {
    val categories: List<Category> get() = unsorted.sortedWith(compareBy({ it.position }, { it.id }))
}

data class NoteWithPhotos(
    @Embedded val note: DayNote,
    @Relation(parentColumn = "id", entityColumn = "noteId") val photos: List<Photo>,
)

class Converters {
    @TypeConverter fun toEpochDay(date: LocalDate): Long = date.toEpochDay()
    @TypeConverter fun fromEpochDay(day: Long): LocalDate = LocalDate.ofEpochDay(day)
}
