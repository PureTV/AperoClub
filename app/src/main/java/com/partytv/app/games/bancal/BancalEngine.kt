package com.partytv.app.games.bancal

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class InternalBancalPlayer(
    var player: Player,
    var height: Float = 0f,
    var peakHeight: Float = 0f,
    var lives: Int = 3,
    val maxLives: Int = 3,
    var state: String = "READY", // READY, BUILDING, ELIMINATED, WON
    var score: Int = 0,
    var lastRoundPoints: Int = 0,
    var rank: Int = 1,
    var activeAttack: String? = null,
    var activeAttackSeq: Long = 0L,
    var activeAttackUntilMs: Long = 0L,
    var nextType: String = "T",
    var blocks: List<BancalBlockDto> = emptyList(),
    // Bot-only lightweight simulation fields
    var botNextDropAtMs: Long = 0L,
    var botNextAttackAtMs: Long = 0L,
    var botStackCols: IntArray = IntArray(4) { 0 },
    var botPendingStatuses: MutableList<String> = mutableListOf(),
    var botFallingX: Float = 0f,
    var botFallingY: Float = -240f,
    var botFallingType: String = "T",
    var botFallingStatus: String = "normal",
    var botFallingAngle: Float = 0f
)

class BancalEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: (includeSelfies: Boolean) -> Unit,
    private val onAttackSent: (targetPlayerId: String, attackEvent: BancalAttackEvent) -> Unit,
    private val onSound: (String, Float) -> Unit,
    private val onAudioStage: (stageIndex: Int) -> Unit
) {
    companion object {
        const val TARGET_METERS = 30
        const val UNITS_PER_METER = 18f
        const val CELL = 24f
        const val ROUND_DURATION_SEC = 120
        val TETROMINO_TYPES = listOf("I", "O", "T", "L", "J", "S", "Z")
    }

    private var phase = BancalPhase.LOBBY
    private var mode = "race30"           // "race30" | "survival"
    private var difficulty = "normal"     // "normal" | "unstable"
    private var attacksEnabled = true
    private var totalRounds = 3
    private var round = 1
    private var timeRemainingSec = ROUND_DURATION_SEC
    private var panicMode = false
    private var serverUrl = ""
    private var hostId: String? = null
    private var roundWinnerId: String? = null
    private var roundWinnerName: String? = null
    private var wobbliestPlayerId: String? = null

    private val participants = mutableListOf<InternalBancalPlayer>()
    private val events = mutableListOf<BancalEventItem>()
    private var eventSeq = 1L
    private var attackSeq = 1L
    private var milestoneAnnouncedPlayers = mutableSetOf<String>()

    private var tickJob: Job? = null
    private var lastBroadcastMs = 0L
    private var roundStartAtMs = 0L
    private var roundElapsedPauseAccumMs = 0L
    private var lastTickAtMs = 0L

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
    fun openLobby(
        players: List<Player>,
        mode: String = "race30",
        difficulty: String = "normal",
        attacksEnabled: Boolean = true,
        totalRounds: Int = 3,
        serverUrl: String = ""
    ) {
        cancelJobs()
        this.mode = if (mode in listOf("race30", "survival")) mode else "race30"
        this.difficulty = if (difficulty in listOf("normal", "unstable")) difficulty else "normal"
        this.attacksEnabled = attacksEnabled
        this.totalRounds = totalRounds.coerceIn(1, 5)
        this.serverUrl = serverUrl
        this.round = 1
        this.phase = BancalPhase.LOBBY
        this.timeRemainingSec = ROUND_DURATION_SEC
        this.panicMode = false
        this.rulesPaused = false
        this.roundWinnerId = null
        this.roundWinnerName = null
        this.wobbliestPlayerId = null
        this.events.clear()
        this.milestoneAnnouncedPlayers.clear()

        syncLobbyPlayersInternal(players)
        addEvent("Tous les bâtisseurs sont prêts sur le chantier !", "info")
        onAudioStage(0)
        onStateChanged(true)
    }

    @Synchronized
    fun syncLobbyPlayers(players: List<Player>) {
        if (phase != BancalPhase.LOBBY) {
            val map = players.associateBy { it.id }
            participants.forEach { ip ->
                map[ip.player.id]?.let { latest ->
                    ip.player = latest
                }
            }
            hostId = participants.firstOrNull { !it.player.isBot && it.player.isHost }?.player?.id
                ?: participants.firstOrNull { !it.player.isBot && it.player.connected }?.player?.id
            return
        }
        syncLobbyPlayersInternal(players)
        onStateChanged(true)
    }

    private fun syncLobbyPlayersInternal(players: List<Player>) {
        val active = players.take(8)
        val existingScores = participants.associate { it.player.id to it.score }
        participants.clear()
        active.forEachIndexed { idx, p ->
            participants.add(
                InternalBancalPlayer(
                    player = p,
                    score = existingScores[p.id] ?: 0,
                    rank = idx + 1,
                    nextType = TETROMINO_TYPES[Random.nextInt(TETROMINO_TYPES.size)]
                )
            )
        }
        hostId = participants.firstOrNull { !it.player.isBot && it.player.isHost }?.player?.id
            ?: participants.firstOrNull { !it.player.isBot && it.player.connected }?.player?.id
    }

    @Synchronized
    fun updateConfig(
        mode: String? = null,
        difficulty: String? = null,
        attacksEnabled: Boolean? = null,
        totalRounds: Int? = null
    ) {
        if (mode != null && mode in listOf("race30", "survival")) this.mode = mode
        if (difficulty != null && difficulty in listOf("normal", "unstable")) this.difficulty = difficulty
        if (attacksEnabled != null) this.attacksEnabled = attacksEnabled
        if (totalRounds != null && totalRounds in listOf(1, 3, 5)) this.totalRounds = totalRounds
        onStateChanged(true)
    }

    @Synchronized
    fun syncHost(newHostId: String?) {
        hostId = newHostId
        participants.forEach { it.player = it.player.copy(isHost = (it.player.id == newHostId)) }
        onStateChanged(false)
    }

    @Synchronized
    fun setPlayerConnected(playerId: String, connected: Boolean) {
        val p = participants.find { it.player.id == playerId } ?: return
        p.player = p.player.copy(connected = connected)
        onStateChanged(false)
    }

    @Synchronized
    fun stopGame() {
        cancelJobs()
        participants.clear()
        events.clear()
        phase = BancalPhase.LOBBY
    }

    @Synchronized
    fun handleAction(playerId: String, action: String, isHostOverride: Boolean = false) {
        val isHost = isHostOverride || (playerId == hostId) || (participants.find { it.player.id == playerId }?.player?.isHost == true)
        when (action) {
            "start_round" -> {
                if (isHost && phase == BancalPhase.LOBBY && participants.size >= 2) {
                    startRoundInternal(1)
                }
            }
            "next_round" -> {
                if (isHost && phase == BancalPhase.ROUND_END) {
                    if (round < totalRounds) {
                        startRoundInternal(round + 1)
                    } else {
                        phase = BancalPhase.GAME_OVER
                        assignFinalRanks()
                        onAudioStage(2)
                        onSound("bonus_jingle", 1.0f)
                        onStateChanged(true)
                    }
                }
            }
            "restart" -> {
                if (isHost && (phase == BancalPhase.GAME_OVER || phase == BancalPhase.ROUND_END)) {
                    participants.forEach {
                        it.score = 0
                        it.lastRoundPoints = 0
                    }
                    startRoundInternal(1)
                }
            }
        }
    }

    @Synchronized
    fun handleStatePush(
        playerId: String,
        height: Float,
        lives: Int,
        state: String?,
        nextType: String?,
        blocks: List<BancalBlockDto>?
    ) {
        if (phase != BancalPhase.PLAYING) return
        val p = participants.find { it.player.id == playerId } ?: return
        if (p.player.isBot) return

        val safeHeight = height.coerceIn(0f, 60f)
        val prevLives = p.lives
        val safeLives = lives.coerceIn(0, p.maxLives)
        p.height = safeHeight
        if (safeHeight > p.peakHeight) p.peakHeight = safeHeight
        p.lives = safeLives
        if (!nextType.isNullOrBlank() && nextType in TETROMINO_TYPES) {
            p.nextType = nextType
        }
        if (blocks != null) {
            p.blocks = blocks.take(65)
        }

        val cleanState = when {
            safeLives <= 0 -> "ELIMINATED"
            state == "ELIMINATED" -> "ELIMINATED"
            state == "WON" -> "WON"
            else -> state ?: "BUILDING"
        }
        p.state = cleanState

        if (safeLives < prevLives) {
            onSound("bad_tile", 1.0f)
            events.removeAll { it.kind == "fall" && it.text.startsWith("${p.player.name} ") }
            if (safeLives == 0) {
                addEvent("${p.player.name} a tout fait dégringoler !", "fall")
            } else {
                addEvent("${p.player.name} perd 1 cœur (${safeLives} restant${if (safeLives > 1) "s" else ""}) !", "fall")
            }
        }

        checkMilestonesAndVictory(p)
        maybeThrottledBroadcast()
    }

    @Synchronized
    fun handleAttack(fromId: String, toId: String, rawType: String) {
        if (phase != BancalPhase.PLAYING || !attacksEnabled) return
        val attacker = participants.find { it.player.id == fromId } ?: return
        val target = participants.find { it.player.id == toId } ?: return
        if (attacker.player.id == target.player.id) return
        if (target.state == "ELIMINATED" || target.lives <= 0) return

        val atkType = when (rawType.uppercase()) {
            "VENT", "WIND" -> "WIND"
            "GLISSADE", "ICE" -> "ICE"
            "POIDS LOURD", "POIDS_LOURD", "HEAVY" -> "HEAVY"
            else -> return
        }

        val now = System.currentTimeMillis()
        val durationMs = when (atkType) {
            "WIND" -> 4800L
            "ICE" -> 6000L
            else -> 5000L
        }
        val seq = attackSeq++
        target.activeAttack = atkType
        target.activeAttackSeq = seq
        target.activeAttackUntilMs = now + durationMs

        if (target.player.isBot) {
            applyAttackToBot(target, atkType)
        }

        val msg = when (atkType) {
            "WIND" -> "${attacker.player.name} souffle un vent de folie sur ${target.player.name} !"
            "ICE" -> "${attacker.player.name} verglace la tour ${deName(target.player.name)} !"
            else -> "${attacker.player.name} lâche un poids lourd sur ${target.player.name} !"
        }
        addEvent(msg, "attack")
        onSound(if (atkType == "HEAVY") "dice_land" else "glass_clink", 1.05f)

        val ev = BancalAttackEvent(
            seq = seq,
            fromId = attacker.player.id,
            fromName = attacker.player.name,
            toId = target.player.id,
            toName = target.player.name,
            attackType = atkType
        )
        if (!target.player.isBot) {
            onAttackSent(target.player.id, ev)
        }
        onStateChanged(false)
    }

    private fun applyAttackToBot(bot: InternalBancalPlayer, atkType: String) {
        when (atkType) {
            "WIND" -> {
                // Slightly tilt bot blocks & 25% chance to drop top block
                if (bot.blocks.isNotEmpty() && Random.nextFloat() < 0.30f && bot.lives > 1) {
                    val dropped = bot.blocks.dropLast(1)
                    bot.blocks = dropped
                    bot.height = computeHeightFromBlocks(dropped)
                    bot.lives = (bot.lives - 1).coerceAtLeast(1)
                }
            }
            "ICE" -> {
                bot.botPendingStatuses.add("ice")
                bot.botPendingStatuses.add("ice")
            }
            "HEAVY" -> {
                bot.botPendingStatuses.add("heavy")
            }
        }
    }

    private fun startRoundInternal(roundIdx: Int) {
        cancelJobs()
        round = roundIdx
        phase = BancalPhase.PLAYING
        timeRemainingSec = ROUND_DURATION_SEC
        panicMode = false
        roundWinnerId = null
        roundWinnerName = null
        wobbliestPlayerId = null
        milestoneAnnouncedPlayers.clear()
        events.clear()

        val now = System.currentTimeMillis()
        roundStartAtMs = now
        lastTickAtMs = now
        roundElapsedPauseAccumMs = 0L

        participants.forEachIndexed { idx, ip ->
            ip.height = 0f
            ip.peakHeight = 0f
            ip.lives = ip.maxLives
            ip.state = "BUILDING"
            ip.lastRoundPoints = 0
            ip.activeAttack = null
            ip.activeAttackUntilMs = 0L
            ip.blocks = emptyList()
            ip.nextType = TETROMINO_TYPES[(idx + Random.nextInt(TETROMINO_TYPES.size)) % TETROMINO_TYPES.size]
            ip.botNextDropAtMs = now + 750L + idx * 680L
            ip.botNextAttackAtMs = now + 8500L + Random.nextLong(5500L)
            ip.botStackCols = IntArray(4) { 0 }
            ip.botPendingStatuses.clear()
            ip.botFallingType = ip.nextType
            ip.botFallingX = 0f
            ip.botFallingY = -280f
            ip.botFallingStatus = "normal"
            ip.botFallingAngle = 0f
        }

        val modeTitle = if (mode == "race30") "Course aux 30m" else "Mode Survie"
        addEvent("Manche $round/$totalRounds — $modeTitle : c'est parti !", "info")
        onAudioStage(1)
        onSound("all_validated", 1.0f)
        onStateChanged(true)

        startGameLoop()
    }

    private fun startGameLoop() {
        tickJob = scope.launch {
            while (isActive && phase == BancalPhase.PLAYING) {
                delay(120L)
                tickStep()
            }
        }
    }

    @Synchronized
    private fun tickStep() {
        if (phase != BancalPhase.PLAYING) return
        val now = System.currentTimeMillis()
        if (rulesPaused) {
            roundElapsedPauseAccumMs += (now - lastTickAtMs).coerceAtLeast(0L)
            lastTickAtMs = now
            return
        }
        lastTickAtMs = now

        val elapsedSec = ((now - roundStartAtMs - roundElapsedPauseAccumMs).coerceAtLeast(0L) / 1000L).toInt()
        val newRemaining = (ROUND_DURATION_SEC - elapsedSec).coerceAtLeast(0)
        val timerChanged = newRemaining != timeRemainingSec
        timeRemainingSec = newRemaining

        // Clear expired attacks
        participants.forEach { ip ->
            if (ip.activeAttack != null && now >= ip.activeAttackUntilMs) {
                ip.activeAttack = null
            }
        }

        // Step lightweight bots
        var anyBotUpdated = false
        participants.filter { it.player.isBot && it.state != "ELIMINATED" && it.lives > 0 }.forEach { bot ->
            if (stepBot(bot, now)) {
                anyBotUpdated = true
            }
        }

        // Check panic threshold (any player >= 22m OR remaining <= 20s)
        val reached22 = participants.any { it.state != "ELIMINATED" && it.height >= 22f }
        if (!panicMode && (reached22 || timeRemainingSec <= 20)) {
            panicMode = true
            onAudioStage(2)
            addEvent(
                if (reached22) "Alerte sommet : un joueur dépasse 22m !" else "Plus que 20 secondes ! Accélération !",
                "leader"
            )
        }

        if (timeRemainingSec <= 0) {
            finishRoundInternal(reasonWinnerId = null)
            return
        }

        // Check if everyone eliminated or only 1 survivor left (when 2+ players)
        val alive = participants.filter { it.state != "ELIMINATED" && it.lives > 0 }
        if (participants.size >= 2 && alive.size <= 1) {
            finishRoundInternal(reasonWinnerId = alive.firstOrNull()?.player?.id)
            return
        }

        if (timerChanged || anyBotUpdated || now - lastBroadcastMs >= 160L) {
            lastBroadcastMs = now
            onStateChanged(false)
        }
    }

    private fun tetrominoCells(type: String): List<Pair<Float, Float>> = when (type) {
        "I" -> listOf(-1.5f to 0f, -0.5f to 0f, 0.5f to 0f, 1.5f to 0f)
        "O" -> listOf(-0.5f to -0.5f, 0.5f to -0.5f, -0.5f to 0.5f, 0.5f to 0.5f)
        "T" -> listOf(-1f to -0.25f, 0f to -0.25f, 1f to -0.25f, 0f to 0.75f)
        "L" -> listOf(-0.25f to -1.25f, -0.25f to -0.25f, -0.25f to 0.75f, 0.75f to 0.75f)
        "J" -> listOf(0.25f to -1.25f, 0.25f to -0.25f, 0.25f to 0.75f, -0.75f to 0.75f)
        "S" -> listOf(0f to -0.5f, 1f to -0.5f, -1f to 0.5f, 0f to 0.5f)
        else -> listOf(-1f to -0.5f, 0f to -0.5f, 0f to 0.5f, 1f to 0.5f) // Z
    }

    private fun tetrominoMetrics(type: String): Triple<Float, Float, Float> {
        // Returns (halfWidth, topExtentFromCenter, bottomExtentFromCenter)
        return when (type) {
            "I" -> Triple(48f, 12f, 12f)
            "O" -> Triple(24f, 24f, 24f)
            "T" -> Triple(36f, 18f, 30f)
            "L", "J" -> Triple(24f, 42f, 30f)
            else -> Triple(36f, 24f, 24f) // S, Z
        }
    }

    private fun computeBotDropY(stack: List<BancalBlockDto>, laneX: Float, fallingType: String, angleRad: Float): Float {
        val cells = tetrominoCells(fallingType)
        val cF = kotlin.math.cos(angleRad.toDouble()).toFloat()
        val sF = kotlin.math.sin(angleRad.toDouble()).toFloat()
        val fWorldRel = cells.map { (cx, cy) ->
            ((cx * cF - cy * sF) * CELL) to ((cx * sF + cy * cF) * CELL)
        }
        // Baseline: lowest cell bottom must rest on platform surface y = 0
        var targetCenterY = -(fWorldRel.maxOf { it.second } + CELL * 0.5f)

        for (b in stack) {
            val cB = kotlin.math.cos(b.angle.toDouble()).toFloat()
            val sB = kotlin.math.sin(b.angle.toDouble()).toFloat()
            val bCells = tetrominoCells(b.type)
            for ((bxRel, byRel) in bCells) {
                val wxB = b.x + (bxRel * cB - byRel * sB) * CELL
                val wyBTop = b.y + (bxRel * sB + byRel * cB) * CELL - CELL * 0.5f
                for ((fxRel, fyRel) in fWorldRel) {
                    val wxF = laneX + fxRel
                    if (kotlin.math.abs(wxF - wxB) < CELL * 0.92f) {
                        val candidateCenterY = wyBTop - (fyRel + CELL * 0.5f)
                        if (candidateCenterY < targetCenterY) {
                            targetCenterY = candidateCenterY
                        }
                    }
                }
            }
        }
        return targetCenterY
    }

    private fun stepBot(bot: InternalBancalPlayer, now: Long): Boolean {
        var changed = false
        val underWind = bot.activeAttack == "WIND"
        val swayOffset = if (underWind) (sin(now / 190.0) * 0.04f).toFloat() else 0f

        if (bot.botNextDropAtMs > now) {
            val totalWait = 2300f
            val frac = (1f - ((bot.botNextDropAtMs - now).toFloat() / totalWait)).coerceIn(0f, 1f)
            val topY = -(bot.height * UNITS_PER_METER)
            bot.botFallingY = (topY - 170f) + frac * 135f
            if (underWind) {
                bot.botFallingX = (bot.botFallingX + (sin(now / 240.0) * 1.8f).toFloat()).coerceIn(-56f, 56f)
            }
            changed = true
        } else {
            val stack = bot.blocks.filter { !it.status.startsWith("falling") }.toMutableList()
            val (halfW, _, _) = tetrominoMetrics(bot.botFallingType)

            val placedStatus = if (bot.botPendingStatuses.isNotEmpty()) {
                bot.botPendingStatuses.removeAt(0)
            } else {
                "normal"
            }
            val jitterAmp = if (underWind || placedStatus == "ice" || difficulty == "unstable") 0.14f else 0.06f
            val finalAngle = ((Random.nextFloat() - 0.5f) * jitterAmp) + swayOffset

            // Evaluate candidate lanes using exact cell-to-cell contact geometry so blocks NEVER levitate!
            val candidateLanes = listOf(-48f, -24f, 0f, 24f, 48f).shuffled()
            var bestLane = 0f
            var bestY = 0f
            var bestScore = Float.NEGATIVE_INFINITY
            for (cand in candidateLanes) {
                val safeX = cand.coerceIn(-(88f - halfW), 88f - halfW)
                val dropY = computeBotDropY(stack, safeX, bot.botFallingType, finalAngle)
                // Prefer flatter/lower support (larger dropY) so towers build up solidly without giant air steps
                val score = dropY + Random.nextFloat() * 18f
                if (score > bestScore) {
                    bestScore = score
                    bestLane = safeX
                    bestY = dropY
                }
            }

            stack.add(
                BancalBlockDto(
                    type = bot.botFallingType,
                    x = bestLane,
                    y = bestY,
                    angle = finalAngle,
                    status = placedStatus
                )
            )

            // Occasional realistic slip of the topmost block if unstable or on ice
            if ((placedStatus == "ice" || difficulty == "unstable") && stack.size > 4 && Random.nextFloat() < 0.13f) {
                stack.removeAt(stack.lastIndex)
                bot.lives = (bot.lives - 1).coerceAtLeast(0)
                events.removeAll { it.kind == "fall" && it.text.startsWith("${bot.player.name} ") }
                if (bot.lives <= 0) {
                    bot.state = "ELIMINATED"
                    addEvent("${bot.player.name} a tout fait dégringoler !", "fall")
                } else {
                    addEvent("${bot.player.name} a fait glisser un bloc !", "fall")
                }
            }

            bot.blocks = stack.takeLast(55)
            bot.height = computeHeightFromBlocks(bot.blocks)
            if (bot.height > bot.peakHeight) bot.peakHeight = bot.height

            bot.botFallingType = bot.nextType
            bot.nextType = TETROMINO_TYPES[Random.nextInt(TETROMINO_TYPES.size)]
            bot.botFallingX = (Random.nextFloat() - 0.5f) * 60f
            bot.botFallingY = -(bot.height * UNITS_PER_METER) - 175f
            bot.botFallingStatus = if (bot.botPendingStatuses.isNotEmpty()) bot.botPendingStatuses.first() else "normal"
            bot.botFallingAngle = 0f

            val baseDelay = if (mode == "race30") Random.nextLong(1750L, 3300L) else Random.nextLong(1900L, 3500L)
            bot.botNextDropAtMs = now + baseDelay
            changed = true

            checkMilestonesAndVictory(bot)
        }

        if (attacksEnabled && now >= bot.botNextAttackAtMs && bot.state != "ELIMINATED") {
            bot.botNextAttackAtMs = now + Random.nextLong(12000L, 20000L)
            val targets = participants.filter { it.player.id != bot.player.id && it.state != "ELIMINATED" && it.lives > 0 }
            val leader = targets.maxByOrNull { it.height }
            val chosen = if (leader != null && Random.nextFloat() < 0.7f) leader else targets.randomOrNull()
            if (chosen != null) {
                val atk = listOf("WIND", "ICE", "HEAVY").random()
                handleAttack(bot.player.id, chosen.player.id, atk)
            }
        }

        return changed
    }

    @Synchronized
    fun advanceRoundForTest() {
        if (phase == BancalPhase.PLAYING) {
            finishRoundInternal(reasonWinnerId = null)
        } else if (phase == BancalPhase.ROUND_END) {
            if (round < totalRounds) {
                startRoundInternal(round + 1)
            } else {
                phase = BancalPhase.GAME_OVER
                assignFinalRanks()
                onAudioStage(2)
                onSound("bonus_jingle", 1.0f)
                onStateChanged(true)
            }
        }
    }

    private fun computeHeightFromBlocks(blocks: List<BancalBlockDto>): Float {
        if (blocks.isEmpty()) return 0f
        val highestY = blocks.filter { !it.status.startsWith("falling") }.minOfOrNull { b ->
            val (hw, topExt, _) = tetrominoMetrics(b.type)
            val s = kotlin.math.abs(sin(b.angle.toDouble())).toFloat()
            val c = kotlin.math.abs(kotlin.math.cos(b.angle.toDouble())).toFloat()
            b.y - (hw * s + topExt * c)
        } ?: 0f
        val pxUp = (-highestY).coerceAtLeast(0f)
        return ((pxUp / UNITS_PER_METER) * 10f).roundToInt() / 10f
    }

    private fun checkMilestonesAndVictory(p: InternalBancalPlayer) {
        if (phase != BancalPhase.PLAYING) return
        if (p.height >= 28f && p.state != "ELIMINATED" && milestoneAnnouncedPlayers.add("${p.player.id}_28")) {
            addEvent("${p.player.name} est à ${max(1, (30f - p.height).roundToInt())}m de la victoire !", "leader")
        }
        if (mode == "race30" && p.height >= TARGET_METERS.toFloat() && p.state != "ELIMINATED") {
            p.height = max(p.height, TARGET_METERS.toFloat())
            p.state = "WON"
            finishRoundInternal(reasonWinnerId = p.player.id)
        }
    }

    private fun finishRoundInternal(reasonWinnerId: String?) {
        if (phase != BancalPhase.PLAYING) return
        cancelJobs()
        phase = BancalPhase.ROUND_END

        // Rank players: forced winner first; in race30 height leads before alive status, whereas survival favors survivors first
        val sorted = if (mode == "survival") {
            participants.sortedWith(
                compareByDescending<InternalBancalPlayer> { it.player.id == reasonWinnerId }
                    .thenByDescending { it.state != "ELIMINATED" && it.lives > 0 }
                    .thenByDescending { it.height }
                    .thenByDescending { it.peakHeight }
                    .thenByDescending { it.lives }
            )
        } else {
            participants.sortedWith(
                compareByDescending<InternalBancalPlayer> { it.player.id == reasonWinnerId }
                    .thenByDescending { it.height }
                    .thenByDescending { it.state != "ELIMINATED" && it.lives > 0 }
                    .thenByDescending { it.peakHeight }
                    .thenByDescending { it.lives }
            )
        }

        val pointsTable = listOf(100, 60, 40, 20, 10, 5, 5, 5)
        val compRanks = IntArray(sorted.size) { 1 }
        for (idx in 1 until sorted.size) {
            val prev = sorted[idx - 1]
            val ip = sorted[idx]
            val prevForcedWin = prev.player.id == reasonWinnerId
            val curForcedWin = ip.player.id == reasonWinnerId
            val sameAlive = (prev.state != "ELIMINATED" && prev.lives > 0) == (ip.state != "ELIMINATED" && ip.lives > 0)
            val tied = !prevForcedWin && !curForcedWin &&
                sameAlive &&
                kotlin.math.abs(prev.height - ip.height) < 0.05f
            compRanks[idx] = if (tied) compRanks[idx - 1] else (idx + 1)
        }
        var i = 0
        while (i < sorted.size) {
            var j = i + 1
            while (j < sorted.size && compRanks[j] == compRanks[i]) j++
            val sumPts = (i until j).sumOf { pointsTable.getOrElse(it) { 5 } }
            val splitPts = sumPts / (j - i)
            for (k in i until j) {
                sorted[k].rank = compRanks[i]
                sorted[k].lastRoundPoints = splitPts
                sorted[k].score += splitPts
            }
            i = j
        }

        val winner = sorted.firstOrNull()
        roundWinnerId = winner?.player?.id
        roundWinnerName = winner?.player?.name
        val wobbleCandidates = sorted.filter { it.player.id != roundWinnerId }
            .filter { it.blocks.any { b -> !b.status.startsWith("falling") } || it.lives < it.maxLives }
        wobbliestPlayerId = if (wobbleCandidates.isNotEmpty()) {
            wobbleCandidates.maxByOrNull { ip ->
                val settled = ip.blocks.filter { !it.status.startsWith("falling") }
                val maxTilt = settled.maxOfOrNull { kotlin.math.abs(it.angle) } ?: 0f
                val maxOffCenter = settled.maxOfOrNull { kotlin.math.abs(it.x) / 90f } ?: 0f
                maxTilt * 3.0f + maxOffCenter * 0.6f + (ip.maxLives - ip.lives) * 0.15f
            }?.player?.id
        } else null

        addEvent("${winner?.player?.name ?: "Joueur"} remporte la manche $round !", "win")
        onAudioStage(2)
        onSound("bonus_jingle", 1.0f)
        onStateChanged(true)
    }

    private fun assignFinalRanks() {
        val sortedByScore = participants.sortedWith(
            compareByDescending<InternalBancalPlayer> { it.score }
                .thenBy { it.rank }
                .thenByDescending { it.height }
        )
        var compRank = 1
        sortedByScore.forEachIndexed { idx, ip ->
            if (idx > 0 && ip.score != sortedByScore[idx - 1].score) {
                compRank = idx + 1
            }
            ip.rank = compRank
        }
        val finalWinnerId = sortedByScore.firstOrNull()?.player?.id
        if (wobbliestPlayerId == finalWinnerId) {
            wobbliestPlayerId = sortedByScore.firstOrNull { it.player.id != finalWinnerId }?.player?.id
        }
    }

    private fun deName(name: String): String {
        val trimmed = name.trim()
        val first = trimmed.firstOrNull()?.uppercaseChar()
        return if (first != null && first in "AEIOUYHÀÂÉÈÊÎÔÛ") "d'$trimmed" else "de $trimmed"
    }

    private fun maybeThrottledBroadcast() {
        val now = System.currentTimeMillis()
        if (now - lastBroadcastMs >= 65L) { // ~15 Hz cap
            lastBroadcastMs = now
            onStateChanged(false)
        }
    }

    private fun addEvent(text: String, kind: String) {
        events.add(0, BancalEventItem(id = eventSeq++, text = text, kind = kind))
        while (events.size > 6) {
            events.removeAt(events.lastIndex)
        }
    }

    private fun cancelJobs() {
        tickJob?.cancel()
        tickJob = null
    }

    @Synchronized
    fun seedDemoShowcase(targetPhase: String) {
        val now = System.currentTimeMillis()
        when (targetPhase.lowercase()) {
            "lobby" -> {
                openLobby(
                    players = participants.map { it.player },
                    mode = mode,
                    difficulty = difficulty,
                    attacksEnabled = attacksEnabled,
                    totalRounds = totalRounds,
                    serverUrl = serverUrl
                )
            }
            "playing", "panic" -> {
                startRoundInternal(1)
                val demoHeights = listOf(18.0f, 21.0f, 14.0f, 28.0f, 16.0f, 11.0f, 19.0f, 13.0f)
                val demoTypes = TETROMINO_TYPES
                participants.forEachIndexed { idx, ip ->
                    val h = demoHeights.getOrElse(idx) { 12f + idx * 2f }
                    ip.height = h
                    ip.peakHeight = h
                    val blockCount = (h / 2.2f).roundToInt().coerceIn(3, 15)
                    val built = mutableListOf<BancalBlockDto>()
                    for (b in 0 until blockCount) {
                        val rowY = -(b * 26f + 22f)
                        val lane = ((b % 3) - 1) * 32f
                        val st = when {
                            idx == 2 && b >= blockCount - 3 -> "ice"
                            idx == 1 && b == blockCount - 1 -> "normal"
                            else -> "normal"
                        }
                        built.add(
                            BancalBlockDto(
                                type = demoTypes[(b + idx) % demoTypes.size],
                                x = lane,
                                y = rowY,
                                angle = if (idx == 1) 0.08f * ((b % 2) * 2 - 1) else 0.02f * ((b % 3) - 1),
                                status = st
                            )
                        )
                    }
                    // Add falling piece on crane
                    built.add(
                        BancalBlockDto(
                            type = demoTypes[(idx + 3) % demoTypes.size],
                            x = 10f,
                            y = -(blockCount * 26f + 96f),
                            angle = 0f,
                            status = "falling"
                        )
                    )
                    ip.blocks = built
                    if (idx == 1) {
                        ip.activeAttack = "WIND"
                        ip.activeAttackUntilMs = now + 15000L
                    } else if (idx == 2) {
                        ip.activeAttack = "ICE"
                        ip.activeAttackUntilMs = now + 15000L
                    }
                }
                if (targetPhase.lowercase() == "panic") {
                    panicMode = true
                    timeRemainingSec = 16
                    onAudioStage(2)
                }
                addEvent("Léa est à 2m de la victoire ! • Chloé tangue au vent !", "leader")
                onStateChanged(true)
            }
            "round_end", "game_over" -> {
                val isFinal = targetPhase.lowercase() == "game_over"
                cancelJobs()
                val demoHeights = listOf(18.0f, 21.0f, 14.0f, 28.0f, 16.0f, 11.0f, 19.0f, 13.0f)
                val demoTypes = TETROMINO_TYPES
                participants.forEachIndexed { idx, ip ->
                    val h = demoHeights.getOrElse(idx) { 12f + idx * 2f }
                    ip.height = h
                    ip.peakHeight = h
                    ip.lives = 3
                    ip.state = "BUILDING"
                    ip.activeAttack = null
                    val blockCount = (h / 2.2f).roundToInt().coerceIn(3, 15)
                    val built = mutableListOf<BancalBlockDto>()
                    for (b in 0 until blockCount) {
                        val rowY = -(b * 26f + 22f)
                        val lane = ((b % 3) - 1) * 30f
                        built.add(
                            BancalBlockDto(
                                type = demoTypes[(b + idx) % demoTypes.size],
                                x = lane,
                                y = rowY,
                                angle = if (idx == 5) 0.12f * ((b % 2) * 2 - 1) else 0.03f * ((b % 3) - 1),
                                status = "normal"
                            )
                        )
                    }
                    ip.blocks = built
                }
                val sorted = participants.sortedByDescending { it.height }
                val pointsTable = listOf(100, 60, 40, 20, 10, 5, 5, 5)
                val mult = if (isFinal) 2 else 1
                sorted.forEachIndexed { idx, ip ->
                    val pts = pointsTable.getOrElse(idx) { 5 }
                    ip.rank = idx + 1
                    ip.lastRoundPoints = pts
                    ip.score = pts * mult
                }
                round = if (isFinal) totalRounds else 1
                timeRemainingSec = 0
                roundWinnerId = sorted.firstOrNull()?.player?.id
                roundWinnerName = sorted.firstOrNull()?.player?.name
                wobbliestPlayerId = if (sorted.size >= 2) sorted.lastOrNull()?.player?.id else null
                phase = if (isFinal) BancalPhase.GAME_OVER else BancalPhase.ROUND_END
                addEvent(
                    if (isFinal) "${roundWinnerName ?: "Joueur"} remporte le grand podium !"
                    else "${roundWinnerName ?: "Joueur"} remporte la manche $round !",
                    "win"
                )
                onAudioStage(2)
                onStateChanged(true)
            }
        }
    }

    @Synchronized
    fun getStateFor(viewerPlayerId: String?, includeSelfies: Boolean = true): BancalStatePayload {
        val sortedByHeight = participants.sortedByDescending { it.height }
        val leaderId = if (phase == BancalPhase.PLAYING) {
            participants.filter { it.state != "ELIMINATED" }.maxByOrNull { it.height }?.player?.id
        } else {
            participants.maxByOrNull { it.score }?.player?.id
        }

        val playerViews = participants.map { ip ->
            val currentBlocks = if (ip.player.isBot && phase == BancalPhase.PLAYING) {
                ip.blocks + BancalBlockDto(
                    type = ip.botFallingType,
                    x = ip.botFallingX,
                    y = ip.botFallingY,
                    angle = ip.botFallingAngle,
                    status = "falling"
                )
            } else {
                ip.blocks
            }
            val rankInPlay = if (phase == BancalPhase.PLAYING) {
                (sortedByHeight.indexOfFirst { it.player.id == ip.player.id } + 1).coerceAtLeast(1)
            } else ip.rank

            BancalPlayerView(
                id = ip.player.id,
                name = ip.player.name,
                colorHex = ip.player.color.toCssHex(),
                avatar = ip.player.avatar,
                selfieBase64 = if (includeSelfies) ip.player.selfieBase64 else null,
                isHost = ip.player.isHost,
                isBot = ip.player.isBot,
                connected = ip.player.connected,
                height = ip.height,
                peakHeight = ip.peakHeight,
                lives = ip.lives,
                maxLives = ip.maxLives,
                state = ip.state,
                score = ip.score,
                lastRoundPoints = ip.lastRoundPoints,
                rank = rankInPlay,
                activeAttack = ip.activeAttack,
                activeAttackSeq = ip.activeAttackSeq,
                nextType = ip.nextType,
                blocks = currentBlocks
            )
        }

        return BancalStatePayload(
            phase = phase,
            mode = mode,
            difficulty = difficulty,
            attacksEnabled = attacksEnabled,
            round = round,
            totalRounds = totalRounds,
            targetMeters = TARGET_METERS,
            timeRemainingSec = timeRemainingSec,
            roundDurationSec = ROUND_DURATION_SEC,
            panicMode = panicMode,
            roundWinnerId = roundWinnerId,
            roundWinnerName = roundWinnerName,
            wobbliestPlayerId = wobbliestPlayerId,
            hostId = hostId,
            serverUrl = serverUrl,
            leaderId = leaderId,
            players = playerViews,
            events = events.toList(),
            yourPlayerId = viewerPlayerId
        )
    }
}
