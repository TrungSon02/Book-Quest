package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class EnglishLevel(val label: String) {
    A1("A1 · Beginner"),
    A2("A2 · Elementary"),
    B1("B1 · Intermediate"),
    B2("B2 · Upper-intermediate"),
    C1("C1 · Advanced"),
    C2("C2 · Proficient")
}

@Entity(
    tableName = "users",
    indices = [
        Index(value = ["email"], unique = true),
        Index(value = ["username"], unique = true)
    ]
)
data class UserEntity(
    @ColumnInfo(name = "streak_savers", defaultValue = "0") val streakSavers: Int = 0,
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "user_id") val id: Long? = null,
    val username: String,
    val email: String,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    @ColumnInfo(name = "english_level") val englishLevel: String,
    val timezone: String = "UTC",
    @ColumnInfo(name = "account_role") val accountRole: String = "learner",
    @ColumnInfo(name = "coin_balance", defaultValue = "0") val coinBalance: Int = 0,
    @ColumnInfo(name = "current_reading_streak", defaultValue = "0") val currentReadingStreak: Int = 0,
    @ColumnInfo(name = "longest_streak", defaultValue = "0") val longestStreak: Int = 0,
    @ColumnInfo(name = "last_day_streak_claimed") val lastDayStreakClaimed: String? = null,
    @ColumnInfo(name = "habit_21d_enabled", defaultValue = "0") val habit21dEnabled: Boolean = false,
    @ColumnInfo(name = "reminder_time", defaultValue = "'17:00'") val reminderTime: String = "17:00",
    @ColumnInfo(name = "created_at", defaultValue = "CURRENT_TIMESTAMP") val createdAt: String = ""

)

@Entity(
    tableName = "user_genres",
    primaryKeys = ["user_id", "genre_id"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = GenreEntity::class,
            parentColumns = ["genre_id"],
            childColumns = ["genre_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["genre_id"])]
)
data class UserGenreCrossRef(
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "genre_id") val genreId: Long
)

@Entity(
    tableName = "user_books",
    primaryKeys = ["user_id", "book_id"],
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
    indices = [Index(value = ["book_id"])]
)
data class UserBookCrossRef(
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "book_id") val bookId: Long
)
