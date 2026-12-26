package com.goldeniptv.player.data.model

enum class MediaKind { LIVE, MOVIE, SERIES, EPISODE }

data class MediaItem(
    val id: String,
    val title: String,
    val kind: MediaKind,
    val streamUrl: String = "",
    val category: String = "Uncategorized",
    val posterUrl: String = "",
    val logoUrl: String = "",
    val epgId: String = "",
    val extension: String = "",
    val sourceKey: String = "default",
    /** Provider category identifier; keeps identically named categories distinct. */
    val categoryId: String = "",
    /** Zero-based position in the provider's category response or first-seen M3U group order. */
    val categoryOrder: Int = Int.MAX_VALUE,
    /** Provider added/last-modified time in epoch milliseconds; zero means the source did not supply it. */
    val catalogueTimestampMs: Long = 0L,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val platformHints: List<String> = emptyList(),
    val secondaryCategories: List<String> = emptyList(),
    val details: MediaDetails = MediaDetails(),
    val parentSeriesId: String = ""
) {
    val categoryKey: String
        get() {
            val normalizedCategory = category.trim().ifBlank { "Uncategorized" }
            val identity = categoryId.ifBlank { normalizedCategory }
            return "${kind.name}:$identity"
        }
}

data class MediaDetails(
    val plot: String = "", val cast: String = "", val genre: String = "",
    val year: String = "", val rating: String = "", val duration: String = "",
    val poster: String = "", val tmdbId: Int? = null, val imdbId: String = "",
    val originalTitle: String = ""
) {
    fun withFallback(other: MediaDetails) = MediaDetails(
        plot.ifBlank { other.plot }, cast.ifBlank { other.cast }, genre.ifBlank { other.genre },
        year.ifBlank { other.year }, rating.ifBlank { other.rating }, duration.ifBlank { other.duration },
        poster.ifBlank { other.poster }, tmdbId ?: other.tmdbId,
        imdbId.ifBlank { other.imdbId }, originalTitle.ifBlank { other.originalTitle }
    )
}

data class MediaCategoryOption(
    val key: String,
    val label: String,
    val count: Int,
    val order: Int,
    val firstSeenIndex: Int
)

data class XtreamCredentials(
    val serverUrl: String,
    val username: String,
    val password: String,
    val preferredLiveExtension: String = ""
)

data class EpgProgram(
    val channelId: String,
    val title: String,
    val description: String,
    val startEpochMs: Long,
    val endEpochMs: Long
)

data class XtreamAccount(
    val username: String,
    val status: String,
    val expiresAt: String,
    val maxConnections: Int,
    val createdAt: String = "",
    val activeConnections: Int? = null,
    val isTrial: Boolean = false,
    val explicitlyVerified: Boolean = false
)


data class SavedSource(
    val id: String,
    val name: String,
    val type: String,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val playlistUrl: String = "",
    val epgUrl: String = ""
)

data class UserProfile(
    val id: String,
    val name: String,
    val isDefault: Boolean = false,
    val activationCode: String = "",
    val username: String = "",
    val password: String = "",
    val avatarId: Int = 0
)

data class WatchHistoryEntry(
    val item: MediaItem,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
)

internal fun List<MediaItem>.inPlaybackOrder(): List<MediaItem> =
    sortedWith(compareBy<MediaItem> { it.seasonNumber ?: Int.MAX_VALUE }
        .thenBy { it.episodeNumber ?: Int.MAX_VALUE })


