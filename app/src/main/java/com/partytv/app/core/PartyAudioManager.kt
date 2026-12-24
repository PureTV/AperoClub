package com.partytv.app.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log

import com.partytv.app.games.blindtest.BlindTestAudioPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PartyAudioManager(private val context: Context) : BlindTestAudioPort {
    enum class MusicMode {
        LOBBY, DRUNKOPOLY, SOIF_DE_POUVOIR, BLINDTEST,
        CASSE_ROYAL, UNDERCOVER, SOLO, POKER, SANS_GENE, PICASSO, DIX_CORD, BANCAL, MIEUX_AVANT
    }

    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var bgmFadeJob: Job? = null

    private val sfxIds = mutableMapOf<String, Int>()
    private val soundPool: SoundPool
    private var bgmPlayer: MediaPlayer? = null

    private val bgmTracks = listOf(
        "drunkopoly1", "drunkopoly2", "drunkopoly3"
    ).shuffled()
    private val soifTracks = listOf(
        "soif_bgm_1", "soif_bgm_2", "soif_bgm_3", "soif_bgm_4"
    ).shuffled()
    private var currentTrackIndex = 0
    private var soifTrackIndex = 0
    private var soifTempoSpeed = 1.0f
    @Volatile
    private var gameStageIndex = 0
    private var btActivePlayer: MediaPlayer? = null
    private var btPreloadPlayer: MediaPlayer? = null
    private var btPreloadedUrl: String? = null
    private var btPreloadReady: Boolean = false
    @Volatile
    private var released = false

    @Volatile
    private var inBackground = false

    @Volatile
    private var musicMode = MusicMode.LOBBY

    @Volatile
    var sfxEnabled: Boolean = true
        private set

    @Volatile
    var musicEnabled: Boolean = true
        private set

    @Volatile
    var sfxVolume: Float = 0.45f
        private set

    @Volatile
    var musicVolume: Float = 0.65f
        private set

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()

        val sfxNames = listOf(
            "dice_roll",
            "dice_land",
            "pawn_step",
            "card_flip",
            "glass_clink",
            "validate_ok",
            "all_validated",
            "player_join",
            "bonus_jingle",
            "bad_tile",
            "picasso_tick",
            "picasso_tick_urgent",
            "picasso_buzzer",
            "picasso_reveal"
        )
        var loaded = 0
        for (name in sfxNames) {
            runCatching {
                context.assets.openFd("tv/sfx/$name.wav").use { afd ->
                    sfxIds[name] = soundPool.load(afd, 1)
                    loaded++
                }
            }.onFailure { e ->
                Log.w("PartyAudioManager", "Failed to load SFX $name.wav: ${e.message}")
            }
        }
        val soifSfxNames = listOf(
            "soif_dice_roll",
            "soif_pawn_hop",
            "soif_zap",
            "soif_buy_chaching",
            "soif_rent_ouch",
            "soif_jail_slam",
            "soif_auction_bell",
            "soif_auction_tick",
            "soif_auction_gavel"
        )
        for (name in soifSfxNames) {
            runCatching {
                context.assets.openFd("tv/soif_de_pouvoir/sfx/$name.wav").use { afd ->
                    sfxIds[name] = soundPool.load(afd, 1)
                    loaded++
                }
            }.onFailure { e ->
                Log.w("PartyAudioManager", "Failed to load Soif SFX $name.wav: ${e.message}")
            }
        }
        Log.i("PartyAudioManager", "Loaded $loaded/${sfxNames.size + soifSfxNames.size} SFX into SoundPool")

        playLobbyBgm()
    }

    private fun stageTracksFor(mode: MusicMode): List<String>? = when (mode) {
        MusicMode.CASSE_ROYAL -> listOf("casse_bgm_1", "casse_bgm_2", "casse_bgm_3")
        MusicMode.UNDERCOVER -> listOf("undercover_bgm_1", "undercover_bgm_2", "undercover_bgm_3")
        MusicMode.SOLO -> listOf("solo_bgm_1", "solo_bgm_2", "solo_bgm_3")
        MusicMode.POKER -> listOf("poker_bgm_1", "poker_bgm_2", "poker_bgm_3")
        MusicMode.SANS_GENE -> listOf("sansgene_bgm_1", "sansgene_bgm_2", "sansgene_bgm_3")
        MusicMode.PICASSO -> listOf("picasso_bgm_1", "picasso_bgm_2", "picasso_bgm_3")
        MusicMode.DIX_CORD -> listOf("dixcord_bgm_1", "dixcord_bgm_2", "dixcord_bgm_3")
        MusicMode.BANCAL -> listOf("bancal_bgm_1", "bancal_bgm_2", "bancal_bgm_3")
        else -> null
    }

    @Synchronized
    fun setMusicMode(mode: MusicMode, stageIndex: Int = 0) {
        val clampedStage = stageIndex.coerceIn(0, 2)
        if (stageTracksFor(mode) != null) {
            if (mode == musicMode && clampedStage == gameStageIndex && bgmPlayer != null) return
            musicMode = mode
            gameStageIndex = clampedStage
            playStageBgm(mode, clampedStage)
            return
        }
        if (mode == musicMode && bgmPlayer != null) return
        musicMode = mode
        gameStageIndex = 0
        when (mode) {
            MusicMode.LOBBY -> playLobbyBgm()
            MusicMode.DRUNKOPOLY -> playTrackAt(currentTrackIndex)
            MusicMode.SOIF_DE_POUVOIR -> playSoifLoungeBgm()
            MusicMode.BLINDTEST, MusicMode.MIEUX_AVANT -> stopBgmOnly()
            else -> Unit
        }
    }

    @Synchronized
    private fun playStageBgm(mode: MusicMode, stageIndex: Int) {
        if (released || inBackground) return
        val tracks = stageTracksFor(mode) ?: return
        val track = tracks[stageIndex.coerceIn(0, tracks.lastIndex)]
        bgmFadeJob?.cancel()
        bgmFadeJob = null
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
        runCatching {
            context.assets.openFd("tv/sfx/$track.mp3").use { afd ->
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    isLooping = true
                    val initialAmp = if (mode == MusicMode.DIX_CORD) 0f else (musicVolume * 0.48f).coerceIn(0f, 1f)
                    setVolume(initialAmp, initialAmp)
                    prepare()
                    if (mode == MusicMode.DIX_CORD) {
                        val dur = runCatching { duration }.getOrDefault(0)
                        if (dur > 35_000) {
                            val maxStart = (dur - 25_000).coerceAtLeast(1)
                            val randomStart = kotlin.random.Random.nextInt(0, maxStart)
                            seekTo(randomStart)
                        }
                    }
                    if (musicEnabled) start()
                }
                bgmPlayer = mp
                if (mode == MusicMode.DIX_CORD) {
                    bgmFadeJob = audioScope.launch {
                        val steps = 50
                        for (step in 1..steps) {
                            delay(100L)
                            if (!isActive || released || inBackground) break
                            val active = synchronized(this@PartyAudioManager) {
                                if (bgmPlayer !== mp || !musicEnabled) return@synchronized false
                                val targetAmp = (musicVolume * 0.48f).coerceIn(0f, 1f)
                                val curAmp = (targetAmp * (step / steps.toFloat())).coerceIn(0f, 1f)
                                runCatching { mp.setVolume(curAmp, curAmp) }
                                true
                            }
                            if (!active) break
                        }
                    }
                }
            }
            Log.i("PartyAudioManager", "Playing $mode BGM stage ${stageIndex + 1}/3: $track.mp3")
        }.onFailure { e ->
            Log.w("PartyAudioManager", "Failed to load $track.mp3: ${e.message}")
        }
    }

    @Synchronized
    private fun stopBgmOnly() {
        bgmFadeJob?.cancel()
        bgmFadeJob = null
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
    }

    @Synchronized
    override fun preloadBlindTestTrack(url: String) {
        if (released || url.isBlank() || url == btPreloadedUrl) return
        runCatching {
            btPreloadPlayer?.release()
            btPreloadPlayer = null
            btPreloadedUrl = url
            btPreloadReady = false
            btPreloadPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(url)
                setOnPreparedListener {
                    synchronized(this@PartyAudioManager) {
                        if (btPreloadedUrl == url) {
                            btPreloadReady = true
                        }
                    }
                }
                setOnErrorListener { _, _, _ ->
                    synchronized(this@PartyAudioManager) {
                        if (btPreloadedUrl == url) {
                            btPreloadReady = false
                            btPreloadedUrl = null
                        }
                    }
                    true
                }
                prepareAsync()
            }
        }
    }

    @Synchronized
    override fun playBlindTestTrack(
        url: String,
        onPrepared: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (released || url.isBlank()) {
            onError("URL audio invalide")
            return
        }
        stopBlindTestActiveOnly()
        val amp = if (musicEnabled) musicVolume.coerceIn(0.15f, 1f) else 0f

        if (btPreloadedUrl == url && btPreloadReady && btPreloadPlayer != null) {
            val readyPlayer = btPreloadPlayer!!
            btPreloadPlayer = null
            btPreloadedUrl = null
            btPreloadReady = false
            btActivePlayer = readyPlayer
            runCatching {
                readyPlayer.setVolume(amp, amp)
                readyPlayer.setOnErrorListener { _, what, extra ->
                    onError("Erreur lecture ($what/$extra)")
                    true
                }
                if (!inBackground) readyPlayer.start()
                onPrepared()
            }.onFailure { e ->
                onError(e.message ?: "Erreur démarrage audio")
            }
            return
        }

        runCatching {
            btActivePlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(url)
                setVolume(amp, amp)
                setOnPreparedListener { mp ->
                    if (!released && btActivePlayer === mp) {
                        if (!inBackground) mp.start()
                        onPrepared()
                    }
                }
                setOnErrorListener { mp, what, extra ->
                    if (btActivePlayer === mp) {
                        onError("Erreur lecture ($what/$extra)")
                    }
                    true
                }
                prepareAsync()
            }
        }.onFailure { e ->
            onError(e.message ?: "Impossible de lire l'extrait")
        }
    }

    @Synchronized
    override fun pauseBlindTestTrack() {
        runCatching {
            btActivePlayer?.let { if (it.isPlaying) it.pause() }
        }
    }

    @Synchronized
    override fun resumeBlindTestTrack() {
        if (inBackground || released) return
        runCatching {
            btActivePlayer?.let { if (!it.isPlaying) it.start() }
        }
    }

    @Synchronized
    private fun stopBlindTestActiveOnly() {
        runCatching {
            btActivePlayer?.stop()
        }
        runCatching {
            btActivePlayer?.release()
            btActivePlayer = null
        }
    }

    @Synchronized
    override fun stopBlindTestTrack() {
        stopBlindTestActiveOnly()
        runCatching { btPreloadPlayer?.release() }
        btPreloadPlayer = null
        btPreloadedUrl = null
        btPreloadReady = false
    }

    @Synchronized
    private fun playSoifLoungeBgm(index: Int = soifTrackIndex) {
        if (released || inBackground) return
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
        val track = soifTracks[index % soifTracks.size]
        runCatching {
            context.assets.openFd("tv/soif_de_pouvoir/sfx/$track.mp3").use { afd ->
                bgmPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    isLooping = false
                    val amp = (musicVolume * 0.72f).coerceIn(0f, 1f)
                    setVolume(amp, amp)
                    setOnCompletionListener {
                        if (musicEnabled && !released && musicMode == MusicMode.SOIF_DE_POUVOIR) {
                            soifTrackIndex = (soifTrackIndex + 1) % soifTracks.size
                            playSoifLoungeBgm(soifTrackIndex)
                        }
                    }
                    prepare()
                    if (soifTempoSpeed != 1.0f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        runCatching {
                            val p = playbackParams
                            p.speed = soifTempoSpeed
                            playbackParams = p
                        }
                    }
                    if (musicEnabled) start()
                }
            }
            Log.i("PartyAudioManager", "Playing SOIF BGM ${(index % soifTracks.size) + 1}/${soifTracks.size}: $track.mp3 (speed=$soifTempoSpeed)")
        }.onFailure { e ->
            Log.w("PartyAudioManager", "Failed to load $track.mp3: ${e.message}")
        }
    }

    fun setSoifTempoSpeed(speed: Float) {
        soifTempoSpeed = speed.coerceIn(0.8f, 1.4f)
        if (musicMode != MusicMode.SOIF_DE_POUVOIR || released) return
        runCatching {
            bgmPlayer?.let { mp ->
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    val params = mp.playbackParams
                    params.speed = soifTempoSpeed
                    mp.playbackParams = params
                }
            }
        }
    }

    @Synchronized
    private fun playLobbyBgm() {
        if (released || inBackground) return
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
        runCatching {
            val afd = runCatching { context.assets.openFd("tv/sfx/aperotv.mp3") }
                .getOrElse { context.assets.openFd("tv/sfx/lobby_bgm.ogg") }
            afd.use {
                bgmPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    isLooping = true
                    val amp = (musicVolume * 0.44f).coerceIn(0f, 1f)
                    setVolume(amp, amp)
                    prepare()
                    if (musicEnabled) start()
                }
            }
            Log.i("PartyAudioManager", "Playing LOBBY BGM: lobby_bgm.wav")
        }.onFailure { e ->
            Log.w("PartyAudioManager", "Failed to load lobby_bgm.wav: ${e.message}")
        }
    }

    @Synchronized
    private fun playTrackAt(index: Int) {
        if (released || inBackground) return
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
        val trackName = bgmTracks[index % bgmTracks.size]
        runCatching {
            val afd = runCatching { context.assets.openFd("tv/sfx/$trackName.mp3") }
                .getOrElse { context.assets.openFd("tv/sfx/$trackName.ogg") }
            afd.use {
                bgmPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    isLooping = false
                    val mult = if (musicMode == MusicMode.SOIF_DE_POUVOIR) 0.72f else 0.46f
        val amp = (musicVolume * mult).coerceIn(0f, 1f)
                    setVolume(amp, amp)
                    setOnCompletionListener {
                        if (musicEnabled && !released) {
                            playNextTrack()
                        }
                    }
                    prepare()
                    if (musicEnabled) start()
                }
            }
            Log.i("PartyAudioManager", "Playing BGM track ${(index % bgmTracks.size) + 1}/${bgmTracks.size}: $trackName.wav")
        }.onFailure { e ->
            Log.w("PartyAudioManager", "Failed to load $trackName.wav: ${e.message}")
        }
    }

    fun playNextTrack() {
        if (musicMode != MusicMode.DRUNKOPOLY) return
        currentTrackIndex = (currentTrackIndex + 1) % bgmTracks.size
        playTrackAt(currentTrackIndex)
    }

    fun playSfx(name: String, rate: Float = 1.0f, volume: Float = 0.90f) {
        if (!sfxEnabled || inBackground) return
        val sfxScale = if (name.startsWith("soif_")) 0.34f else 1.0f
        val finalVol = (volume * sfxVolume * sfxScale).coerceIn(0f, 1f)
        if (finalVol <= 0.005f) return
        val id = sfxIds[name] ?: return
        runCatching {
            soundPool.play(id, finalVol, finalVol, 1, 0, rate.coerceIn(0.5f, 2.0f))
        }
    }

    fun setSfxVolume(v: Float): Float {
        sfxVolume = v.coerceIn(0f, 1f)
        sfxEnabled = sfxVolume > 0.01f
        return sfxVolume
    }

    fun setMusicVolume(v: Float): Float {
        musicVolume = v.coerceIn(0f, 1f)
        musicEnabled = musicVolume > 0.01f
        val mult = if (musicMode == MusicMode.SOIF_DE_POUVOIR) 0.72f else 0.46f
        val amp = (musicVolume * mult).coerceIn(0f, 1f)
        runCatching {
            bgmPlayer?.let { mp ->
                mp.setVolume(amp, amp)
                if (musicEnabled) {
                    if (!mp.isPlaying) mp.start()
                } else {
                    if (mp.isPlaying) mp.pause()
                }
            }
            btActivePlayer?.setVolume(
                if (musicEnabled) musicVolume.coerceIn(0.15f, 1f) else 0f,
                if (musicEnabled) musicVolume.coerceIn(0.15f, 1f) else 0f
            )
        }
        return musicVolume
    }

    fun toggleSfx(): Boolean {
        sfxEnabled = !sfxEnabled
        return sfxEnabled
    }

    fun toggleMusic(): Boolean {
        musicEnabled = !musicEnabled
        runCatching {
            bgmPlayer?.let { mp ->
                if (musicEnabled) {
                    if (!mp.isPlaying) mp.start()
                } else {
                    if (mp.isPlaying) mp.pause()
                }
            }
        }
        return musicEnabled
    }

    @Synchronized
    fun onAppBackground() {
        inBackground = true
        runCatching { soundPool.autoPause() }
        runCatching {
            bgmPlayer?.let { mp -> if (mp.isPlaying) mp.pause() }
            btActivePlayer?.let { mp -> if (mp.isPlaying) mp.pause() }
        }
        Log.i("PartyAudioManager", "App moved to background: audio paused")
    }

    @Synchronized
    fun onAppForeground() {
        inBackground = false
        if (released) return
        runCatching { soundPool.autoResume() }
        if (musicEnabled) {
            runCatching {
                bgmPlayer?.let { mp -> if (!mp.isPlaying) mp.start() }
                    ?: when (musicMode) {
                        MusicMode.LOBBY -> playLobbyBgm()
                        MusicMode.SOIF_DE_POUVOIR -> playSoifLoungeBgm()
                        MusicMode.DRUNKOPOLY -> playTrackAt(currentTrackIndex)
                        MusicMode.BLINDTEST -> Unit
                        else -> playStageBgm(musicMode, gameStageIndex)
                    }
            }
        }
        Log.i("PartyAudioManager", "App returned to foreground: audio resumed (music=$musicEnabled)")
    }

    fun release() {
        released = true
        bgmFadeJob?.cancel()
        audioScope.cancel()
        runCatching { soundPool.release() }
        runCatching {
            bgmPlayer?.stop()
            bgmPlayer?.release()
            bgmPlayer = null
        }
        stopBlindTestTrack()
    }
}
