package com.partytv.app.games.sansgene

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class InternalParticipant(
    var player: Player,
    var score: Int = 0,
    val hand: MutableList<SansGeneCard> = mutableListOf(),
    var freeCardUsed: Boolean = false
)

private data class InternalSubmission(
    val submissionId: String,
    val authorId: String,
    val card: SansGeneCard,
    var revealed: Boolean = false
)

class SansGeneEngine(
    context: Context? = null,
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit
) {
    private val deck = SansGeneDeck(context)

    private var phase = SansGenePhase.CHOOSING
    private var roundNumber = 0
    private var targetScore = 7
    private var freeCardEnabled = true
    private var handSize = 8
    private var gameMode = "mixte"
    private var patronCursor = 0

    private val participants = mutableListOf<InternalParticipant>()
    private var currentBlackCard: SansGeneCard = SansGeneCard("b01", "Pour réussir son premier rendez-vous, il suffit de ______.")
    private val pendingSubmissions = linkedMapOf<String, SansGeneCard>()
    private val revealedSubmissions = mutableListOf<InternalSubmission>()

    private var focusedSubmissionId: String? = null
    private var winnerSubmissionId: String? = null
    private var roundWinnerId: String? = null
    private var gameWinnerId: String? = null
    private var statusBanner: String = ""
    private var phaseTimerSec: Int = 0
    private var phaseMaxSec: Int = 0
    private val playerErrors = mutableMapOf<String, String>()
    private var lastPlayers: List<Player> = emptyList()

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var revealJob: Job? = null
    private var transitionJob: Job? = null
    @Volatile private var rulesPaused: Boolean = false

    @Synchronized
    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    private fun PlayerColor.toCssHex(): String = when (this) {
        PlayerColor.RED -> "#D31B3A"
        PlayerColor.BLUE -> "#38BDF8"
        PlayerColor.GREEN -> "#22C55E"
        PlayerColor.YELLOW -> "#FACC15"
        PlayerColor.PURPLE -> "#C084FC"
        PlayerColor.WHITE -> "#F8FAFC"
    }

    @Synchronized
    fun startGame(
        players: List<Player>,
        targetScore: Int = 7,
        freeCardEnabled: Boolean = true,
        handSize: Int = 8,
        gameMode: String = "mixte",
        initialPatronIndex: Int? = null
    ) {
        if (players.size < 2) return
        cancelAllJobs()
        lastPlayers = players
        this.targetScore = targetScore.coerceIn(3, 15)
        this.freeCardEnabled = freeCardEnabled
        this.handSize = handSize.coerceIn(7, 10)
        this.gameMode = if (gameMode in listOf("famille", "adulte", "mixte")) gameMode else "mixte"
        this.roundNumber = 0
        this.patronCursor = initialPatronIndex?.coerceIn(0, players.lastIndex) ?: players.indices.random()
        this.gameWinnerId = null

        deck.resetAndShuffle(this.gameMode)
        participants.clear()
        players.forEach { p ->
            participants.add(
                InternalParticipant(
                    player = p,
                    score = 0,
                    hand = deck.drawWhiteHand(this.handSize),
                    freeCardUsed = false
                )
            )
        }
        startNextRoundInternal(advancePatron = false)
    }

    @Synchronized
    fun stopGame() {
        cancelAllJobs()
        participants.clear()
        pendingSubmissions.clear()
        revealedSubmissions.clear()
        phase = SansGenePhase.CHOOSING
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
    private fun startNextRoundInternal(advancePatron: Boolean) {
        cancelAllJobs()
        if (participants.isEmpty()) return
        if (advancePatron) {
            patronCursor = (patronCursor + 1) % participants.size
        }
        roundNumber++
        pendingSubmissions.clear()
        revealedSubmissions.clear()
        focusedSubmissionId = null
        winnerSubmissionId = null
        roundWinnerId = null
        playerErrors.clear()

        // Refill each player's hand up to handSize
        participants.forEach { part ->
            while (part.hand.size < handSize) {
                part.hand.add(deck.drawWhiteCard())
            }
        }

        currentBlackCard = deck.drawBlackCard()
        phase = SansGenePhase.CHOOSING
        val patron = participants[patronCursor]
        statusBanner = "Choisissez votre meilleure carte pour ${patron.player.name} !"
        onSound("card_flip", 1.0f)

        startPhaseTimer(60) {
            autoCompleteMissingSubmissions()
        }
        scheduleBotSubmissions()
        onStateChanged()
    }

    private fun scheduleBotSubmissions() {
        botJob?.cancel()
        botJob = scope.launch {
            val patronId = synchronized(this@SansGeneEngine) {
                participants.getOrNull(patronCursor)?.player?.id
            }
            val botIds = synchronized(this@SansGeneEngine) {
                participants.filter { it.player.isBot && it.player.id != patronId }.map { it.player.id }
            }
            for (botId in botIds) {
                delay(Random.nextLong(1000, 2200))
                val cardId = synchronized(this@SansGeneEngine) {
                    val part = participants.find { it.player.id == botId }
                    part?.hand?.randomOrNull()?.id
                }
                if (cardId != null) {
                    handleAction(botId, "submit_card", cardId)
                }
            }
        }
    }

    @Synchronized
    private fun autoCompleteMissingSubmissions() {
        if (phase != SansGenePhase.CHOOSING) return
        val patronId = participants.getOrNull(patronCursor)?.player?.id ?: return
        participants.filter { it.player.id != patronId && !pendingSubmissions.containsKey(it.player.id) }
            .forEach { part ->
                val card = part.hand.removeFirstOrNull() ?: deck.drawWhiteCard()
                pendingSubmissions[part.player.id] = card
            }
        beginRevealPhase()
    }

    @Synchronized
    fun handleAction(
        playerId: String,
        action: String,
        payload: String? = null,
        isHostOverride: Boolean = false
    ) {
        when (action) {
            "submit_card" -> {
                if (phase != SansGenePhase.CHOOSING) return
                val patronId = participants.getOrNull(patronCursor)?.player?.id ?: return
                if (playerId == patronId) return
                if (pendingSubmissions.containsKey(playerId)) return
                val part = participants.find { it.player.id == playerId } ?: return
                val cardIdx = part.hand.indexOfFirst { it.id == payload }
                if (cardIdx < 0) return
                val chosen = part.hand.removeAt(cardIdx)
                playerErrors.remove(playerId)
                pendingSubmissions[playerId] = chosen
                onSound("validate_ok", 1.0f)
                checkAllSubmitted()
            }

            "submit_free" -> {
                if (phase != SansGenePhase.CHOOSING) return
                if (!freeCardEnabled) return
                val patronId = participants.getOrNull(patronCursor)?.player?.id ?: return
                if (playerId == patronId) return
                if (pendingSubmissions.containsKey(playerId)) return
                val part = participants.find { it.player.id == playerId } ?: return
                if (part.freeCardUsed) {
                    playerErrors[playerId] = "Tu as déjà utilisé ta Carte Blanche Libre cette partie."
                    onStateChanged()
                    return
                }
                val cleanText = (payload ?: "").trim().replace(Regex("\\s+"), " ").take(85)
                if (cleanText.length < 2) {
                    playerErrors[playerId] = "Écris au moins 2 caractères pour ta Carte Blanche Libre."
                    onStateChanged()
                    return
                }
                part.freeCardUsed = true
                playerErrors.remove(playerId)
                pendingSubmissions[playerId] = SansGeneCard(
                    id = "custom_${roundNumber}_${playerId}",
                    text = cleanText,
                    isCustom = true
                )
                onSound("validate_ok", 1.05f)
                checkAllSubmitted()
            }

            "patron_focus" -> {
                if (phase != SansGenePhase.PATRON_PICKING && phase != SansGenePhase.REVEALING) return
                val patronId = participants.getOrNull(patronCursor)?.player?.id ?: return
                if (playerId != patronId && !isHostOverride) return
                val sub = revealedSubmissions.find { it.submissionId == payload && it.revealed } ?: return
                focusedSubmissionId = sub.submissionId
                onSound("card_flip", 1.15f)
                onStateChanged()
            }

            "patron_pick" -> {
                if (phase != SansGenePhase.PATRON_PICKING) return
                val patronId = participants.getOrNull(patronCursor)?.player?.id ?: return
                if (playerId != patronId) return
                val sub = revealedSubmissions.find { it.submissionId == payload } ?: return
                resolveRoundWinner(sub)
            }

            "next_round" -> {
                if (phase != SansGenePhase.ROUND_RESULT) return
                val caller = participants.find { it.player.id == playerId }
                val patronId = participants.getOrNull(patronCursor)?.player?.id
                if (caller?.player?.isHost == true || playerId == patronId || isHostOverride) {
                    advanceAfterResult()
                }
            }

            "play_again" -> {
                if (phase != SansGenePhase.GAME_OVER) return
                val caller = participants.find { it.player.id == playerId }
                if (caller?.player?.isHost == true || isHostOverride) {
                    val currentRoster = participants.map { it.player }.ifEmpty { lastPlayers }
                    startGame(currentRoster, targetScore, freeCardEnabled, handSize, gameMode)
                }
            }
        }
    }

    @Synchronized
    private fun checkAllSubmitted() {
        val patronId = participants.getOrNull(patronCursor)?.player?.id
        val expected = participants.count { it.player.id != patronId }
        if (pendingSubmissions.size >= expected && expected > 0) {
            onSound("all_validated", 1.0f)
            beginRevealPhase()
        } else {
            onStateChanged()
        }
    }

    @Synchronized
    private fun beginRevealPhase() {
        timerJob?.cancel()
        botJob?.cancel()
        revealJob?.cancel()

        val shuffledEntries = pendingSubmissions.entries.toList().shuffled()
        revealedSubmissions.clear()
        shuffledEntries.forEachIndexed { idx, entry ->
            revealedSubmissions.add(
                InternalSubmission(
                    submissionId = "sub_$idx",
                    authorId = entry.key,
                    card = entry.value,
                    revealed = false
                )
            )
        }

        phase = SansGenePhase.REVEALING
        phaseTimerSec = 0
        phaseMaxSec = 0
        val patronName = participants.getOrNull(patronCursor)?.player?.name ?: "Le Patron"
        statusBanner = "Révélation anonyme — $patronName découvre les propositions..."
        onStateChanged()

        revealJob = scope.launch {
            for (i in revealedSubmissions.indices) {
                delay(if (i == 0) 650L else 1250L)
                synchronized(this@SansGeneEngine) {
                    if (phase != SansGenePhase.REVEALING) return@launch
                    val sub = revealedSubmissions.getOrNull(i) ?: return@launch
                    sub.revealed = true
                    focusedSubmissionId = sub.submissionId
                    onSound("card_flip", 0.95f + (i * 0.04f))
                    onStateChanged()
                }
            }
            delay(900L)
            synchronized(this@SansGeneEngine) {
                if (phase == SansGenePhase.REVEALING) {
                    beginPatronPickingPhase()
                }
            }
        }
    }

    @Synchronized
    private fun beginPatronPickingPhase() {
        revealJob?.cancel()
        revealedSubmissions.forEach { it.revealed = true }
        focusedSubmissionId = revealedSubmissions.firstOrNull()?.submissionId
        phase = SansGenePhase.PATRON_PICKING
        val patron = participants.getOrNull(patronCursor)?.player
        statusBanner = "${patron?.name ?: "Le Patron"} choisit la meilleure carte !"

        startPhaseTimer(45) {
            val pick = synchronized(this) { revealedSubmissions.randomOrNull() }
            if (pick != null) {
                resolveRoundWinner(pick)
            }
        }

        if (patron?.isBot == true) {
            botJob?.cancel()
            botJob = scope.launch {
                delay(1200L)
                val preview = synchronized(this@SansGeneEngine) {
                    revealedSubmissions.randomOrNull()?.submissionId
                }
                if (preview != null) {
                    synchronized(this@SansGeneEngine) {
                        if (phase == SansGenePhase.PATRON_PICKING) {
                            focusedSubmissionId = preview
                            onSound("card_flip", 1.1f)
                            onStateChanged()
                        }
                    }
                }
                delay(1400L)
                val chosen = synchronized(this@SansGeneEngine) {
                    revealedSubmissions.randomOrNull()
                }
                if (chosen != null) {
                    synchronized(this@SansGeneEngine) {
                        if (phase == SansGenePhase.PATRON_PICKING) {
                            resolveRoundWinner(chosen)
                        }
                    }
                }
            }
        }

        onStateChanged()
    }

    @Synchronized
    private fun resolveRoundWinner(winningSub: InternalSubmission) {
        timerJob?.cancel()
        botJob?.cancel()
        revealJob?.cancel()

        val winner = participants.find { it.player.id == winningSub.authorId }
        if (winner != null) {
            winner.score += 1
        }
        winnerSubmissionId = winningSub.submissionId
        focusedSubmissionId = winningSub.submissionId
        roundWinnerId = winner?.player?.id
        phase = SansGenePhase.ROUND_RESULT
        phaseTimerSec = 0
        phaseMaxSec = 0
        statusBanner = "${winner?.player?.name ?: "Un joueur"} remporte la manche (+1 PT) !"
        onSound("bonus_jingle", 1.0f)
        onStateChanged()

        transitionJob?.cancel()
        transitionJob = scope.launch {
            delay(4500L)
            synchronized(this@SansGeneEngine) {
                if (phase == SansGenePhase.ROUND_RESULT) {
                    advanceAfterResult()
                }
            }
        }
    }

    @Synchronized
    private fun advanceAfterResult() {
        transitionJob?.cancel()
        val champion = participants.firstOrNull { it.score >= targetScore }
        if (champion != null) {
            gameWinnerId = champion.player.id
            phase = SansGenePhase.GAME_OVER
            statusBanner = "${champion.player.name} est sacré(e) Roi du Sans Gêne !"
            onSound("all_validated", 1.0f)
            onStateChanged()
        } else {
            startNextRoundInternal(advancePatron = true)
        }
    }

    private fun startPhaseTimer(seconds: Int, onExpire: () -> Unit) {
        timerJob?.cancel()
        phaseMaxSec = seconds
        phaseTimerSec = seconds
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                if (rulesPaused) continue
                var expired = false
                synchronized(this@SansGeneEngine) {
                    if (phaseTimerSec > 0) {
                        phaseTimerSec--
                    }
                    if (phaseTimerSec <= 0) {
                        expired = true
                    } else {
                        onStateChanged()
                    }
                }
                if (expired) {
                    onExpire()
                    break
                }
            }
        }
    }

    private fun cancelAllJobs() {
        timerJob?.cancel()
        botJob?.cancel()
        revealJob?.cancel()
        transitionJob?.cancel()
    }

    @Synchronized
    fun getStateFor(playerId: String?): SansGeneStatePayload {
        val patron = participants.getOrNull(patronCursor)
        val patronId = patron?.player?.id ?: ""
        val patronName = patron?.player?.name ?: ""
        val revealAuthors = phase == SansGenePhase.ROUND_RESULT || phase == SansGenePhase.GAME_OVER

        val playerViews = participants.map { part ->
            SansGenePlayerView(
                id = part.player.id,
                name = part.player.name,
                color = part.player.color,
                colorHex = part.player.color.toCssHex(),
                avatar = part.player.avatar,
                selfieBase64 = part.player.selfieBase64,
                isBot = part.player.isBot,
                isHost = part.player.isHost,
                score = part.score,
                isPatron = part.player.id == patronId,
                hasSubmitted = pendingSubmissions.containsKey(part.player.id),
                freeCardUsed = part.freeCardUsed
            )
        }

        val subViews = revealedSubmissions.map { sub ->
            val author = if (revealAuthors) participants.find { it.player.id == sub.authorId } else null
            SansGeneSubmissionView(
                submissionId = sub.submissionId,
                text = if (sub.revealed || revealAuthors) sub.card.text else "",
                isCustom = if (sub.revealed || revealAuthors) sub.card.isCustom else false,
                revealed = sub.revealed || revealAuthors,
                authorId = author?.player?.id,
                authorName = author?.player?.name,
                authorColorHex = author?.player?.color?.toCssHex(),
                authorAvatar = author?.player?.avatar,
                isWinner = sub.submissionId == winnerSubmissionId
            )
        }

        val me = playerId?.let { id -> participants.find { it.player.id == id } }
        val roundWinner = roundWinnerId?.let { id -> participants.find { it.player.id == id } }
        val gameWinner = gameWinnerId?.let { id -> participants.find { it.player.id == id } }
        val expected = participants.count { it.player.id != patronId }

        return SansGeneStatePayload(
            phase = phase,
            roundNumber = roundNumber,
            targetScore = targetScore,
            freeCardEnabled = freeCardEnabled,
            handSize = handSize,
            gameMode = gameMode,
            patronId = patronId,
            patronName = patronName,
            blackCardText = currentBlackCard.text,
            statusBanner = statusBanner,
            phaseTimerSec = phaseTimerSec,
            phaseMaxSec = phaseMaxSec,
            players = playerViews,
            submissions = subViews,
            focusedSubmissionId = focusedSubmissionId,
            winnerSubmissionId = winnerSubmissionId,
            roundWinnerId = roundWinner?.player?.id,
            roundWinnerName = roundWinner?.player?.name,
            gameWinnerId = gameWinner?.player?.id,
            gameWinnerName = gameWinner?.player?.name,
            submittedCount = pendingSubmissions.size,
            expectedSubmissions = expected,
            myPlayerId = playerId,
            myIsPatron = playerId != null && playerId == patronId,
            myHasSubmitted = playerId != null && pendingSubmissions.containsKey(playerId),
            mySubmittedText = playerId?.let { pendingSubmissions[it]?.text },
            myHand = me?.hand?.toList() ?: emptyList(),
            myFreeCardAvailable = freeCardEnabled && me != null && !me.freeCardUsed && playerId != patronId,
            errorMessage = playerId?.let { playerErrors[it] }
        )
    }

    /**
     * Seeds a rich showcase state for automated TV & Mobile visual QA without waiting for timers.
     */
    @Synchronized
    fun seedDemoShowcase(mode: String = "picking") {
        cancelAllJobs()
        if (participants.size < 3) return
        roundNumber = 8
        // Make index 1 ("Léa") the Patron so p1 ("Alex") has a hand in choosing, or index 1 in picking
        patronCursor = if (participants.size > 1) 1 else 0
        val patronId = participants[patronCursor].player.id
        currentBlackCard = SansGeneCard("b01", "Pour réussir son premier rendez-vous, il suffit de ______.")

        // Exactly 7 points awarded across the 7 completed rounds before round 8
        val sampleScores = listOf(2, 3, 1, 1, 0, 0)
        participants.forEachIndexed { idx, part ->
            part.score = sampleScores.getOrElse(idx) { 1 }
        }

        // Ensure Alex (index 0) has the exact iconic hand cards if in choosing mode
        participants.getOrNull(0)?.let { alex ->
            alex.hand.clear()
            alex.hand.addAll(
                listOf(
                    SansGeneCard("w01", "un PowerPoint de mes ex"),
                    SansGeneCard("w05", "un tuto YouTube suspect"),
                    SansGeneCard("w06", "un chien qui juge"),
                    SansGeneCard("w07", "ma playlist de 2012"),
                    SansGeneCard("w08", "un kebab sauce blanche à 4h du mat"),
                    SansGeneCard("w14", "la danse du poulet sur du Jul"),
                    SansGeneCard("w20", "trois shots de tequila tiède"),
                    SansGeneCard("w41", "un audio WhatsApp de 9 minutes sans respirer")
                )
            )
        }

        pendingSubmissions.clear()
        revealedSubmissions.clear()
        winnerSubmissionId = null
        roundWinnerId = null

        if (mode == "choosing") {
            phase = SansGenePhase.CHOOSING
            // Pre-submit bots except p1 (Alex) so TV shows progress and Alex can pick on mobile
            participants.filter { it.player.id != patronId && it.player.id != "p1" }.forEach { bot ->
                pendingSubmissions[bot.player.id] = bot.hand.firstOrNull() ?: SansGeneCard("w02", "l'addition partagée au centime")
            }
            statusBanner = "Choisissez votre meilleure carte pour ${participants[patronCursor].player.name} !"
            phaseMaxSec = 60
            phaseTimerSec = 42
        } else {
            val demoTexts = listOf(
                "un PowerPoint de mes ex",
                "l'addition partagée au centime",
                "un malaise silencieux",
                "mon historique Google",
                "un tuto YouTube suspect"
            )
            val nonPatrons = participants.filter { it.player.id != patronId }
            nonPatrons.forEachIndexed { idx, part ->
                val txt = demoTexts.getOrElse(idx) { part.hand.firstOrNull()?.text ?: "un silence gênant" }
                val card = SansGeneCard("demo_$idx", txt)
                pendingSubmissions[part.player.id] = card
                revealedSubmissions.add(
                    InternalSubmission(
                        submissionId = "sub_$idx",
                        authorId = part.player.id,
                        card = card,
                        revealed = true
                    )
                )
            }
            if (mode == "result") {
                val winSub = revealedSubmissions.firstOrNull()
                winnerSubmissionId = winSub?.submissionId
                focusedSubmissionId = winSub?.submissionId
                roundWinnerId = winSub?.authorId
                participants.find { it.player.id == roundWinnerId }?.let { it.score += 1 }
                phase = SansGenePhase.ROUND_RESULT
                val winName = participants.find { it.player.id == roundWinnerId }?.player?.name ?: "Alex"
                statusBanner = "$winName remporte la manche (+1 PT) !"
            } else {
                phase = SansGenePhase.PATRON_PICKING
                focusedSubmissionId = revealedSubmissions.firstOrNull()?.submissionId
                statusBanner = "${participants[patronCursor].player.name} choisit la meilleure carte !"
                phaseMaxSec = 45
                phaseTimerSec = 32
            }
        }
        onStateChanged()
    }
}
