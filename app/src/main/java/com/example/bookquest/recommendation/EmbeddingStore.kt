package com.example.bookquest.recommendation

import java.io.DataInputStream
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.sqrt

/** Reads the compact, versioned asset produced by generate_embeddings.py. */
class EmbeddingStore private constructor(private val records: Map<Long, Record>) {
    private data class Record(val digest: ByteArray, val vector: FloatArray)

    val size: Int get() = records.size

    // Return a copy so callers cannot corrupt the cached vectors.
    fun vector(bookId: Long): FloatArray? = records[bookId]?.vector?.copyOf()

    /** Exact ID and embedded metadata match, including edits to titles/descriptions/genres. */
    fun validateCatalog(catalog: List<RecommendationBook>) {
        val ids = catalog.map { it.id }.toSet()
        require(ids.size == catalog.size && ids == records.keys) {
            "Embedding catalog IDs differ from the database; regenerate the asset."
        }
        for (book in catalog) {
            val expected = MessageDigest.getInstance("SHA-256").digest(bookText(book).toByteArray(Charsets.UTF_8))
            require(expected.contentEquals(records.getValue(book.id).digest)) {
                "Embedding metadata differs for book ${book.id}; regenerate the asset."
            }
        }
    }

    companion object {
        const val DIMENSION = 384
        const val MODEL = "sentence-transformers/all-MiniLM-L6-v2"
        private const val VERSION = 1
        private const val MAX_BOOKS = 100_000

        private fun compareUtf8(a: String, b: String): Int {
            val aa = a.toByteArray(Charsets.UTF_8)
            val bb = b.toByteArray(Charsets.UTF_8)
            for (i in 0 until minOf(aa.size, bb.size)) {
                val cmp = (aa[i].toInt() and 255).compareTo(bb[i].toInt() and 255)
                if (cmp != 0) return cmp
            }
            return aa.size.compareTo(bb.size)
        }

        fun bookText(book: RecommendationBook): String {
            val names = book.genres.map { it.name }.distinct().sortedWith(Comparator(::compareUtf8))
            val genreText = if (names.isEmpty()) "Unknown" else names.joinToString(", ")
            return "Title: ${book.title}. Author: ${book.author}. Genres: $genreText. Description: ${book.description}"
        }

        /** Consumes and closes the provided stream, including on errors. */
        fun load(input: InputStream): EmbeddingStore = DataInputStream(input.buffered()).use { data ->
            val magic = ByteArray(4).also(data::readFully)
            require(magic.contentEquals(byteArrayOf(66, 81, 69, 77))) { "Invalid embedding magic" }
            require(data.readInt() == VERSION) { "Unsupported embedding format" }
            val modelLength = data.readInt()
            require(modelLength in 1..1024) { "Invalid model identifier length" }
            val model = ByteArray(modelLength).also(data::readFully).toString(Charsets.UTF_8)
            require(model == MODEL) { "Unexpected embedding model: $model" }
            require(data.readInt() == DIMENSION) { "Unexpected embedding dimension" }
            val count = data.readInt()
            require(count in 1..MAX_BOOKS) { "Invalid book count" }
            val records = HashMap<Long, Record>()
            repeat(count) {
                val id = data.readLong()
                require(id > 0 && !records.containsKey(id)) { "Invalid or duplicate book ID" }
                val digest = ByteArray(32).also(data::readFully)
                val vector = FloatArray(DIMENSION) { data.readFloat() }
                require(vector.all { it.isFinite() }) { "Non-finite vector for book $id" }
                val norm = sqrt(vector.sumOf { it.toDouble() * it.toDouble() })
                require(abs(norm - 1.0) <= 0.002) { "Non-unit vector for book $id" }
                records[id] = Record(digest, vector)
            }
            require(data.read() == -1) { "Unexpected trailing data" }
            EmbeddingStore(records)
        }
    }
}
