package com.partytv.app.games.dixcord

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class InternalDixPlayer(
    var player: Player,
    var score: Int = 0
)

private data class InternalDixCard(
    val playerId: String,
    val playerName: String,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val cardIndex: Int,
    val secretNumber: Int,
    var answerText: String = "",
    var hasSubmitted: Boolean = false,
    var revealed: Boolean = false,
    var revealOrder: Int? = null,
    var isError: Boolean = false
)

class DixCordEngine(
    context: Context? = null,
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit
) {
    private val themeBank = DixCordThemeBank(context)

    private var phase = DixCordPhase.WRITING
    private var roundNumber = 0
    private var totalRounds = 5
    private var writeSeconds = 60
    private var maxLives = 4
    private var lives = 4
    private var teamScore = 0
    private var roundPointsEarned = 0
    private var perfectRound = false

    private var capTenCursor = 0
    private var currentTheme = DixCordTheme("init", "Préparez-vous...")
    private var lastRevealedNumber = 0
    private var lastRevealedPlayerName: String? = null
    private var focusedCardPlayerId: String? = null
    private var nextRevealOrder = 1

    private var statusBanner = ""
    private var subStatusBanner = ""
    private var timerRemainingSec = 0
    private var timerMaxSec = 0
    private var lastEventKind = ""
    private var lastEventSeq = 0L

    private val participants = mutableListOf<InternalDixPlayer>()
    private val roundCards = mutableListOf<InternalDixCard>()
    private val playerErrors = mutableMapOf<String, String>()

    private var lastPlayers: List<Player> = emptyList()
    private var timerJob: Job? = null
    private var botJob: Job? = null
    @Volatile
    private var rulesPaused: Boolean = false

    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    private fun PlayerColor.toCssHex(): String = when (this) {
        PlayerColor.RED -> "#E53935"
        PlayerColor.BLUE -> "#38BDF8"
        PlayerColor.GREEN -> "#22C55E"
        PlayerColor.YELLOW -> "#FACC15"
        PlayerColor.PURPLE -> "#A855F7"
        PlayerColor.WHITE -> "#F8FAFC"
    }

    @Synchronized
    fun startGame(
        players: List<Player>,
        totalRounds: Int = 5,
        writeSeconds: Int = 60,
        maxLives: Int = 4,
        initialCapTenIndex: Int? = null
    ) {
        if (players.size < 2) return
        cancelAllJobs()
        lastPlayers = players.take(11)
        this.totalRounds = totalRounds.coerceIn(1, 10)
        this.writeSeconds = if (writeSeconds in listOf(0, 45, 60, 90)) writeSeconds else 60
        this.maxLives = maxLives.coerceIn(2, 6)
        this.roundNumber = 0
        this.teamScore = 0
        this.capTenCursor = initialCapTenIndex?.coerceIn(0, lastPlayers.lastIndex) ?: 0
        this.rulesPaused = false
        this.lastEventKind = ""
        this.lastEventSeq = 0L

        themeBank.reset()
        participants.clear()
        lastPlayers.forEach { p ->
            participants.add(InternalDixPlayer(player = p, score = 0))
        }
        startNextRoundInternal(advanceCapTen = false)
    }

    @Synchronized
    fun stopGame() {
        cancelAllJobs()
        participants.clear()
        roundCards.clear()
        playerErrors.clear()
        phase = DixCordPhase.WRITING
    }

    @Synchronized
    fun syncHost(hostId: String?) {
        if (participants.isEmpty()) return
        participants.forEach { p ->
            p.player = p.player.copy(isHost = (p.player.id == hostId))
        }
        onStateChanged()
    }

    @Synchronized
    private fun startNextRoundInternal(advanceCapTen: Boolean) {
        cancelAllJobs()
        if (participants.isEmpty()) return
        if (advanceCapTen) {
            capTenCursor = (capTenCursor + 1) % participants.size
        }
        roundNumber++
        lives = maxLives
        roundPointsEarned = 0
        perfectRound = false
        lastRevealedNumber = 0
        lastRevealedPlayerName = null
        focusedCardPlayerId = null
        nextRevealOrder = 1
        lastEventKind = ""
        playerErrors.clear()

        currentTheme = themeBank.drawTheme()
        val capTen = participants[capTenCursor]

        val numbersPool = (1..10).shuffled().toMutableList()
        val responders = participants.filter { it.player.id != capTen.player.id }
        roundCards.clear()
        responders.forEachIndexed { idx, part ->
            val num = if (numbersPool.isNotEmpty()) numbersPool.removeAt(0) else ((idx % 10) + 1)
            roundCards.add(
                InternalDixCard(
                    playerId = part.player.id,
                    playerName = part.player.name,
                    colorHex = part.player.color.toCssHex(),
                    avatar = part.player.avatar,
                    selfieBase64 = part.player.selfieBase64,
                    cardIndex = idx + 1,
                    secretNumber = num
                )
            )
        }

        phase = DixCordPhase.WRITING
        statusBanner = "${capTen.player.name} est Cap'Ten !"
        subStatusBanner = "Inventez une réponse fidèle à votre numéro secret (1 à 10) !"
        onSound("card_flip", 1.0f)

        if (writeSeconds > 0) {
            startWritingCountdown(writeSeconds)
        } else {
            timerMaxSec = 0
            timerRemainingSec = 0
        }
        scheduleBotSubmissions()
        onStateChanged()
    }

    private fun startWritingCountdown(seconds: Int) {
        timerJob?.cancel()
        timerMaxSec = seconds
        timerRemainingSec = seconds
        timerJob = scope.launch {
            while (isActive && timerRemainingSec > 0) {
                delay(1000)
                if (rulesPaused) continue
                val expired = synchronized(this@DixCordEngine) {
                    if (phase != DixCordPhase.WRITING) return@launch
                    timerRemainingSec = (timerRemainingSec - 1).coerceAtLeast(0)
                    if (timerRemainingSec in 1..5) {
                        onSound("picasso_tick_urgent", 1.0f)
                    }
                    timerRemainingSec == 0
                }
                if (expired) {
                    autoCompleteMissingAnswers()
                    break
                } else {
                    onStateChanged()
                }
            }
        }
    }

    private fun scheduleBotSubmissions() {
        botJob?.cancel()
        botJob = scope.launch {
            val bots = synchronized(this@DixCordEngine) {
                roundCards.filter { card ->
                    participants.any { it.player.id == card.playerId && it.player.isBot }
                }.map { it.playerId to it.secretNumber }
            }
            for ((botId, secretNum) in bots) {
                delay(Random.nextLong(900, 2100))
                while (rulesPaused) delay(250)
                handleAction(botId, "submit_answer", DixCordThemeBank.botAnswerFor(secretNum, currentTheme))
            }
        }
    }

    @Synchronized
    private fun autoCompleteMissingAnswers() {
        if (phase != DixCordPhase.WRITING) return
        roundCards.filter { !it.hasSubmitted }.forEach { card ->
            card.answerText = DixCordThemeBank.botAnswerFor(card.secretNumber, currentTheme)
            card.hasSubmitted = true
        }
        enterRevealingPhase()
    }

    @Synchronized
    private fun enterRevealingPhase() {
        timerJob?.cancel()
        botJob?.cancel()
        timerMaxSec = 0
        timerRemainingSec = 0
        phase = DixCordPhase.REVEALING

        // Shuffle display order so card position never leaks secret number
        val shuffled = roundCards.shuffled()
        roundCards.clear()
        shuffled.forEachIndexed { idx, c ->
            roundCards.add(c.copy(cardIndex = idx + 1))
        }

        val capTen = participants.getOrNull(capTenCursor)?.player
        focusedCardPlayerId = roundCards.firstOrNull { !it.revealed }?.playerId
        statusBanner = "${capTen?.name ?: "Cap'Ten"} réfléchit..."
        subStatusBanner = "À l'aide de son téléphone, il choisit quelle carte retourner ensuite !"
        onSound("all_validated", 1.0f)

        if (capTen?.isBot == true) {
            scheduleBotCapTenTurn()
        }
        onStateChanged()
    }

    private fun scheduleBotCapTenTurn() {
        botJob?.cancel()
        botJob = scope.launch {
            while (isActive) {
                delay(1800)
                while (rulesPaused) delay(250)
                val pickId = synchronized(this@DixCordEngine) {
                    if (phase != DixCordPhase.REVEALING) return@launch
                    val capTenId = participants.getOrNull(capTenCursor)?.player?.id ?: return@launch
                    if (participants.none { it.player.id == capTenId && it.player.isBot }) return@launch
                    // Bot Cap'Ten tries to pick the smallest remaining card (with slight realism)
                    val remaining = roundCards.filter { !it.revealed }
                    val sorted = remaining.sortedBy { it.secretNumber }
                    val chosen = if (sorted.size >= 2 && Random.nextFloat() < 0.22f) sorted[1] else sorted.firstOrNull()
                    if (chosen != null) {
                        focusedCardPlayerId = chosen.playerId
                    }
                    chosen?.playerId
                }
                if (pickId == null) break
                onStateChanged()
                delay(900)
                val capTenId = synchronized(this@DixCordEngine) {
                    participants.getOrNull(capTenCursor)?.player?.id
                } ?: break
                handleAction(capTenId, "reveal_card", pickId)
            }
        }
    }

    @Synchronized
    fun handleAction(playerId: String, action: String, payload: String? = null, isHostOverride: Boolean = false) {
        if (participants.isEmpty()) return
        playerErrors.remove(playerId)

        val capTenId = participants.getOrNull(capTenCursor)?.player?.id
        when (action) {
            "submit_answer" -> {
                if (phase != DixCordPhase.WRITING) return
                if (playerId == capTenId) return
                val card = roundCards.find { it.playerId == playerId } ?: return
                val clean = (payload ?: "").trim().take(80)
                if (clean.isBlank()) {
                    playerErrors[playerId] = "Écris une réponse avant d'envoyer !"
                    onStateChanged()
                    return
                }
                card.answerText = clean
                card.hasSubmitted = true
                onSound("validate_ok", 1.05f)
                if (roundCards.all { it.hasSubmitted }) {
                    enterRevealingPhase()
                } else {
                    onStateChanged()
                }
            }
            "hover_card" -> {
                if (phase != DixCordPhase.REVEALING) return
                if (playerId != capTenId && !isHostOverride) return
                val target = payload?.takeIf { id -> roundCards.any { it.playerId == id && !it.revealed } } ?: return
                if (focusedCardPlayerId != target) {
                    focusedCardPlayerId = target
                    onStateChanged()
                }
            }
            "reveal_card" -> {
                if (phase != DixCordPhase.REVEALING) return
                if (playerId != capTenId && !isHostOverride) return
                val targetId = payload ?: focusedCardPlayerId ?: return
                val card = roundCards.find { it.playerId == targetId && !it.revealed } ?: return

                card.revealed = true
                card.revealOrder = nextRevealOrder++
                lastRevealedPlayerName = card.playerName

                val isCorrectOrder = card.secretNumber >= lastRevealedNumber
                if (isCorrectOrder) {
                    card.isError = false
                    lastRevealedNumber = card.secretNumber
                    lastEventKind = "VALID"
                    lastEventSeq++

                    // Award points to responder, Cap'Ten & team
                    participants.find { it.playerIdMatches(card.playerId) }?.let { it.score += 3 }
                    participants.getOrNull(capTenCursor)?.let { it.score += 2 }
                    roundPointsEarned += 15
                    teamScore += 15
                    onSound("validate_ok", 1.0f + (card.secretNumber * 0.02f))
                } else {
                    card.isError = true
                    lives = (lives - 1).coerceAtLeast(0)
                    lastRevealedNumber = maxOf(lastRevealedNumber, card.secretNumber)
                    lastEventKind = "ERROR"
                    lastEventSeq++
                    onSound("picasso_buzzer", 1.0f)
                }

                val remaining = roundCards.filter { !it.revealed }
                if (remaining.isEmpty() || lives <= 0) {
                    finishRound()
                } else {
                    focusedCardPlayerId = remaining.first().playerId
                    val capName = participants.getOrNull(capTenCursor)?.player?.name ?: "Cap'Ten"
                    statusBanner = "$capName réfléchit..."
                    subStatusBanner = if (isCorrectOrder) {
                        "${card.playerName} avait le ${card.secretNumber} — Validé !"
                    } else {
                        "Aïe ! ${card.playerName} avait le ${card.secretNumber} — Une vie perdue !"
                    }
                    onStateChanged()
                }
            }
            "next_round" -> {
                if (phase != DixCordPhase.ROUND_RESULT) return
                val actorIsHost = participants.any { it.player.id == playerId && it.player.isHost }
                if (!actorIsHost && !isHostOverride) return
                if (roundNumber >= totalRounds) {
                    phase = DixCordPhase.GAME_OVER
                    statusBanner = "FIN DE PARTIE !"
                    subStatusBanner = "Merci d'avoir joué à Dix-Cord !"
                    onSound("bonus_jingle", 1.0f)
                    onStateChanged()
                } else {
                    startNextRoundInternal(advanceCapTen = true)
                }
            }
            "play_again" -> {
                if (phase != DixCordPhase.GAME_OVER) return
                val actorIsHost = participants.any { it.player.id == playerId && it.player.isHost }
                if (!actorIsHost && !isHostOverride) return
                startGame(lastPlayers, totalRounds, writeSeconds, maxLives)
            }
        }
    }

    private fun InternalDixPlayer.playerIdMatches(id: String): Boolean = player.id == id

    private fun finishRound() {
        timerJob?.cancel()
        botJob?.cancel()
        focusedCardPlayerId = null

        // Reveal any remaining cards so players see the full sorted 1..10 line-up on TV
        roundCards.forEach { c ->
            if (!c.revealed) {
                c.revealed = true
            }
        }
        val sorted = roundCards.sortedBy { it.secretNumber }
        roundCards.clear()
        sorted.forEachIndexed { idx, c ->
            roundCards.add(c.copy(cardIndex = idx + 1))
        }

        perfectRound = (lives == maxLives)
        if (perfectRound) {
            val bonus = 100 - roundPointsEarned
            if (bonus > 0) {
                teamScore += bonus
                roundPointsEarned += bonus
            }
            participants.forEach { it.score += 3 }
            lastEventKind = "PERFECT"
            lastEventSeq++
            statusBanner = "ZÉRO ERREUR ! GRAND CHELEM DE L'ÉQUIPE !"
            onSound("bonus_jingle", 1.0f)
        } else if (lives <= 0) {
            statusBanner = "PLUS DE VIES ! MANCHE TERMINÉE"
        } else {
            val lost = maxLives - lives
            statusBanner = "MANCHE BOUCLÉE ($lost ${if (lost > 1) "VIES PERDUES" else "VIE PERDUE"})"
            onSound("all_validated", 1.0f)
        }

        val nextCursor = (capTenCursor + 1) % participants.size
        val nextCap = participants.getOrNull(nextCursor)?.player?.name ?: ""
        subStatusBanner = if (roundNumber >= totalRounds) {
            "Dernière manche terminée ! Place au classement final..."
        } else {
            "Prochaine manche : $nextCap devient Cap'Ten ! Préparez-vous..."
        }
        phase = DixCordPhase.ROUND_RESULT
        onStateChanged()
    }

    @Synchronized
    fun getStateFor(viewerPlayerId: String?): DixCordStatePayload {
        val capTen = participants.getOrNull(capTenCursor)?.player
        val nextCap = participants.getOrNull((capTenCursor + 1) % participants.size.coerceAtLeast(1))?.player

        val playerViews = participants.map { p ->
            val card = roundCards.find { it.playerId == p.player.id }
            DixCordPlayerView(
                id = p.player.id,
                name = p.player.name,
                color = p.player.color,
                colorHex = p.player.color.toCssHex(),
                avatar = p.player.avatar,
                selfieBase64 = p.player.selfieBase64,
                isBot = p.player.isBot,
                isHost = p.player.isHost,
                isCapTen = p.player.id == capTen?.id,
                hasSubmitted = card?.hasSubmitted ?: (p.player.id == capTen?.id),
                score = p.score
            )
        }

        val cardViews = roundCards.map { c ->
            val revealNumber = c.revealed || phase == DixCordPhase.ROUND_RESULT || phase == DixCordPhase.GAME_OVER
            DixCordCardView(
                playerId = c.playerId,
                playerName = c.playerName,
                colorHex = c.colorHex,
                avatar = c.avatar,
                selfieBase64 = c.selfieBase64,
                cardIndex = c.cardIndex,
                hasSubmitted = c.hasSubmitted,
                answerText = if (phase == DixCordPhase.WRITING && !c.hasSubmitted) "" else c.answerText,
                revealed = c.revealed,
                secretNumber = if (revealNumber) c.secretNumber else null,
                revealOrder = c.revealOrder,
                isError = c.isError,
                isHighlighted = (phase == DixCordPhase.REVEALING && c.playerId == focusedCardPlayerId)
            )
        }

        val myCard = viewerPlayerId?.let { id -> roundCards.find { it.playerId == id } }
        val isViewerCapTen = viewerPlayerId != null && viewerPlayerId == capTen?.id

        return DixCordStatePayload(
            phase = phase,
            roundNumber = roundNumber.coerceAtLeast(1),
            totalRounds = totalRounds,
            capTenId = capTen?.id ?: "",
            capTenName = capTen?.name ?: "",
            nextCapTenName = nextCap?.name ?: "",
            lives = lives,
            maxLives = maxLives,
            teamScore = teamScore,
            roundPointsEarned = roundPointsEarned,
            perfectRound = perfectRound,
            theme = currentTheme.theme,
            minLabel = currentTheme.minLabel.replace(Regex("\\s*\\(1\\)$"), ""),
            maxLabel = currentTheme.maxLabel.replace(Regex("\\s*\\(10\\)$"), ""),
            lastRevealedNumber = lastRevealedNumber,
            lastRevealedPlayerName = lastRevealedPlayerName,
            focusedCardPlayerId = focusedCardPlayerId,
            statusBanner = statusBanner,
            subStatusBanner = subStatusBanner,
            timerRemainingSec = timerRemainingSec,
            timerMaxSec = timerMaxSec,
            submittedCount = roundCards.count { it.hasSubmitted },
            expectedCount = roundCards.size,
            lastEventKind = lastEventKind,
            lastEventSeq = lastEventSeq,
            players = playerViews,
            cards = cardViews,
            myPlayerId = viewerPlayerId,
            myIsCapTen = isViewerCapTen,
            mySecretNumber = myCard?.secretNumber,
            myHasSubmitted = myCard?.hasSubmitted ?: false,
            myAnswerText = myCard?.answerText?.takeIf { it.isNotBlank() },
            errorMessage = viewerPlayerId?.let { playerErrors[it] }
        )
    }

    @Synchronized
    fun seedDemoShowcase(mode: String) {
        if (participants.size < 3) return
        when (mode) {
            "writing" -> {
                // Keep in writing with 1st card submitted
                roundCards.firstOrNull()?.let {
                    it.answerText = DixCordThemeBank.botAnswerFor(it.secretNumber, currentTheme)
                    it.hasSubmitted = true
                }
                onStateChanged()
            }
            "revealing" -> {
                roundCards.forEach {
                    it.answerText = DixCordThemeBank.botAnswerFor(it.secretNumber, currentTheme)
                    it.hasSubmitted = true
                }
                enterRevealingPhase()
                // Reveal first 2 smallest cards cleanly so TV & Cap'Ten look like android tv.jpeg & telephone 2.jpeg
                val capTenId = participants.getOrNull(capTenCursor)?.player?.id ?: return
                val twoSmallest = roundCards.sortedBy { it.secretNumber }.take(2).map { it.playerId }
                twoSmallest.forEach { pid ->
                    handleAction(capTenId, "reveal_card", pid)
                }
            }
            "round_result" -> {
                roundCards.forEach {
                    it.answerText = DixCordThemeBank.botAnswerFor(it.secretNumber, currentTheme)
                    it.hasSubmitted = true
                }
                enterRevealingPhase()
                val sortedIds = roundCards.sortedBy { it.secretNumber }.map { it.playerId }
                val capTenId = participants.getOrNull(capTenCursor)?.player?.id ?: return
                sortedIds.forEach { pid ->
                    handleAction(capTenId, "reveal_card", pid)
                }
            }
            "game_over" -> {
                roundNumber = totalRounds
                seedDemoShowcase("round_result")
                val hostId = participants.firstOrNull { it.player.isHost }?.player?.id
                    ?: participants.first().player.id
                handleAction(hostId, "next_round", null, isHostOverride = true)
            }
        }
    }

    private fun cancelAllJobs() {
        timerJob?.cancel()
        botJob?.cancel()
        timerJob = null
        botJob = null
    }
}
