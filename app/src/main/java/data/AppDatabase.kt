package data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import data.dao.BookDao
import data.dao.BookPurchaseDao
import data.dao.ChallengeDao
import data.dao.ReadingDao
import data.dao.ReadingStatisticsDao
import data.dao.UserDao
import data.entity.BookEntity
import data.entity.BookFileEntity
import data.entity.BookGenreCrossRef
import data.entity.ChapterEntity
import data.entity.GenreEntity
import data.entity.ReadingProgressEntity
import data.entity.ReadingSessionEntity
import data.entity.UserBookCrossRef
import data.entity.UserEntity
import data.entity.UserGenreCrossRef
import data.entity.UserLibraryEntity
import data.entity.CoinTransactionEntity
import data.entity.DailyActivityEntity
import data.entity.HabitProgressEntity
import data.entity.DailyChallengeEntity
import data.entity.UserDailyChallengeEntity
import data.dao.PreferenceDao
import data.dao.RewardDao
import data.dao.HabitDao


@Database(
    entities = [
        GenreEntity::class,
        BookEntity::class,
        BookGenreCrossRef::class,
        ChapterEntity::class,
        BookFileEntity::class,
        UserEntity::class,
        UserGenreCrossRef::class,
        UserBookCrossRef::class,
        UserLibraryEntity::class,
        ReadingSessionEntity::class,
        ReadingProgressEntity::class,
        CoinTransactionEntity::class,
        DailyActivityEntity::class,
        HabitProgressEntity::class,
        DailyChallengeEntity::class,
        UserDailyChallengeEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun bookPurchaseDao(): BookPurchaseDao
    abstract fun userDao(): UserDao
    abstract fun readingDao(): ReadingDao
    abstract fun readingStatisticsDao(): ReadingStatisticsDao
    abstract fun preferenceDao(): PreferenceDao
    abstract fun rewardDao(): RewardDao
    abstract fun habitDao(): HabitDao
    abstract fun challengeDao(): ChallengeDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE books ADD COLUMN price INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "bookquest.db"
            )
                .createFromAsset("database/bookquest.db")
                .addMigrations(MIGRATION_8_9)
                .fallbackToDestructiveMigration(true)
                .build()
                .also { instance = it }
        }
    }
}
