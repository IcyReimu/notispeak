package com.example.announce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatterTest {
    private val message = "Running late! Start without me.\nBack  soon: https://example.com/map"

    @Test fun `reads only as much as asked`() {
        assertEquals("", Formatter.excerpt(message, ReadMode.SENDER))
        assertEquals("Running late!", Formatter.excerpt(message, ReadMode.SENTENCE))
        assertEquals("Running late! Start without me.", Formatter.excerpt(message, ReadMode.LINE))
        assertEquals("Running late! Start without me. Back soon: a link", Formatter.excerpt(message, ReadMode.FULL))
    }

    @Test fun `long text is cut at a word`() {
        val cut = Formatter.excerpt("word ".repeat(200), ReadMode.SENTENCE)
        assertTrue(cut.length <= 160 && cut.endsWith("word"))
    }

    @Test fun `follow-up announcements start with and`() {
        assertEquals("And from Sam on WhatsApp. Hi", Formatter.joined("From Sam on WhatsApp. Hi"))
    }

    @Test fun `unknown read mode falls back to first sentence`() {
        assertEquals(ReadMode.SENTENCE, ReadMode.of(null))
        assertEquals(ReadMode.SENDER, ReadMode.of("off"))
    }
}
