package com.partytv.app.games.casseroyal

import com.partytv.app.core.Player
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Serializable
enum class CasseRole {
    BRAQUEUR,
    TAUPE
}

@Serializable
enum class CasseCardType {
    GREEN_LOCK,
    FALSE_WIRE,
    RED_ALARM
}

@Serializable
enum class CassePhase {
    OBSERVATION,
    ACTION,
    HACK_SUSPENSE,
    ROUND_END,
    GAME_OVER
}

data class CasseCard(
    val id: String,
    val type: CasseCardType,
    val variant: Int = 0,
    var revealed: Boolean = false
)

@Serializable
data class CasseCardView(
    val index: Int,
    val revealed: Boolean,
    val type: CasseCardType?, // null if hidden or shuffled face-down
    val variant: Int = 0
)

@Serializable
data class CassePlayerView(
    val id: String,
    val name: String,
    val avatar: String,
    val color: com.partytv.app.core.PlayerColor = com.partytv.app.core.PlayerColor.YELLOW,
    val selfieBase64: String? = null,
    val isBot: Boolean,
    val isHost: Boolean = false,
    val connected: Boolean = true,
    val hasDecryptor: Boolean,
    val role: CasseRole?, // only revealed to self or at GAME_OVER
    val unrevealedCount: Int,
    val revealedCards: List<CasseCardType>,
    val revealedVariants: List<Int> = emptyList(),
    val terminals: List<CasseCardView> // for self during OBSERVATION, or face-down terminals
)

@Serializable
data class CasseHackEvent(
    val attackerId: String,
    val targetId: String,
    val terminalIndex: Int,
    val resultType: CasseCardType?, // null during suspense, populated when revealed
    val resultVariant: Int = 0
)

@Serializable
data class CasseStatePayload(
    val type: String = "casse_state",
    val phase: CassePhase,
    val round: Int, // 1..4
    val maxRounds: Int = 4,
    val turnsRemainingInRound: Int,
    val totalTurnsInRound: Int,
    val greenLocksFound: Int,
    val totalGreenLocks: Int,
    val observationRemainingSec: Int,
    val observationMaxSec: Int = 15,
    val actionRemainingSec: Int = 25,
    val actionMaxSec: Int = 25,
    val decryptorPlayerId: String,
    val aperoMode: Boolean,
    val isPaused: Boolean = false,
    val disconnectedPlayers: List<String> = emptyList(),
    val players: List<CassePlayerView>,
    val hackEvent: CasseHackEvent?,
    val myPlayerId: String?,
    val myIsHost: Boolean = false,
    val myRole: CasseRole?,
    val myCards: List<CasseCardView>,
    val myRevealedCards: List<CasseCardView> = emptyList(),
    val winnerCamp: String?, // "BRAQUEURS" or "TAUPES"
    val winnerTitle: String?,
    val winnerReason: String?,
    val aperoGage: String?,
    val alarmTriggeredByPlayerName: String?
)

class CasseRoyalEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit,
    private val observationSeconds: Int = 15,
    private val actionTimerSeconds: Int = 25,
    private val suspenseDelayMs: Long = 1300L,
    private val revealHoldMs: Long = 1600L,
    private val roundEndDelayMs: Long = 2200L,
    private val botThinkDelayMs: Long = 1600L,
    private val rng: Random = Random.Default
) {
    private data class InternalPlayer(
        val id: String,
        val name: String,
        val avatar: String,
        val color: com.partytv.app.core.PlayerColor,
        val selfieBase64: String?,
        val isBot: Boolean,
        var isHost: Boolean = false,
        var connected: Boolean = true,
        val role: CasseRole,
        val hand: MutableList<CasseCard> = mutableListOf(),
        val revealedHistory: MutableList<CasseCardType> = mutableListOf(),
        val revealedVariantsHistory: MutableList<Int> = mutableListOf()
    )

    private var players: MutableList<InternalPlayer> = mutableListOf()
    private var phase: CassePhase = CassePhase.OBSERVATION
    private var round: Int = 1
    private var turnsRevealedInRound: Int = 0
    private var greenLocksFound: Int = 0
    private var totalGreenLocks: Int = 4
    private var observationRemainingSec: Int = observationSeconds
    private var actionRemainingSec: Int = actionTimerSeconds
    private var decryptorPlayerId: String = ""
    private var aperoMode: Boolean = false
    private var isPaused: Boolean = false
    private var hackEvent: CasseHackEvent? = null
    private var winnerCamp: String? = null
    private var winnerTitle: String? = null
    private var winnerReason: String? = null
    private var aperoGage: String? = null
    private var alarmTriggeredByPlayerName: String? = null
    @Volatile private var rulesPaused: Boolean = false

    @Synchronized
    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    private var deckPool: MutableList<CasseCard> = mutableListOf()
    private var glGlobalCounter: Int = 0
    private var fwGlobalCounter: Int = 0
    private var timerJob: Job? = null
    private var actionTimerJob: Job? = null
    private var actionJob: Job? = null
    private var botJob: Job? = null

    fun startGame(lobbyPlayers: List<Player>, aperoEnabled: Boolean, deckOverride: List<CasseCard>? = null) {
        if (lobbyPlayers.size < 4) return
        stop()

        aperoMode = aperoEnabled
        isPaused = false
        val activePlayers = lobbyPlayers.take(8).toMutableList()
        val count = activePlayers.size.coerceIn(4, 8)

        val taupeCount = when (count) {
            4 -> if (rng.nextBoolean()) 1 else 2
            5 -> 2
            6 -> 2
            7 -> if (rng.nextBoolean()) 2 else 3
            else -> 3
        }

        val roles = MutableList(count) { idx ->
            if (idx < taupeCount) CasseRole.TAUPE else CasseRole.BRAQUEUR
        }.shuffled(rng)

        players = activePlayers.mapIndexed { idx, p ->
            InternalPlayer(
                id = p.id,
                name = p.name,
                avatar = p.avatar,
                color = p.color,
                selfieBase64 = p.selfieBase64,
                isBot = p.isBot,
                isHost = p.isHost,
                connected = p.connected || p.isBot,
                role = roles[idx]
            )
        }.toMutableList()

        totalGreenLocks = count
        greenLocksFound = 0
        round = 1
        winnerCamp = null
        winnerTitle = null
        winnerReason = null
        aperoGage = null
        alarmTriggeredByPlayerName = null
        hackEvent = null

        val totalCards = count * 5
        val falseWires = totalCards - totalGreenLocks - 1
        deckPool = if (deckOverride != null && deckOverride.size == totalCards) {
            deckOverride.map { it.copy(revealed = false) }.toMutableList()
        } else {
            mutableListOf<CasseCard>().apply {
                repeat(totalGreenLocks) { i -> add(CasseCard("gl_$i", CasseCardType.GREEN_LOCK, variant = i % 3)) }
                add(CasseCard("alarm_0", CasseCardType.RED_ALARM, variant = 0))
                repeat(falseWires) { i -> add(CasseCard("fw_$i", CasseCardType.FALSE_WIRE, variant = i % 5)) }
            }.shuffled(rng).toMutableList()
        }

        decryptorPlayerId = players.random(rng).id
        startRound(skipInitialShuffle = deckOverride != null)
    }

    private fun startRound(skipInitialShuffle: Boolean = false) {
        turnsRevealedInRound = 0
        hackEvent = null
        val cardsPerPlayer = (6 - round).coerceAtLeast(2) // R1=5, R2=4, R3=3, R4=2

        if (!skipInitialShuffle) {
            deckPool.shuffle(rng)
        }
        var cursor = 0
        players.forEach { p ->
            p.hand.clear()
            for (i in 0 until cardsPerPlayer) {
                if (cursor < deckPool.size) {
                    val rawCard = deckPool[cursor++]
                    val distinctVar = when (rawCard.type) {
                        CasseCardType.FALSE_WIRE -> (fwGlobalCounter++) % 5
                        CasseCardType.GREEN_LOCK -> (glGlobalCounter++) % 3
                        else -> rawCard.variant
                    }
                    p.hand.add(rawCard.copy(revealed = false, variant = distinctVar))
                }
            }
        }
        deckPool.clear()

        phase = CassePhase.OBSERVATION
        observationRemainingSec = observationSeconds.coerceAtLeast(0)
        actionRemainingSec = actionTimerSeconds
        onSound("card_flip", 0.9f)
        if (observationRemainingSec == 0) {
            finishObservationAndShuffle()
            return
        }
        onStateChanged()

        timerJob?.cancel()
        timerJob = scope.launch {
            while (observationRemainingSec > 0 && phase == CassePhase.OBSERVATION) {
                delay(1000L)
                if (rulesPaused) continue
                synchronized(this@CasseRoyalEngine) {
                    if (phase == CassePhase.OBSERVATION && !isPaused) {
                        observationRemainingSec--
                        if (observationRemainingSec <= 0) {
                            finishObservationAndShuffle()
                        } else {
                            onStateChanged()
                        }
                    }
                }
            }
        }
    }

    private fun finishObservationAndShuffle() {
        for (p in players) {
            p.hand.shuffle(rng)
        }
        enterActionPhase()
    }

    private fun enterActionPhase() {
        phase = CassePhase.ACTION
        actionRemainingSec = actionTimerSeconds
        onSound("dice_roll", 0.7f)
        onStateChanged()
        startActionCountdown()
        maybeTriggerBotTurn()
    }

    private fun startActionCountdown() {
        actionTimerJob?.cancel()
        if (actionTimerSeconds <= 0) return
        actionTimerJob = scope.launch {
            while (phase == CassePhase.ACTION) {
                delay(1000L)
                if (rulesPaused) continue
                val autoTarget = synchronized(this@CasseRoyalEngine) {
                    if (phase != CassePhase.ACTION || isPaused) return@synchronized null
                    if (actionRemainingSec > 0) actionRemainingSec--
                    if (actionRemainingSec <= 0) {
                        val attackerId = decryptorPlayerId
                        val candidates = players.filter { it.id != attackerId && it.hand.any { c -> !c.revealed } }
                        val target = candidates.randomOrNull(rng)
                        val idx = target?.hand?.mapIndexedNotNull { i, c -> if (!c.revealed) i else null }?.randomOrNull(rng)
                        if (target != null && idx != null) Triple(attackerId, target.id, idx) else null
                    } else {
                        onStateChanged()
                        null
                    }
                }
                if (autoTarget != null) {
                    hackTerminal(autoTarget.first, autoTarget.second, autoTarget.third)
                    break
                }
            }
        }
    }

    fun hackTerminal(attackerId: String, targetId: String, terminalIndex: Int) {
        synchronized(this) {
            if (isPaused) return
            if (phase != CassePhase.ACTION) return
            if (attackerId != decryptorPlayerId) return
            if (attackerId == targetId) return // cannot target self

            val target = players.find { it.id == targetId } ?: return
            if (terminalIndex !in target.hand.indices) return
            val card = target.hand[terminalIndex]
            if (card.revealed) return

            actionTimerJob?.cancel()
            phase = CassePhase.HACK_SUSPENSE
            hackEvent = CasseHackEvent(
                attackerId = attackerId,
                targetId = targetId,
                terminalIndex = terminalIndex,
                resultType = null,
                resultVariant = card.variant
            )
            onSound("validate_ok", 0.9f)
            onStateChanged()

            actionJob?.cancel()
            actionJob = scope.launch {
                delay(suspenseDelayMs)
                synchronized(this@CasseRoyalEngine) {
                    if (phase != CassePhase.HACK_SUSPENSE) return@synchronized
                    card.revealed = true
                    target.revealedHistory.add(card.type)
                    target.revealedVariantsHistory.add(card.variant)
                    turnsRevealedInRound++
                    hackEvent = CasseHackEvent(
                        attackerId = attackerId,
                        targetId = targetId,
                        terminalIndex = terminalIndex,
                        resultType = card.type,
                        resultVariant = card.variant
                    )

                    when (card.type) {
                        CasseCardType.GREEN_LOCK -> {
                            greenLocksFound++
                            onSound("bonus_jingle", 1.0f)
                        }
                        CasseCardType.FALSE_WIRE -> {
                            onSound("card_flip", 0.8f)
                        }
                        CasseCardType.RED_ALARM -> {
                            onSound("bad_tile", 1.0f)
                        }
                    }
                    onStateChanged()
                }

                delay(revealHoldMs)
                synchronized(this@CasseRoyalEngine) {
                    if (phase != CassePhase.HACK_SUSPENSE) return@synchronized

                    if (card.type == CasseCardType.RED_ALARM) {
                        val attackerName = players.find { it.id == attackerId }?.name ?: "Un joueur"
                        alarmTriggeredByPlayerName = attackerName
                        endGame(
                            camp = "TAUPES",
                            title = "ALARME DÉCLENCHÉE !",
                            reason = "$attackerName a piraté l'Alarme Rouge ! Les Taupes sabordent le\u00A0casse.",
                            gage = if (aperoMode) "$attackerName et tous les Braqueurs prennent une\u00A0gorgée\u00A0!" else null
                        )
                        return@synchronized
                    }

                    if (greenLocksFound >= totalGreenLocks) {
                        endGame(
                            camp = "BRAQUEURS",
                            title = "COFFRE-FORT OUVERT !",
                            reason = "Tous les Verrous Verts ont été débloqués ! Le gang s'empare du magot.",
                            gage = if (aperoMode) "Les Taupes trinquent pour leur\u00A0défaite !" else null
                        )
                        return@synchronized
                    }

                    decryptorPlayerId = target.id

                    if (turnsRevealedInRound >= players.size) {
                        if (round >= 4) {
                            endGame(
                                camp = "TAUPES",
                                title = "TEMPS ÉCOULÉ !",
                                reason = "La 4e manche est terminée et le coffre reste verrouillé. Les Taupes gagnent !",
                                gage = if (aperoMode) "Tous les Braqueurs prennent une\u00A0gorgée\u00A0!" else null
                            )
                        } else {
                            phase = CassePhase.ROUND_END
                            hackEvent = null
                            onSound("all_validated", 0.9f)
                            onStateChanged()
                            actionJob = scope.launch {
                                delay(roundEndDelayMs)
                                synchronized(this@CasseRoyalEngine) {
                                    if (phase == CassePhase.ROUND_END) {
                                        deckPool.clear()
                                        for (p in players) {
                                            for (c in p.hand) {
                                                if (!c.revealed) deckPool.add(c.copy(revealed = false))
                                            }
                                        }
                                        round++
                                        startRound()
                                    }
                                }
                            }
                        }
                    } else {
                        enterActionPhase()
                    }
                }
            }
        }
    }

    private fun endGame(camp: String, title: String, reason: String, gage: String?) {
        timerJob?.cancel()
        actionTimerJob?.cancel()
        botJob?.cancel()
        isPaused = false
        phase = CassePhase.GAME_OVER
        winnerCamp = camp
        winnerTitle = title
        winnerReason = reason
        aperoGage = gage
        onStateChanged()
    }

    private fun maybeTriggerBotTurn() {
        val current = players.find { it.id == decryptorPlayerId } ?: return
        if (!current.isBot || phase != CassePhase.ACTION || isPaused) return

        botJob?.cancel()
        botJob = scope.launch {
            delay(botThinkDelayMs)
            synchronized(this@CasseRoyalEngine) {
                if (phase != CassePhase.ACTION || decryptorPlayerId != current.id || isPaused) return@synchronized
                val candidates = players.filter { it.id != current.id && it.hand.any { c -> !c.revealed } }
                val target = candidates.randomOrNull(rng) ?: return@synchronized
                val unrevealedIndices = target.hand.mapIndexedNotNull { idx, c -> if (!c.revealed) idx else null }
                val chosenIdx = unrevealedIndices.randomOrNull(rng) ?: return@synchronized
                hackTerminal(current.id, target.id, chosenIdx)
            }
        }
    }

    fun setPlayerConnected(playerId: String, connected: Boolean) {
        synchronized(this) {
            if (phase == CassePhase.GAME_OVER) return
            val target = players.find { it.id == playerId } ?: return
            if (target.isBot || target.connected == connected) return
            target.connected = connected
            val stillMissing = players.any { !it.isBot && !it.connected }
            val wasPaused = isPaused
            isPaused = stillMissing
            if (wasPaused && !isPaused) {
                if (phase == CassePhase.ACTION) {
                    startActionCountdown()
                    maybeTriggerBotTurn()
                }
            }
            onStateChanged()
        }
    }

    fun syncHost(hostId: String?) {
        synchronized(this) {
            var changed = false
            players.forEach { p ->
                val next = (hostId != null && p.id == hostId)
                if (p.isHost != next) {
                    p.isHost = next
                    changed = true
                }
            }
            if (changed) onStateChanged()
        }
    }

    fun forceResumeIfHost(playerId: String) {
        synchronized(this) {
            val caller = players.find { it.id == playerId }
            if (caller == null || !caller.isHost || !isPaused) return
            players.forEach { if (!it.isBot) it.connected = true }
            isPaused = false
            if (phase == CassePhase.ACTION) {
                startActionCountdown()
                maybeTriggerBotTurn()
            }
            onStateChanged()
        }
    }

    fun getStateFor(playerId: String?): CasseStatePayload {
        synchronized(this) {
            val isGameOver = phase == CassePhase.GAME_OVER
            val me = players.find { it.id == playerId }
            val discNames = players.filter { !it.isBot && !it.connected }.map { it.name }

            val playerViews = players.map { p ->
                val showRole = isGameOver || p.id == playerId
                val terminals = p.hand.mapIndexed { idx, c ->
                    val showType = c.revealed || isGameOver || (p.id == playerId && phase == CassePhase.OBSERVATION)
                    CasseCardView(
                        index = idx,
                        revealed = c.revealed,
                        type = if (showType) c.type else null,
                        variant = if (showType) c.variant else 0
                    )
                }
                CassePlayerView(
                    id = p.id,
                    name = p.name,
                    avatar = p.avatar,
                    color = p.color,
                    selfieBase64 = p.selfieBase64,
                    isBot = p.isBot,
                    isHost = p.isHost,
                    connected = p.connected,
                    hasDecryptor = p.id == decryptorPlayerId,
                    role = if (showRole) p.role else null,
                    unrevealedCount = p.hand.count { !it.revealed },
                    revealedCards = p.revealedHistory.toList(),
                    revealedVariants = p.revealedVariantsHistory.toList(),
                    terminals = terminals
                )
            }

            val myCards = me?.hand?.mapIndexed { idx, c ->
                val showType = c.revealed || isGameOver || phase == CassePhase.OBSERVATION
                CasseCardView(
                    index = idx,
                    revealed = c.revealed,
                    type = if (showType) c.type else null,
                    variant = if (showType) c.variant else 0
                )
            } ?: emptyList()

            val myRevealedHistory = me?.revealedHistory?.mapIndexed { idx, type ->
                CasseCardView(
                    index = idx,
                    revealed = true,
                    type = type,
                    variant = me.revealedVariantsHistory.getOrElse(idx) { 0 }
                )
            } ?: emptyList()

            return CasseStatePayload(
                phase = phase,
                round = round,
                turnsRemainingInRound = (players.size - turnsRevealedInRound).coerceAtLeast(0),
                totalTurnsInRound = players.size,
                greenLocksFound = greenLocksFound,
                totalGreenLocks = totalGreenLocks,
                observationRemainingSec = observationRemainingSec,
                observationMaxSec = observationSeconds.coerceAtLeast(1),
                actionRemainingSec = actionRemainingSec,
                actionMaxSec = actionTimerSeconds.coerceAtLeast(1),
                decryptorPlayerId = decryptorPlayerId,
                aperoMode = aperoMode,
                isPaused = isPaused,
                disconnectedPlayers = discNames,
                players = playerViews,
                hackEvent = hackEvent,
                myPlayerId = playerId,
                myIsHost = me?.isHost == true,
                myRole = me?.role,
                myCards = myCards,
                myRevealedCards = myRevealedHistory,
                winnerCamp = winnerCamp,
                winnerTitle = winnerTitle,
                winnerReason = winnerReason,
                aperoGage = aperoGage,
                alarmTriggeredByPlayerName = alarmTriggeredByPlayerName
            )
        }
    }

    fun stop() {
        timerJob?.cancel()
        actionTimerJob?.cancel()
        actionJob?.cancel()
        botJob?.cancel()
    }
}
