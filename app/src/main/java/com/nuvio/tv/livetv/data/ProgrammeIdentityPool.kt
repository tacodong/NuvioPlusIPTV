package com.nuvio.tv.livetv.data

/** A bounded table for sharing repeated text during a single read. */
internal class ProgrammeIdentityPool(
    private val maxEntries: Int = 128,
    private val maxLength: Int = 128
) {
    private val values = HashMap<String, String>()

    fun share(value: String?): String? {
        if (value == null || value.length > maxLength) return value
        values[value]?.let { return it }
        if (values.size < maxEntries) values[value] = value
        return value
    }
}
