package com.atools.app.data

/**
 * Plain-text interchange for thoughts. One thought per line, fields joined
 * by a real TAB character. Text fields are escaped so a thought may still
 * contain newlines and tabs without breaking the layout.
 *
 * Field order: createdAt(ms) <TAB> content <TAB> location <TAB> latitude <TAB> longitude
 * Photos are intentionally NOT included (text-only export).
 */
object ThoughtTextIo {

    fun serialize(thoughts: List<Thought>): String = buildString {
        for (t in thoughts) {
            append(t.createdAt)
            append('\t')
            append(escape(t.content))
            append('\t')
            append(escape(t.locationName ?: ""))
            append('\t')
            append(t.latitude?.toString() ?: "")
            append('\t')
            append(t.longitude?.toString() ?: "")
            append('\n')
        }
    }

    fun parse(text: String): List<Thought> {
        val now = System.currentTimeMillis()
        val result = mutableListOf<Thought>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val parts = line.split('\t', limit = 5)
            if (parts.size < 5) continue
            val createdAt = parts[0].trim().toLongOrNull() ?: now
            val content = unescape(parts[1])
            val location = unescape(parts[2]).ifBlank { null }
            val lat = parts[3].trim().toDoubleOrNull()
            val lon = parts[4].trim().toDoubleOrNull()
            result += Thought(
                content = content,
                locationName = location,
                latitude = lat,
                longitude = lon,
                createdAt = createdAt,
            )
        }
        return result
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '\t' -> append("\\t")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> { append('\t'); i += 2; continue }
                    'n' -> { append('\n'); i += 2; continue }
                    'r' -> { append('\r'); i += 2; continue }
                    '\\' -> { append('\\'); i += 2; continue }
                }
            }
            append(ch)
            i++
        }
    }
}
