package com.partytv.app.games.drunkopoly

import com.partytv.app.core.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class TileType {
    DEPART,
    AA,
    BONNE_DESCENTE,
    BISTRO,
    CARD,
    DRINK_SELF,
    GIVE_DRINKS,
    COLORS_DRINK,
    COLORS_EXEMPT,
    ALL_DRINK,
    ALL_EXCEPT_SELF,
    NO_ONE_DRINKS,
    NEIGHBOR_LEFT,
    NEIGHBOR_RIGHT,
    NEIGHBORS_BOTH,
    MOVE_FORWARD_CHOICE,
    MOVE_BACK,
    RETURN_DEPART,
    RETURN_LAST_POS,
    SWAP_LAST,
    DRINK_AND_REPLAY,
    DRINK_AND_ADVANCE,
    CHOOSE_TOAST,
    CHOOSE_DRINKER_3
}

@Serializable
data class BoardTile(
    val index: Int,
    val title: String,
    val subtitle: String = "",
    val type: TileType,
    val amount: Int = 1,
    val targetColors: List<PlayerColor> = emptyList(),
    val choiceOptions: List<Int> = emptyList(),
    val accentColorHex: Long = 0xFF2A2F3D
)

@Serializable
enum class CardSuit(val symbol: String, val isRed: Boolean) {
    HEARTS("♥", true),
    SPADES("♠", false),
    DIAMONDS("♦", true),
    CLUBS("♣", false)
}

@Serializable
data class PlayingCard(
    val rank: String,
    val suit: CardSuit,
    val ruleText: String
)

