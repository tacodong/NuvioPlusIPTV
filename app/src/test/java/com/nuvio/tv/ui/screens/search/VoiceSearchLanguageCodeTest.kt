package com.nuvio.tv.ui.screens.search

import com.nuvio.tv.data.local.VoiceSearchLanguageDataStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSearchLanguageCodeTest {
    @Test
    fun `a language shows its code without the region`() {
        val chosen = listOf("en-US", "hu-HU", "yue-HK")
        assertEquals(listOf("EN", "HU", "YUE"), chosen.map { voiceSearchLanguageCode(it, chosen) })
    }

    @Test
    fun `two picked versions of a language show their regions`() {
        val chosen = listOf("en-US", "en-GB", "zh-CN")
        assertEquals(listOf("EN-US", "EN-GB", "ZH"), chosen.map { voiceSearchLanguageCode(it, chosen) })
    }

    @Test
    fun `Hebrew and Indonesian use their current codes`() {
        assertEquals("HE", voiceSearchLanguageCode("he-IL", listOf("he-IL")))
        assertEquals("ID", voiceSearchLanguageCode("id-ID", listOf("id-ID")))
    }

    @Test
    fun `every offered language can be told apart and fits the button`() {
        val all = VOICE_SEARCH_LANGUAGE_OPTIONS - VoiceSearchLanguageDataStore.DEVICE_LANGUAGE
        val codes = all.map { voiceSearchLanguageCode(it, all) }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.all { it.length <= 5 })
    }
}
