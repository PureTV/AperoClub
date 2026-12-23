package com.partytv.app.core

import kotlinx.serialization.Serializable

@Serializable
enum class PlayerColor(val labelFr: String, val hex: Long) {
    RED("Rouge", 0xFFC81D25),
    BLUE("Bleu", 0xFF1E78C8),
    GREEN("Vert", 0xFF169C65),
    YELLOW("Jaune", 0xFFE6B325),
    PURPLE("Violet", 0xFF8E35B8),
    WHITE("Blanc", 0xFFF0E9DC)
}

@Serializable
enum class AppPhase {
    LOBBY,
    IN_GAME
}

@Serializable
data class PokerAvatar(
    val hat: String = "cowboy",
    val hair: String = "wavy",
    val hairColor: String = "#5c3317",
    val skin: String = "#e8be9e",
    val shirt: String = "#2e5d8a"
)

@Serializable
data class Player(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val avatar: String = "avatar_1",
    val selfieBase64: String? = null,
    val pokerAvatar: PokerAvatar = PokerAvatar(),
    val isHost: Boolean = false,
    val isBot: Boolean = false,
    val connected: Boolean = true
)

@Serializable
data class ClientMessage(
    val type: String,
    val playerId: String? = null,
    val name: String? = null,
    val color: PlayerColor? = null,
    val avatar: String? = null,
    val selfieBase64: String? = null,
    val gameId: String? = null,
    val format: String? = null,
    val turnSeconds: Int? = null,
    val amount: Int? = null,
    val pokerAvatar: PokerAvatar? = null,
    val action: String? = null,
    val choice: String? = null,
    val clearSelfie: Boolean = false,
    val sfxVolume: Float? = null,
    val musicVolume: Float? = null,
    val text: String? = null,
    val targetId: String? = null,
    val packs: List<String>? = null,
    val mrWhite: Boolean? = null,
    val undercoverCount: Int? = null,
    val cardId: String? = null,
    val soloColor: String? = null,
    val soloStacking: Boolean? = null,
    val soloZeroSeven: Boolean? = null,
    val terminalIndex: Int? = null,
    val casseAperoMode: Boolean? = null,
    val offeredTiles: List<Int>? = null,
    val requestedTiles: List<Int>? = null,
    val offeredCash: Int? = null,
    val requestedCash: Int? = null,
    val soifMode: String? = null,
    val btTheme: String? = null,
    val btCustomQuery: String? = null,
    val btRoundCount: Int? = null,
    val btDifficulty: String? = null,
    val btClipSeconds: Int? = null,
    val btMode: String? = null,
    val btAperoMode: Boolean? = null,
    val drunkAlcootest: Boolean? = null,
    val sgTargetScore: Int? = null,
    val sgFreeCard: Boolean? = null,
    val sgHandSize: Int? = null,
    val sgMode: String? = null,
    val picassoDifficulty: String? = null,
    val picassoDrawSeconds: Int? = null,
    val imageData: String? = null,
    val dixCordRounds: Int? = null,
    val dixCordWriteSeconds: Int? = null,
    val dixCordLives: Int? = null,
    val bancalMode: String? = null,
    val bancalDifficulty: String? = null,
    val bancalAttacks: Boolean? = null,
    val bancalRounds: Int? = null,
    val bancalHeight: Float? = null,
    val height: Float? = null,
    val lives: Int? = null,
    val state: String? = null,
    val nextType: String? = null,
    val blocks: List<com.partytv.app.games.bancal.BancalBlockDto>? = null,
    val from: String? = null,
    val to: String? = null,
    val attackType: String? = null,
    val showRulesOnStart: Boolean? = null,
    val rulesNavAction: String? = null,
    val rulesPageIndex: Int? = null,
    val rulesGameId: String? = null
)

@Serializable
data class LobbyStatePayload(
    val type: String = "lobby_state",
    val phase: AppPhase,
    val players: List<Player>,
    val availableColors: List<PlayerColor>,
    val yourPlayerId: String? = null,
    val error: String? = null,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val sfxVolume: Float = 0.45f,
    val musicVolume: Float = 0.65f,
    val selectedGameId: String = "drunkopoly",
    val pokerFormat: String = "normal",
    val ucPacks: List<String> = listOf("classique", "food", "pop", "voyage", "sport"),
    val ucMrWhite: Boolean = true,
    val ucUndercoverCount: Int = 0,
    val ucRemainingWords: Int = 0,
    val ucTotalWords: Int = 0,
    val soloStacking: Boolean = true,
    val soloZeroSeven: Boolean = false,
    val pokerTurnSeconds: Int = 0,
    val casseAperoMode: Boolean = false,
    val soifMode: String = "turbo",
    val btTheme: String = "annees_90",
    val btCustomQuery: String = "",
    val btRoundCount: Int = 15,
    val btDifficulty: String = "balanced",
    val btClipSeconds: Int = 15,
    val btMode: String = "show_tv",
    val btAperoMode: Boolean = false,
    val drunkAlcootest: Boolean = false,
    val sgTargetScore: Int = 7,
    val sgFreeCard: Boolean = true,
    val sgHandSize: Int = 8,
    val sgMode: String = "mixte",
    val picassoDifficulty: String = "classique",
    val picassoDrawSeconds: Int = 60,
    val dixCordRounds: Int = 5,
    val dixCordWriteSeconds: Int = 60,
    val dixCordLives: Int = 4,
    val bancalMode: String = "race30",
    val bancalDifficulty: String = "normal",
    val bancalAttacks: Boolean = true,
    val bancalRounds: Int = 3,
    val showRulesOnStart: Boolean = true,
    val updateStatus: String = "IDLE",
    val updateCurrentVersion: String = "",
    val updateRemoteVersion: String? = null,
    val updateChangelog: String? = null,
    val updateProgress: Int = 0,
    val updateMessage: String? = null
)
