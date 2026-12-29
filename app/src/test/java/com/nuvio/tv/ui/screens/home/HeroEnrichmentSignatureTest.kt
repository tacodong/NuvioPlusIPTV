package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.TmdbSettings
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

// Live TV (fork)
class HeroEnrichmentSignatureTest {
    private val viewModel = mockk<HomeViewModel>()

    private fun signature(settings: TmdbSettings) = viewModel.heroEnrichmentSignaturePipeline(emptyList(), settings)

    @Test
    fun `the hero reloads when the original-language option, its languages or a title's globe change`() {
        val off = TmdbSettings(enabled = true)
        val on = off.copy(preferOriginalLanguage = true)
        val signatures = listOf(
            off, on, on.copy(originalLanguageOnly = listOf("ko")), on.copy(originalLanguageOptOut = setOf("tv:118759"))
        ).map(::signature)

        assertEquals(signatures.size, signatures.toSet().size)
        // With the option off, what it remembers changes nothing.
        assertEquals(signature(off), signature(off.copy(originalLanguageOptOut = setOf("tv:118759"))))
    }
}
