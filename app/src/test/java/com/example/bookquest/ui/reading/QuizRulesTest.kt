package com.example.bookquest.ui.reading

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class QuizRulesTest {
    @Test fun mixedSectionsAndFallbackNames() {
        val sections = QuizSections.read("""<body epub:type="bodymatter"><section epub:type="preface"><p>Intro</p></section><section epub:type="chapter"><h1>Chapter One</h1><p>Story</p></section></body>""", "book.xhtml", null, false)
        assertFalse(sections.single { "Intro" in it.text }.eligible)
        assertTrue(sections.single { "Story" in it.text }.eligible)
        for (file in listOf("Preface001.xhtml", "03_Copyright.xhtml", "toc.xhtml")) {
            assertFalse(QuizSections.read("<p>Read this</p>", file, null, false).single().eligible)
        }
        assertTrue(QuizSections.read("<h1>Prologue</h1><p>Story</p>", "c.xhtml", null, false).all { it.eligible })
    }

    @Test fun bundledFrontMatterRemainsVisibleAndIneligible() {
        for (name in listOf("08-deep-work.epub", "09-psychology-of-money.epub")) {
            val asset = File("src/main/assets/book_data/$name")
            ZipFile(asset).use { archive ->
                val frontMatter = archive.entries().asSequence().filter {
                    // The replacement Psychology of Money EPUB uses numbered files for its TOC.
                    (name == "09-psychology-of-money.epub" && it.name == "OEBPS/Text/chapter0000_split_003.html") ||
                        Regex("(?i)(preface|copyright|toc)[^/]*\\.x?html$").containsMatchIn(it.name)
                }.toList()
                assertTrue("Missing real fixtures in $name", frontMatter.isNotEmpty())
                frontMatter.forEach { entry ->
                    val html = archive.getInputStream(entry).bufferedReader().use { it.readText() }
                    val sections = QuizSections.read(html, entry.name, null, false)
                    assertTrue("No visible text in $name", sections.isNotEmpty())
                    assertTrue("Front matter sent to quiz in $name / " + entry.name, sections.none { it.eligible })
                }
            }
            val chapters = asset.inputStream().use { EpubBookLoader.parseEpubStream(it) }
            assertTrue("No eligible narrative chapters in $name", chapters.any { it.quizEligible })
        }
        val peterPan = File("src/main/assets/book_data/15-peter-pan.epub").inputStream()
            .use { EpubBookLoader.parseEpubStream(it) }
        val tableOfContents = peterPan.filter { chapter ->
            chapter.pages.any { "Table of Contents" in it }
        }
        assertTrue("Peter Pan TOC must remain visible", tableOfContents.isNotEmpty())
        assertTrue("Peter Pan TOC must not count toward quiz text", tableOfContents.none { it.quizEligible })
        assertTrue(
            "TOC links must remain readable",
            tableOfContents.flatMap { it.pages }.any { "Peter Breaks Through" in it }
        )
        val story = peterPan.firstOrNull { chapter ->
            chapter.pages.any { "ALL CHILDREN, EXCEPT ONE, grow up." in it }
        }
        assertNotNull("Peter Pan's first story chapter must remain readable", story)
        assertTrue("A chapter linked from TOC must remain quiz eligible", story!!.quizEligible)
    }

    @Test fun internalLinksDoNotExcludeAChapterWithProse() {
        val html = """<p><a href="a.html">One</a> <a href="b.html">Two</a></p><p>Story text.</p>"""
        assertTrue(QuizSections.read(html, "chapter.html", null, false).any {
            it.eligible && "Story text." in it.text
        })
    }

    @Test fun earlyNextAndReflowDoNotInflateWordCount() {
        val calls = mutableListOf<String>()
        val session = ReadingQuizSession(CoroutineScope(Dispatchers.Unconfined)) {
            calls += it
            error("Simulated service failure")
        }
        val text = List(300) { "x" }.joinToString(" ")
        assertFalse(session.enterPage(0, text, 0, 239, true))
        session.beginPair(0, 0, 239, text.take(239))
        assertFalse(session.enterPage(0, text, 200, 429, true))
        session.beginPair(0, 0, 99, text.take(99))
        assertTrue(session.enterPage(0, text, 100, 199, true))
        assertTrue(calls.isEmpty())
        session.beginPair(0, 200, text.length, text.substring(200))
        assertTrue(calls.isEmpty())
        assertTrue(session.enterPage(1, text, 0, text.length, true))
        assertEquals(text.substring(200) + "\n\n" + text, calls.single())
        session.retry()
        assertEquals(calls.first(), calls.last())
    }

    @Test fun opfTocFragmentDoesNotExcludeTheStoryInTheSameFile() {
        val html = """<body>
            <p>Before the contents.</p>
            <div><p id="contents"><span>Table of Contents</span></p>
            <p><a href="#chapter">Peter Breaks Through</a></p>
            <p><a href="#later">Another chapter</a></p>
            <h1 id="chapter">Peter Breaks Through</h1>
            <p>Actual story follows the contents and must count toward questions.</p></div>
            </body>"""
        val chapters = parseFixture(html, "../text/shared%20book.xhtml#contents")
        val toc = chapters.filter { it.pages.any { page -> "Table of Contents" in page } }
        assertEquals(1, toc.size)
        assertFalse(toc.single().quizEligible)
        assertTrue(toc.single().pages.joinToString(" ").contains("Another chapter"))
        assertTrue(chapters.first { it.pages.joinToString(" ").contains("Actual story follows") }.quizEligible)
        assertTrue(chapters.first { it.pages.joinToString(" ").contains("Before the contents.") }.quizEligible)
    }

    @Test fun tocFallbackRequiresALabelAndInternalLinks() {
        val sections = QuizSections.read(
            """<div><p><span>Table of Contents</span></p>
                <p><a href="#chapter">First chapter</a></p>
                <p><a href="next.xhtml">Next chapter</a></p>
                <h1 id="chapter">First chapter</h1>
                <p>The librarian mentioned the Table of Contents during the story.</p></div>""",
            "numbered.xhtml", null, false
        )
        assertFalse(sections.first { "Table of Contents" == it.text.lineSequence().first() }.eligible)
        assertTrue(sections.first { "The librarian mentioned" in it.text }.eligible)
        val ordinary = QuizSections.read(
            "<h1>Introduction</h1><p>The table of contents helped her find a chapter.</p>",
            "ordinary.xhtml", null, false
        )
        assertTrue(ordinary.all { it.eligible })
        val completeToc = QuizSections.read(
            "<body><p>Table of Contents</p><p>Chapter One</p></body>",
            "contents.xhtml", "Table of Contents", false, tocDocument = true
        )
        assertTrue(completeToc.isNotEmpty())
        assertTrue(completeToc.none { it.eligible })
    }

    private fun parseFixture(html: String, tocHref: String): List<ReadingChapter> {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            val entries = mapOf(
                "EPUB/package/content.opf" to """<package><manifest>
                    <item id="shared" href="../text/shared%20book.xhtml" media-type="application/xhtml+xml"/>
                    </manifest><spine><itemref idref="shared"/></spine>
                    <guide><reference type="toc" title="Table of Contents" href="$tocHref"/></guide></package>""",
                "EPUB/text/shared book.xhtml" to html
            )
            entries.forEach { (path, text) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return EpubBookLoader.parseEpubStream(bytes.toByteArray().inputStream())
    }
}
