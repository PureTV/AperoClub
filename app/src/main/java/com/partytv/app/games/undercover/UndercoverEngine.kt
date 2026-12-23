package com.partytv.app.games.undercover

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.text.Normalizer
import kotlin.random.Random

@Serializable
enum class UndercoverPhase {
    BRIEFING,
    CLUE_TURN,
    DISCUSSION_VOTE,
    VOTE_REVEAL,
    ELIMINATION_REVEAL,
    MR_WHITE_GUESS,
    GAME_OVER
}

@Serializable
enum class UndercoverRole {
    CIVIL,
    UNDERCOVER,
    MR_WHITE
}

@Serializable
data class UndercoverPlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val avatar: String,
    val selfieBase64: String? = null,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val alive: Boolean = true,
    val ready: Boolean = false,
    val clues: List<String> = emptyList(),
    val hasVoted: Boolean = false,
    val votesReceived: Int = 0,
    val revealedRole: UndercoverRole? = null
)

@Serializable
data class UndercoverStatePayload(
    val type: String = "undercover_state",
    val missionNumber: Int = 1,
    val roundNumber: Int = 1,
    val phase: UndercoverPhase = UndercoverPhase.BRIEFING,
    val players: List<UndercoverPlayerView> = emptyList(),
    val speakingOrder: List<String> = emptyList(),
    val activeSpeakerId: String? = null,
    val phaseTimerSec: Int = 0,
    val phaseMaxSec: Int = 0,
    val statusBanner: String = "",
    val eliminatedPlayerId: String? = null,
    val eliminatedRole: UndercoverRole? = null,
    val winnerCamp: String? = null,
    val winnerTitle: String? = null,
    val civilWordReveal: String? = null,
    val undercoverWordReveal: String? = null,
    val mrWhiteGuessText: String? = null,
    val mrWhiteGuessCorrect: Boolean? = null,
    val myWord: String? = null,
    val myIsMrWhite: Boolean = false,
    val myReady: Boolean = false,
    val myVotedTargetId: String? = null,
    val clueError: String? = null,
    val aliveCivilsEst: Int = 0,
    val aliveIntrudersEst: Int = 0
)

private data class InternalAgent(
    val player: Player,
    val role: UndercoverRole,
    val secretWord: String?,
    val botCluePool: List<String>,
    var alive: Boolean = true,
    var ready: Boolean = false,
    val clues: MutableList<String> = mutableListOf(),
    var votedTargetId: String? = null
)

