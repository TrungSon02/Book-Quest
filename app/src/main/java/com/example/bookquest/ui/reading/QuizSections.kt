package com.example.bookquest.ui.reading

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

internal data class BookSection(val title: String, val text: String, val eligible: Boolean)

internal object QuizSections {
    private val excluded = setOf("toc", "contents", "table of contents", "copyright",
        "copyright page", "preface", "foreword", "mục lục", "bản quyền", "lời nói đầu", "lời tựa")
    private val semanticTypes = setOf("toc", "copyright-page", "preface", "foreword")
    private val tocLabels = setOf("toc", "contents", "table of contents", "mục lục")

    private fun isTocLabel(label: String) = label.trim().lowercase() in tocLabels

    private fun isInternalLink(link: Element): Boolean {
        val href = link.attr("href").trim()
        return href.isNotEmpty() && !href.startsWith("//") &&
            !Regex("^[a-z][a-z0-9+.-]*:", RegexOption.IGNORE_CASE).containsMatchIn(href)
    }

    private fun hasInternalLinks(element: Element) = element.select("a[href]").any(::isInternalLink)

    // Some EPUBs use a numbered file containing only links, without a TOC label or guide entry.
    private fun isLinkOnlyIndex(body: Element): Boolean {
        val links = body.select("a[href]")
        if (links.size < 2 || !links.all(::isInternalLink)) return false
        val copy = body.clone()
        copy.select("a[href]").remove()
        return copy.text().isBlank()
    }

    private fun tocTextNodes(body: Element, fragment: String?, document: Boolean): Set<TextNode> {
        val starts = mutableSetOf<Element>()
        if (document || isLinkOnlyIndex(body)) return body.select("*").flatMap { element ->
            element.textNodes()
        }.toSet()
        fragment?.let { body.getElementById(it) }?.let { starts += it }
        // Some EPUBs format a TOC label with p/span rather than a heading or nav.
        for (label in body.select("h1,h2,h3,p")) {
            if (!isTocLabel(label.text())) continue
            val following = label.nextElementSibling()
            if (following != null && hasInternalLinks(following)) starts += label
        }
        val nodes = mutableSetOf<TextNode>()
        var active = false
        fun visit(node: Node) {
            if (node is TextNode) {
                if (active) nodes += node
                return
            }
            if (node !is Element) return
            val label = node.text()
            if (node in starts) {
                active = true
            } else if (active && node.isBlock && label.isNotBlank()) {
                val types = (node.attr("epub:type") + " " + node.attr("role"))
                    .lowercase().split(Regex("\\s+")).map { it.removePrefix("doc-") }
                val chapter = types.any { it in setOf("chapter", "bodymatter", "prologue") }
                val boundaryTags = if (document) setOf("h1", "h2", "h3") else setOf("p", "h1", "h2", "h3")
                val prose = node.normalName() in boundaryTags &&
                    !isTocLabel(label) && !hasInternalLinks(node)
                if (chapter || prose) active = false
            }
            node.childNodes().forEach(::visit)
        }
        visit(body)
        return nodes
    }
    private fun excludedLabel(label: String): Boolean {
        val normalized = label.lowercase().replace(Regex("[_\\-\\d]+"), " ").trim()
            .replace(Regex("\\s+"), " ")
        return normalized in excluded || Regex("^(preface|foreword) (to|by) .+").matches(normalized)
    }

    /** Split at structural boundaries while the EPUB markup is still available. */
    fun read(
        html: String,
        path: String,
        tocTitle: String?,
        splitAtHeadings: Boolean,
        tocFragment: String? = null,
        tocDocument: Boolean = false
    ): List<BookSection> {
        val body = Jsoup.parse(html).body()
        body.select("script,style,svg").remove()
        val tocNodes = tocTextNodes(body, tocFragment, tocDocument)
        val firstHeading = body.selectFirst("h1,h2,h3")?.text().orEmpty()
        val fileLabel = path.substringAfterLast('/').substringBeforeLast('.')
        val title = tocTitle?.takeIf { it.isNotBlank() } ?: firstHeading.take(90)
        val fileExcluded = tocDocument || excludedLabel(fileLabel) ||
            (tocFragment == null && !tocDocument && excludedLabel(tocTitle.orEmpty()))
        val groups = mutableListOf<BookSection>()
        val text = StringBuilder()
        var heading = title
        var headingExcluded = false
        var fileHint = fileExcluded
        var headingDepth = 7
        var currentEligible = false

        fun flush() {
            val clean = text.lines().map { it.replace(Regex("[\\s\\u00a0]+"), " ").trim() }
                .joinToString("\n").replace(Regex("\\n{3,}"), "\n\n").trim()
            if (clean.isNotEmpty()) groups += BookSection(heading, clean, currentEligible)
            text.clear()
        }

        fun visit(node: Node, structural: Boolean?) {
            if (node is TextNode) {
                val eligible = structural != false && !headingExcluded && !tocDocument && node !in tocNodes &&
                    (structural == true || !fileHint)
                if (eligible != currentEligible && node.isBlank) return
                if (eligible != currentEligible) flush()
                currentEligible = eligible
                text.append(node.wholeText.replace(Regex("\\s+"), " "))
                return
            }
            if (node !is Element) return
            val tag = node.normalName()
            val types = (node.attr("epub:type") + " " + node.attr("role"))
                .lowercase().split(Regex("\\s+")).map { it.removePrefix("doc-") }
            val savedHeading = headingExcluded
            val savedDepth = headingDepth
            val savedHint = fileHint
            val local = when {
                structural == false || tag == "nav" -> false
                types.any { it in semanticTypes } -> false
                node.isBlock && types.any { it in setOf("bodymatter", "chapter", "prologue") } -> true
                else -> structural
            }
            val depth = tag.removePrefix("h").toIntOrNull()
            if (tag in setOf("h1", "h2", "h3") && depth != null) {
                val label = node.text()
                val exclude = excludedLabel(label) && !isTocLabel(label)
                if (Regex("^(chapter|part|prologue)\\b", RegexOption.IGNORE_CASE).containsMatchIn(label.trim()))
                    fileHint = false
                if (exclude || depth <= headingDepth) {
                    if (exclude != headingExcluded || splitAtHeadings) flush()
                    headingExcluded = exclude
                    headingDepth = if (exclude) depth else 7
                    if (text.isBlank()) heading = label
                }
            }
            val paragraph = node.isBlock || tag == "br"
            if (paragraph) text.append("\n\n")
            node.childNodes().forEach { visit(it, local) }
            if (paragraph) text.append("\n\n")
            if (local != structural) {
                headingExcluded = savedHeading
                headingDepth = savedDepth
                fileHint = savedHint
            }
        }
        visit(body, null)
        flush()
        return groups
    }
}
