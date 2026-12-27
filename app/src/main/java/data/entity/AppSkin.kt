package data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "app_skins")
data class AppSkin(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "skin_id") val id: Long?,
    @ColumnInfo(name = "skin_name") val name: String,
    val price: Int,
    @ColumnInfo(name = "preview_image_url") val image: String
)

@Entity(
    tableName = "user_app_skins",
    primaryKeys = ["user_id", "skin_id"],
    foreignKeys = [
        ForeignKey(UserEntity::class, ["user_id"], ["user_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(AppSkin::class, ["skin_id"], ["skin_id"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("skin_id")]
)
data class UserAppSkin(
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "skin_id") val skinId: Long,
    @ColumnInfo(name = "is_active", defaultValue = "0") val active: Boolean = false
)