object DrunkopolyBoard {
    // 52 cases exactes alignées sur board_layout_cam_0..7.json (0..51)
    val tiles: List<BoardTile> = listOf(
        BoardTile(0, "DÉPART", "Fin de manche", TileType.DEPART, amount = 0, accentColorHex = 0xFF00E676),
        BoardTile(1, "Boire 1 coup", "", TileType.DRINK_SELF, amount = 1),
        BoardTile(2, "Boire 2 coups", "", TileType.DRINK_SELF, amount = 2),
        BoardTile(3, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(4, "Bleu & Vert", "ne boivent pas", TileType.COLORS_EXEMPT, amount = 1, targetColors = listOf(PlayerColor.BLUE, PlayerColor.GREEN)),
        BoardTile(5, "Personne", "ne boit", TileType.NO_ONE_DRINKS, amount = 0),
        BoardTile(6, "Vert boit", "1 coup", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.GREEN)),
        BoardTile(7, "Violet boit", "2 coups", TileType.COLORS_DRINK, amount = 2, targetColors = listOf(PlayerColor.PURPLE)),
        BoardTile(8, "Retour", "case Départ", TileType.RETURN_DEPART, amount = 0),
        BoardTile(9, "Boire 1 coup", "et rejouer", TileType.DRINK_AND_REPLAY, amount = 1),
        BoardTile(10, "Donner", "1 coup", TileType.GIVE_DRINKS, amount = 1),
        BoardTile(11, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(12, "Blanc & Jaune", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.WHITE, PlayerColor.YELLOW)),
        BoardTile(13, "Donner", "2 coups", TileType.GIVE_DRINKS, amount = 2),
        BoardTile(14, "Reculer", "de 3 cases", TileType.MOVE_BACK, amount = 3),
        BoardTile(15, "Rouge boit", "1 coup", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.RED)),
        BoardTile(16, "ALCOOLIQUE ANONYME", "Passe 2 tours sans boire", TileType.AA, amount = 0, accentColorHex = 0xFFFF9100),
        BoardTile(17, "Bleu boit", "2 coups", TileType.COLORS_DRINK, amount = 2, targetColors = listOf(PlayerColor.BLUE)),
        BoardTile(18, "Tes voisins", "boivent", TileType.NEIGHBORS_BOTH, amount = 1),
        BoardTile(19, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(20, "Boire 1 coup", "et avancer de 4 cases", TileType.DRINK_AND_ADVANCE, amount = 1),
        BoardTile(21, "Blanc & Bleu", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.WHITE, PlayerColor.BLUE)),
        BoardTile(22, "Avancer de", "2 ou 4 cases", TileType.MOVE_FORWARD_CHOICE, amount = 0, choiceOptions = listOf(2, 4)),
        BoardTile(23, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(24, "Choisir qui", "boit 3 coups", TileType.CHOOSE_DRINKER_3, amount = 3),
        BoardTile(25, "Trinquer", "2 coups", TileType.CHOOSE_TOAST, amount = 2),
        BoardTile(26, "BONNE DESCENTE", "Vous: 2 | Autres: 3", TileType.BONNE_DESCENTE, amount = 0, accentColorHex = 0xFFD500F9),
        BoardTile(27, "Blanc & Violet", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.WHITE, PlayerColor.PURPLE)),
        BoardTile(28, "Violet & Jaune", "boivent 2 coups", TileType.COLORS_DRINK, amount = 2, targetColors = listOf(PlayerColor.PURPLE, PlayerColor.YELLOW)),
        BoardTile(29, "Bleu & Vert", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.BLUE, PlayerColor.GREEN)),
        BoardTile(30, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(31, "Boire 1", "verre entier", TileType.DRINK_SELF, amount = 8),
        BoardTile(32, "Bleu & Jaune", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.BLUE, PlayerColor.YELLOW)),
        BoardTile(33, "Reculer", "de 2 cases", TileType.MOVE_BACK, amount = 2),
        BoardTile(34, "Retour", "dernière position", TileType.RETURN_LAST_POS, amount = 0),
        BoardTile(35, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(36, "Avancer de", "1 ou 6 cases", TileType.MOVE_FORWARD_CHOICE, amount = 0, choiceOptions = listOf(1, 6)),
        BoardTile(37, "Tes voisins", "boivent 2 coups", TileType.NEIGHBORS_BOTH, amount = 2),
        BoardTile(38, "Bleu, Rouge, Vert", "ne boivent pas", TileType.COLORS_EXEMPT, amount = 1, targetColors = listOf(PlayerColor.BLUE, PlayerColor.RED, PlayerColor.GREEN)),
        BoardTile(39, "Voisin gauche", "boit 2 coups", TileType.NEIGHBOR_LEFT, amount = 2),
        BoardTile(40, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(41, "Rouge & Vert", "ne boivent pas", TileType.COLORS_EXEMPT, amount = 1, targetColors = listOf(PlayerColor.RED, PlayerColor.GREEN)),
        BoardTile(42, "BISTRO", "Pause au comptoir", TileType.BISTRO, amount = 0, accentColorHex = 0xFF08D9D6),
        BoardTile(43, "Voisin droite", "boit 2 coups", TileType.NEIGHBOR_RIGHT, amount = 2),
        BoardTile(44, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(45, "Jaune, Bleu, Violet", "ne boivent pas", TileType.COLORS_EXEMPT, amount = 1, targetColors = listOf(PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.PURPLE)),
        BoardTile(46, "Tout le monde", "boit sauf toi", TileType.ALL_EXCEPT_SELF, amount = 1),
        BoardTile(47, "Rouge & Vert", "boivent", TileType.COLORS_DRINK, amount = 1, targetColors = listOf(PlayerColor.RED, PlayerColor.GREEN)),
        BoardTile(48, "CARTES", "Pioche une carte", TileType.CARD, amount = 0, accentColorHex = 0xFFFF2E63),
        BoardTile(49, "Échanger place", "avec le dernier", TileType.SWAP_LAST, amount = 0),
        BoardTile(50, "Reculer", "de 6 cases", TileType.MOVE_BACK, amount = 6),
        BoardTile(51, "Boire 2 coups", "", TileType.DRINK_SELF, amount = 2)
    )

    fun buildShuffledDeck(): MutableList<PlayingCard> {
        val ranks = listOf("7", "8", "9", "10", "V", "D", "R", "A")
        val deck = mutableListOf<PlayingCard>()
        for (suit in CardSuit.entries) {
            for (rank in ranks) {
                val rule = when (suit) {
                    CardSuit.HEARTS -> when (rank) {
                        "7" -> "Les filles boivent 1 coup"
                        "8" -> "Boire avec ton voisin de droite"
                        "9" -> "Jette le dé (1 à 4) : bois autant de fois que le dé"
                        "10" -> "Bleu boit 1 coup"
                        "V" -> "Choisir qui boit 1 coup (si refus : les deux boivent 3 coups)"
                        "D" -> "Jaune, Blanc et Vert boivent 2 coups"
                        "R" -> "Choisir avec qui boire 1 coup"
                        else -> "Voisin de droite doit répéter vos mots (1 gorgée par erreur)"
                    }
                    CardSuit.SPADES -> when (rank) {
                        "7" -> "Les garçons boivent 1 coup"
                        "8" -> "Vert boit 1 coup"
                        "9" -> "Tout le monde boit 3 coups"
                        "10" -> "Boire 1 coup à chaque fois que le 10 tombe"
                        "V" -> "Boire 2 coups"
                        "D" -> "Surnom pendant 3 tours (1 erreur = 2 coups)"
                        "R" -> "Choisir 2 personnes qui boivent 1 coup"
                        else -> "Maître pouce ! (pose le pouce, le dernier boit — 5\u00A0fois)"
                    }
                    CardSuit.DIAMONDS -> when (rank) {
                        "7" -> "Rouge boit 2 coups"
                        "8" -> "Reculer de 3 cases"
                        "9" -> "Voisin de gauche boit 1 coup"
                        "10" -> "Jaune boit 1 coup"
                        "V" -> "Valet rouge ou noir : boire 2 coups"
                        "D" -> "Rejouer"
                        "R" -> "Tout le monde boit 2 coups"
                        else -> "Pierre, Feuille, Ciseaux avec la personne de ton choix"
                    }
                    CardSuit.CLUBS -> when (rank) {
                        "7" -> "Bleu boit 2 coups"
                        "8" -> "Violet boit 1 coup"
                        "9" -> "Choisir qui boit 1 coup"
                        "10" -> "Tes 2 voisins boivent 1 coup"
                        "V" -> "1er qui boit 1 coup"
                        "D" -> "Tais-toi pendant 2 tours (1 erreur = 2 coups)"
                        "R" -> "Blanc boit 1 coup"
                        else -> "Tu deviens l'esclave (boire à chaque fois que ton maître boit)"
                    }
                }
                deck.add(PlayingCard(rank, suit, rule))
            }
        }
        val rng = java.security.SecureRandom()
        java.util.Collections.shuffle(deck, rng)
        java.util.Collections.shuffle(deck, rng)
        return deck.toMutableList()
    }
}
