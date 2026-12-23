package com.partytv.app.games.dixcord

import com.partytv.app.core.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class DixCordPhase {
    WRITING,
    REVEALING,
    ROUND_RESULT,
    GAME_OVER
}

@Serializable
data class DixCordTheme(
    val id: String,
    val theme: String,
    val minLabel: String = "PIRE / NUL (1)",
    val maxLabel: String = "TOP / GÉNIAL (10)",
    val category: String = "fun",
    val botAnswers: List<String> = emptyList()
)

@Serializable
data class DixCordPlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val isCapTen: Boolean = false,
    val hasSubmitted: Boolean = false,
    val score: Int = 0
)

@Serializable
data class DixCordCardView(
    val playerId: String,
    val playerName: String,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val cardIndex: Int = 1,
    val hasSubmitted: Boolean = false,
    val answerText: String = "",
    val revealed: Boolean = false,
    val secretNumber: Int? = null,
    val revealOrder: Int? = null,
    val isError: Boolean = false,
    val isHighlighted: Boolean = false
)

@Serializable
data class DixCordStatePayload(
    val type: String = "dix_cord_state",
    val phase: DixCordPhase = DixCordPhase.WRITING,
    val roundNumber: Int = 1,
    val totalRounds: Int = 5,
    val capTenId: String = "",
    val capTenName: String = "",
    val nextCapTenName: String = "",
    val lives: Int = 4,
    val maxLives: Int = 4,
    val teamScore: Int = 0,
    val roundPointsEarned: Int = 0,
    val perfectRound: Boolean = false,
    val theme: String = "",
    val minLabel: String = "PIRE / NUL",
    val maxLabel: String = "TOP / GÉNIAL",
    val lastRevealedNumber: Int = 0,
    val lastRevealedPlayerName: String? = null,
    val focusedCardPlayerId: String? = null,
    val statusBanner: String = "",
    val subStatusBanner: String = "",
    val timerRemainingSec: Int = 0,
    val timerMaxSec: Int = 0,
    val submittedCount: Int = 0,
    val expectedCount: Int = 0,
    val lastEventKind: String = "",
    val lastEventSeq: Long = 0L,
    val players: List<DixCordPlayerView> = emptyList(),
    val cards: List<DixCordCardView> = emptyList(),
    // Mobile private fields
    val myPlayerId: String? = null,
    val myIsCapTen: Boolean = false,
    val mySecretNumber: Int? = null,
    val myHasSubmitted: Boolean = false,
    val myAnswerText: String? = null,
    val errorMessage: String? = null
)
