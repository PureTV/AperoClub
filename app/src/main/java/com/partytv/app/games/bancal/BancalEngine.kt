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
            "ICE" -> "${attacker.player.name} savonne la tour de ${target.player.name} !"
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
            ip.botNextDropAtMs = now + 1100L + idx * 350L
            ip.botNextAttackAtMs = now + 9000L + Random.nextLong(5000L)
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

    private fun stepBot(bot: InternalBancalPlayer, now: Long): Boolean {
        var changed = false
        val underWind = bot.activeAttack == "WIND"
        val swayOffset = if (underWind) (sin(now / 190.0) * 0.085f).toFloat() else 0f

        // Update falling piece animation position
        if (bot.botNextDropAtMs > now) {
            val totalWait = 2300f
            val frac = (1f - ((bot.botNextDropAtMs - now).toFloat() / totalWait)).coerceIn(0f, 1f)
            val topY = -(bot.height * UNITS_PER_METER)
            bot.botFallingY = (topY - 190f) + frac * 150f
            if (underWind) {
                bot.botFallingX = (bot.botFallingX + (sin(now / 240.0) * 2.5f).toFloat()).coerceIn(-75f, 75f)
            }
            changed = true
        } else {
            // Place the falling block onto the stack
            val stack = bot.blocks.filter { it.status != "falling" }.toMutableList()
            val maxStackY = stack.minOfOrNull { it.y } ?: 0f // negative Y goes up
            val slot = Random.nextInt(4)
            val laneX = when (slot) {
                0 -> -54f
                1 -> -18f
                2 -> 18f
                else -> 54f
            } + Random.nextFloat() * 12f - 6f

            val placedStatus = if (bot.botPendingStatuses.isNotEmpty()) {
                bot.botPendingStatuses.removeAt(0)
            } else {
                "normal"
            }

            // Compute realistic Y near top of stack
            val blockRows = when (bot.botFallingType) {
                "I" -> if (Random.nextBoolean()) 1 else 2
                "O" -> 2
                else -> 2
            }
            val stepH = blockRows * CELL * 0.85f
            val newY = (maxStackY - stepH * 0.72f).coerceAtMost(-CELL * 0.7f)
            val jitterAngle = ((Random.nextFloat() - 0.5f) * (if (difficulty == "unstable" || placedStatus == "ice") 0.22f else 0.09f))

            stack.add(
                BancalBlockDto(
                    type = bot.botFallingType,
                    x = laneX.coerceIn(-78f, 78f),
                    y = newY,
                    angle = jitterAngle + swayOffset,
                    status = placedStatus
                )
            )

            // Occasional realistic slip if unstable or on ice
            if ((placedStatus == "ice" || difficulty == "unstable") && stack.size > 4 && Random.nextFloat() < 0.14f) {
                stack.removeAt(stack.lastIndex)
                bot.lives = (bot.lives - 1).coerceAtLeast(0)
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

            // Prepare next piece
            bot.botFallingType = bot.nextType
            bot.nextType = TETROMINO_TYPES[Random.nextInt(TETROMINO_TYPES.size)]
            bot.botFallingX = (Random.nextFloat() - 0.5f) * 90f
            bot.botFallingY = -(bot.height * UNITS_PER_METER) - 180f
            bot.botFallingStatus = if (bot.botPendingStatuses.isNotEmpty()) bot.botPendingStatuses.first() else "normal"
            bot.botFallingAngle = 0f

            val baseDelay = if (mode == "race30") Random.nextLong(2100L, 3000L) else Random.nextLong(2300L, 3200L)
            bot.botNextDropAtMs = now + baseDelay
            changed = true

            checkMilestonesAndVictory(bot)
        }

        // Bot occasionally fires an attack if enabled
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

    private fun computeHeightFromBlocks(blocks: List<BancalBlockDto>): Float {
        if (blocks.isEmpty()) return 0f
        val highestY = blocks.filter { it.status != "falling" }.minOfOrNull { it.y - CELL * 0.6f } ?: 0f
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

        // Rank players: forced winner first, then alive over eliminated, then height desc, then peakHeight desc, then lives desc
        val sorted = participants.sortedWith(
            compareByDescending<InternalBancalPlayer> { it.player.id == reasonWinnerId }
                .thenByDescending { it.state != "ELIMINATED" && it.lives > 0 }
                .thenByDescending { it.height }
                .thenByDescending { it.peakHeight }
                .thenByDescending { it.lives }
        )

        val pointsTable = listOf(100, 60, 40, 20, 10, 5, 5, 5)
        sorted.forEachIndexed { idx, ip ->
            val pts = pointsTable.getOrElse(idx) { 5 }
            ip.rank = idx + 1
            ip.lastRoundPoints = pts
            ip.score += pts
        }

        val winner = sorted.firstOrNull()
        val last = sorted.lastOrNull()
        roundWinnerId = winner?.player?.id
        roundWinnerName = winner?.player?.name
        wobbliestPlayerId = if (sorted.size >= 2) last?.player?.id else null

        addEvent("${winner?.player?.name ?: "Joueur"} remporte la manche $round !", "win")
        onAudioStage(2)
        onSound("bonus_jingle", 1.0f)
        onStateChanged(true)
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
            "round_end" -> {
                seedDemoShowcase("playing")
                finishRoundInternal(participants.maxByOrNull { it.height }?.player?.id)
            }
            "game_over" -> {
                seedDemoShowcase("round_end")
                round = totalRounds
                phase = BancalPhase.GAME_OVER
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
