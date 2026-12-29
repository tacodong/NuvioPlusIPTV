package com.nuvio.tv.domain.model

data class TmdbSettings(
    val enabled: Boolean = false,
    val modernHomeEnabled: Boolean = false,
    val enrichContinueWatching: Boolean = true,
    // TMDB language preference (ISO-639-1, default English)
    val language: String = "en",
    // Group: Artwork (logo, backdrop)
    val useArtwork: Boolean = true,
    // Group: Basic Info (description, genres, rating)
    val useBasicInfo: Boolean = true,
    // Group: Details (runtime, status, country, language)
    val useDetails: Boolean = true,
    // Group: Credits (cast with photos, director, writer)
    val useCredits: Boolean = true,
    // Group: Production companies
    val useProductions: Boolean = true,
    // Group: Networks (logo)
    val useNetworks: Boolean = true,
    // Group: Episodes (episode titles, overviews, thumbnails)
    val useEpisodes: Boolean = true,
    val useSeasonPosters: Boolean = false,
    // Group: Trailers (TMDB trailer candidates merged into detail metadata)
    val useTrailers: Boolean = true,
    // Group: Recommendations (more like this)
    val useMoreLikeThis: Boolean = true,
    // Group: Collections
    val useCollections: Boolean = true, // Live TV (fork)
    val preferOriginalLanguage: Boolean = false,
    val originalLanguageOnly: List<String> = emptyList(),
    val originalLanguageOptOut: Set<String> = emptySet()
) {
    val originalLanguagePreference: OriginalLanguagePreference?
        get() = if (enabled && preferOriginalLanguage) OriginalLanguagePreference(originalLanguageOnly) else null

    fun originalLanguagePreferenceFor(tmdbId: String, type: ContentType): OriginalLanguagePreference? =
        originalLanguagePreference?.takeUnless { tmdbOriginalLanguageKey(tmdbId, type) in originalLanguageOptOut }
}

fun tmdbOriginalLanguageKey(tmdbId: String, type: ContentType): String {
    val tmdbType = if (type == ContentType.SERIES || type == ContentType.TV) "tv" else "movie"
    return "$tmdbType:$tmdbId"
}

class OriginalLanguagePreference(languages: List<String> = emptyList()) {
    val languages = normalizeOriginalLanguageOnly(languages)

    override fun equals(other: Any?): Boolean =
        other is OriginalLanguagePreference && languages == other.languages

    override fun hashCode(): Int = languages.hashCode()
}

fun normalizeOriginalLanguageOnly(languages: Iterable<String>): List<String> = languages
    .map { it.trim().lowercase() }
    .filter { it.length == 2 && it.all { char -> char in 'a'..'z' } }
    .distinct()
    .sorted()
