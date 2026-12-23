package com.partytv.app.games.bancal

import kotlinx.serialization.Serializable

enum class BancalPhase {
    LOBBY,
    PLAYING,
    ROUND_END,
    GAME_OVER
}

@Serializable
data class BancalBlockDto(
    val type: String,
    val x: Float,
    val y: Float,
    val angle: Float,
    val status: String = "normal"
)

@Serializable
data class BancalPlayerView(
    val id: String,
    val name: String,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val isHost: Boolean = false,
    val isBot: Boolean = false,
    val connected: Boolean = true,
    val height: Float = 0f,
    val peakHeight: Float = 0f,
    val lives: Int = 3,
    val maxLives: Int = 3,
    val state: String = "READY",
    val score: Int = 0,
    val lastRoundPoints: Int = 0,
    val rank: Int = 1,
    val activeAttack: String? = null,
    val activeAttackSeq: Long = 0L,
    val nextType: String = "T",
    val blocks: List<BancalBlockDto> = emptyList()
)

@Serializable
data class BancalEventItem(
    val id: Long,
    val text: String,
    val kind: String = "info"
)

@Serializable
data class BancalAttackEvent(
    val type: String = "bancal_attack_incoming",
    val seq: Long,
    val fromId: String,
    val fromName: String,
    val toId: String,
    val toName: String,
    val attackType: String
)

@Serializable
data class BancalStatePayload(
    val type: String = "bancal_state",
    val phase: BancalPhase = BancalPhase.LOBBY,
    val mode: String = "race30",
    val difficulty: String = "normal",
    val attacksEnabled: Boolean = true,
    val round: Int = 1,
    val totalRounds: Int = 3,
    val targetMeters: Int = 30,
    val timeRemainingSec: Int = 120,
    val roundDurationSec: Int = 120,
    val panicMode: Boolean = false,
    val roundWinnerId: String? = null,
    val roundWinnerName: String? = null,
    val wobbliestPlayerId: String? = null,
    val hostId: String? = null,
    val serverUrl: String = "",
    val leaderId: String? = null,
    val players: List<BancalPlayerView> = emptyList(),
    val events: List<BancalEventItem> = emptyList(),
    val yourPlayerId: String? = null
)
