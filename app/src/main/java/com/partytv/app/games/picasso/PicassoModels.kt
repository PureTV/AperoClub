package com.partytv.app.games.picasso

import com.partytv.app.core.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class PicassoDifficulty(val id: String, val labelFr: String) {
    CLASSIQUE("classique", "Classique (Libre)"),
    FACILE("facile", "Facile"),
    MOYEN("moyen", "Moyen"),
    DIFFICILE("difficile", "Difficile");

    companion object {
        fun fromId(id: String?): PicassoDifficulty =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIQUE
    }
}

@Serializable
enum class PicassoPhase {
    WRITING_INITIAL,
    PLAYING_TURN,
    REVEALING,
    GAME_OVER
}

@Serializable
enum class PicassoStepType {
    PROMPT,
    DRAWING,
    GUESS
}

@Serializable
enum class PicassoMobileRole {
    WRITE_PROMPT,
    DRAW,
    GUESS,
    WAIT,
    VOTE_REVEAL,
    GAME_OVER
}

@Serializable
data class PicassoPlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val score: Int = 0,
    val hasSubmitted: Boolean = false
)

@Serializable
data class PicassoStepView(
    val stepIndex: Int,
    val type: PicassoStepType,
    val authorId: String,
    val authorName: String,
    val authorColorHex: String,
    val text: String? = null,
    val imageDataUrl: String? = null,
    val voteCount: Int = 0,
    val revealed: Boolean = true
)

@Serializable
data class PicassoChainView(
    val chainId: String,
    val ownerId: String,
    val ownerName: String,
    val ownerColorHex: String,
    val steps: List<PicassoStepView> = emptyList()
)

@Serializable
data class PicassoStatePayload(
    val type: String = "picasso_state",
    val phase: PicassoPhase = PicassoPhase.WRITING_INITIAL,
    val difficulty: String = "classique",
    val difficultyLabel: String = "Classique (Libre)",
    val drawSeconds: Int = 60,
    val currentTurn: Int = 1,
    val totalTurns: Int = 3,
    val roundLabel: String = "MANCHE 1 / 3",
    val turnKind: String = "WRITE", // WRITE, DRAW, GUESS, REVEAL, GAME_OVER
    val timerRemainingSec: Int = 0,
    val timerMaxSec: Int = 0,
    val statusBanner: String = "",
    val players: List<PicassoPlayerView> = emptyList(),
    val submittedCount: Int = 0,
    val expectedCount: Int = 0,
    // TV Reveal fields
    val revealedChainIndex: Int = 0,
    val totalChains: Int = 0,
    val revealedStepCount: Int = 0,
    val autoPlayReveal: Boolean = true,
    val currentChain: PicassoChainView? = null,
    // Mobile private fields
    val myPlayerId: String? = null,
    val myScore: Int = 0,
    val myRole: PicassoMobileRole = PicassoMobileRole.WAIT,
    val myHasSubmitted: Boolean = false,
    val myPromptText: String? = null,
    val mySourceAuthorName: String? = null,
    val mySourceDrawing: String? = null,
    val myRandomSuggestion: String? = null,
    val myVotedStepIndex: Int? = null,
    val errorMessage: String? = null
)
