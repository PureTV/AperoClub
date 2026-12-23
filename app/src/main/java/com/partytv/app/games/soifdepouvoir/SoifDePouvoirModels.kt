package com.partytv.app.games.soifdepouvoir

import kotlinx.serialization.Serializable

enum class SoifMode(val id: String, val labelFr: String, val defaultMinutes: Int) {
    TURBO("turbo", "Mode Turbo (Dé de Rapidité)", 30),
    VIP_RUSH("vip_rush", "Mode Ruée VIP", 20),
    CLASSIC("classic", "Mode Soirée Classique", 45);

    companion object {
        fun fromId(id: String?): SoifMode = entries.firstOrNull { it.id == id } ?: TURBO
    }
}

enum class SoifTileType {
    START,
    PROPERTY,
    TRANSPORT,
    UTILITY,
    CHANCE,
    SOIREE,
    TAX,
    JAIL,
    FREE_PARKING,
    GO_TO_JAIL
}

enum class SoifColorGroup(val id: String, val labelFr: String, val hex: String) {
    BROWN("brown", "Marron", "#8D5524"),
    LIGHT_BLUE("light_blue", "Bleu Ciel", "#38BDF8"),
    PINK("pink", "Rose", "#F472B6"),
    ORANGE("orange", "Orange", "#FB923C"),
    RED("red", "Rouge", "#EF4444"),
    YELLOW("yellow", "Jaune", "#FACC15"),
    GREEN("green", "Vert", "#22C55E"),
    DARK_BLUE("dark_blue", "Bleu Foncé", "#3B82F6")
}

@Serializable
data class SoifTile(
    val index: Int,
    val name: String,
    val type: SoifTileType,
    val colorGroup: SoifColorGroup? = null,
    val price: Int = 0,
    val baseRent: Int = 0,
    val houseCost: Int = 0,
    val taxAmount: Int = 0,
    val subtitle: String = "",
    val rentLevels: List<Int> = emptyList()
)

data class SoifCard(
    val id: String,
    val deck: String, // "CHANCE" or "SOIREE"
    val title: String,
    val description: String,
    val cashDelta: Int = 0,
    val moveTo: Int? = null,
    val moveSteps: Int = 0,
    val goToJail: Boolean = false,
    val getOutOfJail: Boolean = false,
    val collectFromAll: Int = 0,
    val payToAll: Int = 0,
    val repairPerHouse: Int = 0,
    val repairPerHotel: Int = 0
)

@Serializable
data class SoifPlayerState(
    val id: String,
    val name: String,
    val colorKey: String,
    val colorName: String,
    val colorHex: String,
    val avatarUrl: String,
    val cash: Int,
    val netWorth: Int,
    val position: Int,
    val inJail: Boolean,
    val jailTurns: Int,
    val jailCards: Int,
    val bankrupt: Boolean,
    val doublesStreak: Int
)

@Serializable
data class SoifPropertyState(
    val tileIndex: Int,
    val ownerId: String?,
    val level: Int, // 0..4 = Terrasse, DJ Set, Carré VIP, Open Bar; 5 = Complexe Ultra-VIP
    val mortgaged: Boolean
)

@Serializable
data class SoifAuctionState(
    val tileIndex: Int,
    val tileName: String,
    val currentBid: Int,
    val highestBidderId: String?,
    val highestBidderName: String?,
    val secondsLeft: Int
)

@Serializable
data class SoifTradeOffer(
    val id: String,
    val fromPlayerId: String,
    val fromPlayerName: String,
    val toPlayerId: String,
    val toPlayerName: String,
    val offeredTileIndices: List<Int>,
    val offeredCash: Int,
    val requestedTileIndices: List<Int>,
    val requestedCash: Int
)

@Serializable
data class SoifDiceResult(
    val die1: Int,
    val die2: Int,
    val speedDie: String?, // null, "1", "2", "3", "ECLAIR", "BOOST"
    val totalMove: Int,
    val isDouble: Boolean
)

@Serializable
data class SoifStatePayload(
    val gameId: String = "soif_de_pouvoir",
    val mode: String,
    val phase: String, // "ROLL", "ACTION", "AUCTION", "CHOOSE_BUS", "CHOOSE_TRIPLE", "DEBT", "GAME_OVER"
    val currentPlayerId: String,
    val currentPlayerName: String,
    val remainingSeconds: Int,
    val freeParkingPot: Int,
    val freeParkingEnabled: Boolean,
    val players: List<SoifPlayerState>,
    val properties: List<SoifPropertyState>,
    val lastDice: SoifDiceResult?,
    val activeAuction: SoifAuctionState?,
    val pendingTrades: List<SoifTradeOffer>,
    val lastEventTitle: String?,
    val lastEventDesc: String?,
    val lastSfx: String?,
    val winnerId: String?,
    val winnerName: String?,
    val canBuyTileIndex: Int?,
    val canBuyPrice: Int?,
    val boostAvailable: Boolean = false,
    val currentTileName: String = "L'Apéro Commence",
    val currentTileSubtitle: String = "Rue de la Soif",
    val currentTilePrice: Int = 0,
    val currentTileBaseRent: Int = 0,
    val currentTileHouseCost: Int = 0,
    val currentTileColorHex: String = "#c26a19",
    val busChoices: List<Int> = emptyList(),
    val pendingEclair: Boolean = false,
    val bankStars: Int = 32,
    val bankCrowns: Int = 12,
    val turnNumber: Int = 1,
    val debtPlayerId: String? = null,
    val debtAmount: Int = 0,
    val debtCreditorId: String? = null,
    val currentTileRents: List<Int> = emptyList(),
    val rollSeq: Int = 0,
    val triplePreviewTile: Int? = null
)
