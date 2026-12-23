package com.partytv.app.games.sansgene

import com.partytv.app.core.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class SansGenePhase {
    CHOOSING,
    REVEALING,
    PATRON_PICKING,
    ROUND_RESULT,
    GAME_OVER
}

@Serializable
data class SansGeneCard(
    val id: String,
    val text: String,
    val isCustom: Boolean = false,
    val pack: String = "famille"
)

@Serializable
data class SansGenePlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val score: Int = 0,
    val isPatron: Boolean = false,
    val hasSubmitted: Boolean = false,
    val freeCardUsed: Boolean = false
)

@Serializable
data class SansGeneSubmissionView(
    val submissionId: String,
    val text: String,
    val isCustom: Boolean = false,
    val revealed: Boolean = false,
    val authorId: String? = null,
    val authorName: String? = null,
    val authorColorHex: String? = null,
    val authorAvatar: String? = null,
    val isWinner: Boolean = false
)

@Serializable
data class SansGeneStatePayload(
    val type: String = "sans_gene_state",
    val phase: SansGenePhase = SansGenePhase.CHOOSING,
    val roundNumber: Int = 1,
    val targetScore: Int = 7,
    val freeCardEnabled: Boolean = true,
    val handSize: Int = 8,
    val gameMode: String = "mixte",
    val patronId: String = "",
    val patronName: String = "",
    val blackCardText: String = "",
    val statusBanner: String = "",
    val phaseTimerSec: Int = 0,
    val phaseMaxSec: Int = 0,
    val players: List<SansGenePlayerView> = emptyList(),
    val submissions: List<SansGeneSubmissionView> = emptyList(),
    val focusedSubmissionId: String? = null,
    val winnerSubmissionId: String? = null,
    val roundWinnerId: String? = null,
    val roundWinnerName: String? = null,
    val gameWinnerId: String? = null,
    val gameWinnerName: String? = null,
    val submittedCount: Int = 0,
    val expectedSubmissions: Int = 0,
    val myPlayerId: String? = null,
    val myIsPatron: Boolean = false,
    val myHasSubmitted: Boolean = false,
    val mySubmittedText: String? = null,
    val myHand: List<SansGeneCard> = emptyList(),
    val myFreeCardAvailable: Boolean = false,
    val errorMessage: String? = null
)
