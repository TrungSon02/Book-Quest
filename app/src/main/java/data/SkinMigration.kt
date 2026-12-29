package data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// v9 builds each introduced a different column. The two v10 builds have
// different Room identities and ship different catalogs, so both need v11.
class SkinMigration private constructor(from: Int) : Migration(from, 11) {
    companion object {
        val supported = arrayOf(SkinMigration(8), SkinMigration(9), SkinMigration(10))
    }

    override fun migrate(db: SupportSQLiteDatabase) {
        fun hasColumn(table: String, column: String) =
            db.query("SELECT * FROM $table LIMIT 0").use { it.getColumnIndex(column) >= 0 }

        if (!hasColumn("users", "streak_savers")) {
            db.execSQL("ALTER TABLE users ADD COLUMN streak_savers INTEGER NOT NULL DEFAULT 0")
        }
        if (!hasColumn("books", "price")) {
            db.execSQL("ALTER TABLE books ADD COLUMN price INTEGER NOT NULL DEFAULT 0")
        }
        addPaidBooksIfMissing(db)
        // Present in the bundled asset, but absent in some Room-created databases.
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS app_skins (
                skin_id INTEGER PRIMARY KEY AUTOINCREMENT,
                skin_name TEXT NOT NULL,
                price INTEGER NOT NULL CHECK(price >= 0),
                preview_image_url TEXT NOT NULL
            )
        """)
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS user_app_skins (
                user_id INTEGER NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
                skin_id INTEGER NOT NULL REFERENCES app_skins(skin_id) ON DELETE CASCADE,
                is_active INTEGER NOT NULL DEFAULT 0 CHECK(is_active IN (0,1)),
                PRIMARY KEY(user_id, skin_id)
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS index_user_app_skins_skin_id ON user_app_skins(skin_id)")
        db.execSQL("""
            INSERT OR IGNORE INTO app_skins(skin_id,skin_name,price,preview_image_url) VALUES
            (1,'Default',0,'skin_default'), (2,'Forest',100,'skin_forest'),
            (3,'Vintage',150,'skin_vintage'), (4,'Sakura',200,'skin_sakura'),
            (5,'Galaxy',300,'skin_galaxy')
        """)
        db.execSQL("""
            INSERT OR IGNORE INTO user_app_skins(user_id,skin_id,is_active)
            SELECT user_id,1,NOT EXISTS (
                SELECT 1 FROM user_app_skins s WHERE s.user_id = users.user_id AND s.is_active = 1
            ) FROM users
        """)
    }
}
