package moe.hoshikuze.reader.core.parser.html
import moe.hoshikuze.reader.core.model.BookParagraphStyle
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.FootnoteBody
import moe.hoshikuze.reader.core.model.FootnoteRef
import moe.hoshikuze.reader.core.model.InlineImage
import moe.hoshikuze.reader.core.model.LinkTarget
import moe.hoshikuze.reader.core.model.RubyAnnotation
import moe.hoshikuze.reader.core.model.TextColorSpan
import moe.hoshikuze.reader.core.model.TextLink
import moe.hoshikuze.reader.core.model.textOrNull
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
private val blockDisplay = Regex("(?i)(?:^|;)\\s*display\\s*:\\s*block\\b")
internal fun hasBlockDisplay(declarations: String): Boolean = blockDisplay.containsMatchIn(declarations)
internal interface BookLayout {
    fun paragraphStyle(node: Element): BookParagraphStyle?
    fun rubyFontScale(rt: Element): Float
    fun textColor(node: Element): Int? = null
    fun isHidden(node: Element): Boolean = false
}
data class FootnoteCandidate(
    val noteId: String,
    val fallbackTarget: LinkTarget? = null,
)
class HtmlToElements(
    private val keepImages: Boolean = false,
    private val keepBlocks: Boolean = keepImages,
    private val resolveImage: ((Element) -> String?)? = null,
    private val keepInlineImages: Boolean = false,
    private val blockImages: Set<Element> = emptySet(),
    private val preserveLineBreaks: Boolean = false,
    private val resolveLink: ((Element) -> LinkTarget?)? = null,
    private val resolveFootnote: ((Element) -> FootnoteCandidate?)? = null,
    private val omittedFootnotes: Set<Element> = emptySet(),
    private val chapterFootnotes: Map<String, FootnoteBody> = emptyMap(),
) {
    fun convert(body: Element, anchors: MutableMap<String, Int>? = null): List<ContentElement> =
        convert(body, anchors, formatBook = false)
    private class BookMarkup(val layout: BookLayout?, omittedFootnotes: Set<Element>) {
        val omittedNumbers = mutableSetOf<Element>()
        val omittedRuby = mutableSetOf<Element>()
        val omittedFootnotes: MutableSet<Element> = omittedFootnotes.toMutableSet()
        var restoredNotes: Set<String> = emptySet()
    }
    internal fun convertBook(body: Element, trackAnchors: Boolean = false, layout: BookLayout? = null): ChapterContent {
        val anchors = if (trackAnchors) mutableMapOf<String, Int>() else null
        val anchorOffsets = if (trackAnchors) mutableMapOf<String, Int>() else null
        val markup = BookMarkup(layout, omittedFootnotes)
        var elements = convert(body, anchors, formatBook = true, markup = markup, anchorOffsets = anchorOffsets)
        if (markup.omittedFootnotes.isNotEmpty()) {
            val referenced = elements.asSequence().filterIsInstance<ContentElement.Paragraph>()
                .flatMap { it.footnotes.asSequence() }.mapTo(hashSetOf()) { it.noteId }
            if (markup.omittedFootnotes.removeAll { it.id() !in referenced }) {
                markup.restoredNotes = chapterFootnotes.keys - referenced
                anchors?.clear()
                anchorOffsets?.clear()
                markup.omittedRuby.clear()
                markup.omittedNumbers.clear()
                elements = convert(body, anchors, formatBook = true, markup = markup, anchorOffsets = anchorOffsets)
            }
        }
        val legacyElements = if (markup.omittedRuby.isNotEmpty() ||
            markup.omittedFootnotes.isNotEmpty() ||
            elements.any {
                it is ContentElement.Code || it is ContentElement.TableCell ||
                    (it is ContentElement.Paragraph && it.isTableCaption)
            }
        ) {
            convert(body, if (trackAnchors) mutableMapOf() else null, formatBook = false, markup = markup)
        } else null
        return ChapterContent(
            elements = elements,
            anchors = anchors.orEmpty(),
            legacyElements = legacyElements,
            footnotes = if (markup.restoredNotes.isEmpty()) chapterFootnotes else chapterFootnotes - markup.restoredNotes,
            anchorOffsets = anchorOffsets.orEmpty(),
        )
    }
    private fun convert(
        body: Element,
        anchors: MutableMap<String, Int>?,
        formatBook: Boolean,
        markup: BookMarkup? = null,
        anchorOffsets: MutableMap<String, Int>? = null,
    ): List<ContentElement> {
        val run = Run(anchors, anchorOffsets, formatBook, markup)
        run.recordAnchors(body)
        run.walkBlock(body)
        return run.out
    }
    private inner class Run(
        private val anchors: MutableMap<String, Int>?,
        private val anchorOffsets: MutableMap<String, Int>?,
        private val formatBook: Boolean,
        private val markup: BookMarkup?,
    ) {
        val out = mutableListOf<ContentElement>()
        private val textBuf = StringBuilder()
        private val inlineImages = mutableListOf<ContentElement.Image>()
        private val rawLineNumbers = mutableListOf<IntRange>()
        private var inLineNumber = false
        private val layout = if (formatBook) markup?.layout else null
        private var paragraphStyle: BookParagraphStyle? = null
        private var activeColor: Int? = null
        private val rawRuby = mutableListOf<RubyAnnotation>()
        private val legacyRuby = mutableListOf<IntRange>()
        private val rawColorSpans = mutableListOf<TextColorSpan>()
        private val rawLinks = mutableListOf<TextLink>()
        private val rawFootnotes = mutableListOf<FootnoteRef>()
        private val pendingImageFootnotes = mutableMapOf<Int, FootnoteCandidate>()
        private val rawAnchors = mutableListOf<Pair<String, Int>>()
        fun recordAnchors(element: Element, includeChildren: Boolean = false) {
            val targets = anchors ?: return
            fun record(node: Element) {
                val rawPos = textBuf.length
                node.id().takeIf(String::isNotEmpty)?.let { id ->
                    if (targets.putIfAbsent(id, out.size) == null && rawPos > 0 && anchorOffsets != null) {
                        rawAnchors += id to rawPos
                    }
                }
                if (node.normalName() == "a") {
                    node.attr("name").takeIf(String::isNotEmpty)?.let { name ->
                        if (targets.putIfAbsent(name, out.size) == null && rawPos > 0 && anchorOffsets != null) {
                            rawAnchors += name to rawPos
                        }
                    }
                }
            }
            if (includeChildren) element.getAllElements().forEach(::record) else record(element)
        }
        fun flushText() {
            if (textBuf.isEmpty()) {
                rawAnchors.clear()
                return
            }
            val raw = textBuf.toString()
            textBuf.setLength(0)
            val numbers = if (rawLineNumbers.isEmpty()) null else RawPositions(raw, rawLineNumbers, splitOnSpace = true)
            val omitted = if (legacyRuby.isEmpty()) null else RawPositions(raw, legacyRuby)
            val readings = if (rawRuby.isEmpty()) null else RawPositions(raw, rawRuby.map { it.start until it.endExclusive })
            val colors = if (rawColorSpans.isEmpty()) null else RawPositions(raw, rawColorSpans.map { it.start until it.endExclusive })
            val linksPos = if (rawLinks.isEmpty()) null else RawPositions(raw, rawLinks.map { it.start until it.endExclusive })
            val notesPos = if (rawFootnotes.isEmpty()) null else RawPositions(raw, rawFootnotes.map { it.start until it.endExclusive })
            val anchorPos = if (rawAnchors.isEmpty() || anchorOffsets == null) null else RawPositions(
                raw,
                rawAnchors.map { (_, pos) -> pos.coerceAtMost(raw.lastIndex).let { it..it } },
            )
            fun emit(text: String, images: List<InlineImage> = emptyList(), imageBaseIndex: Int = 0) {
                val projectedNotes = notesPos?.project(text) { i, span ->
                    rawFootnotes[i].copy(start = span.first, endExclusive = span.last + 1)
                }.orEmpty()
                val iconNotes = if (pendingImageFootnotes.isEmpty() || images.isEmpty()) emptyList() else {
                    images.mapIndexedNotNull { localIdx, img ->
                        val cand = pendingImageFootnotes[imageBaseIndex + localIdx] ?: return@mapIndexedNotNull null
                        FootnoteRef(
                            start = img.offset,
                            endExclusive = img.offset,
                            noteId = cand.noteId,
                            inlineImageIndex = localIdx,
                            fallbackTarget = cand.fallbackTarget,
                        )
                    }
                }
                if (anchorPos != null && anchorOffsets != null) {
                    val elemIdx = out.size
                    anchorPos.project(text) { i, span ->
                        val id = rawAnchors[i].first
                        anchors?.put(id, elemIdx)
                        if (span.first > 0) anchorOffsets[id] = span.first
                    }
                }
                out += ContentElement.Paragraph(
                    text = text,
                    inlineImages = images,
                    legacyLineNumbers = numbers?.ranges(text).orEmpty(),
                    bookStyle = paragraphStyle,
                    ruby = readings?.project(text) { i, span ->
                        rawRuby[i].copy(start = span.first, endExclusive = span.last + 1)
                    }.orEmpty(),
                    legacyRubyRanges = omitted?.ranges(text).orEmpty(),
                    colorSpans = colors?.project(text) { i, span ->
                        rawColorSpans[i].copy(start = span.first, endExclusive = span.last + 1)
                    }.orEmpty(),
                    links = linksPos?.project(text) { i, span ->
                        rawLinks[i].copy(start = span.first, endExclusive = span.last + 1)
                    }.orEmpty(),
                    footnotes = if (iconNotes.isEmpty()) projectedNotes else projectedNotes + iconNotes,
                )
            }
            var imageIndex = 0
            raw.split(INDENT_BREAK).forEach { piece ->
                val text = normalize(piece)
                if (inlineImages.isEmpty() || INLINE_IMAGE_MARKER !in text) {
                    val paragraph = restoreLineBreaks(text)
                    if (paragraph.isNotBlank()) emit(paragraph)
                    return@forEach
                }
                val parts = text.split(INLINE_IMAGE_MARKER)
                val paragraph = StringBuilder()
                val baseImgIdx = imageIndex
                val images = ArrayList<InlineImage>(parts.lastIndex)
                for ((index, part) in parts.withIndex()) {
                    paragraph.append(normalize(part))
                    if (index != parts.lastIndex) {
                        images += InlineImage(
                            offset = paragraph.length,
                            image = inlineImages[imageIndex++],
                            spaceBefore = part.lastOrNull()?.isWhitespace() == true,
                            spaceAfter = parts[index + 1].firstOrNull()?.isWhitespace() == true,
                        )
                    }
                }
                if (paragraph.isEmpty()) images.forEach { out += it.image }
                else emit(restoreLineBreaks(paragraph.toString()), images, baseImgIdx)
            }
            inlineImages.clear()
            rawLineNumbers.clear()
            rawRuby.clear()
            legacyRuby.clear()
            rawColorSpans.clear()
            rawLinks.clear()
            rawFootnotes.clear()
            pendingImageFootnotes.clear()
            rawAnchors.clear()
        }
        fun walk(node: Node) {
            when (node) {
                is TextNode -> appendText(node.wholeText)
                is Element -> {
                    if (formatBook && markup?.omittedFootnotes?.contains(node) == true) return
                    val previous = inLineNumber
                    if (!formatBook && markup?.omittedNumbers?.contains(node) == true) inLineNumber = true
                    val prevColor = activeColor
                    if (formatBook && layout != null) {
                        activeColor = layout.textColor(node)
                    }
                    val start = textBuf.length
                    walkElement(node)
                    if (!formatBook && textBuf.length > start &&
                        (markup?.omittedRuby?.contains(node) == true || markup?.omittedFootnotes?.contains(node) == true)
                    ) {
                        legacyRuby += start until textBuf.length
                    }
                    activeColor = prevColor
                    inLineNumber = previous
                }
            }
        }
        private fun appendText(raw: String) {
            var text = raw
            if (keepInlineImages) text = text.replace(INLINE_IMAGE_MARKER, '\uFFFD')
            if (preserveLineBreaks) text = text.replace(LINE_BREAK_MARKER, '\uFFFD')
            val start = textBuf.length
            val end = start + text.length
            if (inLineNumber && text.isNotEmpty()) rawLineNumbers += start until end
            val color = activeColor
            if (formatBook && color != null && text.isNotEmpty()) {
                val last = rawColorSpans.lastOrNull()
                if (last != null && last.argb == color && last.endExclusive == start) {
                    rawColorSpans[rawColorSpans.lastIndex] = last.copy(endExclusive = end)
                } else {
                    rawColorSpans += TextColorSpan(start, end, color)
                }
            }
            textBuf.append(text)
        }
        fun walkBlock(node: Element) {
            flushText()
            val style = layout?.paragraphStyle(node)
            val previous = paragraphStyle
            val first = out.size
            paragraphStyle = if (style == null || (style.marginTopEm ?: 0f) == 0f && (style.marginBottomEm ?: 0f) == 0f) {
                style
            } else {
                style.copy(marginTopEm = style.marginTopEm?.let { 0f }, marginBottomEm = style.marginBottomEm?.let { 0f })
            }
            node.childNodes().forEach(::walk)
            flushText()
            paragraphStyle = previous
            if (first == out.size || style == null || (style.marginTopEm == null && style.marginBottomEm == null)) return
            fun applyEdges(index: Int, top: Float?, bottom: Float?) {
                val p = out[index] as? ContentElement.Paragraph ?: return
                val own = p.bookStyle ?: BookParagraphStyle()
                val before = top?.coerceAtLeast(own.marginTopEm ?: 0f) ?: own.marginTopEm
                val after = bottom?.coerceAtLeast(own.marginBottomEm ?: 0f) ?: own.marginBottomEm
                if (before == own.marginTopEm && after == own.marginBottomEm) return
                out[index] = p.copy(bookStyle = own.copy(marginTopEm = before, marginBottomEm = after))
            }
            if (first == out.lastIndex) {
                applyEdges(first, style.marginTopEm, style.marginBottomEm)
            } else {
                if (style.marginTopEm != null) applyEdges(first, style.marginTopEm, null)
                if (style.marginBottomEm != null) applyEdges(out.lastIndex, null, style.marginBottomEm)
            }
        }
        private fun walkRuby(node: Element, style: BookLayout) {
            val count = readingCount(node)
            if (count == 0) {
                node.childNodes().forEach(::walk)
                return
            }
            var start = textBuf.length
            val bases = if (count > 1) ArrayDeque<IntRange>() else null
            for (child in node.childNodes()) {
                if (child is TextNode) {
                    val raw = child.wholeText
                    if (!child.isBlank) appendText(if ('\n' in raw || '\r' in raw) raw.trim() else raw)
                    continue
                }
                if (child !is Element) continue
                val tag = child.normalName()
                if (tag == "rt" || tag == "rp") {
                    if (tag == "rt" && bases.isNullOrEmpty() && start == textBuf.length) {
                        walk(child)
                        start = textBuf.length
                        continue
                    }
                    checkNotNull(markup).omittedRuby.add(child)
                    recordAnchors(child, includeChildren = child.childrenSize() > 0)
                    if (tag == "rp") continue
                    val range = bases?.removeFirstOrNull() ?: (start until textBuf.length)
                    val reading = child.text().trim()
                    if (reading.isNotEmpty() && !range.isEmpty()) {
                        rawRuby += RubyAnnotation(range.first, range.last + 1, reading, style.rubyFontScale(child))
                    }
                    start = textBuf.length
                } else {
                    val before = textBuf.length
                    walk(child)
                    if (tag == "rb" && textBuf.length > before) bases?.addLast(before until textBuf.length)
                }
            }
        }
        private fun walkElement(node: Element) {
            val tag = node.normalName()
            val bookCode = if (tag == "pre" && formatBook && isBookCode(node) && !hasDistinctChildAnchors(node)) {
                codeOf(node, preserveWhitespace = true, omittedNumbers = markup?.omittedNumbers)
            } else null
            val codeBlock = tag == "pre" && (keepBlocks || bookCode != null)
            if (anchors != null && tag !in IGNORED_ANCHOR_TAGS) {
                if (tag in ANCHOR_BLOCKS || codeBlock) flushText()
                recordAnchors(node, includeChildren = tag in HEADING_TAGS || tag == "svg" || codeBlock)
            }
            when (tag) {
                    "ruby" -> if (layout != null) walkRuby(node, layout) else node.childNodes().forEach(::walk)
                    "h1", "h2", "h3", "h4", "h5", "h6" -> {
                        flushText()
                        val level = node.tagName()[1].digitToInt()
                        if (markup?.layout != null && (node.selectFirst("ruby, a[href], span, font") != null || layout?.textColor(node) != null)) {
                            val first = out.size
                            node.childNodes().forEach(::walk)
                            flushText()
                            for (i in first until out.size) {
                                val p = out[i] as? ContentElement.Paragraph ?: continue
                                out[i] = ContentElement.Heading(level, p.text, p.ruby, p.legacyRubyRanges, p.colorSpans, p.links)
                            }
                        } else {
                            val text = headingText(node)
                            if (text.isNotEmpty()) out += ContentElement.Heading(level, text)
                        }
                    }
                    "a" -> {
                        if (!formatBook || (resolveFootnote == null && resolveLink == null)) {
                            node.childNodes().forEach(::walk)
                        } else {
                            val fn = resolveFootnote?.invoke(node)?.takeUnless { markup?.restoredNotes?.contains(it.noteId) == true }
                            if (fn != null) {
                                val start = textBuf.length
                                val imgStart = inlineImages.size
                                node.childNodes().forEach(::walk)
                                val hasVisibleChars = (start until textBuf.length).any {
                                    val c = textBuf[it]
                                    !c.isWhitespace() && c != INLINE_IMAGE_MARKER
                                }
                                if (hasVisibleChars) {
                                    rawFootnotes += FootnoteRef(start, textBuf.length, fn.noteId, fallbackTarget = fn.fallbackTarget)
                                } else if (inlineImages.size > imgStart) {
                                    pendingImageFootnotes[imgStart] = fn
                                }
                            } else {
                                val link = resolveLink?.invoke(node)
                                if (link != null) {
                                    val start = textBuf.length
                                    node.childNodes().forEach(::walk)
                                    if (textBuf.length > start) {
                                        rawLinks += TextLink(start, textBuf.length, link)
                                    }
                                } else {
                                    node.childNodes().forEach(::walk)
                                }
                            }
                        }
                    }
                    "img", "image" -> {
                        val emoji = emojiText(node)
                        if (emoji != null) {
                            textBuf.append(emoji)
                        } else if (keepImages && keepInlineImages && tag == "img" &&
                            node !in blockImages && !hasBlockDisplay(node.attr("style"))
                        ) {
                            imageOf(node)?.let {
                                inlineImages += it
                                textBuf.append(INLINE_IMAGE_MARKER)
                            }
                        } else {
                            flushText()
                            if (keepImages) imageOf(node)?.let { out += it }
                        }
                    }
                    "hr" -> {
                        flushText()
                        out += ContentElement.Divider
                    }
                    "br" -> if (preserveLineBreaks) {
                        textBuf.append(LINE_BREAK_MARKER)
                    } else {
                        flushText()
                    }
                    "pre" -> if (codeBlock) {
                        flushText()
                        (bookCode ?: codeOf(node))?.let { out += it }
                    } else {
                        node.childNodes().forEach(::walk)
                    }
                    "ul", "ol" -> if (keepBlocks) {
                        flushText()
                        listItems(node, depth = 0)
                    } else {
                        node.childNodes().forEach(::walk)
                    }
                    "blockquote" -> {
                        flushText()
                        if (keepBlocks) quote(node) else node.childNodes().forEach(::walk)
                        flushText()
                    }
                    "p", "div", "li", "td", "section", "article", "dd", "dt", "figure", "figcaption" -> walkBlock(node)
                    "table" -> {
                        flushText()
                        if (keepBlocks && node.selectFirst("pre") != null) {
                            codeTable(node)
                        } else if (!formatBook || !textTable(node)) {
                            if (layout != null) tableCaptions(node)
                            node.select("td, th").filter { cell ->
                                cell.parents().firstOrNull { it.tagName() == "table" } === node
                            }.forEach { cell ->
                                if (layout != null) cell.parent()?.let { row ->
                                    row.parent()?.let { recordAnchors(it) }
                                    recordAnchors(row)
                                }
                                recordAnchors(cell)
                                cell.childNodes().forEach(::walk)
                                flushText()
                            }
                        }
                    }
                    "svg" -> if (keepImages && resolveImage != null) {
                        flushText()
                        node.select("image, img").forEach { img -> imageOf(img)?.let { out += it } }
                    }
                    "script", "style", "head" -> Unit
                    else -> node.childNodes().forEach(::walk)
            }
        }
        private fun listItems(list: Element, depth: Int) {
            val ordered = list.tagName().equals("ol", ignoreCase = true)
            var number = list.attr("start").trim().toIntOrNull() ?: 1
            for (child in list.children()) {
                if (!child.tagName().equals("li", ignoreCase = true)) {
                    walk(child)
                    flushText()
                    continue
                }
                val marker = if (ordered) "${number++}." else BULLETS[minOf(depth, BULLETS.lastIndex)]
                val text = inlineText(child)
                if (text.isNotEmpty()) out += ContentElement.ListItem(text, marker, depth)
                listItemBlocks(child, depth)
            }
        }
        private fun listItemBlocks(node: Element, depth: Int) {
            for (child in node.children()) {
                when (child.tagName().lowercase()) {
                    "ul", "ol" -> listItems(child, depth + 1)
                    "pre" -> codeOf(child)?.let { out += it }
                    "img", "image" -> if (keepImages && emojiText(child) == null) imageOf(child)?.let { out += it }
                    "table", "script", "style", "svg" -> Unit
                    else -> listItemBlocks(child, depth)
                }
            }
        }
        private fun quote(blockquote: Element) {
            val inner = HtmlToElements(keepImages = keepImages, keepBlocks = false, resolveImage = resolveImage).convert(blockquote)
            val text = inner
                .filter { it is ContentElement.Paragraph || it is ContentElement.Heading }
                .mapNotNull { it.textOrNull }
                .joinToString("\n")
            if (text.isNotBlank()) out += ContentElement.Quote(text)
            out += inner.filterIsInstance<ContentElement.Image>()
        }
        private fun codeTable(table: Element) {
            for (pre in table.select("pre")) {
                if (LINE_NUMBERS_ONLY.matches(pre.wholeText())) continue
                codeOf(pre)?.let { out += it }
            }
        }
        private fun textTable(table: Element): Boolean {
            val role = table.attr("role").trim().lowercase()
            if (role == "presentation" || role == "none") return false
            val hasTableSemantics = role == "table" || table.selectFirst("th, thead, caption") != null
            val bordered = (table.attr("border").trim().toIntOrNull() ?: 0) > 0
            if (!hasTableSemantics && !bordered) return false
            if (table.getElementsByTag("table").size > 1 ||
                table.selectFirst("pre, img, image, svg, hr, [rowspan]:not([rowspan=1])") != null ||
                (layout != null && table.selectFirst("ruby") != null)
            ) return false
            val rows = table.getElementsByTag("tr").associateWith { row ->
                row.children().filter { it.normalName() in CELL_TAGS }
            }.filterValues { it.isNotEmpty() }
            val columnCount = rows.values.maxOfOrNull { row -> row.sumOf(::columnSpan) } ?: return false
            if (!hasTableSemantics && columnCount == 1) return false
            if (rows.values.any { cells -> cells.any(::hasDistinctChildAnchors) }) return false
            tableCaptions(table)
            val converter = HtmlToElements()
            val firstCellIndex = out.size
            for ((row, cells) in rows) {
                row.parent()?.let { recordAnchors(it) }
                recordAnchors(row)
                var column = 0
                for (cell in cells) {
                    recordAnchors(cell, includeChildren = true)
                    val text = converter.convert(cell).mapNotNull { it.textOrNull }.joinToString("\n")
                    val span = columnSpan(cell)
                    out += ContentElement.TableCell(text, column, columnCount, span,
                        isHeader = cell.normalName() == "th", startsTable = out.size == firstCellIndex)
                    column += span
                }
                if (column < columnCount) out += ContentElement.TableCell("", column, columnCount, columnCount - column)
            }
            return true
        }
        private fun tableCaptions(table: Element) {
            for (caption in table.children().filter { it.normalName() == "caption" }) {
                val begin = out.size
                walk(caption)
                flushText()
                for (index in begin until out.size) {
                    val paragraph = out[index] as? ContentElement.Paragraph ?: continue
                    out[index] = paragraph.copy(isTableCaption = true)
                }
            }
        }
        private fun hasDistinctChildAnchors(block: Element): Boolean {
            if (anchors == null || block.children().none { it.selectFirst("[id], a[name]") != null }) return false
            val targets = mutableMapOf<String, Int>()
            HtmlToElements().convert(block, targets)
            return targets.values.any { it > 0 }
        }
        private fun columnSpan(cell: Element): Int = cell.attr("colspan").toIntOrNull()?.coerceIn(1, 1000) ?: 1
    }
    private fun readingCount(node: Element): Int {
        var base = false
        var count = 0
        var hasReading = false
        for (child in node.childNodes()) {
            if (child is TextNode && !child.isBlank) base = true
            if (child !is Element) continue
            if (child.normalName() in INVALID_RUBY_BASES ||
                (child.childrenSize() > 0 && child.getAllElements().any { it.normalName() in INVALID_RUBY_BASES })
            ) return 0
            when (child.normalName()) {
                "rt" -> {
                    if (!base) return 0
                    count++
                    if (child.hasText()) hasReading = true
                }
                "rp" -> Unit
                else -> if (child.hasText()) base = true
            }
        }
        return if (hasReading) count else 0
    }
    private inner class RawPositions(
        private val raw: String,
        private val spans: List<IntRange>,
        private val splitOnSpace: Boolean = false,
    ) {
        private var source = 0
        private var index = 0
        fun ranges(text: String): List<IntRange> = project(text) { _, range -> range }
        fun <T> project(text: String, transform: (Int, IntRange) -> T): List<T> {
            val ranges = mutableListOf<T>()
            var first = -1
            var last = -1
            for (offset in text.indices) {
                val char = text[offset]
                if (char.isWhitespace()) {
                    if (splitOnSpace && first >= 0) {
                        ranges += transform(index, first..last)
                        first = -1
                    }
                    continue
                }
                while (source < raw.length && isIgnored(raw[source])) source++
                if (raw.getOrNull(source) != char) {
                    source = raw.length
                    return emptyList()
                }
                while (index < spans.size && spans[index].last < source) {
                    if (first >= 0) ranges += transform(index, first..last)
                    first = -1
                    index++
                }
                if (spans.getOrNull(index)?.contains(source) == true) {
                    if (first < 0) first = offset
                    last = offset
                }
                source++
            }
            if (first >= 0) ranges += transform(index, first..last)
            return ranges
        }
        private fun isIgnored(char: Char): Boolean = char.isWhitespace() ||
            (keepInlineImages && char == INLINE_IMAGE_MARKER) ||
            (preserveLineBreaks && char == LINE_BREAK_MARKER)
    }
    private fun isBookCode(pre: Element): Boolean =
        pre.selectFirst("img, image, svg, hr, table") == null &&
            (pre.selectFirst("code") != null || languageOf(pre) != null)
    private fun codeOf(
        pre: Element,
        preserveWhitespace: Boolean = false,
        omittedNumbers: MutableSet<Element>? = null,
    ): ContentElement.Code? {
        val sb = StringBuilder()
        val lineNumbers = if (omittedNumbers != null) mutableListOf<Element>() else null
        fun newLine() {
            if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
        }
        fun collect(node: Node) {
            when (node) {
                is TextNode -> sb.append(node.wholeText)
                is Element -> {
                    val tag = node.tagName().lowercase()
                    when {
                        LINE_NUMBER_CLASS.containsMatchIn(node.className()) -> lineNumbers?.add(node)
                        tag == "br" -> sb.append('\n')
                        tag == "img" || tag == "image" -> emojiText(node)?.let { sb.append(it) }
                        tag in CODE_LINE_TAGS -> {
                            newLine()
                            val lineStart = sb.length
                            node.childNodes().forEach(::collect)
                            if (preserveWhitespace && sb.length == lineStart) sb.append('\n') else newLine()
                        }
                        else -> node.childNodes().forEach(::collect)
                    }
                }
            }
        }
        pre.childNodes().forEach(::collect)
        val raw = sb.toString()
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('\u00A0', ' ')
            .replace("\t", TAB)
        val text = if (preserveWhitespace) raw else raw.lines()
            .map { it.trimEnd() }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }.joinToString("\n")
        if (text.isBlank()) return null
        omittedNumbers?.addAll(lineNumbers.orEmpty())
        return ContentElement.Code(text, languageOf(pre))
    }
    private fun languageOf(pre: Element): String? {
        fun clean(raw: String): String? =
            raw.trim().lowercase().takeIf { it.isNotEmpty() && it.length <= MAX_LANGUAGE && it !in NO_LANGUAGE }
        fun fromSelf(el: Element): String? {
            LANGUAGE_ATTRS.firstNotNullOfOrNull { el.attr(it).takeIf(String::isNotBlank) }?.let { return clean(it) }
            val m = LANGUAGE_CLASS.find(el.className()) ?: return null
            return clean(m.groupValues[1].ifEmpty { m.groupValues[2] })
        }
        fromSelf(pre)?.let { return it }
        pre.selectFirst("code")?.let { code -> fromSelf(code)?.let { return it } }
        var ancestor = pre.parent()
        repeat(2) {
            val a = ancestor ?: return null
            ANCESTOR_LANGUAGE_CLASS.find(a.className())?.let { m -> clean(m.groupValues[1])?.let { return it } }
            ancestor = a.parent()
        }
        return null
    }
    private fun inlineText(item: Element): String {
        val copy = item.clone()
        copy.select("ul, ol, pre, table, script, style, svg").remove()
        copy.select("img, image").forEach { img ->
            val emoji = emojiText(img)
            if (emoji != null) img.replaceWith(TextNode(emoji)) else img.remove()
        }
        return normalize(copy.text())
    }
    private fun imageOf(img: Element): ContentElement.Image? {
        val tiny = sequenceOf("width", "height").any { img.attr(it).trim().toIntOrNull()?.let { n -> n <= TRACKING_PIXEL } == true }
        if (tiny) return null
        resolveImage?.let { resolve ->
            return resolve(img)?.let { ContentElement.Image(it, img.attr("alt").trim().ifEmpty { null }) }
        }
        fun usable(name: String) = img.attr(name).trim().let { it.isNotEmpty() && !it.startsWith("data:", ignoreCase = true) }
        val lazy = LAZY_SRC_ATTRS.firstOrNull(::usable)
        val attr = when {
            usable("src") && (lazy == null || !PLACEHOLDER.containsMatchIn(img.attr("src"))) -> "src"
            else -> lazy
        } ?: return null
        val url = img.absUrl(attr).takeIf { it.startsWith("http", ignoreCase = true) } ?: return null
        return ContentElement.Image(url, img.attr("alt").trim().ifEmpty { null })
    }
    private fun emojiText(img: Element): String? {
        if (!isEmojiImage(img)) return null
        return img.attr("alt").trim().takeIf { it.length <= MAX_EMOJI_ALT } ?: ""
    }
    private fun headingText(heading: Element): String {
        val emojis = heading.select("img").filter { emojiText(it) != null }
        if (emojis.isEmpty()) return heading.text().trim()
        val copy = heading.clone()
        copy.select("img").forEach { img -> emojiText(img)?.let { img.replaceWith(TextNode(it)) } }
        return copy.text().trim()
    }
    private fun normalize(text: String): String =
        text
            .replace('\u00A0', ' ')
            .replace(WHITESPACE, " ")
            .trim()
            .trimStart('　')
            .trim()
            .let {
                if (preserveLineBreaks) it.replace(" $LINE_BREAK_MARKER", "$LINE_BREAK_MARKER")
                    .replace("$LINE_BREAK_MARKER ", "$LINE_BREAK_MARKER") else it
            }
    private fun restoreLineBreaks(text: String): String =
        if (preserveLineBreaks) text.replace(LINE_BREAK_MARKER, '\n') else text
    private companion object {
        val CELL_TAGS = setOf("td", "th")
        val HEADING_TAGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")
        val IGNORED_ANCHOR_TAGS = setOf("script", "style", "head")
        val ANCHOR_BLOCKS = HEADING_TAGS + setOf(
            "p", "div", "li", "td", "section", "article", "dd", "dt", "figure", "figcaption",
            "blockquote", "br", "hr", "table", "svg",
        )
        val INVALID_RUBY_BASES = ANCHOR_BLOCKS + IGNORED_ANCHOR_TAGS + setOf("ruby", "pre", "img", "image")
        val WHITESPACE = Regex("[ \\t\\r\\n]+")
        const val INLINE_IMAGE_MARKER = '\uFFFC'
        const val LINE_BREAK_MARKER = '\uFDD0'
        val LAZY_SRC_ATTRS = arrayOf("data-src", "data-original", "data-lazy-src", "data-actualsrc", "data-url")
        val PLACEHOLDER = Regex("(?i)blank\\.(gif|png)|placeholder|loading\\.(gif|svg|png)|lazy|spacer\\.|pixel\\.(gif|png)")
        const val TRACKING_PIXEL = 2
        const val MAX_EMOJI_ALT = 16
        val BULLETS = arrayOf("•", "◦", "▪")
        val CODE_LINE_TAGS = setOf("div", "p", "li")
        val LINE_NUMBER_CLASS = Regex("(?i)(^|\\s)(ln|lnt|lineno|line-?numbers?|gutter)(\\s|$)")
        val LINE_NUMBERS_ONLY = Regex("[\\d\\s]*")
        const val TAB = "    "
        val LANGUAGE_ATTRS = arrayOf("data-lang", "data-language", "data-enlighter-language")
        val LANGUAGE_CLASS = Regex("(?:^|\\s)(?:language|lang)-([\\w+#.-]+)|brush:\\s*([\\w+#-]+)")
        val ANCESTOR_LANGUAGE_CLASS = Regex("(?:^|\\s)language-([\\w+#.-]+)")
        val NO_LANGUAGE = setOf("text", "plaintext", "plain", "txt", "none", "nohighlight", "no-highlight")
        const val MAX_LANGUAGE = 20
        val INDENT_BREAK = Regex("\\n[ \\t]*[　\\u00A0]+|[ \\t]+[　\\u00A0]{2,}")
    }
}
fun isEmojiImage(img: Element): Boolean =
    EMOJI_CLASS.containsMatchIn(img.className()) || EMOJI_SRC.containsMatchIn(img.attr("src"))
private val EMOJI_CLASS = Regex("(?i)smiley|emoji|emoticon")
private val EMOJI_SRC = Regex("(?i)/emoji/|twemoji|emojione|joypixels")
