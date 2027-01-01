package me.rerere.rikkahub.ui.pages.setting

import org.junit.Assert.assertEquals
import org.junit.Test

class TavilyApiKeysTest {
    @Test
    fun `split keeps one empty field for empty config`() {
        assertEquals(listOf(""), splitTavilyApiKeys(""))
    }

    @Test
    fun `split accepts newline comma and whitespace separated keys`() {
        assertEquals(
            listOf("key-a", "key-b", "key-c"),
            splitTavilyApiKeys("key-a\nkey-b, key-c"),
        )
    }

    @Test
    fun `join writes newline separated keys that the roulette splits`() {
        assertEquals("key-a\nkey-b", joinTavilyApiKeys(listOf("key-a", "key-b")))
    }
}
