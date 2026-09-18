package id.my.f1zz.bacawok.core.epub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceholderEpubParserTest {

    @Test
    fun `parsing reports failure as a value instead of throwing`() {
        val result = PlaceholderEpubParser.parse(ByteArray(0))

        assertTrue(result is EpubParseResult.Malformed)
        assertEquals(
            PlaceholderEpubParser.NOT_IMPLEMENTED_REASON,
            (result as EpubParseResult.Malformed).reason,
        )
    }

    @Test
    fun `parsing arbitrary bytes never throws`() {
        val result = PlaceholderEpubParser.parse("not an epub".toByteArray())

        assertTrue(result is EpubParseResult.Malformed)
    }
}