class UndercoverEngine(
    context: Context?,
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit,
    val wordBank: UndercoverWordBank = UndercoverWordBank(context)
) {

    private var missionNumber = 0
    private var roundNumber = 1
    private var phase = UndercoverPhase.BRIEFING
    private var agents = mutableListOf<InternalAgent>()
    private var currentPair: DrawnWordPair? = null
    private var speakingOrder = mutableListOf<String>()
    private var speakerCursor = 0
    private var statusBanner = ""
    private var phaseTimerSec = 0
    private var phaseMaxSec = 0
    private var eliminatedId: String? = null
    private var eliminatedRole: UndercoverRole? = null
    private var winnerCamp: String? = null
    private var winnerTitle: String? = null
    private var mrWhiteGuessText: String? = null
    private var mrWhiteGuessCorrect: Boolean? = null
    private val clueErrors = mutableMapOf<String, String>()

    private var activePacks: Set<String> = setOf("classique", "food", "pop", "voyage", "sport")
    private var mrWhiteEnabled: Boolean = true
    private var undercoverCountConfig: Int = 0
    private var lastPlayers: List<Player> = emptyList()

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var transitionJob: Job? = null
    @Volatile private var rulesPaused = false

    @Synchronized
    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    internal var briefingTimerSec = 30
    internal var clueTimerSec = 45
    internal var voteTimerSec = 60
    internal var mrWhiteTimerSec = 30
    internal var voteTieDelayMs = 3500L
    internal var voteElimDelayMs = 2800L
    internal var elimRevealDelayMs = 4200L

    @Synchronized
    fun startGame(
        players: List<Player>,
        packs: Set<String>,
        mrWhite: Boolean,
        ucCount: Int
    ) {
        if (players.size < 3) return
        lastPlayers = players
        activePacks = if (packs.isEmpty()) setOf("classique", "food", "pop", "voyage", "sport") else packs
        mrWhiteEnabled = mrWhite
        undercoverCountConfig = ucCount
        missionNumber = 0
        startNewMission(players)
    }

    @Synchronized
    fun stopGame() {
        timerJob?.cancel()
        botJob?.cancel()
        transitionJob?.cancel()
        agents.clear()
        phase = UndercoverPhase.BRIEFING
    }

    @Synchronized
    private fun startNewMission(players: List<Player>) {
        timerJob?.cancel()
        botJob?.cancel()
        transitionJob?.cancel()
        missionNumber++
        roundNumber = 1
        eliminatedId = null
        eliminatedRole = null
        winnerCamp = null
        winnerTitle = null
        mrWhiteGuessText = null
        mrWhiteGuessCorrect = null
        clueErrors.clear()

        val pair = wordBank.drawPair(activePacks)
        currentPair = pair

        val total = players.size
        val useMrWhite = mrWhiteEnabled && total >= 4
        val ucCount = when {
            undercoverCountConfig > 0 -> undercoverCountConfig.coerceAtMost((total - (if (useMrWhite) 2 else 1)).coerceAtLeast(1))
            total <= 5 -> 1
            total <= 8 -> 2
            else -> 3
        }

        val roles = mutableListOf<UndercoverRole>()
        repeat(ucCount) { roles.add(UndercoverRole.UNDERCOVER) }
        if (useMrWhite) roles.add(UndercoverRole.MR_WHITE)
        while (roles.size < total) roles.add(UndercoverRole.CIVIL)
        roles.shuffle()

        val mrWhiteFallbackClues = listOf("Intéressant", "Classique", "Souvent", "Pratique", "Populaire", "Quotidien")

        agents = players.mapIndexed { idx, p ->
            val role = roles[idx]
            val word = when (role) {
                UndercoverRole.CIVIL -> pair.civilWord
                UndercoverRole.UNDERCOVER -> pair.undercoverWord
                UndercoverRole.MR_WHITE -> null
            }
            val pool = when (role) {
                UndercoverRole.CIVIL -> pair.civilClues.shuffled()
                UndercoverRole.UNDERCOVER -> pair.undercoverClues.shuffled()
                UndercoverRole.MR_WHITE -> mrWhiteFallbackClues.shuffled()
            }
            InternalAgent(
                player = p,
                role = role,
                secretWord = word,
                botCluePool = pool
            )
        }.toMutableList()

        phase = UndercoverPhase.BRIEFING
        statusBanner = "Consultez votre dossier secret"
        startPhaseTimer(briefingTimerSec) {
            beginClueRound()
        }
        scheduleBotBriefingReady()
        onStateChanged()
    }

    private fun scheduleBotBriefingReady() {
        botJob?.cancel()
        botJob = scope.launch {
            val bots = synchronized(this@UndercoverEngine) {
                agents.filter { it.player.isBot && !it.ready }.map { it.player.id }
            }
            for (botId in bots) {
                delay(Random.nextLong(900, 1700))
                handleAction(botId, "ready", null)
            }
        }
    }

    @Synchronized
    fun syncHost(hostId: String?) {
        if (agents.isEmpty()) return
        agents = agents.map { it.copy(player = it.player.copy(isHost = (it.player.id == hostId))) }.toMutableList()
        onStateChanged()
    }

    @Synchronized
    private fun beginClueRound() {
        timerJob?.cancel()
        botJob?.cancel()
        clueErrors.clear()
        agents.forEach { it.votedTargetId = null }

        val aliveIds = agents.filter { it.alive }.map { it.player.id }.shuffled().toMutableList()
        if (roundNumber == 1 && aliveIds.size > 1) {
            val firstAgent = agents.find { it.player.id == aliveIds.first() }
            if (firstAgent?.role == UndercoverRole.MR_WHITE) {
                val swapIdx = aliveIds.indexOfFirst { id -> agents.find { it.player.id == id }?.role != UndercoverRole.MR_WHITE }
                if (swapIdx > 0) {
                    val tmp = aliveIds[0]
                    aliveIds[0] = aliveIds[swapIdx]
                    aliveIds[swapIdx] = tmp
                }
            }
        }
        speakingOrder = aliveIds
        speakerCursor = 0
        phase = UndercoverPhase.CLUE_TURN
        val speaker = agents.find { it.player.id == speakingOrder.getOrNull(0) }
        statusBanner = "Tour $roundNumber — ${speaker?.player?.name ?: "Agent"} donne un indice"
        onSound("card_flip", 1.0f)
        startClueTimer()
        scheduleBotClueIfNeeded()
        onStateChanged()
    }

    private fun startClueTimer() {
        startPhaseTimer(clueTimerSec) {
            val activeId = synchronized(this) { speakingOrder.getOrNull(speakerCursor) }
            if (activeId != null) {
                submitClueInternal(activeId, "...", force = true)
            }
        }
    }

    private fun scheduleBotClueIfNeeded() {
        val active = synchronized(this) {
            if (phase != UndercoverPhase.CLUE_TURN) null
            else agents.find { it.player.id == speakingOrder.getOrNull(speakerCursor) && it.player.isBot }
        } ?: return

        botJob?.cancel()
        botJob = scope.launch {
            delay(Random.nextLong(2100, 3200))
            val clue = synchronized(this@UndercoverEngine) {
                val usedClues = agents.flatMap { it.clues }.map { normalizeText(it) }.toSet()
                active.botCluePool.firstOrNull { normalizeText(it) !in usedClues }
                    ?: active.botCluePool.firstOrNull()
                    ?: "Évident"
            }
            submitClueInternal(active.player.id, clue, force = true)
        }
    }

    @Synchronized
    fun handleAction(playerId: String, action: String, payload: String?, isHostOverride: Boolean = false) {
        when (action) {
            "ready" -> {
                if (phase != UndercoverPhase.BRIEFING) return
                val ag = agents.find { it.player.id == playerId } ?: return
                if (!ag.ready) {
                    ag.ready = true
                    onSound("validate_ok", 1.0f)
                    if (agents.all { it.ready }) {
                        onSound("all_validated", 1.0f)
                        beginClueRound()
                    } else {
                        onStateChanged()
                    }
                }
            }
            "submit_clue" -> {
                if (phase != UndercoverPhase.CLUE_TURN) return
                submitClueInternal(playerId, payload ?: "", force = false)
            }
            "vote" -> {
                if (phase != UndercoverPhase.DISCUSSION_VOTE) return
                val voter = agents.find { it.player.id == playerId && it.alive } ?: return
                val target = agents.find { it.player.id == payload && it.alive && it.player.id != playerId } ?: return
                voter.votedTargetId = target.player.id
                onSound("validate_ok", 1.0f)
                val aliveAgents = agents.filter { it.alive }
                if (aliveAgents.all { it.votedTargetId != null }) {
                    resolveVotes()
                } else {
                    onStateChanged()
                }
            }
            "mr_white_guess" -> {
                if (phase != UndercoverPhase.MR_WHITE_GUESS) return
                if (playerId != eliminatedId) return
                resolveMrWhiteGuess(payload ?: "")
            }
            "next_mission" -> {
                if (phase != UndercoverPhase.GAME_OVER) return
                val caller = agents.find { it.player.id == playerId }
                if (caller?.player?.isHost == true || isHostOverride) {
                    val currentPlayers = if (agents.isNotEmpty()) agents.map { it.player } else lastPlayers
                    lastPlayers = currentPlayers
                    startNewMission(currentPlayers)
                }
            }
        }
    }

    @Synchronized
    private fun submitClueInternal(playerId: String, rawText: String, force: Boolean) {
        if (phase != UndercoverPhase.CLUE_TURN) return
        val expectedId = speakingOrder.getOrNull(speakerCursor) ?: return
        if (playerId != expectedId) return
        val ag = agents.find { it.player.id == playerId } ?: return

        val cleaned = rawText.trim().take(28)
        if (!force) {
            if (cleaned.isBlank()) {
                clueErrors[playerId] = "Écris un indice avant de valider."
                onStateChanged()
                return
            }
            val secret = ag.secretWord
            if (secret != null && normalizeText(cleaned) == normalizeText(secret)) {
                clueErrors[playerId] = "Interdit d'écrire ton mot secret !"
                onStateChanged()
                return
            }
        }

        clueErrors.remove(playerId)
        ag.clues.add(cleaned.ifBlank { "..." })
        speakerCursor++

        if (speakerCursor >= speakingOrder.size) {
            beginDiscussionVote()
        } else {
            val nextSpeaker = agents.find { it.player.id == speakingOrder[speakerCursor] }
            statusBanner = "Tour $roundNumber — ${nextSpeaker?.player?.name ?: "Agent"} donne un indice"
            startClueTimer()
            scheduleBotClueIfNeeded()
            onStateChanged()
        }
    }

    @Synchronized
    private fun beginDiscussionVote() {
        timerJob?.cancel()
        botJob?.cancel()
        phase = UndercoverPhase.DISCUSSION_VOTE
        statusBanner = "Débat & Vote — Qui est l'intrus ?"
        onSound("glass_clink", 1.0f)
        startPhaseTimer(voteTimerSec) {
            resolveVotes()
        }
        scheduleBotVotes()
        onStateChanged()
    }

    private fun scheduleBotVotes() {
        botJob?.cancel()
        botJob = scope.launch {
            val aliveBots = synchronized(this@UndercoverEngine) {
                agents.filter { it.alive && it.player.isBot }.map { it.player.id }
            }
            for (botId in aliveBots) {
                delay(Random.nextLong(2200, 4200))
                val targetId = synchronized(this@UndercoverEngine) {
                    if (phase != UndercoverPhase.DISCUSSION_VOTE) return@synchronized null
                    val bot = agents.find { it.player.id == botId } ?: return@synchronized null
                    val candidates = agents.filter { it.alive && it.player.id != botId }
                    if (candidates.isEmpty()) return@synchronized null
                    if (bot.role == UndercoverRole.CIVIL && Random.nextFloat() < 0.55f) {
                        val intruders = candidates.filter { it.role != UndercoverRole.CIVIL }
                        if (intruders.isNotEmpty()) return@synchronized intruders.random().player.id
                    }
                    candidates.random().player.id
                }
                if (targetId != null) {
                    handleAction(botId, "vote", targetId)
                }
            }
        }
    }

    @Synchronized
    private fun resolveVotes() {
        timerJob?.cancel()
        botJob?.cancel()

        val counts = mutableMapOf<String, Int>()
        agents.filter { it.alive }.forEach { ag ->
            val target = ag.votedTargetId
            if (target != null) {
                counts[target] = (counts[target] ?: 0) + 1
            }
        }

        phase = UndercoverPhase.VOTE_REVEAL
        val maxVotes = counts.values.maxOrNull() ?: 0
        val topTargets = if (maxVotes > 0) counts.filterValues { it == maxVotes }.keys.toList() else emptyList()

        if (topTargets.size != 1) {
            statusBanner = "Égalité des votes ! Personne n'est éliminé ce tour."
            onStateChanged()
            transitionJob?.cancel()
            transitionJob = scope.launch {
                delay(voteTieDelayMs)
                synchronized(this@UndercoverEngine) {
                    if (phase == UndercoverPhase.VOTE_REVEAL) {
                        roundNumber++
                        beginClueRound()
                    }
                }
            }
            return
        }

        val targetId = topTargets.first()
        val targetAgent = agents.find { it.player.id == targetId }!!
        statusBanner = "Dépouillement terminé — ${targetAgent.player.name} est désigné(e) !"
        onStateChanged()

        transitionJob?.cancel()
        transitionJob = scope.launch {
            delay(voteElimDelayMs)
            synchronized(this@UndercoverEngine) {
                if (phase != UndercoverPhase.VOTE_REVEAL) return@synchronized
                targetAgent.alive = false
                eliminatedId = targetAgent.player.id
                eliminatedRole = targetAgent.role
                phase = UndercoverPhase.ELIMINATION_REVEAL
                val roleLabel = when (targetAgent.role) {
                    UndercoverRole.CIVIL -> "CIVIL"
                    UndercoverRole.UNDERCOVER -> "UNDERCOVER"
                    UndercoverRole.MR_WHITE -> "MR. WHITE"
                }
                statusBanner = "${targetAgent.player.name} était $roleLabel !"
                if (targetAgent.role == UndercoverRole.CIVIL) onSound("bad_tile", 1.0f) else onSound("bonus_jingle", 1.0f)
                onStateChanged()
            }

            delay(elimRevealDelayMs)
            synchronized(this@UndercoverEngine) {
                if (phase != UndercoverPhase.ELIMINATION_REVEAL) return@synchronized
                if (targetAgent.role == UndercoverRole.MR_WHITE) {
                    beginMrWhiteGuess(targetAgent)
                } else {
                    checkWinOrNextRound()
                }
            }
        }
    }

    @Synchronized
    private fun beginMrWhiteGuess(mrWhiteAgent: InternalAgent) {
        phase = UndercoverPhase.MR_WHITE_GUESS
        statusBanner = "INTERCEPTION ! ${mrWhiteAgent.player.name} tente le mot secret !"
        startPhaseTimer(mrWhiteTimerSec) {
            resolveMrWhiteGuess("")
        }
        if (mrWhiteAgent.player.isBot) {
            botJob?.cancel()
            botJob = scope.launch {
                delay(2800)
                val guess = synchronized(this@UndercoverEngine) {
                    val pair = currentPair ?: return@synchronized "Mystère"
                    if (Random.nextFloat() < 0.25f) pair.civilWord else pair.undercoverWord
                }
                resolveMrWhiteGuess(guess)
            }
        }
        onStateChanged()
    }

    @Synchronized
    private fun resolveMrWhiteGuess(rawGuess: String) {
        timerJob?.cancel()
        botJob?.cancel()
        val civilWord = currentPair?.civilWord ?: ""
        val cleaned = rawGuess.trim()
        mrWhiteGuessText = cleaned.ifBlank { "(Aucune réponse)" }
        val correct = cleaned.isNotBlank() && normalizeForMatch(cleaned) == normalizeForMatch(civilWord)
        mrWhiteGuessCorrect = correct

        if (correct) {
            winnerCamp = "MR_WHITE"
            winnerTitle = "MR. WHITE REMPORTE LA MISSION !"
            statusBanner = "Incroyable ! Mr. White a deviné le mot secret : $civilWord"
            phase = UndercoverPhase.GAME_OVER
            onSound("bonus_jingle", 1.0f)
            onStateChanged()
        } else {
            checkWinOrNextRound()
        }
    }

    @Synchronized
    private fun checkWinOrNextRound() {
        val aliveCivils = agents.count { it.alive && it.role == UndercoverRole.CIVIL }
        val aliveUc = agents.count { it.alive && it.role == UndercoverRole.UNDERCOVER }
        val aliveMw = agents.count { it.alive && it.role == UndercoverRole.MR_WHITE }
        val aliveIntruders = aliveUc + aliveMw

        when {
            aliveIntruders == 0 -> {
                winnerCamp = "CIVILS"
                winnerTitle = "LES CIVILS REMPORTENT LA MISSION !"
                statusBanner = "Tous les agents infiltrés ont été démasqués."
                phase = UndercoverPhase.GAME_OVER
                onSound("all_validated", 1.0f)
                onStateChanged()
            }
            aliveCivils <= 1 -> {
                if (aliveUc > 0) {
                    winnerCamp = "UNDERCOVER"
                    winnerTitle = "L'UNDERCOVER REMPORTE LA MISSION !"
                    statusBanner = "L'infiltration est totale."
                } else {
                    winnerCamp = "MR_WHITE"
                    winnerTitle = "MR. WHITE REMPORTE LA MISSION !"
                    statusBanner = "Mr. White a survécu jusqu'au bout."
                }
                phase = UndercoverPhase.GAME_OVER
                onSound("bonus_jingle", 1.0f)
                onStateChanged()
            }
            else -> {
                roundNumber++
                beginClueRound()
            }
        }
    }

    private fun startPhaseTimer(seconds: Int, onExpire: () -> Unit) {
        timerJob?.cancel()
        phaseMaxSec = seconds
        phaseTimerSec = seconds
        timerJob = scope.launch {
            while (phaseTimerSec > 0) {
                delay(1000)
                if (rulesPaused) continue
                synchronized(this@UndercoverEngine) {
                    if (phaseTimerSec > 0) phaseTimerSec--
                }
                onStateChanged()
            }
            if (isActive) onExpire()
        }
    }

    @Synchronized
    fun getStateFor(playerId: String?): UndercoverStatePayload {
        val isGameOver = phase == UndercoverPhase.GAME_OVER
        val showVotes = phase == UndercoverPhase.VOTE_REVEAL || phase == UndercoverPhase.ELIMINATION_REVEAL

        val voteCounts = mutableMapOf<String, Int>()
        if (showVotes) {
            agents.filter { it.alive || it.player.id == eliminatedId }.forEach { ag ->
                ag.votedTargetId?.let { t -> voteCounts[t] = (voteCounts[t] ?: 0) + 1 }
            }
        }

        val playerViews = agents.map { ag ->
            val revealRole = isGameOver || !ag.alive
            UndercoverPlayerView(
                id = ag.player.id,
                name = ag.player.name,
                color = ag.player.color,
                avatar = ag.player.avatar,
                selfieBase64 = ag.player.selfieBase64,
                isBot = ag.player.isBot,
                isHost = ag.player.isHost,
                alive = ag.alive,
                ready = ag.ready,
                clues = ag.clues.toList(),
                hasVoted = ag.votedTargetId != null,
                votesReceived = if (showVotes) (voteCounts[ag.player.id] ?: 0) else 0,
                revealedRole = if (revealRole) ag.role else null
            )
        }

        val me = if (playerId != null) agents.find { it.player.id == playerId } else null
        val activeSpeakerId = if (phase == UndercoverPhase.CLUE_TURN) speakingOrder.getOrNull(speakerCursor) else null

        return UndercoverStatePayload(
            missionNumber = missionNumber,
            roundNumber = roundNumber,
            phase = phase,
            players = playerViews,
            speakingOrder = speakingOrder.toList(),
            activeSpeakerId = activeSpeakerId,
            phaseTimerSec = phaseTimerSec,
            phaseMaxSec = phaseMaxSec,
            statusBanner = statusBanner,
            eliminatedPlayerId = eliminatedId,
            eliminatedRole = eliminatedRole,
            winnerCamp = winnerCamp,
            winnerTitle = winnerTitle,
            civilWordReveal = if (isGameOver) currentPair?.civilWord else null,
            undercoverWordReveal = if (isGameOver) currentPair?.undercoverWord else null,
            mrWhiteGuessText = mrWhiteGuessText,
            mrWhiteGuessCorrect = mrWhiteGuessCorrect,
            myWord = me?.secretWord,
            myIsMrWhite = me?.role == UndercoverRole.MR_WHITE,
            myReady = me?.ready ?: false,
            myVotedTargetId = me?.votedTargetId,
            clueError = if (playerId != null) clueErrors[playerId] else null,
            aliveCivilsEst = agents.count { it.alive && it.role == UndercoverRole.CIVIL },
            aliveIntrudersEst = agents.count { it.alive && it.role != UndercoverRole.CIVIL }
        )
    }

    private fun normalizeText(s: String): String {
        val noAccents = Normalizer.normalize(s.lowercase().trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
        return noAccents.replace("[^a-z0-9]".toRegex(), "")
    }

    private fun normalizeForMatch(s: String): String {
        var t = Normalizer.normalize(s.lowercase().trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
        t = t.replace("^(le |la |les |l'|un |une |des )".toRegex(), "")
        return t.replace("[^a-z0-9]".toRegex(), "")
    }
}
