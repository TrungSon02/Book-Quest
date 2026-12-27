package data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import data.entity.CoinTransactionEntity
import data.entity.UserAppSkin
import kotlinx.coroutines.flow.Flow

data class SkinItem(
    val id: Long,
    val name: String,
    val price: Int,
    val image: String,
    val owned: Boolean,
    val active: Boolean
)

enum class PurchaseResult { UNLOCKED, OWNED, INSUFFICIENT, PRICE_CHANGED }

@Dao
abstract class SkinDao {
    @Query("""
        SELECT s.skin_id AS id, s.skin_name AS name, s.price, s.preview_image_url AS image,
               u.skin_id IS NOT NULL AS owned, COALESCE(u.is_active,0) AS active
        FROM app_skins s LEFT JOIN user_app_skins u
        ON s.skin_id = u.skin_id AND u.user_id = :user
        ORDER BY s.skin_id
    """)
    abstract fun observeSkins(user: Long): Flow<List<SkinItem>>

    @Query("""
        SELECT s.preview_image_url FROM user_app_skins u JOIN app_skins s ON s.skin_id = u.skin_id
        WHERE u.user_id = :user AND u.is_active = 1 LIMIT 1
    """)
    abstract fun observeActive(user: Long): Flow<String?>

    @Query("""
        INSERT OR IGNORE INTO user_app_skins(user_id,skin_id,is_active)
        SELECT :user,skin_id,NOT EXISTS (
            SELECT 1 FROM user_app_skins WHERE user_id = :user AND is_active = 1
        ) FROM app_skins WHERE skin_id = 1
    """)
    abstract suspend fun ensureDefault(user: Long)

    @Query("SELECT * FROM app_skins WHERE skin_id = :skin")
    protected abstract suspend fun find(skin: Long): data.entity.AppSkin?

    @Query("SELECT EXISTS(SELECT 1 FROM user_app_skins WHERE user_id = :user AND skin_id = :skin)")
    protected abstract suspend fun owns(user: Long, skin: Long): Boolean

    @Query("UPDATE users SET coin_balance = coin_balance - :price WHERE user_id = :user AND coin_balance >= :price")
    protected abstract suspend fun debit(user: Long, price: Int): Int

    @Insert
    protected abstract suspend fun unlock(row: UserAppSkin)

    @Insert
    protected abstract suspend fun record(entry: CoinTransactionEntity)

    @Transaction
    open suspend fun purchase(user: Long, skin: Long, quotedPrice: Int): PurchaseResult {
        if (owns(user, skin)) return PurchaseResult.OWNED
        val item = checkNotNull(find(skin))
        if (item.price != quotedPrice) return PurchaseResult.PRICE_CHANGED
        require(item.price > 0)
        if (debit(user, item.price) != 1) return PurchaseResult.INSUFFICIENT
        unlock(UserAppSkin(user, skin))
        record(CoinTransactionEntity(userId = user, amount = -item.price, description = "App skin: ${item.name}"))
        return PurchaseResult.UNLOCKED
    }

    @Query("UPDATE user_app_skins SET is_active = (skin_id = :skin) WHERE user_id = :user")
    protected abstract suspend fun selectOnly(user: Long, skin: Long): Int

    @Transaction
    open suspend fun equip(user: Long, skin: Long) {
        check(owns(user, skin))
        check(selectOnly(user, skin) > 0)
    }
}
