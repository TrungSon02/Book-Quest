package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "habit_program_progress",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id"], unique = true)
    ]
)
data class HabitProgressEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "progress_id")
    val id: Long? = null,

    @ColumnInfo(name = "user_id")
    val userId: Long,

    @ColumnInfo(name = "current_stage")
    val stage: String,

    @ColumnInfo(name = "current_day")
    val day: Int,

    @ColumnInfo(name = "consecutive_missed_days", defaultValue = "0")
    val missedDays: Int = 0,

    val status: String
)