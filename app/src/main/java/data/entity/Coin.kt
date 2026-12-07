package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "coin_transactions",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["user_id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id", "transaction_at"])
    ]
)
data class CoinTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "transaction_id")
    val id: Long? = null,

    @ColumnInfo(name = "user_id")
    val userId: Long,

    // Positive = earned, negative = spent
    val amount: Int,

    val description: String,

    @ColumnInfo(name = "transaction_at", defaultValue = "CURRENT_TIMESTAMP")
    val transactionAt: String = currentTimestamp()
)