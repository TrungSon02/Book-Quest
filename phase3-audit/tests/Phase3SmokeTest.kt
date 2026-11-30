package com.example.bookquest.ui.browse

import com.example.bookquest.recommendation.*
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest

private fun syntheticStore(books: List<RecommendationBook>): EmbeddingStore {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        out.writeBytes("BQEM"); out.writeInt(1)
        val model = EmbeddingStore.MODEL.toByteArray(Charsets.UTF_8)
        out.writeInt(model.size); out.write(model)
        out.writeInt(EmbeddingStore.DIMENSION); out.writeInt(books.size)
        for (b in books) {
            out.writeLong(b.id)
            out.write(MessageDigest.getInstance("SHA-256").digest(EmbeddingStore.bookText(b).toByteArray(Charsets.UTF_8)))
            repeat(384) { i -> out.writeFloat(when { i != 0 -> 0f; b.id == 3L -> -1f; else -> 1f }) }
        }
    }
    return EmbeddingStore.load(bytes.toByteArray().inputStream())
}

fun main() {
    val fantasy = RecommendationGenre(1, "Fantasy")
    val science = RecommendationGenre(2, "Science")
    val all = listOf(
        RecommendationBook(1, "Zeta", "A", "Quest", "B1", listOf(fantasy)),
        RecommendationBook(2, "Alpha", "B", "Magic", "B1", listOf(fantasy)),
        RecommendationBook(3, "Beta", "C", "Physics", "C1", listOf(science))
    )
    val store = syntheticStore(all)
    val engine = RecommendationEngine()
    val a = buildProfile("B1", listOf(1,1), emptyList(), emptyList())
    val b = buildProfile("C1", listOf(2), emptyList(), emptyList())
    var passed = 0
    fun test(name: String, f: () -> Unit) { f(); passed++; println("PASS: $name") }
    fun order(rows: List<RecommendationBook>, ids: List<Long>?) = orderVisibleBooks(rows, ids, { it.id }, { it.title }).map { it.id }
    test("Room profile mapping: genre deduplication, status and favorites") {
        val p = buildProfile("B1", listOf(1,1,-1), listOf(LibrarySignal(1,"COMPLETED",true), LibrarySignal(2,"want_to_read",false), LibrarySignal(3,"unknown",false)), listOf(1,1,3))
        check(p.preferredGenreIds == setOf(1L)); check(p.englishLevel == "B1")
        check(p.history == listOf(ReadingSignal(1,ReadingStatus.COMPLETED,true), ReadingSignal(2,ReadingStatus.WANT_TO_READ), ReadingSignal(3,ReadingStatus.UNKNOWN), ReadingSignal(1,ReadingStatus.READING), ReadingSignal(3,ReadingStatus.READING)))
    }
    test("New users get different rankings from Room preferences") {
        check(engine.rank(all,a,true,store).books.first().book.id==2L)
        check(engine.rank(all,b,true,store).books.first().book.id==3L)
    }
    test("History is passed into real Phase 2 ranker; no self similarity") {
        val p=buildProfile("B1", listOf(1), listOf(LibrarySignal(3,"COMPLETED",false)), emptyList())
        val ranked=engine.rank(all,p,true,store)
        check(ranked.books.first{it.book.id==1L}.semanticScore==0.0)
        check(ranked.books.first{it.book.id==3L}.semanticScore==null)
    }
    test("Filtered subset uses full catalog ranking without validating subset") {
        val r=engine.rank(all,a,true,store)
        check(r.mode==RankingMode.PERSONALIZED)
        check(order(listOf(all[2],all[0]), r.books.map{it.book.id}) == listOf(1L,3L))
        check(engine.rank(listOf(all[2],all[0]),a,true,store).mode==RankingMode.FALLBACK)
    }
    test("AI off or fallback: alphabetical, same set") { check(order(all,null)==listOf(2L,3L,1L)); check(order(listOf(all[2],all[0]),null)==listOf(3L,1L)) }
    test("No matches stays empty") { check(order(emptyList(),listOf(1,2,3)).isEmpty()) }
    test("Catalog race: unranked new book is not dropped") { check(order(all,listOf(1,2))==listOf(1L,2L,3L)) }
    test("Missing embedding handled by Phase 2 fallback") { check(engine.rank(all,a,true,null).mode==RankingMode.FALLBACK) }
    println("$passed Phase 3 JVM checks passed")
}
