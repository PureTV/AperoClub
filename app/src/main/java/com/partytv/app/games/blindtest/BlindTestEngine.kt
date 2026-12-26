package com.partytv.app.games.blindtest

import com.partytv.app.core.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

interface BlindTestAudioPort {
    fun preloadBlindTestTrack(url: String)
    fun playBlindTestTrack(url: String, onPrepared: () -> Unit, onError: (String) -> Unit)
    fun pauseBlindTestTrack()
    fun resumeBlindTestTrack()
    fun stopBlindTestTrack()
}

class BlindTestEngine(
    private val scope: CoroutineScope,
    private val audioManager: BlindTestAudioPort,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit
) {
    private val deezerClient = DeezerApiClient()

    internal var fetchTracksOverride: (suspend (String, Int, BlindTestDifficulty, List<Long>) -> Result<DeezerFetchResult>)? = null
    internal var relatedArtistsOverride: (suspend (Long) -> List<Pair<Long, String>>)? = null
    internal var roundIntroDelayMs: Long = 2000L
    internal var roundRevealDelayMs: Long = 5000L
    internal var audioWaitTimeoutMs: Int = 4500
    internal var roundTickMs: Long = 500L

    private data class PlayerRuntime(
        var player: Player,
        var score: Int = 0,
        var roundDelta: Int = 0,
        var streak: Int = 0,
        var answered: Boolean = false,
        var answeredCorrect: Boolean = false,
        var lockedOut: Boolean = false,
        var buzzed: Boolean = false,
        var selectedOptionId: String? = null,
        var typingFeedback: String? = null,
        var typingMessage: String? = null
    )

    private data class PlannedRound(
        val track: BlindTestTrack,
        val roundType: BlindTestRoundType,
        val target: BlindTestQuestionTarget,
        var qcmOptions: List<BlindTestQcmOption>,
        var correctOptionId: String?
    )

    private var gameJob: Job? = null
    private var playersRuntime = mutableListOf<PlayerRuntime>()
    private var plannedRounds = listOf<PlannedRound>()
    private var distractorPool = listOf<BlindTestTrack>()
    private var config = BlindTestConfig()
    private var themeLabel = "ANNÉES 90"

    @Volatile private var phase: BlindTestPhase = BlindTestPhase.LOADING
    @Volatile private var currentRoundIndex = 0
    @Volatile private var remainingMs = 0L
    @Volatile private var totalMs = 15_000L
    @Volatile private var isAudioPlaying = false
    @Volatile private var buzzedPlayerId: String? = null
    @Volatile private var roundWinnerName: String? = null
    @Volatile private var roundWinnerDelta: Int = 0
    @Volatile private var correctCountThisRound = 0
    @Volatile private var errorMessage: String? = null
    @Volatile private var aperoGage: String? = null
    @Volatile private var roundEndedEarly = false
    @Volatile private var currentArbitratorId: String? = null
    private var buzzerRoundCounter = 0

    private val aperoGages = listOf(
        "Le dernier du classement distribue 2 gorgées… à lui-même !",
        "Les perdants trinquent à la santé du DJ de la soirée !",
        "Le dernier chante le refrain du dernier morceau pendant 10 secondes !",
        "Tournée générale : tout le monde prend 1 gorgée sauf le Champion !"
    )

    fun enterSetup(lobbyPlayers: List<Player>, initialConfig: BlindTestConfig) {
        stopGame()
        config = initialConfig
        val (label, _, _) = BlindTestThemes.resolve(initialConfig.themeId, initialConfig.customQuery)
        themeLabel = label
        playersRuntime = lobbyPlayers.map { PlayerRuntime(player = it) }.toMutableList()
        phase = BlindTestPhase.SETUP
        currentRoundIndex = 0
        errorMessage = null
        aperoGage = null
        onStateChanged()
    }

    @Synchronized
    fun updateConfig(
        playerId: String,
        themeId: String? = null,
        customQuery: String? = null,
        roundCount: Int? = null,
        difficulty: String? = null,
        clipSeconds: Int? = null,
        mode: String? = null,
        aperoMode: Boolean? = null
    ) {
        if (!isHost(playerId) || phase != BlindTestPhase.SETUP) return
        config = config.copy(
            themeId = themeId ?: config.themeId,
            customQuery = customQuery ?: config.customQuery,
            roundCount = roundCount ?: config.roundCount,
            difficulty = difficulty?.let { BlindTestDifficulty.fromId(it) } ?: config.difficulty,
            clipSeconds = clipSeconds ?: config.clipSeconds,
            mode = mode?.let { BlindTestMode.fromId(it) } ?: config.mode,
            aperoMode = aperoMode ?: config.aperoMode
        )
        val (label, _, _) = BlindTestThemes.resolve(config.themeId, config.customQuery)
        themeLabel = label
        onStateChanged()
    }

    fun syncHost(hostId: String?) {
        if (playersRuntime.isEmpty()) return
        playersRuntime.forEach { it.player = it.player.copy(isHost = (it.player.id == hostId)) }
        onStateChanged()
    }

    fun launchFromSetup(playerId: String) {
        if (!isHost(playerId) || phase != BlindTestPhase.SETUP) return
        startGame(playersRuntime.map { it.player }, config)
    }

    fun returnToSetup(playerId: String) {
        if (!isHost(playerId)) return
        enterSetup(playersRuntime.map { it.player }, config)
    }

    fun startGame(
        lobbyPlayers: List<Player>,
        cfg: BlindTestConfig,
        demoForceMode: String? = null
    ) {
        stopGame()
        config = cfg
        buzzerRoundCounter = 0
        currentArbitratorId = null
        val (label, query, curatedIds) = BlindTestThemes.resolve(cfg.themeId, cfg.customQuery)
        themeLabel = label
        playersRuntime = lobbyPlayers.map { PlayerRuntime(player = it) }.toMutableList()
        phase = BlindTestPhase.LOADING
        currentRoundIndex = 0
        errorMessage = null
        aperoGage = null
        onStateChanged()

        gameJob = scope.launch {
            val fetchRes = fetchTracksOverride?.invoke(query, cfg.roundCount, cfg.difficulty, curatedIds)
                ?: deezerClient.fetchTracks(query, cfg.roundCount, cfg.difficulty, curatedIds)
            if (fetchRes.isFailure) {
                phase = BlindTestPhase.ERROR
                errorMessage = fetchRes.exceptionOrNull()?.message
                    ?: "Impossible de charger la playlist Deezer."
                onStateChanged()
                return@launch
            }

            val data = fetchRes.getOrThrow()
            distractorPool = data.distractorPool
            plannedRounds = buildPlannedRounds(data.roundTracks, cfg, demoForceMode)
            if (plannedRounds.isEmpty()) {
                phase = BlindTestPhase.ERROR
                errorMessage = "Aucun extrait audio disponible pour ce thème."
                onStateChanged()
                return@launch
            }

            // Preload first track immediately
            audioManager.preloadBlindTestTrack(plannedRounds.first().track.previewUrl)

            for (idx in plannedRounds.indices) {
                currentRoundIndex = idx
                runSingleRound(plannedRounds[idx], idx)
            }

            finishGame()
        }
    }

    private fun buildPlannedRounds(
        tracks: List<BlindTestTrack>,
        cfg: BlindTestConfig,
        demoForceMode: String?
    ): List<PlannedRound> {
        val total = tracks.size
        return tracks.mapIndexed { idx, track ->
            val rType = when {
                demoForceMode == "qcm" -> BlindTestRoundType.QCM
                demoForceMode == "typing" -> BlindTestRoundType.TYPING
                demoForceMode == "buzzer" -> BlindTestRoundType.BUZZER
                cfg.mode == BlindTestMode.QCM -> BlindTestRoundType.QCM
                cfg.mode == BlindTestMode.TYPING -> BlindTestRoundType.TYPING
                cfg.mode == BlindTestMode.BUZZER -> BlindTestRoundType.BUZZER
                else -> {
                    if (idx == total - 1 && total >= 3) {
                        BlindTestRoundType.BUZZER
                    } else {
                        when (idx % 5) {
                            0, 1 -> BlindTestRoundType.QCM
                            2 -> BlindTestRoundType.TYPING
                            3 -> BlindTestRoundType.QCM
                            else -> BlindTestRoundType.BUZZER
                        }
                    }
                }
            }

            val target = when (rType) {
                BlindTestRoundType.QCM -> if (idx % 2 == 0) BlindTestQuestionTarget.ARTIST else BlindTestQuestionTarget.TITLE
                BlindTestRoundType.TYPING -> if (idx % 2 == 0) BlindTestQuestionTarget.ARTIST else BlindTestQuestionTarget.TITLE
                BlindTestRoundType.BUZZER -> BlindTestQuestionTarget.EITHER
            }

            PlannedRound(
                track = track,
                roundType = rType,
                target = target,
                qcmOptions = emptyList(),
                correctOptionId = null
            )
        }
    }

    private suspend fun buildSmartQcmOptions(
        correct: BlindTestTrack,
        target: BlindTestQuestionTarget
    ): Pair<List<BlindTestQcmOption>, String> {
        val showName = correct.musicalShow?.takeIf { it.isNotBlank() }
        val correctLabel = when {
            target == BlindTestQuestionTarget.ARTIST && showName != null -> showName
            target == BlindTestQuestionTarget.ARTIST -> correct.artist
            else -> correct.cleanTitle
        }
        val distractors = mutableListOf<String>()

        if (target == BlindTestQuestionTarget.ARTIST && showName != null) {
            distractors.addAll(BlindTestMusicalCatalog.musicalDistractors(showName, 3))
        } else {
            val related = relatedArtistsOverride?.invoke(correct.artistId)
                ?: deezerClient.fetchRelatedArtists(correct.artistId)

            if (target == BlindTestQuestionTarget.ARTIST) {
                val targetGender = ArtistGenderHelper.detect(correct.artist)
                val allRelatedNames = related
                    .map { it.second }
                    .filter { !it.equals(correctLabel, ignoreCase = true) }
                    .filter { ArtistGenderHelper.isCompatible(targetGender, ArtistGenderHelper.detect(it)) }
                val sameGenderFirst = if (targetGender != ArtistGenderHelper.VocalProfile.UNKNOWN) {
                    val exact = allRelatedNames.filter { ArtistGenderHelper.detect(it) == targetGender }
                    if (exact.size >= 3) exact else allRelatedNames
                } else {
                    allRelatedNames
                }
                val pickedRelated = when (config.difficulty) {
                    BlindTestDifficulty.EXPERT -> sameGenderFirst.take(5).shuffled().take(3)
                    BlindTestDifficulty.BALANCED -> sameGenderFirst.take(10).shuffled().take(3)
                    BlindTestDifficulty.EASY -> sameGenderFirst.drop(4).ifEmpty { sameGenderFirst }.shuffled().take(3)
                }
                distractors.addAll(pickedRelated)
            } else {
                val sameArtistCount = when (config.difficulty) {
                    BlindTestDifficulty.EXPERT -> 3
                    BlindTestDifficulty.BALANCED -> 1
                    BlindTestDifficulty.EASY -> 0
                }
                if (sameArtistCount > 0) {
                    val top = deezerClient.fetchArtistTopTracks(correct.artistId)
                        .filter { !it.equals(correctLabel, ignoreCase = true) }
                        .shuffled()
                        .take(sameArtistCount)
                    distractors.addAll(top)
                }
                if (distractors.size < 3 && related.isNotEmpty()) {
                    val relArtists = if (config.difficulty == BlindTestDifficulty.EASY) {
                        related.drop(2).ifEmpty { related }.shuffled()
                    } else {
                        related.take(6).shuffled()
                    }
                    for ((relId, _) in relArtists) {
                        if (distractors.size >= 3) break
                        val relTop = deezerClient.fetchArtistTopTracks(relId)
                            .filter { lbl -> lbl.isNotBlank() && !lbl.equals(correctLabel, ignoreCase = true) && distractors.none { it.equals(lbl, ignoreCase = true) } }
                        val pick = relTop.shuffled().firstOrNull()
                        if (pick != null) distractors.add(pick)
                    }
                }
            }
        }

        val targetIsFr = isLikelyFrench(correctLabel)

        if (distractors.size < 3) {
            val samePlSameLang = distractorPool
                .filter { it.id != correct.id && it.sourcePlaylistId == correct.sourcePlaylistId && !it.artist.equals(correct.artist, ignoreCase = true) }
                .map { if (target == BlindTestQuestionTarget.ARTIST) it.artist else it.cleanTitle }
                .filter { lbl -> lbl.isNotBlank() && isLikelyFrench(lbl) == targetIsFr && !lbl.equals(correctLabel, ignoreCase = true) && distractors.none { it.equals(lbl, ignoreCase = true) } }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3 - distractors.size)
            distractors.addAll(samePlSameLang)
        }

        if (distractors.size < 3) {
            val samePl = distractorPool
                .filter { it.id != correct.id && it.sourcePlaylistId == correct.sourcePlaylistId && !it.artist.equals(correct.artist, ignoreCase = true) }
                .map { if (target == BlindTestQuestionTarget.ARTIST) it.artist else it.cleanTitle }
                .filter { lbl -> lbl.isNotBlank() && !lbl.equals(correctLabel, ignoreCase = true) && distractors.none { it.equals(lbl, ignoreCase = true) } }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3 - distractors.size)
            distractors.addAll(samePl)
        }

        if (distractors.size < 3) {
            val fallback = distractorPool
                .filter { it.id != correct.id && !it.artist.equals(correct.artist, ignoreCase = true) }
                .map { if (target == BlindTestQuestionTarget.ARTIST) it.artist else it.cleanTitle }
                .filter { lbl -> lbl.isNotBlank() && !lbl.equals(correctLabel, ignoreCase = true) && distractors.none { it.equals(lbl, ignoreCase = true) } }
                .distinctBy { it.lowercase() }
                .shuffled()
                .take(3 - distractors.size)
            distractors.addAll(fallback)
        }

        val allLabels = (listOf(correctLabel) + distractors.take(3)).shuffled()
        val options = allLabels.mapIndexed { i, lbl ->
            BlindTestQcmOption(id = "opt_$i", label = lbl)
        }
        val correctId = options.first { it.label == correctLabel }.id
        return options to correctId
    }

    private fun isLikelyFrench(text: String): Boolean {
        val low = " ${text.lowercase()} "
        if (low.any { it in "éèêàçôûùîïœ" }) return true
        val frMarkers = listOf("l'", "d'", "j'", "m'", "t'", "c'est", "qu'", " le ", " la ", " les ", " un ", " une ", " des ", " du ", " pour ", " dans ", " moi ", " toi ", " mon ", " ma ", " pas ", " tout ", " amour ", " nuit ", " vie ")
        return frMarkers.any { low.contains(it) }
    }

    private suspend fun runSingleRound(round: PlannedRound, idx: Int) {
        resetRoundPlayerStates()
        buzzedPlayerId = null
        roundWinnerName = null
        roundWinnerDelta = 0
        correctCountThisRound = 0
        roundEndedEarly = false
        totalMs = config.clipSeconds.coerceIn(5, 30) * 1000L
        remainingMs = totalMs
        isAudioPlaying = false
        currentArbitratorId = if (round.roundType == BlindTestRoundType.BUZZER) {
            val humans = playersRuntime.filter { !it.player.isBot }
            if (humans.size >= 2) {
                val chosen = humans[buzzerRoundCounter % humans.size].player.id
                buzzerRoundCounter++
                chosen
            } else {
                playersRuntime.firstOrNull { it.player.isHost }?.player?.id
            }
        } else {
            null
        }

        phase = BlindTestPhase.ROUND_INTRO
        if (round.roundType == BlindTestRoundType.QCM && round.qcmOptions.isEmpty()) {
            val (opts, cId) = buildSmartQcmOptions(round.track, round.target)
            round.qcmOptions = opts
            round.correctOptionId = cId
        }
        onStateChanged()
        delay(roundIntroDelayMs)

        // Start audio & wait for onPrepared
        var prepared = false
        var failed = false
        audioManager.playBlindTestTrack(
            url = round.track.previewUrl,
            onPrepared = { prepared = true },
            onError = { failed = true }
        )

        var waitMs = 0
        while (!prepared && !failed && waitMs < audioWaitTimeoutMs) {
            delay(50)
            waitMs += 50
        }

        // Refresh URL once if expired
        if (failed && fetchTracksOverride == null) {
            val freshUrl = deezerClient.refreshPreviewUrl(round.track.id)
            if (freshUrl != null) {
                prepared = false
                failed = false
                audioManager.playBlindTestTrack(
                    url = freshUrl,
                    onPrepared = { prepared = true },
                    onError = { failed = true }
                )
                waitMs = 0
                while (!prepared && !failed && waitMs < audioWaitTimeoutMs) {
                    delay(50)
                    waitMs += 50
                }
            }
        }

        phase = BlindTestPhase.PLAYING
        isAudioPlaying = prepared && !failed
        onStateChanged()

        // Launch bot behaviors for this round
        val botJob = scope.launch { runBotsForRound(round) }

        while (remainingMs > 0 && !roundEndedEarly && phase != BlindTestPhase.REVEAL) {
            delay(roundTickMs)
            if (phase == BlindTestPhase.PLAYING) {
                remainingMs = (remainingMs - roundTickMs).coerceAtLeast(0L)
                onStateChanged()
            }
        }

        botJob.cancel()
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false

        // Preload next track during reveal
        plannedRounds.getOrNull(idx + 1)?.let { next ->
            audioManager.preloadBlindTestTrack(next.track.previewUrl)
        }

        phase = BlindTestPhase.REVEAL
        onSound("card_flip", 1.0f)
        onStateChanged()
        delay(roundRevealDelayMs)
    }

    private suspend fun runBotsForRound(round: PlannedRound) {
        val bots = playersRuntime.filter { it.player.isBot }
        if (bots.isEmpty()) return

        for (bot in bots) {
            scope.launch {
                val wait = when (round.roundType) {
                    BlindTestRoundType.BUZZER -> Random.nextLong(6500L, maxOf(7000L, totalMs - 1500L))
                    else -> Random.nextLong(2800L, maxOf(3500L, totalMs - 2000L))
                }
                delay(wait)
                if (phase != BlindTestPhase.PLAYING) return@launch
                when (round.roundType) {
                    BlindTestRoundType.QCM -> {
                        val correct = Random.nextFloat() < 0.72f
                        val optId = if (correct) {
                            round.correctOptionId ?: return@launch
                        } else {
                            round.qcmOptions.firstOrNull { it.id != round.correctOptionId }?.id ?: return@launch
                        }
                        submitQcmAnswer(bot.player.id, optId)
                    }
                    BlindTestRoundType.TYPING -> {
                        if (Random.nextFloat() < 0.55f) {
                            val ans = when {
                                round.target == BlindTestQuestionTarget.ARTIST -> round.track.musicalShow ?: round.track.artist
                                else -> round.track.cleanTitle
                            }
                            submitTypedAnswer(bot.player.id, ans)
                        }
                    }
                    BlindTestRoundType.BUZZER -> {
                        if (buzzedPlayerId == null && !bot.lockedOut) {
                            buzz(bot.player.id)
                            // Bot auto-resolves after 1.8s
                            delay(1800)
                            if (phase == BlindTestPhase.BUZZ_LOCKED && buzzedPlayerId == bot.player.id) {
                                resolveBuzzInternal(Random.nextFloat() < 0.75f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Synchronized
    fun handleAction(playerId: String, action: String, choice: String? = null, text: String? = null) {
        when (action) {
            "launch" -> launchFromSetup(playerId)
            "back_to_setup" -> returnToSetup(playerId)
            "qcm" -> if (choice != null) submitQcmAnswer(playerId, choice)
            "type" -> if (text != null) submitTypedAnswer(playerId, text)
            "buzz" -> buzz(playerId)
            "validate_yes" -> if (canArbitrate(playerId)) resolveBuzzInternal(true)
            "validate_no" -> if (canArbitrate(playerId)) resolveBuzzInternal(false)
            "skip" -> if (isHost(playerId)) {
                roundEndedEarly = true
                phase = BlindTestPhase.REVEAL
                onStateChanged()
            }
        }
    }

    @Synchronized
    private fun submitQcmAnswer(playerId: String, optionId: String) {
        val round = plannedRounds.getOrNull(currentRoundIndex) ?: return
        if (phase != BlindTestPhase.PLAYING || round.roundType != BlindTestRoundType.QCM) return
        val pr = playersRuntime.firstOrNull { it.player.id == playerId } ?: return
        if (pr.answered) return

        pr.answered = true
        pr.selectedOptionId = optionId
        val isCorrect = optionId == round.correctOptionId
        pr.answeredCorrect = isCorrect

        if (isCorrect) {
            correctCountThisRound++
            pr.streak++
            val ratio = (remainingMs.toDouble() / totalMs.toDouble()).coerceIn(0.0, 1.0)
            var pts = (500 + (500 * ratio)).roundToInt()
            if (correctCountThisRound == 1) pts += 150
            if (pr.streak >= 3) pts += 100
            pr.score += pts
            pr.roundDelta = pts
            if (roundWinnerName == null) {
                roundWinnerName = pr.player.name
                roundWinnerDelta = pts
            }
            onSound("validate_ok", 1.0f)
        } else {
            pr.streak = 0
            pr.roundDelta = 0
        }

        if (playersRuntime.all { it.answered }) {
            roundEndedEarly = true
        }
        onStateChanged()
    }

    @Synchronized
    private fun submitTypedAnswer(playerId: String, rawText: String) {
        val round = plannedRounds.getOrNull(currentRoundIndex) ?: return
        if (phase != BlindTestPhase.PLAYING || round.roundType != BlindTestRoundType.TYPING) return
        val pr = playersRuntime.firstOrNull { it.player.id == playerId } ?: return
        if (pr.answeredCorrect) return

        when (BlindTestMatcher.evaluate(
            guess = rawText,
            targetTitle = round.track.title,
            targetArtist = round.track.artist,
            target = round.target,
            extraArtists = round.track.extraArtists,
            musicalShow = round.track.musicalShow
        )) {
            BlindTestMatcher.MatchOutcome.EXACT,
            BlindTestMatcher.MatchOutcome.FUZZY_ACCEPTED -> {
                pr.answered = true
                pr.answeredCorrect = true
                correctCountThisRound++
                pr.streak++
                val ratio = (remainingMs.toDouble() / totalMs.toDouble()).coerceIn(0.0, 1.0)
                val orderBonus = when (correctCountThisRound) {
                    1 -> 300
                    2 -> 150
                    else -> 0
                }
                val pts = (550 + (450 * ratio)).roundToInt() + orderBonus
                pr.score += pts
                pr.roundDelta = pts
                pr.typingFeedback = "CORRECT"
                pr.typingMessage = "Trouvé ! +$pts PTS"
                if (roundWinnerName == null) {
                    roundWinnerName = pr.player.name
                    roundWinnerDelta = pts
                }
                onSound("validate_ok", 1.0f)
                if (playersRuntime.all { it.answeredCorrect }) {
                    roundEndedEarly = true
                }
            }
            BlindTestMatcher.MatchOutcome.CLOSE -> {
                pr.typingFeedback = "CLOSE"
                pr.typingMessage = "Presque ! Vérifie l'orthographe…"
            }
            BlindTestMatcher.MatchOutcome.WRONG -> {
                pr.typingFeedback = "WRONG"
                pr.typingMessage = "Raté, réessaie !"
            }
        }
        onStateChanged()
    }

    @Synchronized
    private fun buzz(playerId: String) {
        val round = plannedRounds.getOrNull(currentRoundIndex) ?: return
        if (phase != BlindTestPhase.PLAYING || round.roundType != BlindTestRoundType.BUZZER) return
        val pr = playersRuntime.firstOrNull { it.player.id == playerId } ?: return
        if (playerId == effectiveArbitratorId() || pr.lockedOut || buzzedPlayerId != null) return

        buzzedPlayerId = playerId
        pr.buzzed = true
        audioManager.pauseBlindTestTrack()
        isAudioPlaying = false
        phase = BlindTestPhase.BUZZ_LOCKED
        onSound("player_join", 1.15f)
        onStateChanged()
    }

    @Synchronized
    private fun resolveBuzzInternal(accepted: Boolean) {
        if (phase != BlindTestPhase.BUZZ_LOCKED) return
        val pid = buzzedPlayerId ?: return
        val pr = playersRuntime.firstOrNull { it.player.id == pid } ?: return

        if (accepted) {
            pr.answered = true
            pr.answeredCorrect = true
            pr.streak++
            val elapsedMs = totalMs - remainingMs
            val pts = if (elapsedMs <= 4000L) 1200 else 1000
            pr.score += pts
            pr.roundDelta = pts
            roundWinnerName = pr.player.name
            roundWinnerDelta = pts
            onSound("bonus_jingle", 1.0f)
            roundEndedEarly = true
            phase = BlindTestPhase.REVEAL
        } else {
            pr.streak = 0
            pr.lockedOut = true
            pr.buzzed = false
            pr.score = (pr.score - 200).coerceAtLeast(0)
            pr.roundDelta = -200
            buzzedPlayerId = null
            onSound("bad_tile", 1.0f)
            val arbId = effectiveArbitratorId()
            val eligiblePlayers = playersRuntime.filter { it.player.id != arbId }
            if (eligiblePlayers.none { !it.lockedOut }) {
                roundEndedEarly = true
                phase = BlindTestPhase.REVEAL
            } else {
                phase = BlindTestPhase.PLAYING
                audioManager.resumeBlindTestTrack()
                isAudioPlaying = true
            }
        }
        onStateChanged()
    }

    private fun finishGame() {
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false
        phase = BlindTestPhase.GAME_OVER
        if (config.aperoMode) {
            aperoGage = aperoGages.random()
        }
        onSound("all_validated", 1.0f)
        onStateChanged()
    }

    private fun resetRoundPlayerStates() {
        playersRuntime.forEach {
            it.roundDelta = 0
            it.answered = false
            it.answeredCorrect = false
            it.lockedOut = false
            it.buzzed = false
            it.selectedOptionId = null
            it.typingFeedback = null
            it.typingMessage = null
        }
    }

    private fun isHost(playerId: String): Boolean =
        playersRuntime.any { it.player.id == playerId && it.player.isHost }

    private fun effectiveArbitratorId(): String? {
        val id = currentArbitratorId
        if (id != null && playersRuntime.any { it.player.id == id }) return id
        return playersRuntime.firstOrNull { it.player.isHost }?.player?.id
    }

    private fun canArbitrate(playerId: String): Boolean {
        val arb = effectiveArbitratorId()
        return playerId == arb
    }

    fun getStateFor(playerId: String?): BlindTestStatePayload {
        val round = plannedRounds.getOrNull(currentRoundIndex)
        val me = playerId?.let { pid -> playersRuntime.firstOrNull { it.player.id == pid } }
        val buzzedPr = buzzedPlayerId?.let { bid -> playersRuntime.firstOrNull { it.player.id == bid } }
        val showReveal = phase == BlindTestPhase.REVEAL && round != null
        val arbId = if (round?.roundType == BlindTestRoundType.BUZZER) effectiveArbitratorId() else null
        val arbName = arbId?.let { id -> playersRuntime.firstOrNull { it.player.id == id }?.player?.name }
        val isMeArb = playerId != null && arbId != null && playerId == arbId
        val hostHint = if (phase == BlindTestPhase.BUZZ_LOCKED && isMeArb && round != null) {
            "${round.track.cleanTitle} — ${round.track.displayArtistWithShow()}"
        } else null

        val sortedWinner = if (phase == BlindTestPhase.GAME_OVER && playersRuntime.isNotEmpty()) {
            val maxScore = playersRuntime.maxOf { it.score }
            val winners = playersRuntime.filter { it.score == maxScore }
            winners.joinToString(" & ") { it.player.name }
        } else null

        return BlindTestStatePayload(
            phase = phase,
            round = currentRoundIndex + 1,
            totalRounds = if (plannedRounds.isNotEmpty()) plannedRounds.size else config.roundCount,
            themeLabel = themeLabel,
            roundType = round?.roundType ?: BlindTestRoundType.QCM,
            questionPrompt = when {
                round == null -> "ÉCOUTEZ BIEN…"
                round.target == BlindTestQuestionTarget.ARTIST && !round.track.musicalShow.isNullOrBlank() -> "QUELLE COMÉDIE MUSICALE ?"
                else -> round.target.promptFr
            },
            remainingMs = remainingMs,
            totalMs = totalMs,
            isAudioPlaying = isAudioPlaying,
            qcmOptions = round?.qcmOptions ?: emptyList(),
            correctOptionId = if (showReveal) round?.correctOptionId else null,
            buzzedPlayerId = buzzedPlayerId,
            buzzedPlayerName = buzzedPr?.player?.name,
            buzzedPlayerColor = buzzedPr?.let { String.format("#%06X", 0xFFFFFF and it.player.color.hex.toInt()) },
            reveal = if (showReveal) {
                BlindTestRevealInfo(
                    title = round.track.cleanTitle,
                    artist = round.track.displayArtistWithShow(),
                    album = round.track.album,
                    coverUrl = round.track.coverXl.ifBlank { round.track.coverBig },
                    winnerName = roundWinnerName,
                    winnerDelta = roundWinnerDelta
                )
            } else null,
            players = playersRuntime.map { pr ->
                BlindTestPlayerView(
                    id = pr.player.id,
                    name = pr.player.name,
                    colorHex = String.format("#%06X", 0xFFFFFF and pr.player.color.hex.toInt()),
                    avatar = pr.player.avatar,
                    selfieBase64 = if (playerId == null || phase == BlindTestPhase.SETUP || phase == BlindTestPhase.REVEAL || phase == BlindTestPhase.GAME_OVER) pr.player.selfieBase64 else null,
                    isHost = pr.player.isHost,
                    isBot = pr.player.isBot,
                    score = pr.score,
                    roundDelta = pr.roundDelta,
                    streak = pr.streak,
                    answered = pr.answered,
                    answeredCorrect = pr.answeredCorrect,
                    lockedOut = pr.lockedOut,
                    buzzed = pr.buzzed
                )
            },
            myPlayerId = playerId,
            mySelectedOptionId = me?.selectedOptionId,
            myTypingFeedback = me?.typingFeedback,
            myTypingMessage = me?.typingMessage,
            myHostAnswerHint = hostHint,
            arbitratorId = arbId,
            arbitratorName = arbName,
            myIsArbitrator = isMeArb,
            myLockedOut = me?.lockedOut ?: false,
            aperoMode = config.aperoMode,
            aperoGage = aperoGage,
            errorMessage = errorMessage,
            winnerName = sortedWinner,
            hostName = playersRuntime.firstOrNull { it.player.isHost }?.player?.name ?: "",
            configThemeId = config.themeId,
            configCustomQuery = config.customQuery,
            configRoundCount = config.roundCount,
            configDifficulty = config.difficulty.id,
            configClipSeconds = config.clipSeconds,
            configMode = config.mode.id
        )
    }

    fun stopGame() {
        gameJob?.cancel()
        gameJob = null
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false
    }
}
