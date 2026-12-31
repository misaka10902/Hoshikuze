package moe.hoshikuze.reader.reader.paginate
import moe.hoshikuze.reader.core.model.BookParagraphStyle
import moe.hoshikuze.reader.core.model.ChapterContent
import moe.hoshikuze.reader.core.model.ContentElement
import moe.hoshikuze.reader.core.model.FootnoteBody
import moe.hoshikuze.reader.core.model.FootnoteRef
import moe.hoshikuze.reader.core.model.TextColorSpan
import moe.hoshikuze.reader.core.model.TextLink
import moe.hoshikuze.reader.core.model.asParagraph
import moe.hoshikuze.reader.reader.api.ReaderSettings
import moe.hoshikuze.reader.reader.measure.MeasuredParagraph
import moe.hoshikuze.reader.reader.measure.InlineImageSpan
import moe.hoshikuze.reader.reader.measure.ResolvedTextStyle
import moe.hoshikuze.reader.reader.measure.RubyLayout
import moe.hoshikuze.reader.reader.measure.RubyParagraph
import moe.hoshikuze.reader.reader.measure.TextMeasureFacade
class Paginator(private val measurer: TextMeasureFacade) {
    class Result(
        val chapter: PaginatedChapter,
        val measured: Map<Int, MeasuredParagraph>,
        val complete: Boolean = true,
        val elementOffsets: IntArray = intArrayOf(),
        val textOffsets: ChapterTextOffsets = ChapterTextOffsets.Identity,
        val footnotes: Map<String, FootnoteBody> = emptyMap(),
    )
    fun paginate(
        chapterIndex: Int,
        title: String,
        content: ChapterContent,
        spec: LayoutSpec,
        notifyAfterChar: Int = 0,
        onPartial: ((Result) -> Unit)? = null,
        isAbandoned: () -> Boolean = { false },
        displayTitle: String = title,
        textOffsets: ChapterTextOffsets = ChapterTextOffsets.Identity,
        images: (ContentElement.Image) -> ImageInfo? = { null },
    ): Result {
        val pageArtwork = (content.elements.singleOrNull() as? ContentElement.Image)
            ?.takeIf { it.isPageArtwork && spec.showImages }
        val artworkInfo = pageArtwork?.let(images)
        val showArtwork = artworkInfo is ImageInfo.Sized && fitImage(artworkInfo, spec) != null
        val elements = buildList {
            add(TitleElement(if (showArtwork) "" else displayTitle))
            addAll(content.elements.map { it.asParagraph() })
        }
        val measured = HashMap<Int, MeasuredParagraph>()
        val elementOffsets = IntArray(elements.size + 1)
        val pages = mutableListOf<PageSpec>()
        var cursor = PageCursor(spec)
        var charOffset = 0
        val bodyStyle = spec.bodyStyle()
        val paragraphStyle = bodyStyle.copy(isBodyText = true)
        val titleStyle = spec.titleStyle()
        val headingStyle = spec.headingStyle()
        val codeStyle = bodyStyle.copy(fontId = "mono", firstLineIndentEm = 0f, justify = false, letterSpacingEm = 0f)
        val cellStyle = bodyStyle.copy(firstLineIndentEm = 0f, justify = false, letterSpacingEm = 0f)
        val headerCellStyle = cellStyle.copy(isBold = true)
        val failedImageLabel by lazy(LazyThreadSafetyMode.NONE) {
            measurer.measureParagraph(IMAGE_FAILED_LABEL, spec.failedLabelStyle(), spec.contentWidthPx)
        }
        var partialEmitted = false
        val partialCb = onPartial.takeIf { notifyAfterChar != Int.MAX_VALUE }
        fun snapshot(complete: Boolean) = Result(
            PaginatedChapter(
                chapterIndex, displayTitle, pages.toList(),
                if (complete) charOffset else maxOf(charOffset, pages.lastOrNull()?.endCharOffset ?: 0),
                if (complete) content.anchors.mapValues { (id, index) ->
                    elementOffsets[index + 1] + (content.anchorOffsets[id] ?: 0)
                } else emptyMap(),
                if (complete) content.anchors else emptyMap(),
            ),
            if (complete) measured else HashMap(measured),
            complete,
            if (complete) elementOffsets else intArrayOf(),
            textOffsets,
            content.footnotes,
        )
        fun sealPage(endOfChapter: Boolean) {
            if (!cursor.isEmpty) {
                val page = cursor.seal(chapterIndex, pages.size, keepTrailingGap = !endOfChapter)
                pages += if (pages.isEmpty() && (displayTitle != title || showArtwork)) page.copy(startCharOffset = 0) else page
                cursor = PageCursor(spec)
                if (partialCb != null && !partialEmitted && notifyAfterChar < pages.last().endCharOffset) {
                    partialEmitted = true
                    partialCb(snapshot(complete = false))
                }
            }
        }
        fun seal() = sealPage(endOfChapter = false)
        fun measureBody(element: ContentElement.Paragraph): MeasuredParagraph? {
            val base = if (element.isTableCaption) bodyStyle else paragraphStyle
            val style = base.withBookStyle(element.bookStyle)
            val inline = if (element.inlineImages.isEmpty()) emptyList() else inlineImageSpans(element, spec, style, images)
            if (element.text.isBlank() && inline.isEmpty()) return null
            val raw = if (element.ruby.isEmpty()) {
                measurer.measureParagraph(element.text, style, spec.contentWidthPx, inline)
            } else {
                measurer.measureParagraph(element.text, style, spec.contentWidthPx, inline, element.ruby)
            }
            return raw.withAnnotations(element.colorSpans, element.links, element.footnotes)
        }
        val marginUnitPx = spec.paragraphSpacingPx / defaults.paragraphSpacingEm
        fun topGap(style: BookParagraphStyle?) = style?.marginTopEm?.times(marginUnitPx) ?: 0f
        fun bottomGap(style: BookParagraphStyle?) = style?.marginBottomEm?.times(marginUnitPx) ?: spec.paragraphSpacingPx
        var measuredThrough = 0
        var nextElement = 0
        for ((idx, element) in elements.withIndex()) {
            if (idx < nextElement) continue
            if (isAbandoned()) return snapshot(complete = false)
            elementOffsets[idx] = charOffset
            when (element) {
                is TitleElement -> {
                    if (element.text.isNotBlank()) {
                        val mp = measurer.measureParagraph(element.text, titleStyle, spec.contentWidthPx)
                        measured[idx] = mp
                        cursor.addLeadingSpace(spec.titleTopSpacingPx)
                        val titleOffset = title.indexOf(displayTitle).coerceAtLeast(0)
                        placeParagraph(idx, element.text.length, mp, spec, cursor, titleOffset,
                            isTitle = true, onSeal = ::seal, currentCursor = { cursor })
                        cursor.addGap(spec.paragraphSpacingPx * 1.5f)
                    }
                    charOffset += title.length
                    cursor.noteCharEnd(charOffset)
                }
                is ContentElement.Paragraph -> {
                    val group = element.bookStyle?.keepGroup
                    if (group != null && !cursor.isEmpty &&
                        (elements[idx - 1] as? ContentElement.Paragraph)?.bookStyle?.keepGroup != group
                    ) {
                        var height = 0f
                        var gap = 0f
                        for (i in idx until elements.size) {
                            val part = elements[i] as? ContentElement.Paragraph ?: break
                            if (part.bookStyle?.keepGroup != group) break
                            if (i > idx && isAbandoned()) return snapshot(complete = false)
                            measuredThrough = i
                            val block = measureBody(part) ?: continue
                            measured[i] = block
                            val top = topGap(part.bookStyle)
                            if (height == 0f) cursor.ensureGap(top) else height += maxOf(gap, top)
                            height += block.lineBottom(block.lineCount - 1) - block.lineTop(0)
                            if (height > spec.contentHeightPx) break
                            gap = bottomGap(part.bookStyle)
                        }
                        if (height > 0f && height <= spec.contentHeightPx && !cursor.fits(height)) seal()
                    }
                    val mp = if (idx <= measuredThrough) measured[idx] else measureBody(element)?.also { measured[idx] = it }
                    if (mp != null) {
                        cursor.ensureGap(topGap(element.bookStyle))
                        placeParagraph(idx, element.text.length, mp, spec, cursor, charOffset,
                            isTitle = false, onSeal = ::seal, currentCursor = { cursor })
                        cursor.addGap(bottomGap(element.bookStyle))
                    }
                    charOffset += element.text.length
                }
                is ContentElement.Heading -> {
                    if (element.text.isNotBlank()) {
                        val raw = if (element.ruby.isEmpty()) {
                            measurer.measureParagraph(element.text, headingStyle, spec.contentWidthPx)
                        } else {
                            measurer.measureParagraph(element.text, headingStyle, spec.contentWidthPx, emptyList(), element.ruby)
                        }
                        val mp = raw.withAnnotations(element.colorSpans, element.links, emptyList())
                        measured[idx] = mp
                        placeParagraph(idx, element.text.length, mp, spec, cursor, charOffset,
                            isTitle = true, onSeal = ::seal, currentCursor = { cursor })
                        cursor.addGap(spec.paragraphSpacingPx)
                    }
                    charOffset += element.text.length
                }
                is ContentElement.Code -> {
                    if (element.text.isNotBlank()) {
                        val mp = measurer.measureParagraph(element.text, codeStyle, spec.contentWidthPx)
                        measured[idx] = mp
                        placeParagraph(idx, element.text.length, mp, spec, cursor, charOffset,
                            isTitle = false, onSeal = ::seal, currentCursor = { cursor })
                        cursor.addGap(spec.paragraphSpacingPx)
                    }
                    charOffset += element.text.length
                }
                is ContentElement.TableCell -> {
                    val cells = mutableListOf(element)
                    nextElement = idx + 1
                    while (nextElement < elements.size) {
                        val cell = elements[nextElement] as? ContentElement.TableCell ?: break
                        if (cell.column == 0) break
                        cells += cell
                        nextElement++
                    }
                    val columnWidth = spec.contentWidthPx.toFloat() / element.columnCount
                    val padding = minOf(spec.fontSizePx / 3f, columnWidth / 8f)
                    val grid = if (columnWidth >= cellStyle.fontSizePx * 1.5f) {
                        cells.map { cell ->
                            val style = if (cell.isHeader) headerCellStyle else cellStyle
                            val width = (columnWidth * cell.columnSpan - 2 * padding).toInt()
                            measurer.measureParagraph(cell.text, style, width)
                        }
                    } else emptyList()
                    val rowHeight = (grid.maxOfOrNull { it.lineBottom(it.lineCount - 1) - it.lineTop(0) } ?: 0f) + 2 * padding
                    val keepGrid = grid.isNotEmpty() && rowHeight <= spec.contentHeightPx
                    if (keepGrid && !cursor.fits(rowHeight) && !cursor.isEmpty) seal()
                    cells.forEachIndexed { index, cell ->
                        val cellIndex = idx + index
                        elementOffsets[cellIndex] = charOffset
                        if (keepGrid) {
                            val mp = grid[index]
                            measured[cellIndex] = mp
                            val box = TableCellBox(columnWidth * cell.column, columnWidth * cell.columnSpan,
                                rowHeight, padding, cell.isHeader)
                            cursor.addTextSlice(cellIndex, 0 until mp.lineCount, mp, false, charOffset, box)
                        } else if (cell.text.isNotBlank()) {
                            val style = if (cell.isHeader) headerCellStyle else cellStyle
                            val mp = measurer.measureParagraph(cell.text, style, spec.contentWidthPx)
                            measured[cellIndex] = mp
                            placeParagraph(cellIndex, cell.text.length, mp, spec, cursor, charOffset,
                                isTitle = false, onSeal = ::seal, currentCursor = { cursor })
                            cursor.addGap(spec.paragraphSpacingPx)
                        }
                        charOffset += cell.text.length
                    }
                    if (keepGrid) cursor.finishTableRow(rowHeight)
                    val nextCell = elements.getOrNull(nextElement) as? ContentElement.TableCell
                    if (keepGrid && (nextCell == null || nextCell.startsTable)) cursor.addGap(spec.paragraphSpacingPx)
                }
                is ContentElement.Image -> {
                    val info = when {
                        !spec.showImages -> null
                        element === pageArtwork -> artworkInfo
                        else -> images(element)
                    }
                    when (info) {
                        is ImageInfo.Sized -> fitImage(info, spec)?.let { size ->
                            placeImage(idx, element, size, failed = false, spec, cursor, charOffset,
                                onSeal = ::seal, currentCursor = { cursor })
                            cursor.addGap(spec.paragraphSpacingPx)
                        }
                        is ImageInfo.Reserved -> {
                            measured[idx] = failedImageLabel
                            val width = spec.contentWidthPx.toFloat()
                            val height = if (info.illustrationOnly) spec.contentHeightPx
                                else minOf(width * 0.65f, spec.contentHeightPx)
                            placeImage(idx, element, ImageSize(width, height), failed = false,
                                spec, cursor, charOffset, onSeal = ::seal, currentCursor = { cursor })
                            cursor.addGap(spec.paragraphSpacingPx)
                        }
                        ImageInfo.Failed -> {
                            val mp = failedImageLabel
                            measured[idx] = mp
                            val textH = mp.lineBottom(mp.lineCount - 1) - mp.lineTop(0)
                            val minH = IMAGE_FAILED_MIN_DP * spec.density
                            val size = ImageSize(
                                spec.contentWidthPx.toFloat(),
                                maxOf(minH, textH + minH / 3f).coerceAtMost(spec.contentHeightPx),
                            )
                            placeImage(idx, element, size, failed = true, spec, cursor, charOffset,
                                onSeal = ::seal, currentCursor = { cursor })
                            cursor.addGap(spec.paragraphSpacingPx)
                        }
                        null -> Unit
                    }
                }
                ContentElement.Divider -> {
                    cursor.addGap(spec.lineHeightPx)
                    charOffset += 1
                }
            }
        }
        elementOffsets[elements.size] = charOffset
        sealPage(endOfChapter = true)
        if (pages.isEmpty()) {
            pages += PageSpec(chapterIndex, 0, emptyList(), 0, 0)
        }
        return snapshot(complete = true)
    }
    private fun inlineImageSpans(
        element: ContentElement.Paragraph,
        spec: LayoutSpec,
        bodyStyle: ResolvedTextStyle,
        images: (ContentElement.Image) -> ImageInfo?,
    ): List<InlineImageSpan> = element.inlineImages.mapIndexedNotNull { index, inline ->
        val em = bodyStyle.fontSizePx
        val before = if (inline.spaceBefore) em / 4f else 0f
        val after = if (inline.spaceAfter) em / 4f else 0f
        val availableWidth = (spec.contentWidthPx - em * bodyStyle.indentWidthEm -
            before - after - 1f).coerceAtLeast(1f)
        val size = when (val info = if (spec.showImages) images(inline.image) else null) {
            is ImageInfo.Sized -> {
                val scale = minOf(em / info.height, availableWidth / info.width)
                ImageSize(info.width * scale, info.height * scale)
            }
            is ImageInfo.Reserved -> {
                val side = minOf(em, availableWidth)
                ImageSize(side, side)
            }
            else -> null
        }
        if (size != null) {
            InlineImageSpan(inline.offset, inline.image.resourceId, size.width, size.height, before, after, index)
        } else {
            if (before + after == 0f) null else InlineImageSpan(inline.offset, null, 0f, 0f, maxOf(before, after), 0f)
        }
    }
    private inline fun placeParagraph(
        elementIndex: Int,
        textLength: Int,
        mp: MeasuredParagraph,
        spec: LayoutSpec,
        startCursor: PageCursor,
        elementCharBase: Int,
        isTitle: Boolean,
        onSeal: () -> Unit,
        currentCursor: () -> PageCursor,
    ) {
        var line = 0
        var cursor = startCursor
        while (line < mp.lineCount) {
            if (isTitle && line == 0 && !cursor.isEmpty && !cursor.fits(keepWithNextHeight(mp, spec))) {
                onSeal()
                cursor = currentCursor()
                continue
            }
            val effectiveFit = cursor.fitLines(mp, fromLine = line)
            if (effectiveFit == 0) {
                if (cursor.isEmpty) {
                    cursor.addTextSlice(elementIndex, line..line, mp, isTitle, elementCharBase)
                    line += 1
                    if (line < mp.lineCount) onSeal()
                    cursor = currentCursor()
                    continue
                }
                onSeal()
                cursor = currentCursor()
                continue
            }
            cursor.addTextSlice(elementIndex, line until line + effectiveFit, mp, isTitle, elementCharBase)
            line += effectiveFit
            if (line < mp.lineCount) {
                onSeal()
                cursor = currentCursor()
            }
        }
        currentCursor().noteCharEnd(elementCharBase + textLength)
    }
    private fun keepWithNextHeight(title: MeasuredParagraph, spec: LayoutSpec): Float =
        (title.lineBottom(title.lineCount - 1) - title.lineTop(0)) +
            spec.paragraphSpacingPx +
            KEEP_WITH_NEXT_LINES * spec.lineHeightPx
    private inline fun placeImage(
        elementIndex: Int,
        element: ContentElement.Image,
        size: ImageSize,
        failed: Boolean,
        spec: LayoutSpec,
        startCursor: PageCursor,
        elementCharBase: Int,
        onSeal: () -> Unit,
        currentCursor: () -> PageCursor,
    ) {
        var cursor = startCursor
        val boxH = size.height.coerceAtMost(spec.contentHeightPx)
        if (!cursor.fits(boxH) && !cursor.isEmpty) {
            onSeal()
            cursor = currentCursor()
        }
        cursor.addImage(elementIndex, element.resourceId, size.width, boxH, elementCharBase, failed)
    }
    internal class TitleElement(val text: String)
    private companion object {
        const val KEEP_WITH_NEXT_LINES = 2
        val defaults = ReaderSettings()
    }
    private fun ResolvedTextStyle.withBookStyle(book: BookParagraphStyle?): ResolvedTextStyle {
        if (book == null || (book.fontScale == 1f && book.lineHeightEm == null && book.letterSpacingEm == null)) return this
        val size = fontSizePx * book.fontScale
        val lineScale = book.lineHeightEm?.let { it / defaults.lineSpacingMult } ?: 1f
        return copy(
            fontSizePx = size,
            lineHeightPx = (lineHeightPx * book.fontScale * lineScale).coerceAtLeast(size),
            letterSpacingEm = letterSpacingEm + (book.letterSpacingEm ?: 0f),
        )
    }
    private fun LayoutSpec.bodyStyle() = ResolvedTextStyle(
        fontSizePx = fontSizePx,
        lineHeightPx = lineHeightPx,
        fontId = fontId,
        firstLineIndentEm = firstLineIndentEm,
        justify = justify,
        letterSpacingEm = letterSpacingEm,
        fontWeight = bodyFontWeight,
    )
    private fun LayoutSpec.titleStyle() = ResolvedTextStyle(
        fontSizePx = fontSizePx * titleFontScale,
        lineHeightPx = lineHeightPx * titleFontScale,
        fontId = fontId,
        firstLineIndentEm = 0f,
        isBold = true,
        justify = false,
        letterSpacingEm = letterSpacingEm,
    )
    private fun LayoutSpec.headingStyle() = ResolvedTextStyle(
        fontSizePx = fontSizePx * 1.15f,
        lineHeightPx = lineHeightPx * 1.15f,
        fontId = fontId,
        firstLineIndentEm = 0f,
        isBold = true,
        justify = false,
        letterSpacingEm = letterSpacingEm,
    )
    private fun LayoutSpec.failedLabelStyle() = ResolvedTextStyle(
        fontSizePx = fontSizePx * IMAGE_FAILED_TEXT_SCALE,
        lineHeightPx = fontSizePx * IMAGE_FAILED_TEXT_SCALE * 1.4f,
        fontId = fontId,
        firstLineIndentEm = 0f,
        justify = false,
    )
}
internal class PageCursor(private val spec: LayoutSpec) {
    private val items = mutableListOf<PageItem>()
    private var usedHeight = 0f
    private var contentBottom = 0f
    private var startChar = -1
    private var endChar = 0
    val isEmpty: Boolean get() = items.isEmpty()
    private val remaining: Float get() = spec.contentHeightPx - usedHeight
    fun fits(height: Float): Boolean = height <= remaining + EPSILON
    fun fitLines(mp: MeasuredParagraph, fromLine: Int): Int {
        var count = 0
        val base = mp.lineTop(fromLine)
        while (fromLine + count < mp.lineCount) {
            val h = mp.lineBottom(fromLine + count) - base
            if (h > remaining + EPSILON) break
            count++
        }
        return count
    }
    fun addTextSlice(
        elementIndex: Int,
        lineRange: IntRange,
        mp: MeasuredParagraph,
        isTitle: Boolean,
        elementCharBase: Int,
        tableCell: TableCellBox? = null,
    ) {
        val startLine = lineRange.first
        val endLine = lineRange.last
        val height = mp.lineBottom(endLine) - mp.lineTop(startLine)
        val top = usedHeight + (tableCell?.padding ?: 0f)
        items += PageItem.TextSlice(elementIndex, startLine, endLine, top, height, isTitle, tableCell)
        for (image in mp.inlineImages) {
            if (image.line !in lineRange) continue
            val resourceId = image.span.resourceId ?: continue
            items += PageItem.ImageBox(
                elementIndex = elementIndex,
                resourceId = resourceId,
                left = image.left,
                top = usedHeight + image.top - mp.lineTop(startLine),
                width = image.span.width,
                height = image.span.height,
                bitmapKey = -items.size,
            )
        }
        if (tableCell == null) {
            usedHeight += height
            contentBottom = usedHeight
        }
        val sliceStart = elementCharBase + mp.lineStartOffset(startLine)
        val sliceEnd = elementCharBase + mp.lineEndOffset(endLine)
        if (startChar < 0) startChar = sliceStart
        endChar = maxOf(endChar, sliceEnd)
    }
    fun finishTableRow(height: Float) {
        usedHeight += height
        contentBottom = usedHeight
    }
    fun addImage(
        elementIndex: Int,
        resourceId: String,
        width: Float,
        height: Float,
        elementCharBase: Int,
        failed: Boolean = false,
    ) {
        val left = (spec.contentWidthPx - width) / 2f
        items += PageItem.ImageBox(elementIndex, resourceId, left, usedHeight, width, height, failed)
        usedHeight += height
        contentBottom = usedHeight
        if (startChar < 0) startChar = elementCharBase
        endChar = maxOf(endChar, elementCharBase)
    }
    fun addGap(gap: Float) {
        if (items.isNotEmpty()) usedHeight += gap
    }
    fun ensureGap(gap: Float) {
        if (gap > 0f && items.isNotEmpty()) usedHeight = maxOf(usedHeight, contentBottom + gap)
    }
    fun addLeadingSpace(space: Float) {
        usedHeight += space
    }
    fun noteCharEnd(offset: Int) {
        if (items.isNotEmpty()) endChar = maxOf(endChar, offset)
    }
    fun seal(chapterIndex: Int, pageIndex: Int, keepTrailingGap: Boolean = true): PageSpec =
        PageSpec(
            chapterIndex, pageIndex, items.toList(), startChar.coerceAtLeast(0), endChar,
            trailingGapPx = if (keepTrailingGap) (usedHeight - contentBottom).coerceAtLeast(0f) else 0f,
        )
    private companion object {
        const val EPSILON = 0.5f
    }
}
private fun MeasuredParagraph.withAnnotations(
    colorSpans: List<TextColorSpan>,
    links: List<TextLink>,
    footnotes: List<FootnoteRef>,
): MeasuredParagraph {
    if (colorSpans.isEmpty() && links.isEmpty() && footnotes.isEmpty()) return this
    return AnnotatedMeasuredParagraph(this, colorSpans, links, footnotes)
}
private class AnnotatedMeasuredParagraph(
    private val delegate: MeasuredParagraph,
    override val colorSpans: List<TextColorSpan>,
    override val links: List<TextLink>,
    override val footnotes: List<FootnoteRef>,
) : MeasuredParagraph by delegate, RubyParagraph {
    override val rubyLayout: RubyLayout?
        get() = (delegate as? RubyParagraph)?.rubyLayout
}
