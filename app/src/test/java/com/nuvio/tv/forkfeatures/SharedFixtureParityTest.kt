package com.nuvio.tv.forkfeatures

// Live TV (fork): checks this fork's own code against the fixtures shared with the Desktop and
// Smart TV forks (shared/nuvio-fork-features). The app does not use the shared library; these
// tests only say where Android TV agrees with the other forks and where it does not.
//
// Each test lists the cases where Android TV gives a different answer. A new difference fails
// the test, and so does fixing a listed one: then take it off the list, and update the
// fork's column in shared/nuvio-fork-features/FEATURES.md.

import com.nuvio.tv.core.tmdb.OriginalLanguageText
import com.nuvio.tv.core.tmdb.originalEpisodeLocale
import com.nuvio.tv.core.tmdb.originalLanguageText
import com.nuvio.tv.core.tmdb.originalLogoLanguages
import com.nuvio.tv.core.tmdb.pickOriginalLogo
import com.nuvio.tv.core.tmdb.wantsOriginalSearchText
import com.nuvio.tv.data.local.AVAILABLE_SUBTITLE_LANGUAGES
import com.nuvio.tv.data.local.AVAILABLE_TMDB_LANGUAGES
import com.nuvio.tv.data.local.VoiceSearchLanguageDataStore
import com.nuvio.tv.data.local.VoiceSearchLanguages
import com.nuvio.tv.data.remote.api.TmdbCountry
import com.nuvio.tv.data.remote.api.TmdbDetailsResponse
import com.nuvio.tv.data.remote.api.TmdbImage
import com.nuvio.tv.data.remote.api.TmdbTranslation
import com.nuvio.tv.data.remote.api.TmdbTranslationData
import com.nuvio.tv.data.remote.api.TmdbTranslationsResponse
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.OriginalLanguagePreference
import com.nuvio.tv.domain.model.tmdbOriginalLanguageKey
import com.nuvio.tv.inMemoryStoreFactory
import com.nuvio.tv.livetv.ui.LiveTvSearchBridge
import com.nuvio.tv.livetv.ui.titleMarks
import com.nuvio.tv.profileManagerMock
import com.nuvio.tv.ui.screens.player.PlayerSubtitleUtils
import com.nuvio.tv.ui.screens.search.VOICE_SEARCH_LANGUAGE_OPTIONS
import com.nuvio.tv.ui.screens.search.voiceSearchLanguageCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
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
        assertKnown(differences, emptySet())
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
        assertKnown(differences, emptySet())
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

    @Test
    fun originalLanguageApplies() {
        for (case in originalLanguage.list("applies")) {
            val actual = wantsOriginalSearchText(case.preference(), case.strOrNull("originalLanguage"), case.str("locale"))
            assertEquals(case.bool("expected"), actual, case.toString())
        }
    }

    @Test
    fun originalLanguageEpisodeLocale() {
        for (case in originalLanguage.list("episodeLocale")) {
            val actual = originalEpisodeLocale(
                case.preference(), case.strOrNull("originalLanguage"), case.strOrNull("originCountry"), case.str("locale"),
            )
            assertEquals(case.strOrNull("expected"), actual, case.toString())
        }
    }

    /** TMDB names a movie's title "title" and a show's "name", so each case runs as both. */
    @Test
    fun originalLanguageTitlesAndDescriptions() {
        for (case in originalLanguage.list("text")) for (isMovie in listOf(true, false)) {
            val originalTitle = case.strOrNull("originalTitle")
            val details = TmdbDetailsResponse(
                id = 1,
                originalTitle = originalTitle.takeIf { isMovie },
                originalName = originalTitle.takeUnless { isMovie },
                originalLanguage = case.strOrNull("originalLanguage"),
                originCountry = case.getValue("originCountries").strings(),
                productionCountries = case.getValue("productionCountries").strings().map { TmdbCountry(iso31661 = it) },
                translations = TmdbTranslationsResponse(translations = case.list("translations").map {
                    val title = it.strOrNull("title")
                    TmdbTranslation(
                        iso6391 = it.strOrNull("language"),
                        iso31661 = it.strOrNull("region"),
                        data = TmdbTranslationData(
                            title = title.takeIf { isMovie },
                            name = title.takeUnless { isMovie },
                            overview = it.strOrNull("overview"),
                        ),
                    )
                }),
            )
            val expected = case.getValue("expected").takeUnless { it is JsonNull }?.let {
                val text = case.obj("expected")
                OriginalLanguageText(text.strOrNull("title"), text.strOrNull("overview"))
            }
            val actual = originalLanguageText(details, isMovie, case.str("locale"), case.preference())
            assertEquals(expected, actual, "${case.str("note")} (movie=$isMovie)")
        }
    }

    @Test
    fun originalLanguageLogos() {
        for (case in originalLanguage.list("logoLanguages")) {
            assertEquals(case.getValue("expected").strings(), originalLogoLanguages(case.str("originalLanguage")))
        }
        for (case in originalLanguage.list("pickLogo")) {
            val logos = case.list("logos").map {
                TmdbImage(it.strOrNull("path"), it.strOrNull("language"), it.strOrNull("region"), it.strOrNull("rating")?.toDouble())
            }
            val actual = pickOriginalLogo(logos, case.str("originalLanguage"), case.str("locale"))
            assertEquals(case.strOrNull("expected"), actual, case.toString())
        }
    }

    @Test
    fun originalLanguageTitleKeys() {
        for (case in originalLanguage.list("titleKey")) {
            val type = if (case.bool("isSeries")) ContentType.SERIES else ContentType.MOVIE
            assertEquals(case.str("expected"), tmdbOriginalLanguageKey(case.str("tmdbId"), type))
        }
    }

    @Test
    fun voiceSearchLanguageOptions() {
        assertEquals(voice.getValue("options").strings(), VOICE_SEARCH_LANGUAGE_OPTIONS)
    }

    @Test
    fun voiceSearchLanguageCodes() {
        for (case in voice.list("codes")) {
            val chosen = case.getValue("chosen").strings()
            val expected = case.obj("expected")
            // Device language has no code: its button says "Auto".
            assertEquals(
                expected.mapValues { (tag, _) -> expected.str(tag) },
                chosen.filter { it != VoiceSearchLanguageDataStore.DEVICE_LANGUAGE }
                    .associateWith { voiceSearchLanguageCode(it, chosen) },
                case.toString(),
            )
        }
    }

    /** The rules are private to the data store, so this saves each pick and reads it back. */
    @Test
    fun voiceSearchLanguagePicks() = runBlocking {
        for (case in voice.list("normalize")) {
            val store = VoiceSearchLanguageDataStore(inMemoryStoreFactory(), profileManagerMock())
            // The language in use before Save.
            case.strOrNull("active")?.let { store.setChosen(listOf(it)) }
            store.setChosen(case.getValue("chosen").strings())
            val expected = case.obj("expected")
            assertEquals(
                VoiceSearchLanguages(expected.getValue("chosen").strings(), expected.str("active")),
                store.languages.first(),
                case.toString(),
            )
            store.cycleActive()
            assertEquals(case.str("nextActive"), store.languages.first().active, case.toString())
        }
    }

    private val originalLanguage get() = Fixtures.read("multi-language", "original-language.json")

    /** The fixtures' null means the option is off, [] that every language is picked. */
    private fun JsonObject.preference(): OriginalLanguagePreference? =
        getValue("languages").takeUnless { it is JsonNull }?.let { OriginalLanguagePreference(it.strings()) }

    private val voice get() = Fixtures.read("voice-search-languages", "voice-search-languages.json")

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
}
