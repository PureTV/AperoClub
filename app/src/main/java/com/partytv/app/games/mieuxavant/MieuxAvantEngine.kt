package com.partytv.app.games.mieuxavant

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.games.blindtest.BlindTestAudioPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.random.Random

class MieuxAvantEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val audioManager: BlindTestAudioPort,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val deezerClient = MieuxAvantDeezerClient()

    private data class PlayerRuntime(
        var player: Player,
        var score: Int = 0,
        var lastDelta: Int = 0,
        var streak: Int = 0,
        var selectedIndex: Int? = null,
        var lockedIndex: Int? = null,
        var badgeTitle: String? = null
    )

    private var dbCache: Map<String, Map<String, List<SongDbEntry>>>? = null
    private var gameJob: Job? = null
    private var preloadJob: Job? = null
    private var playersRuntime = mutableListOf<PlayerRuntime>()
    private var config = MieuxAvantConfig()

    @Volatile private var phase: MieuxAvantPhase = MieuxAvantPhase.LOADING
    @Volatile private var currentYearIndex = 0
    @Volatile private var currentYear = 1980
    @Volatile private var currentTrackIndex = 0
    @Volatile private var remainingMs = 0L
    @Volatile private var totalMs = 20_000L
    @Volatile private var isAudioPlaying = false
    @Volatile private var currentTracks = listOf<ResolvedYearTrack>()
    @Volatile private var yearWinnerTrackIndex: Int? = null
    @Volatile private var yearWinnerTieBreak = false
    @Volatile private var savedPlaylist = mutableListOf<SavedHitView>()
    @Volatile private var finaleWinnerIndex: Int? = null
    @Volatile private var errorMessage: String? = null

    @Volatile private var skipTrackRequested = false
    @Volatile private var skipVoteRequested = false
    @Volatile private var skipRevealRequested = false

    private fun loadDb(): Map<String, Map<String, List<SongDbEntry>>> {
        dbCache?.let { return it }
        val raw = context.assets.open("songs_db.json").bufferedReader().use { it.readText() }
        val parsed = json.decodeFromString<Map<String, Map<String, List<SongDbEntry>>>>(raw)
        dbCache = parsed
        return parsed
    }

    fun startGame(lobbyPlayers: List<Player>, cfg: MieuxAvantConfig) {
        stopGame()
        config = cfg.copy(
            decade = cfg.decade.coerceIn(1960, 2010),
            clipSeconds = cfg.clipSeconds.coerceIn(5, 30),
            voteSeconds = cfg.voteSeconds.coerceIn(10, 30)
        )
        playersRuntime = lobbyPlayers.map { PlayerRuntime(player = it) }.toMutableList()
        savedPlaylist.clear()
        finaleWinnerIndex = null
        yearWinnerTrackIndex = null
        yearWinnerTieBreak = false
        errorMessage = null
        currentYearIndex = 0
        currentYear = config.decade
        currentTrackIndex = 0
        phase = MieuxAvantPhase.LOADING
        onStateChanged()

        gameJob = scope.launch {
            val db = runCatching { loadDb() }.getOrElse { e ->
                phase = MieuxAvantPhase.ERROR
                errorMessage = "Impossible de charger songs_db.json : ${e.message}"
                onStateChanged()
                return@launch
            }
            val genreMap = db[config.genre] ?: emptyMap()
            val years = (0..9).map { config.decade + it }

            for ((yIdx, year) in years.withIndex()) {
                currentYearIndex = yIdx
                currentYear = year
                val entries = genreMap[year.toString()].orEmpty()
                if (entries.isEmpty()) {
                    phase = MieuxAvantPhase.ERROR
                    errorMessage = "Aucun titre trouvé pour l'année $year."
                    onStateChanged()
                    return@launch
                }

                phase = MieuxAvantPhase.LOADING
                currentTrackIndex = 0
                yearWinnerTrackIndex = null
                yearWinnerTieBreak = false
                resetPlayerVotes()
                onStateChanged()

                val resolved = deezerClient.resolveYearTracks(config.decade, year, entries)
                currentTracks = resolved

                // Preload next year in background
                val nextYear = years.getOrNull(yIdx + 1)
                if (nextYear != null) {
                    val nextEntries = genreMap[nextYear.toString()].orEmpty()
                    if (nextEntries.isNotEmpty()) {
                        preloadJob?.cancel()
                        preloadJob = scope.launch {
                            runCatching { deezerClient.resolveYearTracks(config.decade, nextYear, nextEntries) }
                        }
                    }
                }

                runListeningPhase(resolved)
                runVotingPhase(resolved)
                runYearRevealPhase(year, resolved)
            }

            runFinaleVotePhase()
            finishGame()
        }
    }

    private suspend fun runListeningPhase(tracks: List<ResolvedYearTrack>) {
        phase = MieuxAvantPhase.LISTENING
        val clipDurationMs = config.clipSeconds * 1000L
        val tickMs = 250L

        if (tracks.isNotEmpty() && tracks[0].previewUrl.isNotBlank()) {
            audioManager.preloadBlindTestTrack(tracks[0].previewUrl)
        }

        for (idx in tracks.indices) {
            currentTrackIndex = idx
            skipTrackRequested = false
            totalMs = clipDurationMs
            remainingMs = clipDurationMs
            isAudioPlaying = false
            onStateChanged()

            val track = tracks[idx]
            val nextTrack = tracks.getOrNull(idx + 1)
            if (nextTrack != null && nextTrack.previewUrl.isNotBlank()) {
                audioManager.preloadBlindTestTrack(nextTrack.previewUrl)
            }

            if (track.previewUrl.isNotBlank()) {
                audioManager.playBlindTestTrack(
                    url = track.previewUrl,
                    onPrepared = {
                        isAudioPlaying = true
                        onStateChanged()
                    },
                    onError = {
                        isAudioPlaying = false
                    }
                )
            }

            // Bots pick a favorite as tracks play
            triggerBotsDuringListening(idx, tracks.size)

            var elapsed = 0L
            while (elapsed < clipDurationMs && !skipTrackRequested) {
                delay(tickMs)
                elapsed += tickMs
                remainingMs = (clipDurationMs - elapsed).coerceAtLeast(0L)
                if (elapsed % 1000L == 0L || skipTrackRequested) {
                    onStateChanged()
                }
            }
            audioManager.stopBlindTestTrack()
            isAudioPlaying = false
        }
    }

    private suspend fun runVotingPhase(tracks: List<ResolvedYearTrack>) {
        // Ensure all bots have voted
        for (pr in playersRuntime) {
            if (pr.player.isBot && pr.lockedIndex == null) {
                val pick = pr.selectedIndex ?: Random.nextInt(tracks.size)
                pr.selectedIndex = pick
                pr.lockedIndex = pick
            }
        }

        if (allHumansVoted()) {
            onStateChanged()
            return
        }

        phase = MieuxAvantPhase.VOTING
        skipVoteRequested = false
        val voteDurationMs = config.voteSeconds * 1000L
        totalMs = voteDurationMs
        remainingMs = voteDurationMs
        onStateChanged()

        val tickMs = 250L
        var elapsed = 0L
        while (elapsed < voteDurationMs && !skipVoteRequested && !allHumansVoted()) {
            delay(tickMs)
            elapsed += tickMs
            remainingMs = (voteDurationMs - elapsed).coerceAtLeast(0L)
            if (elapsed % 1000L == 0L) {
                onStateChanged()
            }
        }
    }

    private suspend fun runYearRevealPhase(year: Int, tracks: List<ResolvedYearTrack>) {
        phase = MieuxAvantPhase.YEAR_REVEAL
        skipRevealRequested = false

        val counts = IntArray(tracks.size)
        for (pr in playersRuntime) {
            val v = pr.lockedIndex ?: pr.selectedIndex
            if (v != null && v in tracks.indices) {
                pr.lockedIndex = v
                counts[v]++
            }
        }
        val maxVotes = counts.maxOrNull() ?: 0
        val tiedIndices = if (maxVotes > 0) {
            counts.indices.filter { counts[it] == maxVotes }
        } else {
            listOf(0)
        }
        val winnerIdx = tiedIndices.random()
        yearWinnerTrackIndex = winnerIdx
        yearWinnerTieBreak = tiedIndices.size > 1

        val votersNames = playersRuntime
            .filter { it.lockedIndex == winnerIdx }
            .map { it.player.name }

        for (pr in playersRuntime) {
            if (pr.lockedIndex == winnerIdx) {
                pr.streak += 1
                val pts = 100 + ((pr.streak - 1).coerceAtLeast(0) * 25)
                pr.score += pts
                pr.lastDelta = pts
            } else {
                pr.streak = 0
                pr.lastDelta = 0
            }
        }

        val winTrack = tracks[winnerIdx]
        savedPlaylist.add(
            SavedHitView(
                year = year,
                title = winTrack.title,
                artist = winTrack.artist,
                coverUrl = winTrack.coverUrl,
                previewUrl = winTrack.previewUrl,
                deezerTrackId = winTrack.deezerTrackId,
                voteCount = counts[winnerIdx],
                votersNames = votersNames
            )
        )

        onSound("bonus_jingle", 1.0f)
        val revealDurationMs = 6000L
        totalMs = revealDurationMs
        remainingMs = revealDurationMs
        onStateChanged()

        if (winTrack.previewUrl.isNotBlank()) {
            val freshUrl = deezerClient.refreshPreviewUrl(winTrack.deezerTrackId) ?: winTrack.previewUrl
            audioManager.playBlindTestTrack(
                url = freshUrl,
                onPrepared = { isAudioPlaying = true; onStateChanged() },
                onError = { isAudioPlaying = false }
            )
        }

        val tickMs = 250L
        var elapsed = 0L
        while (elapsed < revealDurationMs && !skipRevealRequested) {
            delay(tickMs)
            elapsed += tickMs
            remainingMs = (revealDurationMs - elapsed).coerceAtLeast(0L)
            if (elapsed % 1000L == 0L) onStateChanged()
        }
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false
    }

    private suspend fun runFinaleVotePhase() {
        if (savedPlaylist.isEmpty()) return
        phase = MieuxAvantPhase.FINALE_VOTE
        skipVoteRequested = false
        resetPlayerVotes()

        for (pr in playersRuntime) {
            if (pr.player.isBot) {
                val pick = Random.nextInt(savedPlaylist.size)
                pr.selectedIndex = pick
                pr.lockedIndex = pick
            }
        }

        val finaleDurationMs = 30_000L
        totalMs = finaleDurationMs
        remainingMs = finaleDurationMs
        onStateChanged()

        val tickMs = 250L
        var elapsed = 0L
        while (elapsed < finaleDurationMs && !skipVoteRequested && !allHumansVoted()) {
            delay(tickMs)
            elapsed += tickMs
            remainingMs = (finaleDurationMs - elapsed).coerceAtLeast(0L)
            if (elapsed % 1000L == 0L) onStateChanged()
        }
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false
    }

    private suspend fun finishGame() {
        if (savedPlaylist.isNotEmpty()) {
            val counts = IntArray(savedPlaylist.size)
            for (pr in playersRuntime) {
                val v = pr.lockedIndex ?: pr.selectedIndex
                if (v != null && v in savedPlaylist.indices) counts[v]++
            }
            val maxVotes = counts.maxOrNull() ?: 0
            val tied = if (maxVotes > 0) counts.indices.filter { counts[it] == maxVotes } else listOf(0)
            val winnerIdx = tied.random()
            finaleWinnerIndex = winnerIdx

            for (pr in playersRuntime) {
                if (pr.lockedIndex == winnerIdx) {
                    pr.score += 200
                    pr.lastDelta = 200
                }
            }
        }

        val sorted = playersRuntime.sortedByDescending { it.score }
        sorted.forEachIndexed { idx, pr ->
            pr.badgeTitle = when (idx) {
                0 -> "Légende Rétro"
                1 -> "Gardien du Vinyle"
                else -> "Nostalgique"
            }
        }

        phase = MieuxAvantPhase.GAME_OVER
        onSound("all_validated", 1.0f)
        onStateChanged()

        val winHit = finaleWinnerIndex?.let { savedPlaylist.getOrNull(it) }
        if (winHit != null && winHit.previewUrl.isNotBlank()) {
            val fresh = deezerClient.refreshPreviewUrl(winHit.deezerTrackId) ?: winHit.previewUrl
            audioManager.playBlindTestTrack(
                url = fresh,
                onPrepared = { isAudioPlaying = true; onStateChanged() },
                onError = { isAudioPlaying = false }
            )
        }
    }

    private fun triggerBotsDuringListening(trackIdx: Int, totalTracks: Int) {
        for (pr in playersRuntime) {
            if (!pr.player.isBot) continue
            if (pr.lockedIndex == null && (trackIdx == totalTracks - 1 || Random.nextFloat() < 0.2f)) {
                val pick = Random.nextInt(trackIdx + 1)
                pr.selectedIndex = pick
                pr.lockedIndex = pick
            }
        }
    }

    private fun resetPlayerVotes() {
        for (pr in playersRuntime) {
            pr.selectedIndex = null
            pr.lockedIndex = null
            pr.lastDelta = 0
        }
    }

    private fun allHumansVoted(): Boolean {
        val humans = playersRuntime.filter { !it.player.isBot && it.player.connected }
        if (humans.isEmpty()) return true
        return humans.all { it.lockedIndex != null }
    }

    private fun isHost(playerId: String): Boolean =
        playersRuntime.firstOrNull { it.player.id == playerId }?.player?.isHost == true

    @Synchronized
    fun selectTrack(playerId: String, index: Int) {
        if (phase != MieuxAvantPhase.LISTENING && phase != MieuxAvantPhase.VOTING && phase != MieuxAvantPhase.FINALE_VOTE) return
        val maxIdx = if (phase == MieuxAvantPhase.FINALE_VOTE) savedPlaylist.lastIndex else currentTracks.lastIndex
        if (index !in 0..maxIdx) return
        val pr = playersRuntime.firstOrNull { it.player.id == playerId } ?: return
        if (pr.lockedIndex != null) return
        pr.selectedIndex = index
        onStateChanged()
    }

    @Synchronized
    fun lockVote(playerId: String, index: Int?) {
        if (phase != MieuxAvantPhase.LISTENING && phase != MieuxAvantPhase.VOTING && phase != MieuxAvantPhase.FINALE_VOTE) return
        val maxIdx = if (phase == MieuxAvantPhase.FINALE_VOTE) savedPlaylist.lastIndex else currentTracks.lastIndex
        val pr = playersRuntime.firstOrNull { it.player.id == playerId } ?: return
        val chosen = index ?: pr.selectedIndex ?: return
        if (chosen !in 0..maxIdx) return
        pr.selectedIndex = chosen
        pr.lockedIndex = chosen
        onSound("validate_ok", 1.0f)
        onStateChanged()
    }

    @Synchronized
    fun skipTrack(playerId: String) {
        if (!isHost(playerId) || phase != MieuxAvantPhase.LISTENING) return
        skipTrackRequested = true
    }

    @Synchronized
    fun skipVote(playerId: String) {
        if (!isHost(playerId)) return
        if (phase == MieuxAvantPhase.VOTING || phase == MieuxAvantPhase.FINALE_VOTE) {
            skipVoteRequested = true
        }
    }

    @Synchronized
    fun skipReveal(playerId: String) {
        if (!isHost(playerId) || phase != MieuxAvantPhase.YEAR_REVEAL) return
        skipRevealRequested = true
    }

    fun previewFinaleTrack(playerId: String, index: Int) {
        if (!isHost(playerId) || phase != MieuxAvantPhase.FINALE_VOTE) return
        val hit = savedPlaylist.getOrNull(index) ?: return
        if (hit.previewUrl.isBlank()) return
        scope.launch {
            val fresh = deezerClient.refreshPreviewUrl(hit.deezerTrackId) ?: hit.previewUrl
            audioManager.playBlindTestTrack(
                url = fresh,
                onPrepared = { isAudioPlaying = true; onStateChanged() },
                onError = { isAudioPlaying = false }
            )
        }
    }

    fun advanceForTest() {
        when (phase) {
            MieuxAvantPhase.LISTENING -> skipTrackRequested = true
            MieuxAvantPhase.VOTING, MieuxAvantPhase.FINALE_VOTE -> skipVoteRequested = true
            MieuxAvantPhase.YEAR_REVEAL -> skipRevealRequested = true
            else -> Unit
        }
    }

    @Synchronized
    fun syncPlayers(players: List<Player>) {
        val byId = players.associateBy { it.id }
        playersRuntime.forEach { pr ->
            byId[pr.player.id]?.let { pr.player = it }
        }
        onStateChanged()
    }

    fun getStateFor(playerId: String?, includeSelfies: Boolean = true): MieuxAvantStatePayload {
        val me = playersRuntime.firstOrNull { it.player.id == playerId }
        val counts = IntArray(currentTracks.size.coerceAtLeast(10))
        for (pr in playersRuntime) {
            val v = pr.lockedIndex
            if (v != null && v in counts.indices) counts[v]++
        }

        val trackViews = currentTracks.mapIndexed { idx, t ->
            val st = when {
                phase == MieuxAvantPhase.LISTENING && idx < currentTrackIndex -> "PLAYED"
                phase == MieuxAvantPhase.LISTENING && idx == currentTrackIndex -> "PLAYING"
                phase == MieuxAvantPhase.VOTING || phase == MieuxAvantPhase.YEAR_REVEAL -> "PLAYED"
                else -> "UPCOMING"
            }
            MieuxAvantTrackView(
                index = idx,
                title = t.title,
                artist = t.artist,
                coverUrl = if (st == "UPCOMING") "" else t.coverUrl,
                previewUrl = t.previewUrl,
                deezerTrackId = t.deezerTrackId,
                status = st,
                voteCount = counts.getOrElse(idx) { 0 }
            )
        }

        val playerViews = playersRuntime.map { pr ->
            MieuxAvantPlayerView(
                id = pr.player.id,
                name = pr.player.name,
                color = pr.player.color,
                avatar = pr.player.avatar,
                selfieBase64 = if (includeSelfies) pr.player.selfieBase64 else null,
                isHost = pr.player.isHost,
                isBot = pr.player.isBot,
                connected = pr.player.connected,
                score = pr.score,
                lastDelta = pr.lastDelta,
                streak = pr.streak,
                hasVoted = pr.lockedIndex != null,
                votedTrackIndex = if (phase == MieuxAvantPhase.YEAR_REVEAL || phase == MieuxAvantPhase.GAME_OVER) pr.lockedIndex else null,
                selectedTrackIndex = pr.selectedIndex,
                badgeTitle = pr.badgeTitle
            )
        }

        val decLabel = when (config.decade) {
            1960 -> "ANNÉES 60"
            1970 -> "ANNÉES 70"
            1980 -> "ANNÉES 80"
            1990 -> "ANNÉES 90"
            2000 -> "ANNÉES 2000"
            2010 -> "ANNÉES 2010"
            else -> "ANNÉES ${config.decade}"
        }

        return MieuxAvantStatePayload(
            phase = phase,
            genre = config.genre,
            decade = config.decade,
            decadeLabel = decLabel,
            currentYear = currentYear,
            yearIndex = currentYearIndex,
            totalYears = 10,
            currentTrackIndex = currentTrackIndex,
            remainingMs = remainingMs,
            totalMs = totalMs,
            clipSeconds = config.clipSeconds,
            isAudioPlaying = isAudioPlaying,
            tracks = trackViews,
            players = playerViews,
            yearWinnerTrackIndex = yearWinnerTrackIndex,
            yearWinnerTieBreak = yearWinnerTieBreak,
            savedPlaylist = savedPlaylist.toList(),
            finaleWinnerIndex = finaleWinnerIndex,
            yourPlayerId = playerId,
            yourSelectedIndex = me?.selectedIndex,
            yourLockedIndex = me?.lockedIndex,
            canSkip = me?.player?.isHost == true && (phase == MieuxAvantPhase.LISTENING || phase == MieuxAvantPhase.VOTING || phase == MieuxAvantPhase.YEAR_REVEAL || phase == MieuxAvantPhase.FINALE_VOTE),
            errorMessage = errorMessage
        )
    }

    fun stopGame() {
        gameJob?.cancel()
        gameJob = null
        preloadJob?.cancel()
        preloadJob = null
        audioManager.stopBlindTestTrack()
        isAudioPlaying = false
        skipTrackRequested = false
        skipVoteRequested = false
        skipRevealRequested = false
    }
}
