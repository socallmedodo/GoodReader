package com.goodreader.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfOffsetCodecTest {
    @Test
    fun encodesPageAndCharacterOffsetsWithoutOverlap() {
        val encoded = PdfOffsetCodec.encode(pageIndex = 42, characterOffset = 987)
        assertEquals(42, PdfOffsetCodec.pageIndex(encoded))
        assertEquals(987, PdfOffsetCodec.characterOffset(encoded))
    }

    @Test
    fun clampsCharacterOffsetWithinPageStride() {
        val encoded = PdfOffsetCodec.encode(pageIndex = 1, characterOffset = Int.MAX_VALUE)
        assertEquals(1, PdfOffsetCodec.pageIndex(encoded))
        assertEquals(PdfOffsetCodec.MAX_PAGE_CHARS, PdfOffsetCodec.characterOffset(encoded))
    }

    @Test
    fun supportsThousandsOfPdfPages() {
        val encoded = PdfOffsetCodec.encode(pageIndex = 12_345, characterOffset = 12_345)
        assertEquals(12_345, PdfOffsetCodec.pageIndex(encoded))
        assertEquals(12_345, PdfOffsetCodec.characterOffset(encoded))
    }
}
