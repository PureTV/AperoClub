package com.partytv.app.games.blindtest

import kotlinx.serialization.Serializable

@Serializable
enum class BlindTestMode(val id: String, val labelFr: String) {
    SHOW_TV("show_tv", "Mixte"),
    QCM("qcm", "100% QCM"),
    TYPING("typing", "100% Clavier"),
    BUZZER("buzzer", "100% Buzzer");

    companion object {
        fun fromId(id: String?): BlindTestMode = entries.firstOrNull { it.id == id } ?: SHOW_TV
    }
}

@Serializable
enum class BlindTestDifficulty(val id: String, val labelFr: String) {
    EASY("easy", "Hits"),
    BALANCED("balanced", "Équilibré"),
    EXPERT("expert", "Expert");

    companion object {
        fun fromId(id: String?): BlindTestDifficulty = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

@Serializable
enum class BlindTestRoundType {
    QCM,
    TYPING,
    BUZZER
}

@Serializable
enum class BlindTestQuestionTarget(val promptFr: String) {
    ARTIST("QUI CHANTE ?"),
    TITLE("QUEL EST LE TITRE ?"),
    EITHER("TITRE OU ARTISTE ?")
}

@Serializable
enum class BlindTestPhase {
    SETUP,
    LOADING,
    ROUND_INTRO,
    PLAYING,
    BUZZ_LOCKED,
    REVEAL,
    GAME_OVER,
    ERROR
}

data class BlindTestThemePreset(
    val id: String,
    val label: String,
    val query: String,
    val curatedPlaylistIds: List<Long> = emptyList()
)

object BlindTestThemes {
    val presets = listOf(
        BlindTestThemePreset("annees_80", "Années 80", "annees 80", listOf(1163842311L, 16112903783L, 1413309725L)),
        BlindTestThemePreset("annees_90", "Années 90", "annees 90", listOf(1251125011L, 13717537941L)),
        BlindTestThemePreset("annees_2000", "Années 2000", "annees 2000", listOf(751764391L, 713806955L, 248297032L)),
        BlindTestThemePreset("annees_2010", "Années 2010", "en mode 2010", listOf(2051712324L, 6952926004L)),
        BlindTestThemePreset("rap_fr", "Rap FR", "classiques rap francais", listOf(2897264566L, 12438553743L)),
        BlindTestThemePreset("pop_rock", "Pop / Rock", "pop rock classics", listOf(1771076742L, 8821299062L, 1413309725L)),
        BlindTestThemePreset("variete_fr", "Variété FR", "variete francaise classiques", listOf(10245705382L, 15937071503L)),
        BlindTestThemePreset("electro_club", "Électro / Club", "electro dance hits", listOf(2249258602L, 1495242491L, 12134756071L))
    )

    fun resolve(themeId: String, customQuery: String): Triple<String, String, List<Long>> {
        val custom = customQuery.trim()
        if (custom.isNotEmpty()) {
            return Triple(custom.uppercase(), custom, emptyList())
        }
        val preset = presets.firstOrNull { it.id == themeId } ?: presets[1]
        return Triple(preset.label.uppercase(), preset.query, preset.curatedPlaylistIds)
    }
}

data class BlindTestConfig(
    val themeId: String = "annees_90",
    val customQuery: String = "",
    val roundCount: Int = 15,
    val difficulty: BlindTestDifficulty = BlindTestDifficulty.BALANCED,
    val clipSeconds: Int = 15,
    val mode: BlindTestMode = BlindTestMode.SHOW_TV,
    val aperoMode: Boolean = false
)

data class BlindTestTrack(
    val id: Long,
    val title: String,
    val cleanTitle: String,
    val artist: String,
    val artistId: Long = 0L,
    val sourcePlaylistId: Long = 0L,
    val album: String,
    val coverBig: String,
    val coverXl: String,
    val previewUrl: String,
    val rank: Long,
    val releaseYear: Int? = null,
    val musicalShow: String? = null,
    val extraArtists: List<String> = emptyList()
) {
    fun displayArtistWithShow(): String {
        val show = musicalShow?.takeIf { it.isNotBlank() } ?: return artist
        val allSingers = (listOf(artist) + extraArtists)
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(show, ignoreCase = true) }
            .distinctBy { it.lowercase() }
        return if (allSingers.isEmpty()) show else "$show (${allSingers.take(3).joinToString(", ")})"
    }
}

@Serializable
data class BlindTestQcmOption(
    val id: String,
    val label: String
)

@Serializable
data class BlindTestPlayerView(
    val id: String,
    val name: String,
    val colorHex: String,
    val avatar: String,
    val selfieBase64: String? = null,
    val isHost: Boolean,
    val isBot: Boolean,
    val score: Int,
    val roundDelta: Int,
    val streak: Int,
    val answered: Boolean,
    val answeredCorrect: Boolean,
    val lockedOut: Boolean,
    val buzzed: Boolean
)

@Serializable
data class BlindTestRevealInfo(
    val title: String,
    val artist: String,
    val album: String,
    val coverUrl: String,
    val winnerName: String? = null,
    val winnerDelta: Int = 0
)

@Serializable
data class BlindTestStatePayload(
    val type: String = "blindtest_state",
    val phase: BlindTestPhase,
    val round: Int,
    val totalRounds: Int,
    val themeLabel: String,
    val roundType: BlindTestRoundType,
    val questionPrompt: String,
    val remainingMs: Long,
    val totalMs: Long,
    val isAudioPlaying: Boolean,
    val qcmOptions: List<BlindTestQcmOption> = emptyList(),
    val correctOptionId: String? = null,
    val buzzedPlayerId: String? = null,
    val buzzedPlayerName: String? = null,
    val buzzedPlayerColor: String? = null,
    val reveal: BlindTestRevealInfo? = null,
    val players: List<BlindTestPlayerView> = emptyList(),
    val myPlayerId: String? = null,
    val mySelectedOptionId: String? = null,
    val myTypingFeedback: String? = null, // "CLOSE", "WRONG", "CORRECT"
    val myTypingMessage: String? = null,
    val myHostAnswerHint: String? = null,
    val arbitratorId: String? = null,
    val arbitratorName: String? = null,
    val myIsArbitrator: Boolean = false,
    val myLockedOut: Boolean = false,
    val aperoMode: Boolean = false,
    val aperoGage: String? = null,
    val errorMessage: String? = null,
    val winnerName: String? = null,
    val hostName: String = "",
    val configThemeId: String = "annees_90",
    val configCustomQuery: String = "",
    val configRoundCount: Int = 15,
    val configDifficulty: String = "balanced",
    val configClipSeconds: Int = 15,
    val configMode: String = "show_tv"
)
