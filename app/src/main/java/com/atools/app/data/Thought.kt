package com.atools.app.data

/**
 * A single captured thought. Text is always saved; a photo and/or a location
 * fix are optional. Voice input is transcribed into [content], not stored
 * as an audio file.
 */
data class Thought(
    val id: Long = 0L,
    val content: String,
    val photoPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
)
