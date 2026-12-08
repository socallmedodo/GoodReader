package com.goodreader.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goodreader.app.data.PdfOffsetCodec
import com.goodreader.app.data.PdfSearchMatch
import com.goodreader.app.data.PdfTextPage
import com.goodreader.app.model.HighlightRange
import kotlin.math.max
import kotlin.math.min

private val PdfHighlightOptions = listOf(
    0xFFFFE08AL to Color(0xFFFFE08A),
    0xFFB9E6C7L to Color(0xFFB9E6C7),
    0xFFAEDDF5L to Color(0xFFAEDDF5),
    0xFFF2C4D8L to Color(0xFFF2C4D8),
)

@Composable
internal fun PdfTextInteractionOverlay(
    pageIndex: Int,
    bitmap: Bitmap,
    pageText: PdfTextPage?,
    isPreparing: Boolean,
    textError: String?,
    highlights: List<HighlightRange>,
    searchMatch: PdfSearchMatch?,
    foreground: Color,
    secondary: Color,
    divider: Color,
    barBackground: Color,
    onRequestText: (Int) -> Unit,
    onHighlight: (Int, Int, Long) -> Unit,
    onCreateNote: (Int, Int, String) -> Unit,
    onShareQuote: (String) -> Unit,
    onAskAI: (String, String) -> Unit,
) {
    var selection by remember(pageIndex) { mutableStateOf<Pair<Int, Int>?>(null) }
    var selectionAnchorStart by remember(pageIndex) { mutableIntStateOf(-1) }
    var selectionAnchorEnd by remember(pageIndex) { mutableIntStateOf(-1) }
    var pendingPoint by remember(pageIndex) { mutableStateOf<Pair<Float, Float>?>(null) }

    fun applyWordSelection(textPage: PdfTextPage, character: Int) {
        val word = textPage.wordRangeAt(character) ?: return
        selectionAnchorStart = word.first
        selectionAnchorEnd = word.second
        selection = word
    }

    LaunchedEffect(pageText, pageIndex, pendingPoint) {
        val page = pageText?.takeIf { it.pageIndex == pageIndex } ?: return@LaunchedEffect
        val point = pendingPoint ?: return@LaunchedEffect
        val character = page.nearestCharacter(point.first, point.second)
        if (character != null) applyWordSelection(page, character)
        pendingPoint = null
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIndex, pageText, bitmap.width, bitmap.height) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            val normalized = normalizedPoint(point, size, bitmap)
                            if (normalized != null) {
                                val page = pageText?.takeIf { it.pageIndex == pageIndex }
                                if (page == null) {
                                    pendingPoint = normalized
                                    onRequestText(pageIndex)
                                } else {
                                    val character = page.nearestCharacter(normalized.first, normalized.second)
                                    if (character != null) applyWordSelection(page, character)
                                }
                            }
                        },
                        onDrag = { change, _ ->
                            val normalized = normalizedPoint(change.position, size, bitmap)
                            val page = pageText?.takeIf { it.pageIndex == pageIndex }
                            if (normalized != null && page != null && selectionAnchorStart >= 0) {
                                val character = page.nearestCharacter(normalized.first, normalized.second)
                                if (character != null) {
                                    val start = min(selectionAnchorStart, character)
                                    val end = max(selectionAnchorEnd, character + 1)
                                    selection = start to end
                                }
                            } else if (normalized != null && page == null) {
                                pendingPoint = normalized
                                onRequestText(pageIndex)
                            }
                            change.consume()
                        },
                    )
                },
        ) {
            val page = pageText?.takeIf { it.pageIndex == pageIndex } ?: return@Canvas
            val pageRect = fittedPageRect(size.width, size.height, bitmap.width, bitmap.height)

            highlights.forEach { range ->
                if (range.end <= range.start || PdfOffsetCodec.pageIndex(range.start) != pageIndex) {
                    return@forEach
                }
                val start = PdfOffsetCodec.characterOffset(range.start)
                val end = if (PdfOffsetCodec.pageIndex(range.end - 1) == pageIndex) {
                    PdfOffsetCodec.characterOffset(range.end - 1) + 1
                } else {
                    page.text.length
                }
                drawTextRange(page, start, end, pageRect, Color(range.color).copy(alpha = 0.48f))
            }

            searchMatch?.takeIf { it.pageIndex == pageIndex }?.let { match ->
                drawTextRange(page, match.start, match.end, pageRect, Color(0xFFFFC857).copy(alpha = 0.55f))
            }

            selection?.let { range ->
                drawTextRange(page, range.first, range.second, pageRect, Color(0xFF4C9CE8).copy(alpha = 0.35f))
            }
        }

        val page = pageText?.takeIf { it.pageIndex == pageIndex }
        val activeRange = selection
        val selectedQuote = if (page != null && activeRange != null &&
            activeRange.first >= 0 && activeRange.second <= page.text.length &&
            activeRange.second > activeRange.first
        ) page.text.substring(activeRange.first, activeRange.second).trim() else ""

        if (isPreparing) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter),
                shape = RoundedCornerShape(18.dp),
                color = barBackground.copy(alpha = 0.96f),
                shadowElevation = 3.dp,
            ) {
                Text(
                    "Preparing selectable text…",
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    fontSize = 11.sp,
                    color = foreground,
                )
            }
        } else if (page != null && page.text.isBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = barBackground.copy(alpha = 0.96f),
                shadowElevation = 3.dp,
            ) {
                Text(
                    "No selectable text on this page. It may be a scanned PDF.",
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    fontSize = 11.sp,
                    color = secondary,
                )
            }
        } else if (!textError.isNullOrBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = barBackground.copy(alpha = 0.96f),
                shadowElevation = 3.dp,
            ) {
                Text(
                    textError,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                    fontSize = 11.sp,
                    color = secondary,
                )
            }
        }

        if (page != null && activeRange != null && selectedQuote.isNotBlank()) {
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(
                    start = 10.dp,
                    end = 10.dp,
                    bottom = 10.dp,
                    top = 10.dp,
                ),
                shape = RoundedCornerShape(24.dp),
                color = barBackground,
                shadowElevation = 9.dp,
                tonalElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text("Highlight", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = foreground)
                    PdfHighlightOptions.forEach { (value, tint) ->
                        Box(
                            Modifier
                                .size(25.dp)
                                .clip(CircleShape)
                                .background(tint)
                                .clickable {
                                    onHighlight(
                                        PdfOffsetCodec.encode(pageIndex, activeRange.first),
                                        PdfOffsetCodec.encode(pageIndex, activeRange.second),
                                        value,
                                    )
                                    selection = null
                                    selectionAnchorStart = -1
                                    selectionAnchorEnd = -1
                                },
                        )
                    }
                    Box(Modifier.width(1.dp).height(24.dp).background(divider))
                    TextButton(onClick = {
                        onCreateNote(
                            PdfOffsetCodec.encode(pageIndex, activeRange.first),
                            PdfOffsetCodec.encode(pageIndex, activeRange.second),
                            selectedQuote,
                        )
                        selection = null
                        selectionAnchorStart = -1
                        selectionAnchorEnd = -1
                    }) { Text("Note", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = {
                        val start = (activeRange.first - 280).coerceAtLeast(0)
                        val end = (activeRange.second + 280).coerceAtMost(page.text.length)
                        onAskAI(selectedQuote, page.text.substring(start, end))
                        selection = null
                        selectionAnchorStart = -1
                        selectionAnchorEnd = -1
                    }) { Text("Ask AI", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = { onShareQuote(selectedQuote) }) {
                        Text("Instagram", fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(2.dp))
                }
            }
        }
    }
}

