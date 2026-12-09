package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// One row for each day the user claimed their reading streak
@Entity(
    tableName = "daily_activity",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "activity_date"], unique = true)
    ]
)
data class DailyActivityEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "activity_id")
    val id: Long? = null,

    @ColumnInfo(name = "user_id")
    val userId: Long,

    // The calendar day, like "2026-12-06"
    @ColumnInfo(name = "activity_date")
    val date: String,
    @ColumnInfo(name = "is_completed", defaultValue = "1") val isCompleted: Boolean = true
)