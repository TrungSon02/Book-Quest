package data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import data.entity.BookWithGenres
import data.entity.GenreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    //FILTER BOOKS
    @Transaction
    @Query(
        """
    SELECT * FROM books
    WHERE
        (
            :searchText = ''
            OR instr(lower(title), lower(:searchText)) > 0
            OR instr(lower(author_name), lower(:searchText)) > 0
        )
    AND
        (
            :level IS NULL
            OR english_level = :level
        )
    AND
        (
            :genreName IS NULL
            OR book_id IN (
                SELECT book_genres.book_id
                FROM book_genres
                INNER JOIN genres ON genres.genre_id = book_genres.genre_id
                WHERE genres.genre_name = :genreName
            )
        )
    ORDER BY title
    """
    )
    fun searchBooks(
        searchText: String,
        level: String?,
        genreName: String?
    ): Flow<List<BookWithGenres>>

    //GET ALL GENRES
    @Query("SELECT genre_name FROM genres ORDER BY genre_name")
    fun getGenreNames(): Flow<List<String>>

    @Query("SELECT * FROM genres ORDER BY genre_name")
    fun getGenres(): Flow<List<GenreEntity>>

    @Query("SELECT * FROM books WHERE book_id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): data.entity.BookEntity?

    @Query("SELECT file_url FROM book_files WHERE book_id = :bookId AND format = 'EPUB' LIMIT 1")
    suspend fun getEpubFileUrl(bookId: Long): String?

    @Query("SELECT * FROM chapters WHERE book_id = :bookId ORDER BY chapter_number ASC")
    suspend fun getChaptersForBook(bookId: Long): List<data.entity.ChapterEntity>

}

