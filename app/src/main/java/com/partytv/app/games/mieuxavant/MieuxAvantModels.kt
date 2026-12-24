package com.partytv.app.games.mieuxavant

import com.partytv.app.core.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class MieuxAvantPhase {
    LOADING,
    LISTENING,
    VOTING,
    YEAR_REVEAL,
    FINALE_VOTE,
    GAME_OVER,
    ERROR
}

@Serializable
data class MieuxAvantConfig(
    val genre: String = "variete_fr",
    val decade: Int = 1980,
    val clipSeconds: Int = 20,
    val voteSeconds: Int = 20
)

@Serializable
data class SongDbEntry(
    val title: String,
    val artist: String,
    val deezer_query: String
)

data class ResolvedYearTrack(
    val index: Int,
    val title: String,
    val artist: String,
    val coverUrl: String,
    val previewUrl: String,
    val deezerTrackId: Long
)

@Serializable
data class MieuxAvantTrackView(
    val index: Int,
    val title: String,
    val artist: String,
    val coverUrl: String = "",
    val previewUrl: String = "",
    val deezerTrackId: Long = 0L,
    val status: String = "UPCOMING", // PLAYED | PLAYING | UPCOMING
    val voteCount: Int = 0
)

@Serializable
data class SavedHitView(
    val year: Int,
    val title: String,
    val artist: String,
    val coverUrl: String = "",
    val previewUrl: String = "",
    val deezerTrackId: Long = 0L,
    val voteCount: Int = 0,
    val votersNames: List<String> = emptyList()
)

@Serializable
data class MieuxAvantPlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val avatar: String,
    val selfieBase64: String? = null,
    val isHost: Boolean = false,
    val isBot: Boolean = false,
    val connected: Boolean = true,
    val score: Int = 0,
    val lastDelta: Int = 0,
    val streak: Int = 0,
    val hasVoted: Boolean = false,
    val votedTrackIndex: Int? = null,
    val selectedTrackIndex: Int? = null,
    val badgeTitle: String? = null
)

@Serializable
data class MieuxAvantStatePayload(
    val type: String = "mieux_avant_state",
    val phase: MieuxAvantPhase,
    val genre: String = "variete_fr",
    val decade: Int = 1980,
    val decadeLabel: String = "ANNÉES 80",
    val currentYear: Int = 1980,
    val yearIndex: Int = 0,
    val totalYears: Int = 10,
    val currentTrackIndex: Int = 0,
    val remainingMs: Long = 0L,
    val totalMs: Long = 20_000L,
    val clipSeconds: Int = 20,
    val isAudioPlaying: Boolean = false,
    val tracks: List<MieuxAvantTrackView> = emptyList(),
    val players: List<MieuxAvantPlayerView> = emptyList(),
    val yearWinnerTrackIndex: Int? = null,
    val yearWinnerTieBreak: Boolean = false,
    val savedPlaylist: List<SavedHitView> = emptyList(),
    val finaleWinnerIndex: Int? = null,
    val yourPlayerId: String? = null,
    val yourSelectedIndex: Int? = null,
    val yourLockedIndex: Int? = null,
    val canSkip: Boolean = false,
    val errorMessage: String? = null
)
