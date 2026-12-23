package com.partytv.app.games.drunkopoly

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class DrunkopolyPhase {
    WAITING_FOR_ROLL,
    ROLLING_DICE,
    MOVING_PAWN,
    CARD_FLIP,
    CHOICE_REQUIRED,
    AWAITING_VALIDATIONS,
    ROUND_END
}

@Serializable
data class DrunkopolyPlayerState(
    val player: Player,
    val position: Int = 0,
    val previousPosition: Int = 0,
    val aaTurnsLeft: Int = 0,
    val finishedRound: Boolean = false,
    val drinksCount: Int = 0,
    val activeCurse: String = "",
    val curseTurnsLeft: Int = 0,
    val slaveMasterId: String? = null,
    val slaveMasterName: String = "",
    val recentDrinks: List<Int> = emptyList(),
    val lastFullGlassTurn: Int = -99,
    val bacLevel: Float = 0.0f
)

@Serializable
data class ValidationPrompt(
    val playerId: String,
    val message: String,
    val validated: Boolean = false,
    val drinks: Int = 0
)

@Serializable
data class ChoicePrompt(
    val playerId: String,
    val title: String,
    val options: List<ChoiceOption>,
    val context: String = ""
)

@Serializable
data class ChoiceOption(
    val id: String,
    val label: String
)

@Serializable
data class DrunkopolyState(
    val type: String = "game_state",
    val gameId: String = "drunkopoly",
    val phase: DrunkopolyPhase = DrunkopolyPhase.WAITING_FOR_ROLL,
    val players: List<DrunkopolyPlayerState> = emptyList(),
    val currentTurnIndex: Int = 0,
    val lastDiceRoll: Int = 1,
    val currentTile: BoardTile? = null,
    val drawnCard: PlayingCard? = null,
    val cardRevealed: Boolean = false,
    val cardStep: Int = 0,
    val statusBanner: String = "",
    val validations: List<ValidationPrompt> = emptyList(),
    val choicePrompt: ChoicePrompt? = null,
    val roundNumber: Int = 1,
    val isPaused: Boolean = false,
    val disconnectedPlayers: List<String> = emptyList(),
    val tileTitle: String = "",
    val targetColors: List<String> = emptyList(),
    val actionText: String = "",
    val canValidateAction: Boolean = false,
    val sfxEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val sfxVolume: Float = 0.45f,
    val musicVolume: Float = 0.65f,
    val alcootestMode: Boolean = false,
    val turnCounter: Int = 1
) {
    val currentPlayer: DrunkopolyPlayerState?
        get() = players.getOrNull(currentTurnIndex)
}

class DrunkopolyEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (name: String, rate: Float) -> Unit = { _, _ -> },
    private val rollDelayMs: Long = 1000L,
    private val rollHoldMs: Long = 1500L,
    private val stepDelayMs: Long = 260L,
    private val tilePreResolveDelayMs: Long = 900L,
    private val chainDelayMs: Long = 750L,
    private val botDelayScale: Float = 1.0f,
    private val diceProvider: () -> Int = { Random.nextInt(1, 7) },
    private val initialDeckOverride: List<PlayingCard>? = null
) {
    private val _state = MutableStateFlow(DrunkopolyState())
    val state: StateFlow<DrunkopolyState> = _state.asStateFlow()

    private var deck = initialDeckOverride?.toMutableList() ?: DrunkopolyBoard.buildShuffledDeck()
    private var activeJob: Job? = null
    private var botJob: Job? = null
    private var replayAfterValidations = false
    private var currentCardDrawerId: String? = null
    private var pendingCardFinisherDrawerId: String? = null
    private var chainDepth = 0
    private val maxChainDepth = 3

    fun updateAudioFlags(
        sfx: Boolean,
        music: Boolean,
        sfxVol: Float = _state.value.sfxVolume,
        musicVol: Float = _state.value.musicVolume
    ) {
        _state.value = _state.value.copy(
            sfxEnabled = sfx,
            musicEnabled = music,
            sfxVolume = sfxVol,
            musicVolume = musicVol
        )
        onStateChanged()
    }

    fun startGame(players: List<Player>, alcootestMode: Boolean = false) {
        activeJob?.cancel()
        botJob?.cancel()
        pendingCardFinisherDrawerId = null
        deck = initialDeckOverride?.toMutableList() ?: DrunkopolyBoard.buildShuffledDeck()
        replayAfterValidations = false
        val playerStates = players.map { DrunkopolyPlayerState(player = it) }
        val firstName = playerStates.firstOrNull()?.player?.name ?: ""
        val deFirst = if (firstName.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$firstName" else "de $firstName"
        _state.value = DrunkopolyState(
            phase = DrunkopolyPhase.WAITING_FOR_ROLL,
            players = playerStates,
            currentTurnIndex = 0,
            statusBanner = "Au tour $deFirst de lancer le dé !",
            roundNumber = 1,
            sfxEnabled = _state.value.sfxEnabled,
            musicEnabled = _state.value.musicEnabled,
            sfxVolume = _state.value.sfxVolume,
            musicVolume = _state.value.musicVolume,
            alcootestMode = alcootestMode,
            turnCounter = 1
        )
        onSound("bonus_jingle", 1.0f)
        onStateChanged()
        scheduleBotIfNeeded()
    }

    fun stopGame() {
        activeJob?.cancel()
        botJob?.cancel()
    }

    fun syncHost(hostPlayerId: String?) {
        val current = _state.value
        if (current.players.isEmpty()) return
        val updated = current.players.map { ps ->
            ps.copy(player = ps.player.copy(isHost = (hostPlayerId != null && ps.player.id == hostPlayerId)))
        }
        _state.value = current.copy(players = updated)
        onStateChanged()
    }

    private fun playerForColor(color: PlayerColor, players: List<DrunkopolyPlayerState>): DrunkopolyPlayerState? {
        return players.firstOrNull { it.player.color == color }
    }

    private fun resolveColorTargets(colors: List<PlayerColor>, players: List<DrunkopolyPlayerState>): List<DrunkopolyPlayerState> {
        return colors.mapNotNull { playerForColor(it, players) }.distinctBy { it.player.id }
    }

    private fun formatNames(names: List<String>): String = when (names.size) {
        0 -> "Personne"
        1 -> names[0]
        2 -> "${names[0]} & ${names[1]}"
        else -> "${names.dropLast(1).joinToString(", ")} & ${names.last()}"
    }

    private fun coupsLabel(n: Int): String = if (n == 1) "1 coup" else "$n coups"

    private fun personalizeColorText(text: String, players: List<DrunkopolyPlayerState>): String {
        if (players.isEmpty()) return text
        var result = text
        for (c in PlayerColor.entries) {
            val targetName = playerForColor(c, players)?.player?.name ?: continue
            result = result.replace(Regex("\\b${c.labelFr}\\b", RegexOption.IGNORE_CASE), targetName)
        }
        return result
    }

    fun setPlayerConnected(playerId: String, connected: Boolean) {
        val current = _state.value
        val updated = current.players.map { ps ->
            if (ps.player.id == playerId) ps.copy(player = ps.player.copy(connected = connected)) else ps
        }
        val disc = updated.filter { !it.player.isBot && !it.player.connected }.map { it.player.name }
        _state.value = current.copy(
            players = updated,
            isPaused = disc.isNotEmpty(),
            disconnectedPlayers = disc
        )
        onStateChanged()
        if (disc.isEmpty()) scheduleBotIfNeeded()
    }

    fun disqualifyPlayer(playerId: String) {
        val current = _state.value
        val idx = current.players.indexOfFirst { it.player.id == playerId }
        if (idx < 0) return
        val wasTurn = idx == current.currentTurnIndex
        val remaining = current.players.filterNot { it.player.id == playerId }
        if (remaining.isEmpty()) return
        val newTurnIdx = when {
            idx < current.currentTurnIndex -> current.currentTurnIndex - 1
            current.currentTurnIndex >= remaining.size -> 0
            else -> current.currentTurnIndex
        }
        val disc = remaining.filter { !it.player.isBot && !it.player.connected }.map { it.player.name }
        val updatedVals = current.validations.filterNot { it.playerId == playerId }
        _state.value = current.copy(
            players = remaining,
            currentTurnIndex = newTurnIdx,
            validations = updatedVals,
            isPaused = disc.isNotEmpty(),
            disconnectedPlayers = disc,
            statusBanner = "${current.players[idx].player.name} a été disqualifié."
        )
        onStateChanged()
        if (disc.isEmpty()) {
            if (wasTurn || (current.phase == DrunkopolyPhase.AWAITING_VALIDATIONS && updatedVals.all { it.validated })) {
                activeJob?.cancel()
                advanceTurn()
            } else {
                scheduleBotIfNeeded()
            }
        }
    }

    fun handleAction(playerId: String, action: String, choice: String?) {
        val current = _state.value
        if (current.isPaused && action !in setOf("new_game", "skip_turn")) return
        when (action) {
            "roll_dice" -> {
                if (current.phase == DrunkopolyPhase.WAITING_FOR_ROLL &&
                    current.currentPlayer?.player?.id == playerId
                ) {
                    performDiceRoll()
                }
            }
            "CARD_REVEALED" -> {
                if (current.phase == DrunkopolyPhase.CARD_FLIP &&
                    current.currentPlayer?.player?.id == playerId
                ) {
                    _state.value = current.copy(cardStep = 1, cardRevealed = true)
                    onStateChanged()
                    onSound("card_flip", 1.0f)
                }
            }
            "CARD_RULE_SHOWN" -> {
                if (current.phase == DrunkopolyPhase.CARD_FLIP &&
                    current.currentPlayer?.player?.id == playerId
                ) {
                    _state.value = current.copy(cardStep = 2, cardRevealed = true)
                    onStateChanged()
                    onSound("card_flip", 1.0f)
                }
            }
            "validate" -> {
                if (current.phase == DrunkopolyPhase.AWAITING_VALIDATIONS) {
                    handleValidation(playerId)
                } else if (current.phase == DrunkopolyPhase.CARD_FLIP &&
                    current.cardStep == 2 &&
                    current.currentPlayer?.player?.id == playerId
                ) {
                    _state.value = current.copy(cardStep = 3)
                    activeJob?.cancel()
                    activeJob = scope.launch {
                        resolveCardEffect(playerId, current.drawnCard)
                    }
                }
            }
            "choose" -> {
                if (current.phase == DrunkopolyPhase.CHOICE_REQUIRED &&
                    current.choicePrompt?.playerId == playerId &&
                    choice != null
                ) {
                    handleChoice(choice)
                }
            }
            "slave_punish" -> {
                val slaveId = choice ?: return
                val updated = current.players.toMutableList()
                val slaveIdx = updated.indexOfFirst { it.player.id == slaveId && it.slaveMasterId == playerId }
                if (slaveIdx >= 0) {
                    val slave = updated[slaveIdx]
                    val masterName = updated.find { it.player.id == playerId }?.player?.name ?: "Son maître"
                    updated[slaveIdx] = recordPlayerDrinks(slave, 4, false, current.turnCounter)
                    _state.value = current.copy(
                        players = updated,
                        statusBanner = "$masterName sanctionne ${slave.player.name} (refus d'esclave : +4 gorgées) !"
                    )
                    onSound("glass_clink", 1.05f)
                    onStateChanged()
                }
            }
            "next_round" -> {
                val isHost = current.players.any { it.player.id == playerId && it.player.isHost } || current.players.none { it.player.isHost }
                if (current.phase == DrunkopolyPhase.ROUND_END && isHost) {
                    startNextRound()
                }
            }
            "new_game" -> {
                val isHost = current.players.any { it.player.id == playerId && it.player.isHost } || current.players.none { it.player.isHost }
                if (isHost) {
                    resetFullGame()
                }
            }
            "skip_turn" -> {
                val isHost = current.players.any { it.player.id == playerId && it.player.isHost }
                if (isHost && current.phase != DrunkopolyPhase.ROUND_END) {
                    activeJob?.cancel()
                    advanceTurn()
                }
            }
        }
    }

    private fun performDiceRoll() {
        chainDepth = 0
        val dice = diceProvider().coerceIn(1, 6)
        val current = _state.value
        val activePlayer = current.currentPlayer ?: return

        _state.value = current.copy(
            phase = DrunkopolyPhase.ROLLING_DICE,
            lastDiceRoll = dice,
            drawnCard = null,
            cardRevealed = false,
            statusBanner = "${activePlayer.player.name} lance le dé..."
        )
        onStateChanged()
        onSound("dice_roll", 1.0f)

        activeJob?.cancel()
        activeJob = scope.launch {
            delay(rollDelayMs)
            onSound("dice_land", 1.0f)
            _state.value = _state.value.copy(statusBanner = "${activePlayer.player.name} fait $dice !")
            onStateChanged()
            delay(rollHoldMs)
            movePawnStepByStep(activePlayer.player.id, dice)
        }
    }

    private suspend fun hopRelative(playerId: String, fromPos: Int, targetPos: Int, banner: String): Int {
        val boardSize = DrunkopolyBoard.tiles.size
        val clampedTarget = targetPos.coerceIn(0, boardSize - 1)
        if (clampedTarget == fromPos) return fromPos
        val step = if (clampedTarget > fromPos) 1 else -1
        var cur = fromPos
        var hopCount = 0
        while (cur != clampedTarget) {
            delay(stepDelayMs)
            cur += step
            hopCount++
            val updated = _state.value.players.toMutableList()
            val pIdx = updated.indexOfFirst { it.player.id == playerId }
            if (pIdx < 0) return cur
            val destIsAa = cur == clampedTarget && DrunkopolyBoard.tiles.getOrNull(cur)?.type == TileType.AA
            updated[pIdx] = updated[pIdx].copy(
                position = cur,
                aaTurnsLeft = if (destIsAa) 2 else updated[pIdx].aaTurnsLeft
            )
            _state.value = _state.value.copy(
                phase = DrunkopolyPhase.MOVING_PAWN,
                players = updated,
                statusBanner = banner
            )
            onSound("pawn_step", (0.94f + hopCount * 0.04f).coerceAtMost(1.3f))
            onStateChanged()
        }
        return cur
    }

    private suspend fun movePawnStepByStep(playerId: String, steps: Int) {
        val players = _state.value.players.toMutableList()
        val idx = players.indexOfFirst { it.player.id == playerId }
        if (idx < 0) return

        val startPos = players[idx].position
        players[idx] = players[idx].copy(previousPosition = startPos)
        _state.value = _state.value.copy(
            phase = DrunkopolyPhase.MOVING_PAWN,
            players = players,
            currentTile = null,
            drawnCard = null,
            validations = emptyList(),
            choicePrompt = null,
            statusBanner = "${players[idx].player.name} fait $steps !"
        )
        onStateChanged()

        var pos = startPos
        var direction = 1
        var reachedDepart = false
        val boardSize = DrunkopolyBoard.tiles.size
        for (step in 1..steps) {
            delay(stepDelayMs)
            if (direction == 1) {
                if (pos + 1 >= boardSize) {
                    pos = 0
                    if (step == steps) {
                        reachedDepart = true
                    } else {
                        direction = -1
                    }
                } else {
                    pos += 1
                }
            } else {
                pos = if (pos == 0) boardSize - 1 else pos - 1
            }
            val updated = _state.value.players.toMutableList()
            val curIdx = updated.indexOfFirst { it.player.id == playerId }
            if (curIdx < 0) return
            updated[curIdx] = updated[curIdx].copy(position = pos)
            val banner = if (direction == -1) "${updated[curIdx].player.name} dépasse le Départ et rebondit !" else "${updated[curIdx].player.name} fait $steps !"
            _state.value = _state.value.copy(players = updated, statusBanner = banner)
            onSound("pawn_step", (0.92f + step * 0.045f).coerceAtMost(1.35f))
            onStateChanged()
        }

        val arrivalIdx = _state.value.players.indexOfFirst { it.player.id == playerId }
        if (arrivalIdx < 0) return
        if (reachedDepart) {
            val updated = _state.value.players.toMutableList()
            updated[arrivalIdx] = updated[arrivalIdx].copy(position = 0, finishedRound = true)
            val tile = DrunkopolyBoard.tiles[0]
            _state.value = _state.value.copy(
                players = updated,
                currentTile = tile,
                statusBanner = "${updated[arrivalIdx].player.name} est arrivé au Départ !"
            )
            requireValidations(
                listOf(ValidationPrompt(playerId, "Tu es arrivé au Départ ! Tu attends les autres."))
            )
            return
        }

        delay(tilePreResolveDelayMs)
        resolveTile(arrivalIdx, DrunkopolyBoard.tiles[pos])
    }

    private suspend fun resolveTile(playerIdx: Int, tile: BoardTile) {
        val current = _state.value
        val active = current.players[playerIdx]
        val activeId = active.player.id
        replayAfterValidations = false

        _state.value = current.copy(
            currentTile = tile,
            statusBanner = "${active.player.name} : ${tile.title} ${tile.subtitle}".trim()
        )
        onStateChanged()

        when (tile.type) {
            TileType.DEPART, TileType.BISTRO, TileType.NO_ONE_DRINKS, TileType.BONNE_DESCENTE, TileType.MOVE_FORWARD_CHOICE -> {
                onSound("bonus_jingle", 1.0f)
            }
            TileType.AA, TileType.MOVE_BACK, TileType.RETURN_DEPART, TileType.RETURN_LAST_POS, TileType.SWAP_LAST -> {
                onSound("bad_tile", 1.0f)
            }
            TileType.CARD -> {
                onSound("card_flip", 1.0f)
            }
            else -> {
                onSound("glass_clink", 1.0f)
            }
        }

        when (tile.type) {
            TileType.DEPART, TileType.NO_ONE_DRINKS -> {
                requireValidations(listOf(ValidationPrompt(activeId, "${tile.title} ${tile.subtitle}".trim())))
            }
            TileType.BISTRO -> {
                val targets = _state.value.players.filter { it.aaTurnsLeft == 0 }
                _state.value = _state.value.copy(statusBanner = "Bistro : tout le monde trinque (1 coup) !")
                if (targets.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Personne ne boit !")))
                } else {
                    requireValidations(targets.map {
                        ValidationPrompt(it.player.id, "Bistro : tout le monde trinque ! Bois 1 coup !", drinks = 1)
                    })
                }
            }
            TileType.AA -> {
                val updated = _state.value.players.toMutableList()
                updated[playerIdx] = updated[playerIdx].copy(aaTurnsLeft = 2)
                _state.value = _state.value.copy(players = updated)
                requireValidations(
                    listOf(ValidationPrompt(activeId, "Alcooliques Anonymes : tu passes 2 tours et tu ne bois pas !"))
                )
            }
            TileType.BONNE_DESCENTE -> {
                _state.value = _state.value.copy(statusBanner = "${active.player.name} : Bonne Descente !")
                val prompts = _state.value.players.filter { it.aaTurnsLeft == 0 }.map { ps ->
                    if (ps.player.id == activeId) {
                        ValidationPrompt(ps.player.id, "Bonne Descente : bois 2 coups !", drinks = 2)
                    } else {
                        ValidationPrompt(ps.player.id, "Bonne Descente : bois 3 coups !", drinks = 3)
                    }
                }
                if (prompts.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Personne ne boit !")))
                } else {
                    requireValidations(prompts)
                }
            }
            TileType.DRINK_SELF -> {
                val st = _state.value
                val playerSize = st.players.size.coerceAtLeast(1)
                val turnsSinceFull = st.turnCounter - active.lastFullGlassTurn
                val avgRecent = st.players.map { it.recentDrinks.sum() }.average().takeIf { !it.isNaN() } ?: 0.0
                val myRecent = active.recentDrinks.sum()
                val shouldModerate = st.alcootestMode && tile.amount >= 5 &&
                    (turnsSinceFull <= playerSize * 2 || (myRecent >= 6 && myRecent > avgRecent + 2.5))
                val effectiveAmount = if (shouldModerate) (tile.amount / 2).coerceAtLeast(2) else tile.amount
                val msg = when {
                    shouldModerate -> "Alcootest : rythme modéré, bois $effectiveAmount coups au lieu de ${tile.amount} !"
                    effectiveAmount >= 5 -> "Bois 1 verre entier !"
                    effectiveAmount == 1 -> "Bois 1 coup !"
                    else -> "Bois $effectiveAmount coups !"
                }
                if (shouldModerate) {
                    _state.value = st.copy(statusBanner = "Alcootest (${active.player.name}) : pénalité réduite à $effectiveAmount coups !")
                }
                requireValidations(listOf(ValidationPrompt(activeId, msg, drinks = effectiveAmount)))
            }
            TileType.DRINK_AND_REPLAY -> {
                replayAfterValidations = true
                requireValidations(listOf(ValidationPrompt(activeId, "Bois ${tile.amount} coup et rejoue !", drinks = tile.amount)))
            }
            TileType.COLORS_DRINK -> {
                val mapped = resolveColorTargets(tile.targetColors, _state.value.players)
                val targets = mapped.filter { it.aaTurnsLeft == 0 }
                val c = coupsLabel(tile.amount)
                if (targets.isEmpty()) {
                    val colorNames = tile.targetColors.joinToString(" / ") { it.labelFr }
                    val msg = if (mapped.isEmpty()) "Aucun joueur $colorNames en jeu — personne ne boit !" else "Personne ne boit (aux AA) !"
                    _state.value = _state.value.copy(statusBanner = msg)
                    requireValidations(listOf(ValidationPrompt(activeId, msg)))
                } else {
                    val namesStr = formatNames(targets.map { it.player.name })
                    val verb = if (targets.size > 1) "boivent" else "boit"
                    val banner = "$namesStr $verb $c !"
                    _state.value = _state.value.copy(statusBanner = banner)
                    requireValidations(targets.map {
                        ValidationPrompt(it.player.id, "${it.player.name} : bois $c !", drinks = tile.amount)
                    })
                }
            }
            TileType.COLORS_EXEMPT -> {
                val exempt = _state.value.players.filter { it.player.color in tile.targetColors }
                val exemptIds = exempt.map { it.player.id }.toSet()
                val drinkers = _state.value.players.filter { it.player.id !in exemptIds && it.aaTurnsLeft == 0 }
                val c = coupsLabel(tile.amount)
                val exemptNames = formatNames(exempt.map { it.player.name })
                val exemptVerb = if (exempt.size > 1) "ne boivent pas" else "ne boit pas"
                val banner = if (exempt.isEmpty()) "Tout le monde boit $c !" else "$exemptNames $exemptVerb !"
                _state.value = _state.value.copy(statusBanner = banner)
                if (drinkers.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Personne ne boit !")))
                } else {
                    requireValidations(drinkers.map {
                        ValidationPrompt(it.player.id, "$banner\nBois $c !", drinks = tile.amount)
                    })
                }
            }
            TileType.ALL_DRINK -> {
                val targets = _state.value.players.filter { it.aaTurnsLeft == 0 }
                val c = coupsLabel(tile.amount)
                if (targets.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Personne ne boit !")))
                } else {
                    requireValidations(targets.map {
                        ValidationPrompt(it.player.id, "Tout le monde boit $c !", drinks = tile.amount)
                    })
                }
            }
            TileType.ALL_EXCEPT_SELF -> {
                val targets = _state.value.players.filter { it.player.id != activeId && it.aaTurnsLeft == 0 }
                if (targets.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Personne d'autre ne boit !")))
                } else {
                    requireValidations(targets.map {
                        ValidationPrompt(it.player.id, "Tout le monde boit sauf ${active.player.name} : bois ${tile.amount} coup !", drinks = tile.amount)
                    })
                }
            }
            TileType.NEIGHBOR_LEFT, TileType.NEIGHBOR_RIGHT -> {
                val others = _state.value.players.filter { it.player.id != activeId }
                if (others.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Aucun voisin à faire boire !")))
                } else {
                    val side = if (tile.type == TileType.NEIGHBOR_LEFT) "de gauche" else "de droite"
                    val c = coupsLabel(tile.amount)
                    _state.value = _state.value.copy(
                        phase = DrunkopolyPhase.CHOICE_REQUIRED,
                        statusBanner = "${active.player.name} désigne son voisin $side...",
                        choicePrompt = ChoicePrompt(
                            playerId = activeId,
                            title = "Qui est ton voisin $side (boit $c) ?",
                            options = others.map { ChoiceOption(it.player.id, it.player.name) },
                            context = "tile_neighbor_single:${tile.amount}"
                        )
                    )
                    onStateChanged()
                    scheduleBotIfNeeded()
                }
            }
            TileType.NEIGHBORS_BOTH -> {
                val others = _state.value.players.filter { it.player.id != activeId }
                if (others.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Aucun voisin à faire boire !")))
                } else if (others.size == 1) {
                    val target = others.first()
                    if (target.aaTurnsLeft > 0) {
                        requireValidations(listOf(ValidationPrompt(activeId, "${target.player.name} est aux AA et ne boit pas !")))
                    } else {
                        requireValidations(listOf(ValidationPrompt(target.player.id, "Voisin de ${active.player.name} : bois ${coupsLabel(tile.amount)} !", drinks = tile.amount)))
                    }
                } else {
                    val c = coupsLabel(tile.amount)
                    _state.value = _state.value.copy(
                        phase = DrunkopolyPhase.CHOICE_REQUIRED,
                        statusBanner = "${active.player.name} désigne ses deux voisins...",
                        choicePrompt = ChoicePrompt(
                            playerId = activeId,
                            title = "Choisis ton 1er voisin (boit $c) :",
                            options = others.map { ChoiceOption(it.player.id, it.player.name) },
                            context = "tile_neighbors_1:${tile.amount}"
                        )
                    )
                    onStateChanged()
                    scheduleBotIfNeeded()
                }
            }
            TileType.GIVE_DRINKS, TileType.CHOOSE_DRINKER_3 -> {
                val allPlayers = _state.value.players
                if (allPlayers.size <= 1) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Bois ${coupsLabel(tile.amount)} !", drinks = tile.amount)))
                } else if (tile.type == TileType.GIVE_DRINKS && tile.amount > 1) {
                    _state.value = _state.value.copy(
                        phase = DrunkopolyPhase.CHOICE_REQUIRED,
                        statusBanner = "${active.player.name} distribue ${coupsLabel(tile.amount)}...",
                        choicePrompt = ChoicePrompt(
                            playerId = activeId,
                            title = "Donne 1 coup (reste ${tile.amount} sur ${tile.amount}) :",
                            options = allPlayers.map { ChoiceOption(it.player.id, if (it.player.id == activeId) "${it.player.name} (Moi)" else it.player.name) },
                            context = "tile_dist:${tile.amount}:"
                        )
                    )
                    onStateChanged()
                    scheduleBotIfNeeded()
            } else {
                val othersOnly = allPlayers.filter { it.player.id != activeId }.ifEmpty { allPlayers }
                val c = coupsLabel(tile.amount)
                val choiceTitle = if (tile.type == TileType.GIVE_DRINKS) "À qui donnes-tu $c ?" else "Qui doit boire $c ?"
                val tvBanner = if (tile.type == TileType.GIVE_DRINKS) "${active.player.name} choisit à qui donner $c..." else "${active.player.name} choisit qui boit $c..."
                _state.value = _state.value.copy(
                    phase = DrunkopolyPhase.CHOICE_REQUIRED,
                    statusBanner = tvBanner,
                    choicePrompt = ChoicePrompt(
                        playerId = activeId,
                        title = choiceTitle,
                        options = othersOnly.map { ChoiceOption(it.player.id, if (it.player.id == activeId) "${it.player.name} (Moi)" else it.player.name) }
                    )
                )
                onStateChanged()
                scheduleBotIfNeeded()
            }
            }
            TileType.CHOOSE_TOAST -> {
                val others = _state.value.players.filter { it.player.id != activeId }
                if (others.isEmpty()) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Bois ${coupsLabel(tile.amount)} !", drinks = tile.amount)))
                } else {
                    val c = coupsLabel(tile.amount)
                    _state.value = _state.value.copy(
                        phase = DrunkopolyPhase.CHOICE_REQUIRED,
                        statusBanner = "${active.player.name} choisit avec qui trinquer...",
                        choicePrompt = ChoicePrompt(
                            playerId = activeId,
                            title = "Avec qui veux-tu trinquer ($c) ?",
                            options = others.map { ChoiceOption(it.player.id, it.player.name) }
                        )
                    )
                    onStateChanged()
                    scheduleBotIfNeeded()
                }
            }
            TileType.MOVE_FORWARD_CHOICE -> {
                _state.value = _state.value.copy(
                    phase = DrunkopolyPhase.CHOICE_REQUIRED,
                    choicePrompt = ChoicePrompt(
                        playerId = activeId,
                        title = "Choisis de combien avancer :",
                        options = tile.choiceOptions.map {
                            val unit = if (it == 1) "case" else "cases"
                            ChoiceOption("move_$it", "Avancer de $it\u00A0$unit")
                        }
                    )
                )
                onStateChanged()
                scheduleBotIfNeeded()
            }
            TileType.MOVE_BACK -> {
                val targetPos = (active.position - tile.amount).coerceAtLeast(0)
                val destIsAa = DrunkopolyBoard.tiles.getOrNull(targetPos)?.type == TileType.AA
                val updatedStart = _state.value.players.toMutableList()
                updatedStart[playerIdx] = active.copy(aaTurnsLeft = if (destIsAa) 2 else 0)
                _state.value = _state.value.copy(players = updatedStart, statusBanner = "${active.player.name} recule de ${tile.amount} cases !")
                onStateChanged()
                val newPos = hopRelative(activeId, active.position, targetPos, "${active.player.name} recule de ${tile.amount} cases !")
                val finalIdx = _state.value.players.indexOfFirst { it.player.id == activeId }.takeIf { it >= 0 } ?: playerIdx
                if (chainDepth < maxChainDepth && newPos != active.position) {
                    chainDepth++
                    delay(chainDelayMs)
                    resolveTile(finalIdx, DrunkopolyBoard.tiles[newPos])
                } else {
                    requireValidations(listOf(ValidationPrompt(activeId, "Tu recules de ${tile.amount} cases !")))
                }
            }
            TileType.RETURN_DEPART -> {
                val updated = _state.value.players.toMutableList()
                updated[playerIdx] = active.copy(position = 0, aaTurnsLeft = 0)
                _state.value = _state.value.copy(players = updated)
                requireValidations(listOf(ValidationPrompt(activeId, "Retour à la case Départ !")))
            }
            TileType.RETURN_LAST_POS -> {
                val updated = _state.value.players.toMutableList()
                val destPos = active.previousPosition.coerceIn(0, DrunkopolyBoard.tiles.lastIndex)
                val destIsAa = DrunkopolyBoard.tiles.getOrNull(destPos)?.type == TileType.AA
                updated[playerIdx] = active.copy(position = destPos, aaTurnsLeft = if (destIsAa) 2 else 0)
                _state.value = _state.value.copy(players = updated)
                if (chainDepth < maxChainDepth && destPos != active.position) {
                    chainDepth++
                    delay(chainDelayMs)
                    resolveTile(playerIdx, DrunkopolyBoard.tiles[destPos])
                } else {
                    requireValidations(listOf(ValidationPrompt(activeId, "Tu retournes à ta dernière position !")))
                }
            }
            TileType.SWAP_LAST -> {
                val updated = _state.value.players.toMutableList()
                val inCourse = updated.indices.filter { !updated[it].finishedRound }.ifEmpty { updated.indices.toList() }
                val minPos = inCourse.minOf { updated[it].position }
                if (updated[playerIdx].position == minPos && !updated[playerIdx].finishedRound) {
                    requireValidations(listOf(ValidationPrompt(activeId, "Tu es déjà dernier !")))
                } else {
                    val lastPlayerIdx = inCourse.firstOrNull { it != playerIdx && updated[it].position == minPos } ?: playerIdx
                    val lastPos = updated[lastPlayerIdx].position
                    val myPos = updated[playerIdx].position
                    val lastDestAa = DrunkopolyBoard.tiles.getOrNull(lastPos)?.type == TileType.AA
                    val myDestAa = DrunkopolyBoard.tiles.getOrNull(myPos)?.type == TileType.AA
                    updated[playerIdx] = updated[playerIdx].copy(position = lastPos, aaTurnsLeft = if (lastDestAa) 2 else 0)
                    updated[lastPlayerIdx] = updated[lastPlayerIdx].copy(position = myPos, aaTurnsLeft = if (myDestAa) 2 else 0)
                    _state.value = _state.value.copy(players = updated)
                    requireValidations(listOf(
                        ValidationPrompt(activeId, "Tu échanges ta place avec ${updated[lastPlayerIdx].player.name} !")
                    ))
                }
            }
            TileType.DRINK_AND_ADVANCE -> {
                val updated = _state.value.players.toMutableList()
                val targetPos = (active.position + 4).coerceAtMost(DrunkopolyBoard.tiles.lastIndex)
                val destIsAa = DrunkopolyBoard.tiles.getOrNull(targetPos)?.type == TileType.AA
                val sip = if (active.aaTurnsLeft > 0) 0 else 1
                updated[playerIdx] = recordPlayerDrinks(
                    active.copy(aaTurnsLeft = if (destIsAa) 2 else 0),
                    sip,
                    wasFullGlass = false,
                    turnCounter = _state.value.turnCounter
                )
                _state.value = _state.value.copy(
                    players = updated,
                    statusBanner = "${active.player.name} boit 1 coup et avance de 4 cases !"
                )
                onStateChanged()
                val newPos = hopRelative(activeId, active.position, targetPos, "${active.player.name} boit 1 coup et avance de 4 cases !")
                val finalIdx = _state.value.players.indexOfFirst { it.player.id == activeId }.takeIf { it >= 0 } ?: playerIdx
                if (chainDepth < maxChainDepth && newPos != active.position) {
                    chainDepth++
                    delay(chainDelayMs)
                    resolveTile(finalIdx, DrunkopolyBoard.tiles[newPos])
                } else {
                    requireValidations(listOf(ValidationPrompt(activeId, "Bois 1 coup et avance de 4 cases !", drinks = 0)))
                }
            }
            TileType.CARD -> {
                drawAndShowCard(active)
            }
        }
    }

    private suspend fun drawAndShowCard(active: DrunkopolyPlayerState) {
        if (deck.isEmpty()) deck = DrunkopolyBoard.buildShuffledDeck()
        val rawCard = deck.removeAt(0)
        val card = rawCard.copy(ruleText = personalizeColorText(rawCard.ruleText, _state.value.players))
        currentCardDrawerId = active.player.id
        _state.value = _state.value.copy(
            phase = DrunkopolyPhase.CARD_FLIP,
            drawnCard = card,
            cardRevealed = false,
            cardStep = 0,
            statusBanner = "Tour ${dePlayer(active.player.name)} • Case Carte"
        )
        onStateChanged()

        if (active.player.isBot) {
            delay((800 * botDelayScale).toLong())
            _state.value = _state.value.copy(cardStep = 1, cardRevealed = true)
            onStateChanged()
            onSound("card_flip", 1.0f)

            delay((1200 * botDelayScale).toLong())
            _state.value = _state.value.copy(cardStep = 2, cardRevealed = true)
            onStateChanged()
            onSound("card_flip", 1.0f)

            delay((1400 * botDelayScale).toLong())
            resolveCardEffect(active.player.id, card)
        }
    }

    private suspend fun resolveCardEffect(playerId: String, card: PlayingCard?) {
        val current = _state.value
        val players = current.players
        val activeIdx = players.indexOfFirst { it.player.id == playerId }
        if (activeIdx < 0 || card == null) {
            requireValidations(listOf(ValidationPrompt(playerId, "Action validée")))
            return
        }
        val active = players[activeIdx]
        val size = players.size
        val rank = card.rank.uppercase()
        pendingCardFinisherDrawerId = playerId

        fun finishWith(prompts: List<ValidationPrompt>) {
            requireValidations(withFinisherCardBonus(prompts, playerId))
        }

        fun colorDrinks(colors: List<PlayerColor>, amount: Int) {
            val mapped = resolveColorTargets(colors, players)
            val targets = mapped.filter { it.aaTurnsLeft == 0 }
            val c = coupsLabel(amount)
            if (targets.isEmpty()) {
                val colorNames = colors.joinToString(" / ") { it.labelFr }
                val msg = if (mapped.isEmpty()) "Aucun joueur $colorNames en jeu — personne ne boit !" else "Personne ne boit (aux AA) !"
                _state.value = _state.value.copy(drawnCard = null, statusBanner = msg)
                finishWith(listOf(ValidationPrompt(playerId, msg, drinks = 0)))
            } else {
                val namesStr = formatNames(targets.map { it.player.name })
                val verb = if (targets.size > 1) "boivent" else "boit"
                _state.value = _state.value.copy(drawnCard = null, statusBanner = "$namesStr $verb $c !")
                finishWith(targets.map { ValidationPrompt(it.player.id, "${it.player.name} : bois $c !", drinks = amount) })
            }
        }

        fun allDrink(amount: Int) {
            val targets = players.filter { it.aaTurnsLeft == 0 }
            val c = coupsLabel(amount)
            _state.value = _state.value.copy(drawnCard = null, statusBanner = "Tout le monde boit $c !")
            if (targets.isEmpty()) {
                finishWith(listOf(ValidationPrompt(playerId, "Personne ne boit !", drinks = 0)))
            } else {
                finishWith(targets.map { ValidationPrompt(it.player.id, "Tout le monde boit $c !", drinks = amount) })
            }
        }

        fun askChoice(chooserId: String, title: String, context: String, includeSelf: Boolean = false) {
            val pool = if (includeSelf) players else players.filter { it.player.id != chooserId }
            if (pool.isEmpty()) {
                _state.value = _state.value.copy(drawnCard = null)
                finishWith(listOf(ValidationPrompt(chooserId, "Bois 1 coup !", drinks = 1)))
                return
            }
            _state.value = _state.value.copy(
                phase = DrunkopolyPhase.CHOICE_REQUIRED,
                drawnCard = null,
                statusBanner = title,
                choicePrompt = ChoicePrompt(
                    playerId = chooserId,
                    title = title,
                    options = pool.map {
                        ChoiceOption(it.player.id, if (includeSelf && it.player.id == chooserId) "${it.player.name} (Moi)" else it.player.name)
                    },
                    context = context
                )
            )
            onStateChanged()
            scheduleBotIfNeeded()
        }

        when (card.suit) {
            CardSuit.DIAMONDS -> when (rank) {
                "7" -> colorDrinks(listOf(PlayerColor.RED), 2)
                "8" -> {
                    val targetPos = (active.position - 3).coerceAtLeast(0)
                    val destIsAa = DrunkopolyBoard.tiles.getOrNull(targetPos)?.type == TileType.AA
                    val updated = players.toMutableList()
                    updated[activeIdx] = active.copy(aaTurnsLeft = if (destIsAa) 2 else 0)
                    _state.value = _state.value.copy(
                        players = updated,
                        drawnCard = null,
                        statusBanner = "${active.player.name} recule de 3 cases !"
                    )
                    onStateChanged()
                    val newPos = hopRelative(playerId, active.position, targetPos, "${active.player.name} recule de 3 cases !")
                    val finalIdx = _state.value.players.indexOfFirst { it.player.id == playerId }.takeIf { it >= 0 } ?: activeIdx
                    if (chainDepth < maxChainDepth && newPos != active.position) {
                        chainDepth++
                        delay(chainDelayMs)
                        resolveTile(finalIdx, DrunkopolyBoard.tiles[newPos])
                    } else {
                        finishWith(listOf(ValidationPrompt(playerId, "Tu recules de 3 cases !", drinks = 0)))
                    }
                }
                "9" -> askChoice(playerId, "${active.player.name}, qui est ton voisin de gauche (boit 1 coup) ?", "card_give_1")
                "10" -> colorDrinks(listOf(PlayerColor.YELLOW), 1)
                "V" -> {
                    val sipAmt = if (active.aaTurnsLeft > 0) 0 else 2
                    _state.value = _state.value.copy(drawnCard = null, statusBanner = "${active.player.name} boit 2 coups !")
                    finishWith(listOf(ValidationPrompt(playerId, "Valet rouge ou noir : bois 2 coups !", drinks = sipAmt)))
                }
                "D" -> {
                    replayAfterValidations = true
                    _state.value = _state.value.copy(drawnCard = null, statusBanner = "${active.player.name} rejoue !")
                    finishWith(listOf(ValidationPrompt(playerId, "Rejoue ton tour !", drinks = 0)))
                }
                "R" -> allDrink(2)
                else -> {
                    _state.value = _state.value.copy(drawnCard = null)
                    finishWith(listOf(ValidationPrompt(playerId, card.ruleText, drinks = 0)))
                }
            }
            CardSuit.HEARTS -> when (rank) {
                "8" -> askChoice(playerId, "${active.player.name}, qui est ton voisin de droite (pour trinquer 1 coup) ?", "card_toast_1")
                "9" -> {
                    val rolled = (1..4).random()
                    val sipAmt = if (active.aaTurnsLeft > 0) 0 else rolled
                    val c = coupsLabel(rolled)
                    _state.value = _state.value.copy(drawnCard = null, statusBanner = "Dé (1–4) : ${active.player.name} fait $rolled et boit $c !")
                    finishWith(listOf(ValidationPrompt(playerId, "Dé (1 à 4) = $rolled : bois $c !", drinks = sipAmt)))
                }
                "10" -> colorDrinks(listOf(PlayerColor.BLUE), 1)
                "V" -> askChoice(playerId, "${active.player.name}, choisis qui doit boire 1 coup :", "card_give_1", includeSelf = true)
                "D" -> colorDrinks(listOf(PlayerColor.YELLOW, PlayerColor.WHITE, PlayerColor.GREEN), 2)
                "R" -> askChoice(playerId, "${active.player.name}, choisis avec qui boire 1 coup :", "card_toast_1")
                else -> {
                    _state.value = _state.value.copy(drawnCard = null)
                    finishWith(listOf(ValidationPrompt(playerId, card.ruleText, drinks = 0)))
                }
            }
            CardSuit.SPADES -> when (rank) {
                "8" -> colorDrinks(listOf(PlayerColor.GREEN), 1)
                "9" -> allDrink(3)
                "V" -> {
                    _state.value = _state.value.copy(drawnCard = null, statusBanner = "${active.player.name} boit 2 coups !")
                    finishWith(listOf(ValidationPrompt(playerId, "Bois 2 coups !", drinks = if (active.aaTurnsLeft > 0) 0 else 2)))
                }
                "D" -> {
                    val updated = players.toMutableList()
                    updated[activeIdx] = active.copy(activeCurse = "Surnom (3 tours)", curseTurnsLeft = 3)
                    _state.value = _state.value.copy(players = updated, drawnCard = null)
                    finishWith(listOf(ValidationPrompt(playerId, card.ruleText, drinks = 0)))
                }
                "R" -> askChoice(playerId, "${active.player.name}, choisis la 1re personne qui boit 1 coup :", "card_pick_two_1", includeSelf = true)
                else -> {
                    _state.value = _state.value.copy(drawnCard = null)
                    finishWith(listOf(ValidationPrompt(playerId, card.ruleText, drinks = 0)))
                }
            }
            CardSuit.CLUBS -> when (rank) {
                "7" -> colorDrinks(listOf(PlayerColor.BLUE), 2)
                "8" -> colorDrinks(listOf(PlayerColor.PURPLE), 1)
                "9" -> askChoice(playerId, "${active.player.name}, choisis qui boit 1 coup :", "card_give_1", includeSelf = true)
                "10" -> askChoice(playerId, "${active.player.name}, choisis ton 1er voisin (boit 1 coup) :", "card_neighbors_1")
                "V" -> {
                    val candidates = players.filter { !it.finishedRound }.ifEmpty { players }
                    val maxPos = candidates.maxOf { it.position }
                    val leaders = candidates.filter { it.position == maxPos && it.aaTurnsLeft == 0 }
                    _state.value = _state.value.copy(drawnCard = null)
                    if (leaders.isEmpty()) {
                        finishWith(listOf(ValidationPrompt(playerId, "Personne ne boit !", drinks = 0)))
                    } else {
                        finishWith(leaders.map { ValidationPrompt(it.player.id, "Tu es le plus avancé : bois 1 coup !", drinks = 1) })
                    }
                }
                "D" -> {
                    val updated = players.toMutableList()
                    updated[activeIdx] = active.copy(activeCurse = "Silence", curseTurnsLeft = 2)
                    _state.value = _state.value.copy(players = updated, drawnCard = null)
                    finishWith(listOf(ValidationPrompt(playerId, card.ruleText, drinks = 0)))
                }
                "R" -> colorDrinks(listOf(PlayerColor.WHITE), 1)
                else -> askChoice(playerId, "${active.player.name}, qui est ton voisin de droite (ton Maître) ?", "card_slave_master")
            }
        }
    }

    private fun handleChoice(choice: String) {
        val current = _state.value
        val prompt = current.choicePrompt
        val chooser = current.players.find { it.player.id == prompt?.playerId } ?: current.currentPlayer ?: return

        if (choice.startsWith("move_")) {
            val steps = choice.removePrefix("move_").toIntOrNull() ?: 1
            activeJob?.cancel()
            activeJob = scope.launch {
                movePawnStepByStep(chooser.player.id, steps)
            }
            return
        }

        val target = current.players.find { it.player.id == choice } ?: return
        val ctx = prompt?.context.orEmpty()
        if (target.aaTurnsLeft > 0 && ctx != "card_slave_master") {
            val eligibleOthers = current.players.filter { it.player.id != chooser.player.id && it.aaTurnsLeft == 0 }
            if (eligibleOthers.isEmpty()) {
                _state.value = current.copy(
                    statusBanner = "Impossible : ${target.player.name} est aux Alcooliques Anonymes !"
                )
                requireValidations(
                    listOf(ValidationPrompt(chooser.player.id, "Impossible : ${target.player.name} est aux Alcooliques Anonymes ! Personne ne boit."))
                )
            } else {
                _state.value = current.copy(
                    statusBanner = "Impossible ! ${target.player.name} est aux Alcooliques Anonymes.",
                    choicePrompt = prompt?.copy(
                        title = "Impossible : ${target.player.name} est aux AA ! Choisis un autre joueur :",
                        options = eligibleOthers.map { ChoiceOption(it.player.id, it.player.name) }
                    )
                )
                onStateChanged()
                scheduleBotIfNeeded()
            }
            return
        }

        if (ctx.startsWith("card_")) {
            val drawerId = currentCardDrawerId ?: pendingCardFinisherDrawerId ?: chooser.player.id
            fun finishCardChoice(prompts: List<ValidationPrompt>) {
                pendingCardFinisherDrawerId = drawerId
                requireValidations(prompts)
            }
            when (ctx) {
                "card_give_1" -> {
                    _state.value = current.copy(statusBanner = "${chooser.player.name} fait boire 1 coup à ${target.player.name} !")
                    onSound("glass_clink", 1.05f)
                    finishCardChoice(listOf(ValidationPrompt(target.player.id, "${chooser.player.name} t'a choisi : bois 1 coup !", drinks = 1)))
                }
                "card_pick_left_chooser" -> {
                    val othersForNeighbor = current.players.filter { it.player.id != target.player.id }
                    if (othersForNeighbor.isEmpty()) {
                        finishCardChoice(listOf(ValidationPrompt(target.player.id, "Bois 1 coup !", drinks = 1)))
                    } else {
                        _state.value = current.copy(
                            phase = DrunkopolyPhase.CHOICE_REQUIRED,
                            statusBanner = "${target.player.name} choisit avec qui boire 1 coup...",
                            choicePrompt = ChoicePrompt(
                                playerId = target.player.id,
                                title = "${target.player.name}, choisis avec qui boire 1 coup :",
                                options = othersForNeighbor.map { ChoiceOption(it.player.id, it.player.name) },
                                context = "card_toast_1"
                            )
                        )
                        onStateChanged()
                        scheduleBotIfNeeded()
                    }
                }
                "card_slave_master" -> {
                    val updated = current.players.toMutableList()
                    val chooserIdx = updated.indexOfFirst { it.player.id == chooser.player.id }
                    if (chooserIdx >= 0) {
                        updated[chooserIdx] = updated[chooserIdx].copy(
                            slaveMasterId = target.player.id,
                            slaveMasterName = target.player.name,
                            activeCurse = "Esclave de ${target.player.name}",
                            curseTurnsLeft = 3
                        )
                    }
                    _state.value = current.copy(
                        players = updated,
                        statusBanner = "${chooser.player.name} devient l'esclave de ${target.player.name} !"
                    )
                    finishCardChoice(listOf(ValidationPrompt(chooser.player.id, "Tu es l'esclave de ${target.player.name} (4 gorgées par refus) !", drinks = 0)))
                }
                "card_neighbors_1" -> {
                    val remaining = current.players.filter { it.player.id != chooser.player.id && it.player.id != target.player.id }
                    if (remaining.isEmpty()) {
                        onSound("glass_clink", 1.05f)
                        _state.value = current.copy(statusBanner = "${target.player.name} boit 1 coup !")
                        finishCardChoice(listOf(ValidationPrompt(target.player.id, "Voisin de ${chooser.player.name} : bois 1 coup !", drinks = 1)))
                    } else {
                        _state.value = current.copy(
                            phase = DrunkopolyPhase.CHOICE_REQUIRED,
                            statusBanner = "${chooser.player.name} choisit son 2e voisin...",
                            choicePrompt = ChoicePrompt(
                                playerId = chooser.player.id,
                                title = "Choisis ton 2e voisin (boit 1 coup) :",
                                options = remaining.map { ChoiceOption(it.player.id, it.player.name) },
                                context = "card_neighbors_2:${target.player.id}"
                            )
                        )
                        onStateChanged()
                        scheduleBotIfNeeded()
                    }
                }
                "card_toast_1", "card_toast_2" -> {
                    val amt = if (ctx == "card_toast_2") 2 else 1
                    val c = coupsLabel(amt)
                    _state.value = current.copy(statusBanner = "${chooser.player.name} trinque avec ${target.player.name} ($c) !")
                    onSound("glass_clink", 1.05f)
                    val prompts = mutableListOf(
                        ValidationPrompt(target.player.id, "${chooser.player.name} trinque avec toi : bois $c !", drinks = amt)
                    )
                    if (chooser.aaTurnsLeft == 0) {
                        prompts.add(ValidationPrompt(chooser.player.id, "Tu trinques avec ${target.player.name} : bois $c !", drinks = amt))
                    }
                    finishCardChoice(prompts)
                }
                "card_pick_two_1" -> {
                    val remaining = current.players.filter { it.player.id != target.player.id && it.aaTurnsLeft == 0 }
                    if (remaining.isEmpty()) {
                        _state.value = current.copy(statusBanner = "${target.player.name} boit 1 coup !")
                        onSound("glass_clink", 1.05f)
                        finishCardChoice(listOf(ValidationPrompt(target.player.id, "${chooser.player.name} t'a choisi : bois 1 coup !", drinks = 1)))
                    } else {
                        _state.value = current.copy(
                            phase = DrunkopolyPhase.CHOICE_REQUIRED,
                            statusBanner = "${target.player.name} choisi ! Choisis la 2e personne :",
                            choicePrompt = ChoicePrompt(
                                playerId = chooser.player.id,
                                title = "Choisis la 2e personne qui boit 1 coup :",
                                options = remaining.map { ChoiceOption(it.player.id, if (it.player.id == chooser.player.id) "${it.player.name} (Moi)" else it.player.name) },
                                context = "card_pick_two_2:${target.player.id}"
                            )
                        )
                        onStateChanged()
                        scheduleBotIfNeeded()
                    }
                }
                else -> {
                    if (ctx.startsWith("card_neighbors_2:")) {
                        val firstId = ctx.removePrefix("card_neighbors_2:")
                        val first = current.players.find { it.player.id == firstId }
                        val prompts = mutableListOf<ValidationPrompt>()
                        if (first != null && first.aaTurnsLeft == 0) {
                            prompts.add(ValidationPrompt(first.player.id, "Voisin de ${chooser.player.name} : bois 1 coup !", drinks = 1))
                        }
                        prompts.add(ValidationPrompt(target.player.id, "Voisin de ${chooser.player.name} : bois 1 coup !", drinks = 1))
                        _state.value = current.copy(statusBanner = "${first?.player?.name ?: ""} & ${target.player.name} boivent 1 coup !")
                        onSound("glass_clink", 1.05f)
                        finishCardChoice(prompts)
                    } else if (ctx.startsWith("card_pick_two_2:")) {
                        val firstId = ctx.removePrefix("card_pick_two_2:")
                        val first = current.players.find { it.player.id == firstId }
                        val prompts = mutableListOf<ValidationPrompt>()
                        if (first != null && first.aaTurnsLeft == 0) {
                            prompts.add(ValidationPrompt(first.player.id, "${chooser.player.name} t'a choisi : bois 1 coup !", drinks = 1))
                        }
                        prompts.add(ValidationPrompt(target.player.id, "${chooser.player.name} t'a choisi : bois 1 coup !", drinks = 1))
                        _state.value = current.copy(statusBanner = "${first?.player?.name ?: ""} & ${target.player.name} boivent 1 coup !")
                        onSound("glass_clink", 1.05f)
                        finishCardChoice(prompts)
                    }
                }
            }
            return
        }

        if (ctx.startsWith("tile_neighbor_single:")) {
            val amt = ctx.removePrefix("tile_neighbor_single:").toIntOrNull() ?: 1
            val c = coupsLabel(amt)
            _state.value = current.copy(statusBanner = "${target.player.name} (voisin de ${chooser.player.name}) boit $c !")
            onSound("glass_clink", 1.05f)
            requireValidations(listOf(ValidationPrompt(target.player.id, "Voisin de ${chooser.player.name} : bois $c !", drinks = amt)))
            return
        }

        if (ctx.startsWith("tile_neighbors_1:")) {
            val amt = ctx.removePrefix("tile_neighbors_1:").toIntOrNull() ?: 1
            val c = coupsLabel(amt)
            val remaining = current.players.filter { it.player.id != chooser.player.id && it.player.id != target.player.id }
            if (remaining.isEmpty()) {
                _state.value = current.copy(statusBanner = "${target.player.name} boit $c !")
                onSound("glass_clink", 1.05f)
                requireValidations(listOf(ValidationPrompt(target.player.id, "Voisin de ${chooser.player.name} : bois $c !", drinks = amt)))
            } else {
                _state.value = current.copy(
                    phase = DrunkopolyPhase.CHOICE_REQUIRED,
                    statusBanner = "${chooser.player.name} choisit son 2e voisin...",
                    choicePrompt = ChoicePrompt(
                        playerId = chooser.player.id,
                        title = "Choisis ton 2e voisin (boit $c) :",
                        options = remaining.map { ChoiceOption(it.player.id, it.player.name) },
                        context = "tile_neighbors_2:$amt:${target.player.id}"
                    )
                )
                onStateChanged()
                scheduleBotIfNeeded()
            }
            return
        }

        if (ctx.startsWith("tile_neighbors_2:")) {
            val parts = ctx.removePrefix("tile_neighbors_2:").split(":")
            val amt = parts.getOrNull(0)?.toIntOrNull() ?: 1
            val firstId = parts.getOrNull(1)
            val first = current.players.find { it.player.id == firstId }
            val c = coupsLabel(amt)
            val prompts = mutableListOf<ValidationPrompt>()
            if (first != null && first.aaTurnsLeft == 0) {
                prompts.add(ValidationPrompt(first.player.id, "Voisin de ${chooser.player.name} : bois $c !", drinks = amt))
            }
            prompts.add(ValidationPrompt(target.player.id, "Voisin de ${chooser.player.name} : bois $c !", drinks = amt))
            _state.value = current.copy(statusBanner = "${first?.player?.name ?: ""} & ${target.player.name} boivent $c !")
            onSound("glass_clink", 1.05f)
            requireValidations(prompts)
            return
        }

        if (ctx.startsWith("tile_dist:")) {
            val parts = ctx.removePrefix("tile_dist:").split(":", limit = 2)
            val remaining = (parts.getOrNull(0)?.toIntOrNull() ?: 1) - 1
            val picks = (parts.getOrNull(1)?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) + target.player.id
            if (remaining > 0) {
                _state.value = current.copy(
                    phase = DrunkopolyPhase.CHOICE_REQUIRED,
                    statusBanner = "${chooser.player.name} distribue (reste ${coupsLabel(remaining)})...",
                    choicePrompt = ChoicePrompt(
                        playerId = chooser.player.id,
                        title = "Donne 1 coup (reste $remaining) :",
                        options = current.players.map { ChoiceOption(it.player.id, if (it.player.id == chooser.player.id) "${it.player.name} (Moi)" else it.player.name) },
                        context = "tile_dist:$remaining:${picks.joinToString(",")}"
                    )
                )
                onStateChanged()
                scheduleBotIfNeeded()
            } else {
                val counts = picks.groupingBy { it }.eachCount()
                val prompts = counts.mapNotNull { (pid, sips) ->
                    val p = current.players.find { it.player.id == pid } ?: return@mapNotNull null
                    val c = coupsLabel(sips)
                    ValidationPrompt(p.player.id, "${chooser.player.name} te donne $c à boire !", drinks = sips)
                }
                val summary = counts.entries.joinToString(" • ") { (pid, sips) ->
                    val name = current.players.find { it.player.id == pid }?.player?.name ?: "?"
                    "$name (${coupsLabel(sips)})"
                }
                _state.value = current.copy(statusBanner = "${chooser.player.name} distribue : $summary")
                onSound("glass_clink", 1.05f)
                requireValidations(prompts)
            }
            return
        }

        val tile = current.currentTile ?: return
        val c = coupsLabel(tile.amount)
        val banner = when (tile.type) {
            TileType.CHOOSE_TOAST -> "${chooser.player.name} trinque avec ${target.player.name} ($c) !"
            TileType.GIVE_DRINKS -> "${chooser.player.name} donne $c à ${target.player.name} !"
            else -> "${chooser.player.name} fait boire $c à ${target.player.name} !"
        }
        val prompts = when (tile.type) {
            TileType.CHOOSE_TOAST -> listOf(
                ValidationPrompt(chooser.player.id, "Tu trinques avec ${target.player.name} : bois $c !", drinks = tile.amount),
                ValidationPrompt(target.player.id, "${chooser.player.name} trinque avec toi : bois $c !", drinks = tile.amount)
            )
            TileType.GIVE_DRINKS -> listOf(
                ValidationPrompt(target.player.id, "${chooser.player.name} te donne $c à boire !", drinks = tile.amount)
            )
            else -> listOf(
                ValidationPrompt(target.player.id, "${chooser.player.name} t'a choisi : bois $c !", drinks = tile.amount)
            )
        }
        _state.value = _state.value.copy(statusBanner = banner)
        onSound("glass_clink", 1.05f)
        requireValidations(prompts)
    }

    private fun withFinisherCardBonus(prompts: List<ValidationPrompt>, drawerId: String): List<ValidationPrompt> {
        currentCardDrawerId = null
        pendingCardFinisherDrawerId = null
        val allPrompts = prompts.toMutableList()
        val finishers = _state.value.players.filter {
            it.finishedRound && it.player.id != drawerId && it.aaTurnsLeft == 0
        }
        finishers.forEach { finisher ->
            val existingIdx = allPrompts.indexOfFirst { it.playerId == finisher.player.id }
            if (existingIdx >= 0) {
                val existing = allPrompts[existingIdx]
                allPrompts[existingIdx] = existing.copy(
                    message = "${existing.message} (+1 coup Départ)",
                    drinks = existing.drinks + 1
                )
            } else {
                allPrompts.add(
                    ValidationPrompt(finisher.player.id, "Carte jouée (tu es au Départ) : bois 1 coup !", drinks = 1)
                )
            }
        }
        return allPrompts
    }

    private fun requireValidations(prompts: List<ValidationPrompt>) {
        val drawerId = pendingCardFinisherDrawerId
        val finalPrompts = if (drawerId != null) {
            pendingCardFinisherDrawerId = null
            withFinisherCardBonus(prompts, drawerId)
        } else {
            prompts
        }
        _state.value = _state.value.copy(
            phase = DrunkopolyPhase.AWAITING_VALIDATIONS,
            validations = finalPrompts,
            choicePrompt = null
        )
        onStateChanged()
        scheduleBotIfNeeded()
    }

    private fun extractDrinkCount(message: String): Int {
        val lower = message.lowercase()
        if (lower.contains("ne bois pas") || lower.contains("ne boit") || lower.contains("ne boivent pas") || lower.contains("personne")) {
            return 0
        }
        val isDrink = Regex("(boit|bois|boire|coup|gorgée|verre|trinque)").containsMatchIn(lower)
        if (!isDrink) return 0
        val num = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return (num ?: 1).coerceIn(1, 10)
    }

    private fun recordPlayerDrinks(
        ps: DrunkopolyPlayerState,
        added: Int,
        wasFullGlass: Boolean,
        turnCounter: Int
    ): DrunkopolyPlayerState {
        if (added <= 0) return ps
        val nextRecent = (ps.recentDrinks + added).takeLast(5)
        val newTotal = ps.drinksCount + added
        val bac = (newTotal * 0.032f + nextRecent.sum() * 0.035f).coerceAtMost(2.5f)
        return ps.copy(
            drinksCount = newTotal,
            recentDrinks = nextRecent,
            lastFullGlassTurn = if (wasFullGlass || added >= 5) turnCounter else ps.lastFullGlassTurn,
            bacLevel = bac
        )
    }

    private fun handleValidation(playerId: String) {
        val current = _state.value
        var addedDrinks = 0
        var hadFullGlass = false
        val updated = current.validations.map {
            if (it.playerId == playerId && !it.validated) {
                addedDrinks += it.drinks
                if (it.drinks >= 5) hadFullGlass = true
                it.copy(validated = true)
            } else it
        }
        val updatedPlayers = current.players.map { ps ->
            if (ps.player.id == playerId) {
                val realDrinks = if (ps.aaTurnsLeft > 0) 0 else addedDrinks
                recordPlayerDrinks(ps, realDrinks, hadFullGlass, current.turnCounter)
            } else ps
        }
        _state.value = current.copy(validations = updated, players = updatedPlayers)
        onStateChanged()

        if (addedDrinks > 0) {
            onSound("glass_clink", 1.0f)
        }
        if (updated.all { it.validated }) {
            onSound("all_validated", 1.0f)
            advanceTurn()
        } else {
            onSound("validate_ok", 1.0f)
        }
    }

    private fun dePlayer(name: String): String {
        val clean = name.trim()
        return if (clean.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$clean" else "de $clean"
    }

    private fun advanceTurn() {
        val current = _state.value
        val players = current.players.toMutableList()
        if (players.isEmpty()) return

        if (players.all { it.finishedRound }) {
            onSound("bonus_jingle", 1.0f)
            _state.value = current.copy(
                phase = DrunkopolyPhase.ROUND_END,
                validations = emptyList(),
                statusBanner = "Manche ${current.roundNumber} terminée ! Tout le monde est au Départ."
            )
            onStateChanged()
            return
        }

        var nextIdx = if (replayAfterValidations) current.currentTurnIndex else (current.currentTurnIndex + 1) % players.size
        replayAfterValidations = false

        // Skip players in AA (decrementing their counter) or already at Départ
        var safety = 0
        while (safety < players.size * 4) {
            val candidate = players[nextIdx]
            if (candidate.aaTurnsLeft > 0) {
                players[nextIdx] = candidate.copy(aaTurnsLeft = candidate.aaTurnsLeft - 1)
                nextIdx = (nextIdx + 1) % players.size
                safety++
            } else if (candidate.finishedRound) {
                nextIdx = (nextIdx + 1) % players.size
                safety++
            } else {
                break
            }
        }
        if (players[nextIdx].finishedRound) {
            nextIdx = players.indexOfFirst { !it.finishedRound }.takeIf { it >= 0 } ?: 0
        }

        val nextPlayerRaw = players[nextIdx]
        val nextCurseTurns = (nextPlayerRaw.curseTurnsLeft - 1).coerceAtLeast(0)
        val nextPlayer = nextPlayerRaw.copy(
            curseTurnsLeft = nextCurseTurns,
            activeCurse = if (nextCurseTurns == 0) "" else nextPlayerRaw.activeCurse,
            slaveMasterId = if (nextCurseTurns == 0) null else nextPlayerRaw.slaveMasterId,
            slaveMasterName = if (nextCurseTurns == 0) "" else nextPlayerRaw.slaveMasterName
        )
        players[nextIdx] = nextPlayer
        _state.value = current.copy(
            phase = DrunkopolyPhase.WAITING_FOR_ROLL,
            players = players,
            currentTurnIndex = nextIdx,
            turnCounter = current.turnCounter + 1,
            drawnCard = null,
            cardRevealed = false,
            cardStep = 0,
            validations = emptyList(),
            choicePrompt = null,
            statusBanner = "Au tour ${dePlayer(nextPlayer.player.name)} de lancer le dé !"
        )
        onStateChanged()
        scheduleBotIfNeeded()
    }

    private fun startNextRound() {
        botJob?.cancel()
        activeJob?.cancel()
        pendingCardFinisherDrawerId = null
        currentCardDrawerId = null
        replayAfterValidations = false
        val current = _state.value
        val reset = current.players.map { it.copy(position = 0, previousPosition = 0, finishedRound = false, aaTurnsLeft = 0, activeCurse = "", curseTurnsLeft = 0, slaveMasterId = null, slaveMasterName = "") }
        _state.value = current.copy(
            phase = DrunkopolyPhase.WAITING_FOR_ROLL,
            players = reset,
            currentTurnIndex = 0,
            currentTile = null,
            drawnCard = null,
            cardRevealed = false,
            cardStep = 0,
            validations = emptyList(),
            choicePrompt = null,
            roundNumber = current.roundNumber + 1,
            turnCounter = current.turnCounter + 1,
            statusBanner = "Manche ${current.roundNumber + 1} ! Au tour ${dePlayer(reset.firstOrNull()?.player?.name ?: "")}."
        )
        onStateChanged()
        scheduleBotIfNeeded()
    }

    private fun resetFullGame() {
        botJob?.cancel()
        activeJob?.cancel()
        pendingCardFinisherDrawerId = null
        currentCardDrawerId = null
        replayAfterValidations = false
        val current = _state.value
        deck = initialDeckOverride?.toMutableList() ?: DrunkopolyBoard.buildShuffledDeck()
        val reset = current.players.map {
            it.copy(position = 0, previousPosition = 0, finishedRound = false, aaTurnsLeft = 0, drinksCount = 0, activeCurse = "", curseTurnsLeft = 0, slaveMasterId = null, slaveMasterName = "", recentDrinks = emptyList(), lastFullGlassTurn = -99, bacLevel = 0.0f)
        }
        _state.value = current.copy(
            phase = DrunkopolyPhase.WAITING_FOR_ROLL,
            players = reset,
            currentTurnIndex = 0,
            currentTile = null,
            drawnCard = null,
            cardRevealed = false,
            cardStep = 0,
            validations = emptyList(),
            choicePrompt = null,
            roundNumber = 1,
            turnCounter = 1,
            statusBanner = "Nouvelle partie ! Au tour ${dePlayer(reset.firstOrNull()?.player?.name ?: "")}."
        )
        onStateChanged()
        scheduleBotIfNeeded()
    }

    private fun scheduleBotIfNeeded() {
        botJob?.cancel()
        val current = _state.value
        if (current.isPaused) return
        when (current.phase) {
            DrunkopolyPhase.WAITING_FOR_ROLL -> {
                val active = current.currentPlayer ?: return
                if (active.player.isBot) {
                    botJob = scope.launch {
                        delay((2400 * botDelayScale).toLong())
                        handleAction(active.player.id, "roll_dice", null)
                    }
                }
            }
            DrunkopolyPhase.CHOICE_REQUIRED -> {
                val prompt = current.choicePrompt ?: return
                val chooser = current.players.find { it.player.id == prompt.playerId } ?: return
                if (chooser.player.isBot && prompt.options.isNotEmpty()) {
                    botJob = scope.launch {
                        delay((2200 * botDelayScale).toLong())
                        handleAction(chooser.player.id, "choose", prompt.options.random().id)
                    }
                }
            }
            DrunkopolyPhase.AWAITING_VALIDATIONS -> {
                val pendingBots = current.validations.filter { !it.validated }.mapNotNull { v ->
                    current.players.find { it.player.id == v.playerId && it.player.isBot }?.player?.id
                }
                if (pendingBots.isNotEmpty()) {
                    botJob = scope.launch {
                        delay((3800 * botDelayScale).toLong())
                        pendingBots.forEach { botId ->
                            handleAction(botId, "validate", null)
                        }
                    }
                }
            }
            else -> {}
        }
    }
}
