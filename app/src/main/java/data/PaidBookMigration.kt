package data

import androidx.sqlite.db.SupportSQLiteDatabase

// Snapshot of the three paid titles in the v10 master asset. Room only copies
// the asset on first install, so upgrades from the 20-book catalog need these rows.
internal fun addPaidBooksIfMissing(db: SupportSQLiteDatabase) {
    db.query("SELECT COUNT(*) FROM books WHERE book_id BETWEEN 21 AND 23").use {
        if (it.moveToFirst() && it.getInt(0) == 3) return
    }
    db.execSQL("""
        INSERT OR IGNORE INTO books (book_id, author_name, title, description, english_level, word_count, cover_image_url, publication_date, created_at, price) VALUES
        (21, 'Frank Herbert', 'Dune', 'Set on the desert planet Arrakis, young Paul Atreides navigates political betrayal, ecology, and destiny in a landmark science-fiction epic.', 'C1', 213118, 'book_data/covers/21-dune.jpg', '1965-08-01', '2026-12-22 04:50:27', 1000),
        (22, 'Stephen R. Covey', 'The 7 Habits of Highly Effective People', 'A principle-centered guide to personal and professional effectiveness built around seven timeless habits of proactive, purposeful living.', 'B2', 108583, 'book_data/covers/22-the-7-habits-of-highly-effective-people.jpg', '1989-08-15', '2026-12-22 04:50:27', 600),
        (23, 'F. Scott Fitzgerald', 'The Great Gatsby', 'In the glittering Jazz Age of Long Island, Nick Carraway witnesses millionaire Jay Gatsby''s obsessive pursuit of love and the American Dream.', 'B2', 50402, 'book_data/covers/23-the-great-gatsby.jpg', '1925-04-10', '2026-12-22 04:50:27', 500)
    """)
    db.execSQL("""
        INSERT OR IGNORE INTO book_files (file_id, book_id, format, file_url, file_size, uploaded_at) VALUES
        (21, 21, 'EPUB', 'book_data/21-dune.epub', 1936779, '2026-12-22 04:50:27'),
        (22, 22, 'EPUB', 'book_data/22-the-7-habits-of-highly-effective-people.epub', 323916, '2026-12-22 04:50:27'),
        (23, 23, 'EPUB', 'book_data/23-the-great-gatsby.epub', 1079672, '2026-12-22 04:50:27')
    """)
    db.execSQL("""
        INSERT OR IGNORE INTO book_genres (book_id, genre_id) VALUES
        (21, 2),
        (21, 3),
        (21, 4),
        (22, 1),
        (22, 6),
        (23, 2)
    """)
    db.execSQL("""
        INSERT OR IGNORE INTO chapters (chapter_id, book_id, chapter_number, title, word_count, epub_chapter_ref) VALUES
        (61, 21, 1, 'Chapter 1', 4287, 'OEBPS/xhtml/chapter001.xhtml'),
        (62, 21, 2, 'Chapter 2', 3285, 'OEBPS/xhtml/chapter002.xhtml'),
        (63, 21, 3, 'Chapter 3', 2337, 'OEBPS/xhtml/chapter003.xhtml'),
        (64, 22, 1, 'Inside-Out', 12000, 'OEBPS/Text/index_split_000.html'),
        (65, 22, 2, 'Habit 1: Be Proactive', 12000, 'OEBPS/Text/index_split_000.html'),
        (66, 22, 3, 'Habit 2: Begin with the End in Mind', 11824, 'OEBPS/Text/index_split_000.html'),
        (67, 23, 1, 'Chapter I', 6109, 'OEBPS/part0007.xhtml'),
        (68, 23, 2, 'Chapter II', 4453, 'OEBPS/part0008.xhtml'),
        (69, 23, 3, 'Chapter III', 5931, 'OEBPS/part0009.xhtml')
    """)
}