private fun normalizedPoint(point: Offset, canvas: IntSize, bitmap: Bitmap): Pair<Float, Float>? {
    if (canvas.width <= 0 || canvas.height <= 0) return null
    val rect = fittedPageRect(canvas.width.toFloat(), canvas.height.toFloat(), bitmap.width, bitmap.height)
    if (!rect.contains(point)) return null
    return ((point.x - rect.left) / rect.width).coerceIn(0f, 1f) to
        ((point.y - rect.top) / rect.height).coerceIn(0f, 1f)
}

private fun fittedPageRect(containerWidth: Float, containerHeight: Float, imageWidth: Int, imageHeight: Int): Rect {
    if (containerWidth <= 0f || containerHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) {
        return Rect.Zero
    }
    val scale = min(containerWidth / imageWidth, containerHeight / imageHeight)
    val width = imageWidth * scale
    val height = imageHeight * scale
    val left = (containerWidth - width) / 2f
    val top = (containerHeight - height) / 2f
    return Rect(left, top, left + width, top + height)
}

private fun DrawScope.drawTextRange(
    page: PdfTextPage,
    start: Int,
    end: Int,
    pageRect: Rect,
    color: Color,
) {
    if (end <= start || pageRect.width <= 0f || pageRect.height <= 0f) return
    page.glyphs.forEach { glyph ->
        if (glyph.end <= start || glyph.start >= end) return@forEach
        val left = pageRect.left + glyph.left * pageRect.width
        val top = pageRect.top + glyph.top * pageRect.height
        val width = (glyph.width * pageRect.width).coerceAtLeast(1f)
        val height = (glyph.height * pageRect.height).coerceAtLeast(1f)
        drawRoundRect(
            color = color,
            topLeft = Offset(left - 0.5f, top),
            size = Size(width + 1f, height),
            cornerRadius = CornerRadius(2f, 2f),
        )
    }
}
