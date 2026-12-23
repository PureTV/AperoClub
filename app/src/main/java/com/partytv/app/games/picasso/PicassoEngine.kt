package com.partytv.app.games.picasso

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

private data class InternalPicassoPlayer(
    var player: Player,
    var score: Int = 0
)

private data class InternalPicassoStep(
    val stepIndex: Int,
    val type: PicassoStepType,
    val authorId: String,
    val authorName: String,
    val authorColorHex: String,
    var text: String? = null,
    var imageDataUrl: String? = null,
    val voterIds: MutableSet<String> = mutableSetOf()
)

private data class InternalPicassoChain(
    val chainId: String,
    val ownerId: String,
    val ownerName: String,
    val ownerColorHex: String,
    val steps: MutableList<InternalPicassoStep> = mutableListOf()
)

class PicassoEngine(
    context: Context? = null,
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit
) {
    private val promptBank = PicassoPromptBank(context)

    private var phase = PicassoPhase.WRITING_INITIAL
    private var difficulty = PicassoDifficulty.CLASSIQUE
    private var drawSeconds = 60

    private val participants = mutableListOf<InternalPicassoPlayer>()
    private val chains = mutableListOf<InternalPicassoChain>()

    private var currentTurn = 1 // 1..totalPlayingTurns during PLAYING_TURN
    private var totalPlayingTurns = 3
    private var timerRemainingSec = 0
    private var timerMaxSec = 0
    private var statusBanner = ""

    // Submissions for the active turn: playerId -> submitted
    private val turnSubmittedPlayers = mutableSetOf<String>()
    private val randomSuggestions = mutableMapOf<String, String>()
    private val playerErrors = mutableMapOf<String, String>()

    // Reveal state
    private var revealedChainIndex = 0
    private var revealedStepCount = 1
    private var autoPlayReveal = true
    private var advancingTurn = false

    private var lastPlayers: List<Player> = emptyList()
    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var revealJob: Job? = null
    @Volatile
    private var rulesPaused: Boolean = false

    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    private fun PlayerColor.toCssHex(): String = when (this) {
        PlayerColor.RED -> "#EF4444"
        PlayerColor.BLUE -> "#38BDF8"
        PlayerColor.GREEN -> "#22C55E"
        PlayerColor.YELLOW -> "#FACC15"
        PlayerColor.PURPLE -> "#C084FC"
        PlayerColor.WHITE -> "#F8FAFC"
    }

    @Synchronized
    fun startGame(
        players: List<Player>,
        difficultyId: String = "classique",
        drawSeconds: Int = 60
    ) {
        if (players.size < 2) return
        cancelAllJobs()
        lastPlayers = players
        this.difficulty = PicassoDifficulty.fromId(difficultyId)
        this.drawSeconds = if (drawSeconds in listOf(30, 45, 60, 90, 120)) drawSeconds else 60
        this.advancingTurn = false
        this.rulesPaused = false

        participants.clear()
        players.forEach { p ->
            participants.add(InternalPicassoPlayer(player = p, score = 0))
        }

        // Number of drawing/guessing turns after step 0:
        // 2 players -> 3 turns (Prompt -> Draw -> Guess -> Draw)
        // 3..6 players -> N-1 turns (for 4 players: Prompt -> Draw -> Guess -> Draw = 4 steps)
        // 7+ players -> 5 turns (Prompt -> Draw -> Guess -> Draw -> Guess -> Draw = 6 steps)
        val n = participants.size
        totalPlayingTurns = when {
            n == 2 -> 3
            n <= 6 -> n - 1
            else -> 5
        }

        chains.clear()
        participants.forEachIndexed { idx, p ->
            chains.add(
                InternalPicassoChain(
                    chainId = "chain_${idx + 1}",
                    ownerId = p.player.id,
                    ownerName = p.player.name,
                    ownerColorHex = p.player.color.toCssHex()
                )
            )
        }

        revealedChainIndex = 0
        revealedStepCount = 1
        autoPlayReveal = true
        playerErrors.clear()
        randomSuggestions.clear()

        if (this.difficulty == PicassoDifficulty.CLASSIQUE) {
            // Classic mode MUST start with a free-writing phase at turn 1!
            phase = PicassoPhase.WRITING_INITIAL
            currentTurn = 0
            turnSubmittedPlayers.clear()
            val writeSec = minOf(this.drawSeconds, 45).coerceAtLeast(30)
            statusBanner = "Inventez votre phrase de départ !"
            startCountdown(writeSec)
            scheduleBotActionsForWriting()
        } else {
            // Facile / Moyen / Difficile skip writing and deal prompts directly from JSON!
            chains.forEachIndexed { idx, chain ->
                val p = participants[idx]
                val prompt = promptBank.drawPrompt(this.difficulty)
                chain.steps.add(
                    InternalPicassoStep(
                        stepIndex = 0,
                        type = PicassoStepType.PROMPT,
                        authorId = p.player.id,
                        authorName = p.player.name,
                        authorColorHex = p.player.color.toCssHex(),
                        text = prompt
                    )
                )
            }
            enterPlayingTurn(1)
        }
        onStateChanged()
    }

    private fun enterPlayingTurn(turn: Int) {
        currentTurn = turn
        phase = PicassoPhase.PLAYING_TURN
        turnSubmittedPlayers.clear()
        advancingTurn = false

        val isDrawTurn = (turn % 2 == 1)
        val duration = if (isDrawTurn) {
            drawSeconds
        } else {
            minOf(drawSeconds, 45).coerceAtLeast(30)
        }
        statusBanner = if (isDrawTurn) {
            "À vos pinceaux ! Dessinez l'idée reçue."
        } else {
            "Qu'est-ce que c'est ? Devinez le dessin !"
        }
        startCountdown(duration)
        scheduleBotActionsForTurn(isDrawTurn)
    }

    private fun chainIndexForPlayer(playerIndex: Int, turn: Int): Int {
        val n = participants.size
        if (n <= 0) return 0
        // Circular shift so every turn routes the chain to a different player
        return ((playerIndex - turn) % n + n) % n
    }

    private fun startCountdown(seconds: Int) {
        timerJob?.cancel()
        timerMaxSec = seconds
        timerRemainingSec = seconds
        timerJob = scope.launch {
            while (isActive && timerRemainingSec > 0) {
                while (isActive && rulesPaused) {
                    delay(250)
                }
                if (!isActive) break
                delay(1000)
                if (rulesPaused) continue
                var triggerTimeout = false
                synchronized(this@PicassoEngine) {
                    if (phase != PicassoPhase.WRITING_INITIAL && phase != PicassoPhase.PLAYING_TURN) return@launch
                    timerRemainingSec = (timerRemainingSec - 1).coerceAtLeast(0)
                    when {
                        timerRemainingSec in 6..10 -> onSound("picasso_tick", 1.0f)
                        timerRemainingSec in 1..5 -> {
                            val rate = 1.02f + (5 - timerRemainingSec) * 0.045f
                            onSound("picasso_tick_urgent", rate)
                        }
                        timerRemainingSec == 0 -> {
                            onSound("picasso_buzzer", 1.0f)
                            triggerTimeout = true
                        }
                    }
                }
                onStateChanged()
                if (triggerTimeout) {
                    // Grace period for mobile clients to auto-submit canvas/text at 0s
                    delay(1600)
                    synchronized(this@PicassoEngine) {
                        if (!advancingTurn && (phase == PicassoPhase.WRITING_INITIAL || phase == PicassoPhase.PLAYING_TURN)) {
                            forceFinalizeCurrentStage()
                        }
                    }
                }
            }
        }
    }

    private fun scheduleBotActionsForWriting() {
        botJob?.cancel()
        botJob = scope.launch {
            delay(1400)
            val bots = synchronized(this@PicassoEngine) {
                participants.filter { it.player.isBot }.map { it.player.id }
            }
            for (botId in bots) {
                delay(Random.nextLong(500, 1200))
                synchronized(this@PicassoEngine) {
                    if (phase == PicassoPhase.WRITING_INITIAL && botId !in turnSubmittedPlayers) {
                        val idea = promptBank.drawRandomHelperPrompt()
                        submitPromptInternal(botId, idea)
                    }
                }
            }
        }
    }

    private fun scheduleBotActionsForTurn(isDrawTurn: Boolean) {
        botJob?.cancel()
        botJob = scope.launch {
            delay(1800)
            val bots = synchronized(this@PicassoEngine) {
                participants.filter { it.player.isBot }.map { it.player.id }
            }
            for (botId in bots) {
                delay(Random.nextLong(600, 1500))
                synchronized(this@PicassoEngine) {
                    if (phase == PicassoPhase.PLAYING_TURN && botId !in turnSubmittedPlayers) {
                        val pIdx = participants.indexOfFirst { it.player.id == botId }
                        if (pIdx >= 0) {
                            val cIdx = chainIndexForPlayer(pIdx, currentTurn)
                            val chain = chains.getOrNull(cIdx)
                            val prev = chain?.steps?.lastOrNull()
                            if (isDrawTurn) {
                                val prompt = prev?.text ?: "Un monstre rigolo"
                                val img = PicassoBotArt.generateBotDrawingDataUrl(prompt, currentTurn + pIdx)
                                submitDrawingInternal(botId, img)
                            } else {
                                // Use step 0 prompt hint for believable hilarious Wish-style guesses
                                val basePrompt = chain?.steps?.firstOrNull()?.text ?: "Un dessin mystère"
                                val guess = PicassoBotArt.generateBotGuess(basePrompt, currentTurn + pIdx)
                                submitGuessInternal(botId, guess)
                            }
                        }
                    }
                }
            }
        }
    }

    @Synchronized
    fun handleAction(playerId: String, action: String, payload: String?, isHostOverride: Boolean = false) {
        val p = participants.find { it.player.id == playerId } ?: return
        playerErrors.remove(playerId)

        when (action) {
            "random_prompt" -> {
                if (phase == PicassoPhase.WRITING_INITIAL) {
                    randomSuggestions[playerId] = promptBank.drawRandomHelperPrompt()
                    onStateChanged()
                }
            }
            "submit_prompt" -> {
                if (phase == PicassoPhase.WRITING_INITIAL) {
                    val clean = (payload ?: "").trim().take(90)
                    if (clean.length < 2) {
                        playerErrors[playerId] = "Écris au moins 2 caractères ou clique sur Idée au hasard !"
                        onStateChanged()
                        return
                    }
                    submitPromptInternal(playerId, clean)
                }
            }
            "submit_drawing" -> {
                if (phase == PicassoPhase.PLAYING_TURN && currentTurn % 2 == 1) {
                    val dataUrl = (payload ?: "").trim()
                    if (dataUrl.startsWith("data:image/")) {
                        submitDrawingInternal(playerId, dataUrl)
                    }
                }
            }
            "submit_guess" -> {
                if (phase == PicassoPhase.PLAYING_TURN && currentTurn % 2 == 0) {
                    val clean = (payload ?: "").trim().take(90).ifBlank { "???" }
                    submitGuessInternal(playerId, clean)
                }
            }
            "vote_step" -> {
                if (phase == PicassoPhase.REVEALING) {
                    val stepIdx = payload?.toIntOrNull() ?: return
                    val chain = chains.getOrNull(revealedChainIndex) ?: return
                    val step = chain.steps.getOrNull(stepIdx) ?: return
                    if (step.stepIndex == 0 && difficulty != PicassoDifficulty.CLASSIQUE) return
                    // One vote per player per chain
                    val alreadyVoted = chain.steps.any { playerId in it.voterIds }
                    if (!alreadyVoted && step.authorId != playerId) {
                        step.voterIds.add(playerId)
                        participants.find { it.player.id == step.authorId }?.let { author ->
                            author.score += 1
                        }
                        onSound("validate_ok", 1.15f)
                        onStateChanged()
                    }
                }
            }
            "reveal_next" -> {
                if ((p.player.isHost || isHostOverride) && phase == PicassoPhase.REVEALING) {
                    advanceRevealStep()
                }
            }
            "reveal_next_chain" -> {
                if ((p.player.isHost || isHostOverride) && phase == PicassoPhase.REVEALING) {
                    advanceRevealChain()
                }
            }
            "reveal_toggle_auto" -> {
                if ((p.player.isHost || isHostOverride) && phase == PicassoPhase.REVEALING) {
                    autoPlayReveal = !autoPlayReveal
                    if (autoPlayReveal) startRevealAutoLoop() else revealJob?.cancel()
                    onStateChanged()
                }
            }
            "play_again" -> {
                if ((p.player.isHost || isHostOverride) && phase == PicassoPhase.GAME_OVER) {
                    startGame(lastPlayers, difficulty.id, drawSeconds)
                }
            }
        }
    }

    private fun submitPromptInternal(playerId: String, text: String) {
        if (playerId in turnSubmittedPlayers) return
        val idx = participants.indexOfFirst { it.player.id == playerId }
        if (idx < 0) return
        val p = participants[idx]
        val chain = chains[idx]
        if (chain.steps.isEmpty()) {
            chain.steps.add(
                InternalPicassoStep(
                    stepIndex = 0,
                    type = PicassoStepType.PROMPT,
                    authorId = p.player.id,
                    authorName = p.player.name,
                    authorColorHex = p.player.color.toCssHex(),
                    text = text
                )
            )
        }
        turnSubmittedPlayers.add(playerId)
        onSound("validate_ok", 1.0f)
        checkTurnComplete()
        onStateChanged()
    }

    private fun submitDrawingInternal(playerId: String, dataUrl: String) {
        if (playerId in turnSubmittedPlayers) return
        val pIdx = participants.indexOfFirst { it.player.id == playerId }
        if (pIdx < 0) return
        val p = participants[pIdx]
        val cIdx = chainIndexForPlayer(pIdx, currentTurn)
        val chain = chains.getOrNull(cIdx) ?: return
        if (chain.steps.none { it.stepIndex == currentTurn }) {
            chain.steps.add(
                InternalPicassoStep(
                    stepIndex = currentTurn,
                    type = PicassoStepType.DRAWING,
                    authorId = p.player.id,
                    authorName = p.player.name,
                    authorColorHex = p.player.color.toCssHex(),
                    imageDataUrl = dataUrl
                )
            )
        }
        p.score += 1
        turnSubmittedPlayers.add(playerId)
        onSound("validate_ok", 1.0f)
        checkTurnComplete()
        onStateChanged()
    }

    private fun submitGuessInternal(playerId: String, text: String) {
        if (playerId in turnSubmittedPlayers) return
        val pIdx = participants.indexOfFirst { it.player.id == playerId }
        if (pIdx < 0) return
        val p = participants[pIdx]
        val cIdx = chainIndexForPlayer(pIdx, currentTurn)
        val chain = chains.getOrNull(cIdx) ?: return
        if (chain.steps.none { it.stepIndex == currentTurn }) {
            chain.steps.add(
                InternalPicassoStep(
                    stepIndex = currentTurn,
                    type = PicassoStepType.GUESS,
                    authorId = p.player.id,
                    authorName = p.player.name,
                    authorColorHex = p.player.color.toCssHex(),
                    text = text
                )
            )
        }
        p.score += 1
        turnSubmittedPlayers.add(playerId)
        onSound("validate_ok", 1.0f)
        checkTurnComplete()
        onStateChanged()
    }

    private fun checkTurnComplete() {
        if (turnSubmittedPlayers.size >= participants.size && !advancingTurn) {
            advancingTurn = true
            timerJob?.cancel()
            botJob?.cancel()
            onSound("all_validated", 1.0f)
            scope.launch {
                delay(700)
                synchronized(this@PicassoEngine) {
                    advanceAfterStage()
                }
            }
        }
    }

    private fun forceFinalizeCurrentStage() {
        advancingTurn = true
        timerJob?.cancel()
        botJob?.cancel()

        if (phase == PicassoPhase.WRITING_INITIAL) {
            participants.forEachIndexed { idx, p ->
                if (p.player.id !in turnSubmittedPlayers) {
                    val fallback = promptBank.drawRandomHelperPrompt()
                    chains[idx].steps.add(
                        InternalPicassoStep(
                            stepIndex = 0,
                            type = PicassoStepType.PROMPT,
                            authorId = p.player.id,
                            authorName = p.player.name,
                            authorColorHex = p.player.color.toCssHex(),
                            text = fallback
                        )
                    )
                    turnSubmittedPlayers.add(p.player.id)
                }
            }
        } else if (phase == PicassoPhase.PLAYING_TURN) {
            val isDrawTurn = (currentTurn % 2 == 1)
            participants.forEachIndexed { pIdx, p ->
                if (p.player.id !in turnSubmittedPlayers) {
                    val cIdx = chainIndexForPlayer(pIdx, currentTurn)
                    val chain = chains.getOrNull(cIdx)
                    if (chain != null && chain.steps.none { it.stepIndex == currentTurn }) {
                        if (isDrawTurn) {
                            chain.steps.add(
                                InternalPicassoStep(
                                    stepIndex = currentTurn,
                                    type = PicassoStepType.DRAWING,
                                    authorId = p.player.id,
                                    authorName = p.player.name,
                                    authorColorHex = p.player.color.toCssHex(),
                                    imageDataUrl = PicassoBotArt.generateBotDrawingDataUrl("dessin vide", pIdx)
                                )
                            )
                        } else {
                            chain.steps.add(
                                InternalPicassoStep(
                                    stepIndex = currentTurn,
                                    type = PicassoStepType.GUESS,
                                    authorId = p.player.id,
                                    authorName = p.player.name,
                                    authorColorHex = p.player.color.toCssHex(),
                                    text = "Aucune idée !"
                                )
                            )
                        }
                    }
                    turnSubmittedPlayers.add(p.player.id)
                }
            }
        }
        advanceAfterStage()
    }

    private fun advanceAfterStage() {
        when (phase) {
            PicassoPhase.WRITING_INITIAL -> enterPlayingTurn(1)
            PicassoPhase.PLAYING_TURN -> {
                if (currentTurn < totalPlayingTurns) {
                    enterPlayingTurn(currentTurn + 1)
                } else {
                    startRevealPhase()
                }
            }
            else -> Unit
        }
        onStateChanged()
    }

    private fun startRevealPhase() {
        phase = PicassoPhase.REVEALING
        revealedChainIndex = 0
        revealedStepCount = 1
        autoPlayReveal = true
        statusBanner = "Révélation en cours... Tout le monde vote sur son téléphone !"
        onSound("picasso_reveal", 1.0f)
        if (autoPlayReveal) {
            startRevealAutoLoop()
        }
        scheduleBotsVoteForChain(0)
    }

    private fun startRevealAutoLoop() {
        revealJob?.cancel()
        revealJob = scope.launch {
            while (isActive) {
                while (isActive && rulesPaused) {
                    delay(250)
                }
                if (!isActive) break
                delay(3800)
                if (rulesPaused) continue
                var playSound = false
                synchronized(this@PicassoEngine) {
                    if (phase != PicassoPhase.REVEALING || !autoPlayReveal) return@launch
                    val chain = chains.getOrNull(revealedChainIndex) ?: return@launch
                    if (revealedStepCount < chain.steps.size) {
                        revealedStepCount++
                        playSound = true
                        if (revealedStepCount == chain.steps.size) {
                            scheduleBotsVoteForChain(revealedChainIndex)
                        }
                    } else if (revealedChainIndex < chains.size - 1) {
                        // Brief pause after full chain is shown before moving to next chain
                        revealedChainIndex++
                        revealedStepCount = 1
                        playSound = true
                        scheduleBotsVoteForChain(revealedChainIndex)
                    } else {
                        finishGame()
                    }
                }
                if (playSound) onSound("picasso_reveal", 1.0f)
                onStateChanged()
            }
        }
    }

    private fun scheduleBotsVoteForChain(chainIdx: Int) {
        botJob?.cancel()
        botJob = scope.launch {
            delay(1600)
            synchronized(this@PicassoEngine) {
                if (phase != PicassoPhase.REVEALING || revealedChainIndex != chainIdx) return@synchronized
                val chain = chains.getOrNull(chainIdx) ?: return@synchronized
                if (revealedStepCount < chain.steps.size) return@synchronized
                participants.filter { it.player.isBot }.forEach { bot ->
                    val already = chain.steps.any { bot.player.id in it.voterIds }
                    if (!already) {
                        val candidates = chain.steps.filter { it.stepIndex > 0 && it.authorId != bot.player.id }
                        val pick = candidates.randomOrNull(Random)
                        if (pick != null) {
                            pick.voterIds.add(bot.player.id)
                            participants.find { it.player.id == pick.authorId }?.let { author ->
                                author.score += 1
                            }
                        }
                    }
                }
            }
            onStateChanged()
        }
    }

    private fun advanceRevealStep() {
        val chain = chains.getOrNull(revealedChainIndex) ?: return
        if (revealedStepCount < chain.steps.size) {
            revealedStepCount++
            onSound("picasso_reveal", 1.0f)
            if (revealedStepCount == chain.steps.size) {
                scheduleBotsVoteForChain(revealedChainIndex)
            }
        } else {
            advanceRevealChain()
            return
        }
        onStateChanged()
    }

    private fun advanceRevealChain() {
        if (revealedChainIndex < chains.size - 1) {
            revealedChainIndex++
            revealedStepCount = 1
            onSound("picasso_reveal", 1.0f)
            scheduleBotsVoteForChain(revealedChainIndex)
        } else {
            finishGame()
        }
        onStateChanged()
    }

    private fun finishGame() {
        revealJob?.cancel()
        botJob?.cancel()
        timerJob?.cancel()
        phase = PicassoPhase.GAME_OVER
        val maxScore = participants.maxOfOrNull { it.score } ?: 0
        val leaders = participants.filter { it.score == maxScore }
        statusBanner = when {
            leaders.isEmpty() -> "Partie terminée !"
            leaders.size == 1 -> {
                val lName = leaders[0].player.name
                val firstChar = lName.trim().firstOrNull()?.lowercaseChar()
                val dePrefix = if (firstChar in listOf('a', 'e', 'i', 'o', 'u', 'y', 'é', 'è', 'ê', 'h')) "d'" else "de "
                "Victoire $dePrefix$lName ($maxScore pts) !"
            }
            leaders.size == 2 -> "Égalité entre ${leaders[0].player.name} et ${leaders[1].player.name} ($maxScore pts) !"
            else -> "Égalité parfaite (${leaders.size} ex-æquo à $maxScore pts) !"
        }
        onSound("bonus_jingle", 1.0f)
    }

    @Synchronized
    fun syncHost(newHostId: String?) {
        participants.forEach { p ->
            p.player = p.player.copy(isHost = (p.player.id == newHostId))
        }
        onStateChanged()
    }

    @Synchronized
    fun seedDemoShowcase(mode: String) {
        if (participants.size < 4) return
        cancelAllJobs()
        chains.clear()
        val p0 = participants[0]
        val p1 = participants[1]
        val p2 = participants[2]
        val p3 = participants[3]

        val img1 = PicassoBotArt.generateBotDrawingDataUrl("Un dinosaure qui fait du roller", 1)
        val img2 = PicassoBotArt.generateBotDrawingDataUrl("Un gros lézard en patins à roulettes", 2)

        participants.forEachIndexed { idx, part ->
            part.score = listOf(5, 8, 6, 4).getOrElse(idx) { 3 }
        }

        when (mode.lowercase()) {
            "draw", "urgent" -> {
                val prompts = listOf(
                    "Un chat DJ en boîte de nuit",
                    "Un soleil avec des lunettes de soleil",
                    "Un vampire chez le dentiste",
                    "Un dinosaure qui fait du roller"
                )
                participants.forEachIndexed { idx, owner ->
                    chains.add(
                        InternalPicassoChain(
                            chainId = "chain_${idx + 1}",
                            ownerId = owner.player.id,
                            ownerName = owner.player.name,
                            ownerColorHex = owner.player.color.toCssHex(),
                            steps = mutableListOf(
                                InternalPicassoStep(
                                    stepIndex = 0,
                                    type = PicassoStepType.PROMPT,
                                    authorId = owner.player.id,
                                    authorName = owner.player.name,
                                    authorColorHex = owner.player.color.toCssHex(),
                                    text = prompts[idx % prompts.size]
                                )
                            )
                        )
                    )
                }
                phase = PicassoPhase.PLAYING_TURN
                currentTurn = 1
                totalPlayingTurns = 3
                turnSubmittedPlayers.clear()
                timerMaxSec = 60
                timerRemainingSec = if (mode.lowercase() == "urgent") 7 else 38
                statusBanner = if (mode.lowercase() == "urgent") {
                    "Vite ! Les dernières secondes s'écoulent !"
                } else {
                    "À vos pinceaux ! Dessinez l'idée reçue."
                }
            }
            "guess" -> {
                val guessPrompts = listOf(
                    "Un soleil avec des lunettes de soleil",
                    "Une pizza géante",
                    "Un chat qui dort",
                    "Un robot qui danse"
                )
                participants.forEachIndexed { idx, owner ->
                    val drawer = participants[(idx + 1) % participants.size]
                    val prompt = guessPrompts[idx % guessPrompts.size]
                    chains.add(
                        InternalPicassoChain(
                            chainId = "chain_${idx + 1}",
                            ownerId = owner.player.id,
                            ownerName = owner.player.name,
                            ownerColorHex = owner.player.color.toCssHex(),
                            steps = mutableListOf(
                                InternalPicassoStep(0, PicassoStepType.PROMPT, owner.player.id, owner.player.name, owner.player.color.toCssHex(), text = prompt),
                                InternalPicassoStep(1, PicassoStepType.DRAWING, drawer.player.id, drawer.player.name, drawer.player.color.toCssHex(), imageDataUrl = PicassoBotArt.generateBotDrawingDataUrl(prompt, idx + 1))
                            )
                        )
                    )
                }
                phase = PicassoPhase.PLAYING_TURN
                currentTurn = 2
                totalPlayingTurns = 3
                turnSubmittedPlayers.clear()
                timerMaxSec = 45
                timerRemainingSec = 24
                statusBanner = "Qu'est-ce que c'est ? Devinez le dessin !"
            }
            "gameover" -> {
                participants.forEachIndexed { idx, part ->
                    part.score = listOf(11, 14, 8, 5).getOrElse(idx) { 4 }
                }
                phase = PicassoPhase.GAME_OVER
                currentTurn = 4
                totalPlayingTurns = 3
                statusBanner = "Victoire de Léa (14 pts) !"
            }
            else -> {
                val chain = InternalPicassoChain(
                    chainId = "chain_1",
                    ownerId = p1.player.id,
                    ownerName = p1.player.name,
                    ownerColorHex = p1.player.color.toCssHex(),
                    steps = mutableListOf(
                        InternalPicassoStep(0, PicassoStepType.PROMPT, p1.player.id, p1.player.name, p1.player.color.toCssHex(), text = "Un dinosaure qui fait du roller"),
                        InternalPicassoStep(1, PicassoStepType.DRAWING, p0.player.id, p0.player.name, p0.player.color.toCssHex(), imageDataUrl = img1, voterIds = mutableSetOf(p1.player.id)),
                        InternalPicassoStep(2, PicassoStepType.GUESS, p3.player.id, p3.player.name, p3.player.color.toCssHex(), text = "Un gros lézard en patins à roulettes", voterIds = mutableSetOf(p1.player.id)),
                        InternalPicassoStep(3, PicassoStepType.DRAWING, p2.player.id, p2.player.name, p2.player.color.toCssHex(), imageDataUrl = img2, voterIds = mutableSetOf(p0.player.id, p3.player.id))
                    )
                )
                chains.add(chain)
                participants.drop(1).forEachIndexed { i, owner ->
                    chains.add(
                        InternalPicassoChain(
                            chainId = "chain_${i + 2}",
                            ownerId = owner.player.id,
                            ownerName = owner.player.name,
                            ownerColorHex = owner.player.color.toCssHex(),
                            steps = mutableListOf(
                                InternalPicassoStep(0, PicassoStepType.PROMPT, owner.player.id, owner.player.name, owner.player.color.toCssHex(), text = "Un chat DJ en boîte de nuit"),
                                InternalPicassoStep(1, PicassoStepType.DRAWING, p0.player.id, p0.player.name, p0.player.color.toCssHex(), imageDataUrl = PicassoBotArt.generateBotDrawingDataUrl("Un chat DJ", i + 3))
                            )
                        )
                    )
                }
                phase = PicassoPhase.REVEALING
                currentTurn = 3
                totalPlayingTurns = 3
                revealedChainIndex = 0
                revealedStepCount = 4
                autoPlayReveal = false
                statusBanner = "Révélation en cours... Tout le monde vote sur son téléphone !"
            }
        }
        onStateChanged()
    }

    @Synchronized
    fun getStateFor(playerId: String?): PicassoStatePayload {
        val playerViews = participants.map { p ->
            PicassoPlayerView(
                id = p.player.id,
                name = p.player.name,
                color = p.player.color,
                colorHex = p.player.color.toCssHex(),
                avatar = p.player.avatar,
                selfieBase64 = p.player.selfieBase64,
                isBot = p.player.isBot,
                isHost = p.player.isHost,
                score = p.score,
                hasSubmitted = p.player.id in turnSubmittedPlayers
            )
        }

        val currentChainObj = chains.getOrNull(revealedChainIndex)
        val chainView = if (playerId == null && currentChainObj != null && (phase == PicassoPhase.REVEALING || phase == PicassoPhase.GAME_OVER)) {
            PicassoChainView(
                chainId = currentChainObj.chainId,
                ownerId = currentChainObj.ownerId,
                ownerName = currentChainObj.ownerName,
                ownerColorHex = currentChainObj.ownerColorHex,
                steps = currentChainObj.steps.mapIndexed { idx, s ->
                    val vis = idx < revealedStepCount
                    PicassoStepView(
                        stepIndex = s.stepIndex,
                        type = s.type,
                        authorId = s.authorId,
                        authorName = s.authorName,
                        authorColorHex = s.authorColorHex,
                        text = if (vis) s.text else null,
                        imageDataUrl = if (vis) s.imageDataUrl else null,
                        voteCount = s.voterIds.size,
                        revealed = vis
                    )
                }
            )
        } else if (playerId != null && currentChainObj != null && phase == PicassoPhase.REVEALING) {
            // Mobile receives lightweight step metadata (no heavy base64 images) for voting buttons
            PicassoChainView(
                chainId = currentChainObj.chainId,
                ownerId = currentChainObj.ownerId,
                ownerName = currentChainObj.ownerName,
                ownerColorHex = currentChainObj.ownerColorHex,
                steps = currentChainObj.steps.take(revealedStepCount).map { s ->
                    PicassoStepView(
                        stepIndex = s.stepIndex,
                        type = s.type,
                        authorId = s.authorId,
                        authorName = s.authorName,
                        authorColorHex = s.authorColorHex,
                        text = if (s.type != PicassoStepType.DRAWING) s.text else null,
                        imageDataUrl = null,
                        voteCount = s.voterIds.size,
                        revealed = true
                    )
                }
            )
        } else null

        // Private per-player fields
        var myRole = PicassoMobileRole.WAIT
        var myHasSubmitted = false
        var myPromptText: String? = null
        var mySourceAuthorName: String? = null
        var mySourceDrawing: String? = null
        var myScore = 0
        var myVotedStepIndex: Int? = null

        if (playerId != null) {
            val pIdx = participants.indexOfFirst { it.player.id == playerId }
            if (pIdx >= 0) {
                myScore = participants[pIdx].score
                myHasSubmitted = playerId in turnSubmittedPlayers
                when (phase) {
                    PicassoPhase.WRITING_INITIAL -> {
                        myRole = if (myHasSubmitted) PicassoMobileRole.WAIT else PicassoMobileRole.WRITE_PROMPT
                    }
                    PicassoPhase.PLAYING_TURN -> {
                        if (myHasSubmitted) {
                            myRole = PicassoMobileRole.WAIT
                        } else {
                            val cIdx = chainIndexForPlayer(pIdx, currentTurn)
                            val prev = chains.getOrNull(cIdx)?.steps?.lastOrNull()
                            if (currentTurn % 2 == 1) {
                                myRole = PicassoMobileRole.DRAW
                                myPromptText = prev?.text ?: "Un dessin surprise"
                            } else {
                                myRole = PicassoMobileRole.GUESS
                                mySourceAuthorName = prev?.authorName ?: "Un joueur"
                                mySourceDrawing = prev?.imageDataUrl
                            }
                        }
                    }
                    PicassoPhase.REVEALING -> {
                        myRole = PicassoMobileRole.VOTE_REVEAL
                        myVotedStepIndex = currentChainObj?.steps?.firstOrNull { playerId in it.voterIds }?.stepIndex
                    }
                    PicassoPhase.GAME_OVER -> {
                        myRole = PicassoMobileRole.GAME_OVER
                    }
                }
            }
        }

        val totalDisplayRounds = if (difficulty == PicassoDifficulty.CLASSIQUE) totalPlayingTurns + 1 else totalPlayingTurns
        val currentDisplayRound = when (phase) {
            PicassoPhase.WRITING_INITIAL -> 1
            PicassoPhase.PLAYING_TURN -> if (difficulty == PicassoDifficulty.CLASSIQUE) currentTurn + 1 else currentTurn
            PicassoPhase.REVEALING, PicassoPhase.GAME_OVER -> totalDisplayRounds
        }
        val turnKind = when (phase) {
            PicassoPhase.WRITING_INITIAL -> "WRITE"
            PicassoPhase.PLAYING_TURN -> if (currentTurn % 2 == 1) "DRAW" else "GUESS"
            PicassoPhase.REVEALING -> "REVEAL"
            PicassoPhase.GAME_OVER -> "GAME_OVER"
        }

        return PicassoStatePayload(
            phase = phase,
            difficulty = difficulty.id,
            difficultyLabel = difficulty.labelFr,
            drawSeconds = drawSeconds,
            currentTurn = currentDisplayRound,
            totalTurns = totalDisplayRounds,
            roundLabel = "MANCHE $currentDisplayRound / $totalDisplayRounds",
            turnKind = turnKind,
            timerRemainingSec = timerRemainingSec,
            timerMaxSec = timerMaxSec,
            statusBanner = statusBanner,
            players = playerViews,
            submittedCount = turnSubmittedPlayers.size,
            expectedCount = participants.size,
            revealedChainIndex = revealedChainIndex,
            totalChains = chains.size,
            revealedStepCount = revealedStepCount,
            autoPlayReveal = autoPlayReveal,
            currentChain = chainView,
            myPlayerId = playerId,
            myScore = myScore,
            myRole = myRole,
            myHasSubmitted = myHasSubmitted,
            myPromptText = myPromptText,
            mySourceAuthorName = mySourceAuthorName,
            mySourceDrawing = mySourceDrawing,
            myRandomSuggestion = playerId?.let { randomSuggestions[it] },
            myVotedStepIndex = myVotedStepIndex,
            errorMessage = playerId?.let { playerErrors[it] }
        )
    }

    @Synchronized
    fun getStepImageDataUrl(chainIdx: Int, stepIdx: Int): String? {
        return chains.getOrNull(chainIdx)?.steps?.getOrNull(stepIdx)?.imageDataUrl
    }

    @Synchronized
    fun stopGame() {
        cancelAllJobs()
        participants.clear()
        chains.clear()
        turnSubmittedPlayers.clear()
    }

    private fun cancelAllJobs() {
        timerJob?.cancel()
        timerJob = null
        botJob?.cancel()
        botJob = null
        revealJob?.cancel()
        revealJob = null
    }
}
