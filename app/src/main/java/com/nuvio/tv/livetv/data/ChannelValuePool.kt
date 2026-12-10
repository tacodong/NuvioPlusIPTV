package com.nuvio.tv.livetv.data

import com.nuvio.tv.livetv.model.CatchupInfo

/**
 * One shared copy of the values that repeat from channel to channel while a channel list is
 * built: group names and ids, catch-up details, guide languages. Reading a playlist made a new
 * copy of each for every channel (hundreds of groups, but a copy per channel: tens of thousands
 * of identical strings on big playlists). Kept only while the list is built.
 */
internal class ChannelValuePool {
    private val strings = HashMap<String, String>()
    private val catchups = HashMap<CatchupInfo, CatchupInfo>()

    fun string(value: String): String = strings.putIfAbsent(value, value) ?: value

    fun stringOrNull(value: String?): String? = value?.let(::string)

    fun catchup(value: CatchupInfo?): CatchupInfo? = value?.let { catchups.putIfAbsent(it, it) ?: it }

    companion object {
        /** The channel's tvg-name, as the name itself when the two read the same (Xtream lists repeat it). */
        fun tvgName(tvgName: String?, name: String): String? = if (tvgName == name) name else tvgName
    }
}
