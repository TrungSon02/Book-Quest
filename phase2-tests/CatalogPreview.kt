package com.example.bookquest.recommendation

import java.io.File
import java.util.Base64
import java.util.Locale

/** Interactive local preview with actual catalog metadata, not actual user accounts. */
fun main(args: Array<String>) {
    require(args.size == 2) { "Usage: java -jar preview.jar book_embeddings.bin catalog.tsv" }
    fun decode(s: String) = String(Base64.getDecoder().decode(s), Charsets.UTF_8)
    val catalog = File(args[1]).readLines(Charsets.UTF_8).filter { it.isNotEmpty() }.map { line ->
        val cols = line.split('\t')
        require(cols.size == 6) { "Invalid catalog export" }
        val genres = if (cols[5].isEmpty()) emptyList() else cols[5].split(',').map {
            val parts=it.split(':',limit=2); RecommendationGenre(parts[0].toLong(),decode(parts[1]))
        }
        RecommendationBook(cols[0].toLong(),decode(cols[1]),decode(cols[2]),decode(cols[3]),decode(cols[4]),genres)
    }
    val store = runCatching { EmbeddingStore.load(File(args[0]).inputStream()) }.getOrElse {
        println("Embedding load failed: ${it.message}. Alphabetical fallback will be used."); null
    }
    if (store != null) println("Loaded ${store.size} embeddings; catalog has ${catalog.size} books.")
    val genres = catalog.flatMap { it.genres }.distinctBy { it.id }.sortedBy { it.id }
    fun ids(input: String, available: Set<Long>): Set<Long> {
        if (input.isBlank()) return emptySet()
        val values = input.split(',').map { it.trim().toLongOrNull() ?: error("Enter comma-separated numeric IDs") }.toSet()
        require(available.containsAll(values)) { "Unknown ID(s): ${values - available}" }
        return values
    }
    println("Genres: " + genres.joinToString(" | ") { "${it.id}: ${it.name}" })
    println("Books:")
    catalog.forEach { println("${it.id}: ${it.title} [${it.level}]") }
    val engine = RecommendationEngine()
    while (true) {
        try {
            print("\nPreferred genre IDs (comma separated, blank for none, q to quit): ")
            val raw = readlnOrNull() ?: break
            if (raw.trim().equals("q",true)) break
            val preferred = ids(raw,genres.map { it.id }.toSet())
            print("English level (A1-C2, blank for none): ")
            val level = readlnOrNull()?.trim()?.uppercase(Locale.ROOT) ?: break
            require(level.isEmpty() || level in listOf("A1","A2","B1","B2","C1","C2")) { "Invalid level" }
            print("Completed book IDs (comma separated, blank for new user): ")
            val history = ids(readlnOrNull() ?: break,catalog.map { it.id }.toSet()).map { ReadingSignal(it,ReadingStatus.COMPLETED) }
            print("AI enabled? (Y/n): ")
            val ai = !((readlnOrNull() ?: break).trim().equals("n",true))
            val result = engine.rank(catalog,RecommendationProfile(preferred,level.ifEmpty { null },history),ai,store)
            println("\nMode: ${result.mode}" + (result.reason?.let { " ($it)" } ?: ""))
            fun fmt(v: Double?) = v?.let { String.format(Locale.ROOT,"%.3f",it) } ?: "-"
            result.books.forEachIndexed { i, b ->
                println("${i+1}. ${b.book.title} | score=${fmt(b.score)} | semantic=${fmt(b.semanticScore)} genre=${fmt(b.genreScore)} level=${fmt(b.levelScore)}")
            }
        } catch (e: IllegalArgumentException) { println("Invalid input: ${e.message}") }
          catch (e: IllegalStateException) { println("Invalid input: ${e.message}") }
    }
}
