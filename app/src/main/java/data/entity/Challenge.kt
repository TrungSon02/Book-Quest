package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// One of the daily challenges a user can be given (the 4 rows seeded in the database)
@Entity(tableName = "daily_challenges")
data class DailyChallengeEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "challenge_id")
    val id: Long? = null,

    @ColumnInfo(name = "challenge_name")
    val name: String,

    val description: String,

    // The target: 3 answers, 1 session, 900 seconds or 500 words
    val requirement: Int,

    @ColumnInfo(name = "reward_coins")
    val rewardCoins: Int
)

// The challenge a user was given on one day, and how far they got
@Entity(
    tableName = "user_daily_challenges",
    primaryKeys = ["user_id", "challenge_id", "assigned_date"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DailyChallengeEntity::class,
            parentColumns = ["challenge_id"],
            childColumns = ["challenge_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "assigned_date"], unique = true),
        Index(value = ["challenge_id"])
    ]
)
data class UserDailyChallengeEntity(
    @ColumnInfo(name = "user_id")
    val userId: Long,

    @ColumnInfo(name = "challenge_id")
    val challengeId: Long,

    // The calendar day in the user's timezone, like "2026-12-13"
    @ColumnInfo(name = "assigned_date")
    val assignedDate: String,

    @ColumnInfo(name = "progress", defaultValue = "0")
    val progress: Int = 0,

    @ColumnInfo(name = "is_completed", defaultValue = "0")
    val isCompleted: Boolean = false
)