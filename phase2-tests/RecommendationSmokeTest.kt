package com.example.bookquest.recommendation

import java.io.File
import kotlin.math.abs

/** Standalone JVM test runner. Uses synthetic vectors from test_generator.py. */
fun main(args: Array<String>) {
    require(args.size == 1) { "Provide the synthetic fixture path" }
    val file = File(args[0])
    val store = EmbeddingStore.load(file.inputStream())
    val f = RecommendationGenre(1,"Fantasy")
    val s = RecommendationGenre(2,"Science")
    val catalog = listOf(
        RecommendationBook(1,"Zeta Fantasy","A","Dragon quest","B1",listOf(f)),
        RecommendationBook(2,"Alpha Fantasy","B","Magic quest","B1",listOf(f)),
        RecommendationBook(3,"Beta Science","C","Physics experiment","C1",listOf(s)),
        RecommendationBook(4,"Delta Mixed","D","Dragon experiment","B2",listOf(s,f))
    )
    val engine = RecommendationEngine()
    var passed = 0
    fun test(name: String, body: () -> Unit) { body(); passed++; println("PASS: $name") }
    fun RankingResult.ids() = books.map { it.book.id }
    fun close(a: Double?, b: Double) = check(a != null && abs(a-b)<1e-6) { "$a != $b" }
    val fantasy = RecommendationProfile(setOf(1),"B1")
    test("Python to Kotlin format, UTF-8 metadata and dimensions") { store.validateCatalog(catalog); check(store.size == 4); check(store.vector(1)!!.size == 384) }
    test("AI disabled alphabetically, without loading embeddings") { check(engine.rank(catalog,fantasy,false).ids() == listOf(2L,3L,4L,1L)) }
    test("Cold start scoring and deterministic ties") {
        val r=engine.rank(catalog,fantasy,true,store); check(r.ids()==listOf(2L,1L,4L,3L)); close(r.books[0].score,1.0); close(r.books[2].score,.58)
    }
    test("Other user gets a different ranking") { check(engine.rank(catalog,RecommendationProfile(setOf(2),"C1"),true,store).ids().first()==3L) }
    test("History-based semantic score and self exclusion") {
        val r=engine.rank(catalog,fantasy.copy(history=listOf(ReadingSignal(1,ReadingStatus.COMPLETED))),true,store)
        close(r.books.first { it.book.id==2L }.semanticScore,.9); check(r.books.first { it.book.id==1L }.semanticScore==null); close(r.books.first { it.book.id==3L }.semanticScore,0.0)
    }
    test("Duplicate, deleted and want-to-read history ignored") {
        val base=ReadingSignal(1,ReadingStatus.COMPLETED)
        val a=engine.rank(catalog,fantasy.copy(history=listOf(base)),true,store)
        val b=engine.rank(catalog,fantasy.copy(history=listOf(base,ReadingSignal(1,ReadingStatus.READING),ReadingSignal(999,ReadingStatus.COMPLETED),ReadingSignal(3,ReadingStatus.WANT_TO_READ))),true,store)
        check(a==b)
    }
    test("Favorite and completion weighted correctly") {
        val r=engine.rank(catalog,RecommendationProfile(history=listOf(ReadingSignal(1,ReadingStatus.COMPLETED),ReadingSignal(3,ReadingStatus.READING,true))),true,store)
        close(r.books.first { it.book.id==2L }.semanticScore,.42)
    }
    test("No signals sorts alphabetically") { check(engine.rank(catalog,RecommendationProfile(),true,store).mode==RankingMode.ALPHABETICAL) }
    test("No embeddings falls back to alphabetical") { check(engine.rank(catalog,fantasy).mode==RankingMode.FALLBACK) }
    test("Changed metadata and new/deleted book IDs fall back") {
        check(engine.rank(catalog.map { if(it.id==1L) it.copy(description="Edited") else it },fantasy,true,store).mode==RankingMode.FALLBACK)
        check(engine.rank(catalog.dropLast(1),fantasy,true,store).mode==RankingMode.FALLBACK)
    }
    test("Corrupt, truncated and trailing data rejected") {
        val b=file.readBytes(); val bad=b.copyOf(); bad[0]=0
        for (bytes in listOf(bad,b.copyOf(b.size-1),b+byteArrayOf(0))) check(runCatching { EmbeddingStore.load(bytes.inputStream()) }.isFailure)
    }
    test("All books retained, even those already read") { check(engine.rank(catalog,fantasy.copy(history=listOf(ReadingSignal(1,ReadingStatus.COMPLETED))),true,store).ids().toSet()==catalog.map{it.id}.toSet()) }
    test("Empty catalog and missing level handled safely") { check(engine.rank(emptyList(),fantasy).books.isEmpty()); check(engine.rank(catalog,RecommendationProfile(setOf(1),"invalid"),true,store).books.all{it.levelScore==null}) }
    println("$passed Kotlin checks passed")
}
