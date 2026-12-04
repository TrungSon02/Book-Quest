package data.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Entity(
    tableName = "user_library",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["book_id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "book_id"], unique = true),
        Index(value = ["book_id"])
    ]
)
data class UserLibraryEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "user_library_id") val id: Long? = null,
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "book_id") val bookId: Long,
    val status: String = "WANT_TO_READ",
    @ColumnInfo(name = "is_favorite", defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(name = "added_at", defaultValue = "CURRENT_TIMESTAMP") val addedAt: String = ""
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["book_id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "book_id"]),
        Index(value = ["book_id"])
    ]
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "session_id") val id: Long? = null,
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "started_at") val startedAt: String,
    @ColumnInfo(name = "ended_at") val endedAt: String? = null,
    @ColumnInfo(name = "duration_seconds", defaultValue = "0") val durationSeconds: Int = 0,
    @ColumnInfo(name = "words_read", defaultValue = "0") val wordsRead: Int = 0,
    @ColumnInfo(name = "start_position") val startPosition: String,
    @ColumnInfo(name = "end_position") val endPosition: String? = null
)

@Entity(
    tableName = "reading_progress",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["book_id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "book_id"], unique = true),
        Index(value = ["book_id"])
    ]
)
data class ReadingProgressEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "progress_id")
    val id: Long? = null,

    @ColumnInfo(name = "user_id")
    val userId: Long,

    @ColumnInfo(name = "book_id")
    val bookId: Long,

    // Position in the list of chapters the reading screen builds from the EPUB
    @ColumnInfo(name = "chapter_index", defaultValue = "0")
    val chapterIndex: Int = 0,

    @ColumnInfo(name = "page_index", defaultValue = "0")
    val pageIndex: Int = 0,

    // Character position in the chapter text, used to find the right page again
    @ColumnInfo(name = "char_offset", defaultValue = "0")
    val charOffset: Int = 0,

    // 100 = normal size, the reading screen allows 70 to 220
    @ColumnInfo(name = "text_scale_percent", defaultValue = "100")
    val textScalePercent: Int = 100,

    @ColumnInfo(name = "progress_percent", defaultValue = "0.0")
    val progressPercent: Double = 0.0,

    // Every new object is stamped with the current time, so saving it
    // also updates the "most recently read" order
    @ColumnInfo(name = "last_read_at", defaultValue = "CURRENT_TIMESTAMP")
    val lastReadAt: String = currentTimestamp()
)

// Same format as SQLite's CURRENT_TIMESTAMP (UTC), so the text sorts correctly by time
fun currentTimestamp(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date())
}

// A saved reading position together with the book it belongs to
data class ReadingProgressWithBook(
    @Embedded val progress: ReadingProgressEntity,
    @Relation(parentColumn = "book_id", entityColumn = "book_id")
    val book: BookEntity
)