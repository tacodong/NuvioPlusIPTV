package com.nuvio.tv.forkfeatures

// Live TV (fork): checks this fork's own code against the fixtures shared with the Desktop and
// Smart TV forks (shared/nuvio-fork-features). The app does not use the shared library; these
// tests only say where Android TV agrees with the other forks and where it does not.
//
// Each test lists the cases where Android TV gives a different answer. A new difference fails
// the test, and so does fixing a listed one: then take it off the list, and update the
// fork's column in shared/nuvio-fork-features/FEATURES.md.

import com.nuvio.tv.data.local.AVAILABLE_SUBTITLE_LANGUAGES
import com.nuvio.tv.data.local.AVAILABLE_TMDB_LANGUAGES
import com.nuvio.tv.livetv.ui.LiveTvSearchBridge
import com.nuvio.tv.livetv.ui.titleMarks
import com.nuvio.tv.ui.screens.player.PlayerSubtitleUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import nuvio.forkfeatures.Fixtures
import nuvio.forkfeatures.bool
import nuvio.forkfeatures.list
import nuvio.forkfeatures.obj
import nuvio.forkfeatures.str
import nuvio.forkfeatures.strOrNull
import nuvio.forkfeatures.strings

class SharedFixtureParityTest {

    @Test
    fun titleMarks() {
        val differences = Fixtures.read("tivimate-guide", "title-marks.json").list("titleMarks").mapNotNull { case ->
            val input = case.str("input")
            val e = case.obj("expected")
            val expected = "${e.str("title")} live=${e.bool("live")} new=${e.bool("isNew")}"
            val m = titleMarks(input)
            val actual = "${m.title} live=${m.live} new=${m.isNew}"
            difference(input, actual, expected)
        }
        assertKnown(differences, KNOWN_TITLE_MARKS)
    }

    @Test
    fun smallWords() {
        val differences = Fixtures.read("tivimate-guide", "title-marks.json").list("smallWords").mapNotNull { case ->
            val input = case.str("input")
            difference(input, LiveTvSearchBridge.smallWords(input).toString(), case.getValue("expected").strings().toString())
        }
        assertKnown(differences, emptySet())
    }

    @Test
    fun languageCodes() {
        val differences = Fixtures.read("multi-language", "language-codes.json").list("normalize").mapNotNull { case ->
            val input = case.strOrNull("input") ?: return@mapNotNull null
            val actual = PlayerSubtitleUtils.normalizeLanguageCode(input).ifBlank { null }
            difference(input, actual.toString(), case.strOrNull("expected").toString())
        }
        assertKnown(differences, KNOWN_LANGUAGE_CODES)
    }

    @Test
    fun languageLists() {
        val catalog = Fixtures.read("multi-language", "language-catalog.json")
        assertEquals(
            catalog.list("player").map { it.str("code") },
            AVAILABLE_SUBTITLE_LANGUAGES.map { it.code.casedLikeShared() },
            "player and subtitle language list",
        )
        assertEquals(
            catalog.obj("tmdbMetadata").list("choices").map { it.str("code") },
            AVAILABLE_TMDB_LANGUAGES.map { it.code.casedLikeShared() },
            "TMDB metadata language list",
        )
        // The one known difference in the lists: Android TV stores Brazilian Portuguese as "pt-br".
        assertEquals(
            setOf("pt-br"),
            AVAILABLE_TMDB_LANGUAGES.map { it.code }.toSet() - catalog.obj("tmdbMetadata").list("choices").map { it.str("code") }.toSet(),
        )
    }

    private fun String.casedLikeShared(): String = if (this == "pt-br") "pt-BR" else this

    private fun difference(input: String, actual: String, expected: String): String? =
        if (actual == expected) null else "${input.visible()} → $actual (shared: $expected)"

    private fun String.visible(): String = buildString {
        append('"')
        for (c in this@visible) if (c.code < 0x20 || c.code in 0x7f..0xa0) append("\\u%04x".format(c.code)) else append(c)
        append('"')
    }

    private fun assertKnown(differences: List<String>, known: Set<String>) {
        // Known differences are listed by input, as the test prints it.
        val inputs = differences.map { it.substringBefore(" → ") }
        val new = differences.filterNot { it.substringBefore(" → ") in known }
        val fixed = known.filterNot { it in inputs }
        assertEquals(
            "",
            buildString {
                if (new.isNotEmpty()) append("New differences from the shared fixtures:\n").append(new.joinToString("\n")).append('\n')
                if (fixed.isNotEmpty()) append("Now agree with the shared fixtures; take them off the known list:\n").append(fixed.joinToString("\n"))
            },
        )
    }

    private companion object {
        // Android TV does not join runs of spaces (or no-break spaces) after removing "(NEW)".
        val KNOWN_TITLE_MARKS: Set<String> = setOf(
            "\"Old  Spacing (NEW)\"",
            "\"Nightly\\u00a0News (NEW)\"",
        )
        // Android TV reads "Castellano" as Latin American Spanish, and keeps three-letter
        // codes that carry a region ("ger-CH", "por-BR") instead of mapping them to two letters.
        val KNOWN_LANGUAGE_CODES: Set<String> = setOf(
            "\"Castellano\"",
            "\"ger-CH\"",
            "\"por-BR\"",
        )
    }
}
