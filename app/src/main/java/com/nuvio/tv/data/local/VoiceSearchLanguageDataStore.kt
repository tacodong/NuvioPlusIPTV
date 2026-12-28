package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The languages a profile speaks to voice search in, and which one the mic listens for next.
 *
 * Languages are BCP 47 tags (for example "en-US", "zh-CN"). [DEVICE_LANGUAGE] leaves the choice
 * to the speech service, which is how voice search behaved before languages could be picked.
 */
data class VoiceSearchLanguages(
    val chosen: List<String> = listOf(VoiceSearchLanguageDataStore.DEVICE_LANGUAGE),
    val active: String = VoiceSearchLanguageDataStore.DEVICE_LANGUAGE
)

@Singleton
class VoiceSearchLanguageDataStore @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager
) {
    companion object {
        const val DEVICE_LANGUAGE = "device"
        private const val FEATURE = "voice_search_languages"
        private const val SEPARATOR = ","
    }

    private fun store(profileId: Int = profileManager.activeProfileId.value) =
        factory.get(profileId, FEATURE)

    private val chosenKey = stringPreferencesKey("chosen")
    private val activeKey = stringPreferencesKey("active")

    @OptIn(ExperimentalCoroutinesApi::class)
    val languages: Flow<VoiceSearchLanguages> = profileManager.activeProfileId.flatMapLatest { profileId ->
        factory.get(profileId, FEATURE).data.map { prefs ->
            normalize(parse(prefs[chosenKey]), prefs[activeKey])
        }
    }

    /** Saves the picked languages, in the order given. An empty pick falls back to the device language. */
    suspend fun setChosen(tags: List<String>) {
        store().edit { prefs ->
            val current = normalize(parse(prefs[chosenKey]), prefs[activeKey])
            val updated = normalize(tags, current.active)
            prefs[chosenKey] = updated.chosen.joinToString(SEPARATOR)
            prefs[activeKey] = updated.active
        }
    }

    /** Moves the mic on to the next picked language, wrapping round to the first. */
    suspend fun cycleActive() {
        store().edit { prefs ->
            val current = normalize(parse(prefs[chosenKey]), prefs[activeKey])
            val index = current.chosen.indexOf(current.active)
            prefs[activeKey] = current.chosen[(index + 1) % current.chosen.size]
        }
    }

    private fun parse(raw: String?): List<String> =
        raw.orEmpty().split(SEPARATOR).map { it.trim() }.filter { it.isNotEmpty() }

    private fun normalize(chosen: List<String>, active: String?): VoiceSearchLanguages {
        val tags = chosen.distinct().ifEmpty { listOf(DEVICE_LANGUAGE) }
        return VoiceSearchLanguages(
            chosen = tags,
            active = active?.takeIf { it in tags } ?: tags.first()
        )
    }
}
