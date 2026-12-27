package com.partytv.app.core

import android.content.Context
import com.partytv.app.games.soifdepouvoir.SoifDePouvoirEngine
import com.partytv.app.games.soifdepouvoir.SoifMode
import com.partytv.app.games.soifdepouvoir.SoifStatePayload
import com.partytv.app.games.drunkopoly.DrunkopolyBoard
import com.partytv.app.games.drunkopoly.DrunkopolyEngine
import com.partytv.app.games.poker.PokerEngine
import com.partytv.app.games.poker.PokerStatePayload
import com.partytv.app.games.picasso.PicassoEngine
import com.partytv.app.games.picasso.PicassoPhase
import com.partytv.app.games.picasso.PicassoStatePayload
import com.partytv.app.games.dixcord.DixCordEngine
import com.partytv.app.games.dixcord.DixCordPhase
import com.partytv.app.games.dixcord.DixCordStatePayload
import com.partytv.app.games.bancal.BancalEngine
import com.partytv.app.games.bancal.BancalPhase
import com.partytv.app.games.bancal.BancalStatePayload
import com.partytv.app.games.mieuxavant.MieuxAvantConfig
import com.partytv.app.games.mieuxavant.MieuxAvantEngine
import com.partytv.app.games.mieuxavant.MieuxAvantStatePayload
import com.partytv.app.games.sansgene.SansGeneEngine
import com.partytv.app.games.sansgene.SansGenePhase
import com.partytv.app.games.sansgene.SansGeneStatePayload
import com.partytv.app.games.solo.SoloEngine
import com.partytv.app.games.solo.SoloPhase
import com.partytv.app.games.solo.SoloStatePayload
import com.partytv.app.games.casseroyal.CassePhase
import com.partytv.app.games.casseroyal.CasseRoyalEngine
import com.partytv.app.games.casseroyal.CasseStatePayload
import com.partytv.app.games.blindtest.BlindTestConfig
import com.partytv.app.games.blindtest.BlindTestDifficulty
import com.partytv.app.games.blindtest.BlindTestEngine
import com.partytv.app.games.blindtest.BlindTestMode
import com.partytv.app.games.blindtest.BlindTestStatePayload
import com.partytv.app.games.undercover.UndercoverEngine
import com.partytv.app.games.undercover.UndercoverPhase
import com.partytv.app.games.undercover.UndercoverStatePayload
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class PartyServer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private var server: ApplicationEngine? = null
    private val sessions = ConcurrentHashMap<String, DefaultWebSocketServerSession>()
    private val openClients = ConcurrentHashMap.newKeySet<DefaultWebSocketServerSession>()
    private val disconnectGraceJobs = ConcurrentHashMap<String, Job>()
    private val tvObservers = ConcurrentHashMap.newKeySet<DefaultWebSocketServerSession>()

    private val _phase = MutableStateFlow(AppPhase.LOBBY)
    val phase: StateFlow<AppPhase> = _phase.asStateFlow()

    private val _selectedGameId = MutableStateFlow("drunkopoly")
    val selectedGameId: StateFlow<String> = _selectedGameId.asStateFlow()

    private val _activeGameId = MutableStateFlow("drunkopoly")
    val activeGameId: StateFlow<String> = _activeGameId.asStateFlow()

    private val _pokerFormat = MutableStateFlow("normal")
    val pokerFormat: StateFlow<String> = _pokerFormat.asStateFlow()

    private val _ucPacks = MutableStateFlow(listOf("classique", "food", "pop", "voyage", "sport"))
    private val _ucMrWhite = MutableStateFlow(true)
    private val _ucUndercoverCount = MutableStateFlow(0)
    private val _casseAperoMode = MutableStateFlow(false)
    private val _drunkAlcootest = MutableStateFlow(false)

    private val _soloStacking = MutableStateFlow(true)
    private val _soloZeroSeven = MutableStateFlow(false)

    private val _pokerTurnSeconds = MutableStateFlow(0)

    private val _players = MutableStateFlow<List<Player>>(emptyList())
    val players: StateFlow<List<Player>> = _players.asStateFlow()

    private val _pokerTvState = MutableStateFlow<PokerStatePayload?>(null)
    val pokerTvState: StateFlow<PokerStatePayload?> = _pokerTvState.asStateFlow()

    private val _soloTvState = MutableStateFlow<SoloStatePayload?>(null)
    val soloTvState: StateFlow<SoloStatePayload?> = _soloTvState.asStateFlow()

    private val _undercoverTvState = MutableStateFlow<UndercoverStatePayload?>(null)
    val undercoverTvState: StateFlow<UndercoverStatePayload?> = _undercoverTvState.asStateFlow()

    private val _casseRoyalTvState = MutableStateFlow<CasseStatePayload?>(null)
    val casseRoyalTvState: StateFlow<CasseStatePayload?> = _casseRoyalTvState.asStateFlow()

    private val _soifTvState = MutableStateFlow<SoifStatePayload?>(null)
    val soifTvState: StateFlow<SoifStatePayload?> = _soifTvState.asStateFlow()

    private val _soifMode = MutableStateFlow("turbo")
    val soifMode: StateFlow<String> = _soifMode.asStateFlow()

    private val _btTheme = MutableStateFlow("annees_90")
    private val _btCustomQuery = MutableStateFlow("")
    private val _btRoundCount = MutableStateFlow(15)
    private val _btDifficulty = MutableStateFlow("balanced")
    private val _btClipSeconds = MutableStateFlow(15)
    private val _btMode = MutableStateFlow("show_tv")
    private val _btAperoMode = MutableStateFlow(false)

    private val _blindTestTvState = MutableStateFlow<BlindTestStatePayload?>(null)
    val blindTestTvState: StateFlow<BlindTestStatePayload?> = _blindTestTvState.asStateFlow()

    private val _sgTargetScore = MutableStateFlow(7)
    private val _sgFreeCard = MutableStateFlow(true)
    private val _sgHandSize = MutableStateFlow(8)
    private val _sgMode = MutableStateFlow("mixte")

    private val _sansGeneTvState = MutableStateFlow<SansGeneStatePayload?>(null)
    val sansGeneTvState: StateFlow<SansGeneStatePayload?> = _sansGeneTvState.asStateFlow()

    private val _picassoDifficulty = MutableStateFlow("classique")
    private val _picassoDrawSeconds = MutableStateFlow(60)

    private val _picassoTvState = MutableStateFlow<PicassoStatePayload?>(null)
    val picassoTvState: StateFlow<PicassoStatePayload?> = _picassoTvState.asStateFlow()

    private val _dixCordRounds = MutableStateFlow(5)
    private val _dixCordWriteSeconds = MutableStateFlow(60)
    private val _dixCordLives = MutableStateFlow(4)

    private val _dixCordTvState = MutableStateFlow<DixCordStatePayload?>(null)
    val dixCordTvState: StateFlow<DixCordStatePayload?> = _dixCordTvState.asStateFlow()

    private val _bancalMode = MutableStateFlow("race30")
    private val _bancalDifficulty = MutableStateFlow("normal")
    private val _bancalAttacks = MutableStateFlow(true)
    private val _bancalRounds = MutableStateFlow(3)

    private val _bancalTvState = MutableStateFlow<BancalStatePayload?>(null)
    val bancalTvState: StateFlow<BancalStatePayload?> = _bancalTvState.asStateFlow()

    private val _maDecade = MutableStateFlow(1980)
    private val _maClipSeconds = MutableStateFlow(20)

    private val _mieuxAvantTvState = MutableStateFlow<MieuxAvantStatePayload?>(null)
    val mieuxAvantTvState: StateFlow<MieuxAvantStatePayload?> = _mieuxAvantTvState.asStateFlow()

    private val _showRulesOnStart = MutableStateFlow(true)
    val showRulesOnStart: StateFlow<Boolean> = _showRulesOnStart.asStateFlow()

    private val _rulesTvState = MutableStateFlow<RulesStatePayload?>(null)
    val rulesTvState: StateFlow<RulesStatePayload?> = _rulesTvState.asStateFlow()

    @Volatile private var pendingGameStartId: String? = null

    private val audioManager = PartyAudioManager(context)

    val updateManager = UpdateManager(
        context = context,
        onStateChanged = { scope.launch { broadcastLobbyState() } }
    )

    val drunkopolyEngine = DrunkopolyEngine(
        scope = scope,
        onStateChanged = { broadcastGameState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val pokerEngine = PokerEngine(
        scope = scope,
        onStateChanged = { broadcastPokerState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val undercoverEngine = UndercoverEngine(
        context = context,
        scope = scope,
        onStateChanged = { broadcastUndercoverState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val soloEngine = SoloEngine(
        scope = scope,
        onStateChanged = { broadcastSoloState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val casseRoyalEngine = CasseRoyalEngine(
        scope = scope,
        onStateChanged = { broadcastCasseRoyalState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val soifEngine = SoifDePouvoirEngine(
        scope = scope,
        onStateChanged = { state ->
            _soifTvState.value = state
            broadcastSoifState(state)
        },
        onSfx = { name, rate -> audioManager.playSfx(name, rate) },
        onTempoSpeed = { speed -> audioManager.setSoifTempoSpeed(speed) }
    )

    val blindTestEngine = BlindTestEngine(
        scope = scope,
        audioManager = audioManager,
        onStateChanged = { broadcastBlindTestState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val sansGeneEngine = SansGeneEngine(
        context = context,
        scope = scope,
        onStateChanged = { broadcastSansGeneState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val picassoEngine = PicassoEngine(
        context = context,
        scope = scope,
        onStateChanged = { broadcastPicassoState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val dixCordEngine = DixCordEngine(
        context = context,
        scope = scope,
        onStateChanged = { broadcastDixCordState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    val bancalEngine = BancalEngine(
        scope = scope,
        onStateChanged = { includeSelfies -> broadcastBancalState(includeSelfies) },
        onAttackSent = { targetId, attackEv -> sendBancalAttack(targetId, attackEv) },
        onSound = { name, rate -> audioManager.playSfx(name, rate) },
        onAudioStage = { stage ->
            if (_activeGameId.value == "bancal") {
                audioManager.setMusicMode(PartyAudioManager.MusicMode.BANCAL, stage)
            }
        }
    )

    val mieuxAvantEngine = MieuxAvantEngine(
        context = context,
        scope = scope,
        audioManager = audioManager,
        onStateChanged = { broadcastMieuxAvantState() },
        onSound = { name, rate -> audioManager.playSfx(name, rate) }
    )

    private var botCounter = 1

    fun start(port: Int = 8080) {
        if (server != null) return
        server = embeddedServer(CIO, port = port) {
            install(WebSockets) {
                pingPeriodMillis = 15_000L
                timeoutMillis = 45_000L
                maxFrameSize = Long.MAX_VALUE
            }
            routing {
                get("/") {
                    serveAsset(call, "web/index.html", ContentType.Text.Html)
                }
                get("/style.css") {
                    serveAsset(call, "web/style.css", ContentType.Text.CSS)
                }
                get("/app.js") {
                    serveAsset(call, "web/app.js", ContentType.Application.JavaScript)
                }
                get("/views/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    serveAsset(call, "web/views/$file", ContentType.Text.Html)
                }
                get("/js/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    serveAsset(call, "web/js/$file", ContentType.Application.JavaScript)
                }
                get("/css/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    serveAsset(call, "web/css/$file", ContentType.Text.CSS)
                }
                get("/pawns/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("pawns/$file").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.parse("image/webp")))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/cards_kit/sprites/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("cards_kit/sprites/$file").readBytes() }.getOrNull()
                    if (bytes != null) {
                        val ct = if (file.endsWith(".jpg", true) || file.endsWith(".jpeg", true)) ContentType.Image.JPEG else ContentType.Image.PNG
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/dice/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/dice/$file").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.parse("image/webp")))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/cover_drunkopoly.jpg") {
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/cover_drunkopoly.jpg").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Image.JPEG))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/mobile_hero_bg.jpg") {
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/mobile_hero_bg.jpg").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Image.JPEG))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/uc_mobile_bg.jpg") {
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/uc_mobile_bg.jpg").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Image.JPEG))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/solo_mobile_bg.jpg") {
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/solo_mobile_bg.jpg").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType.Image.JPEG))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/fonts/{file}") {
                    val file = call.parameters["file"]?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("web/fonts/$file").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.response.headers.append("Cache-Control", "public, max-age=86400")
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ContentType("font", "ttf")))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/health") {
                    call.respondText("OK", ContentType.Text.Plain)
                }
                get("/tv/index.html") {
                    serveAsset(call, "tv/index.html", ContentType.Text.Html)
                }
                get("/tv/tv.css") {
                    serveAsset(call, "tv/tv.css", ContentType.Text.CSS)
                }
                get("/tv/drunkopoly3d.js") {
                    serveAsset(call, "tv/drunkopoly3d.js", ContentType.Application.JavaScript)
                }
                get("/tv/three.min.js") {
                    serveAsset(call, "tv/three.min.js", ContentType.Application.JavaScript)
                }
                get("/tv/poker") {
                    serveAsset(call, "tv/poker.html", ContentType.Text.Html)
                }
                get("/tv/poker.html") {
                    serveAsset(call, "tv/poker.html", ContentType.Text.Html)
                }
                get("/tv/poker.css") {
                    serveAsset(call, "tv/poker.css", ContentType.Text.CSS)
                }
                get("/tv/poker3d.js") {
                    serveAsset(call, "tv/poker3d.js", ContentType.Application.JavaScript)
                }
                get("/tv/undercover.html") {
                    serveAsset(call, "tv/undercover.html", ContentType.Text.Html)
                }
                get("/tv/undercover.css") {
                    serveAsset(call, "tv/undercover.css", ContentType.Text.CSS)
                }
                get("/tv/undercover.js") {
                    serveAsset(call, "tv/undercover.js", ContentType.Application.JavaScript)
                }
                get("/tv/solo.html") {
                    serveAsset(call, "tv/solo.html", ContentType.Text.Html)
                }
                get("/tv/solo.css") {
                    serveAsset(call, "tv/solo.css", ContentType.Text.CSS)
                }
                get("/tv/solo.js") {
                    serveAsset(call, "tv/solo.js", ContentType.Application.JavaScript)
                }
                get("/api/demo/solo") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Sarah", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Théo", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "solo"
                    startSolo()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/undercover") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Sarah", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Théo", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "undercover"
                    startUndercover()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/poker") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar("cowboy", "wavy", "#5c3317", "#e8be9e", "#2e5d8a"), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar("sheriff", "short", "#3a2414", "#c9936b", "#a63c2b"), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar("bowler", "wavy", "#e0b75e", "#f5d4bc", "#c74c5b"), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar("bandana", "curly", "#1d1a18", "#8d5837", "#3a6b4c"), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Sarah", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar("cow", "bun", "#9c622c", "#e8be9e", "#6a4c93"), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Théo", PlayerColor.WHITE, "avatar_6", null, PokerAvatar("none", "mohawk", "#b84225", "#f5d4bc", "#2f6f7e"), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "poker"
                    _pokerFormat.value = "flash"
                    _pokerTurnSeconds.value = 30
                    startPoker()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/drunkopoly") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Sarah", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Théo", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "drunkopoly"
                    _activeGameId.value = "drunkopoly"
                    _phase.value = AppPhase.IN_GAME
                    drunkopolyEngine.startGame(demoPlayers)
                    audioManager.setMusicMode(PartyAudioManager.MusicMode.DRUNKOPOLY)
                    broadcastLobbyState()
                    broadcastGameState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/lobby") {
                    if (call.request.queryParameters["clean"] == "1") {
                        _players.value = emptyList()
                    }
                    returnToLobby()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/casseroyal/state") {
                    call.respondText(json.encodeToString(casseRoyalEngine.getStateFor(null)), ContentType.Application.Json)
                }
                get("/api/poker/state") {
                    call.respondText(json.encodeToString(pokerEngine.getStateFor(null)), ContentType.Application.Json)
                }
                get("/api/demo/casseroyal") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Sarah", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Théo", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "casse_royal"
                    startCasseRoyal()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/aperotycoon") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Maxime", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Lucas", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "soif_de_pouvoir"
                    startSoifDePouvoir()
                    val zoomPreview = call.request.queryParameters["zoom"] == "1"
                    val triplePreview = call.request.queryParameters["triple"] == "1"
                    soifEngine.seedDemoShowcase(zoomBuyPreview = zoomPreview, triplePreview = triplePreview)
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/select_soif") {
                    _selectedGameId.value = "soif_de_pouvoir"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/select_blindtest") {
                    _selectedGameId.value = "blindtest"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/blindtest") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Léa", PlayerColor.PURPLE, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Max", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Chloé", PlayerColor.YELLOW, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "blindtest"
                    val forceMode = call.request.queryParameters["mode"]
                    val phaseParam = call.request.queryParameters["phase"]
                    startBlindTest(demoForceMode = forceMode, openSetupOnly = (phaseParam == "setup"))
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/blindtest/state") {
                    val st = _blindTestTvState.value
                    if (st != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "blindtest") {
                        call.respondText(json.encodeToString(st), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/demo/select_sansgene") {
                    _selectedGameId.value = "sans_gene"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/sansgene") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.GREEN, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Léa", PlayerColor.RED, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Max", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Chloé", PlayerColor.YELLOW, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "sans_gene"
                    startSansGene()
                    val mode = call.request.queryParameters["mode"]
                    if (!mode.isNullOrBlank()) {
                        sansGeneEngine.seedDemoShowcase(mode)
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/sansgene/state") {
                    val pid = call.request.queryParameters["pid"]
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "sans_gene") {
                        call.respondText(json.encodeToString(sansGeneEngine.getStateFor(pid)), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/demo/select_picasso") {
                    _selectedGameId.value = "picasso"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/picasso") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.YELLOW, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Léa", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Chloé", PlayerColor.BLUE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Papa", PlayerColor.PURPLE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "picasso"
                    val diff = call.request.queryParameters["difficulty"] ?: "classique"
                    _picassoDifficulty.value = diff
                    _picassoDrawSeconds.value = call.request.queryParameters["seconds"]?.toIntOrNull() ?: 60
                    startPicasso()
                    val mode = call.request.queryParameters["mode"]
                    if (!mode.isNullOrBlank()) {
                        picassoEngine.seedDemoShowcase(mode)
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/picasso/state") {
                    val pid = call.request.queryParameters["pid"]
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "picasso") {
                        call.respondText(json.encodeToString(picassoEngine.getStateFor(pid)), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/demo/select_dixcord") {
                    _selectedGameId.value = "dix_cord"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/dixcord") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.BLUE, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Chloé", PlayerColor.RED, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Lucas", PlayerColor.YELLOW, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Maman", PlayerColor.PURPLE, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Papa", PlayerColor.BLUE, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Léa", PlayerColor.GREEN, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "dix_cord"
                    call.request.queryParameters["rounds"]?.toIntOrNull()?.let { _dixCordRounds.value = it.coerceIn(1, 10) }
                    call.request.queryParameters["seconds"]?.toIntOrNull()?.let { _dixCordWriteSeconds.value = it }
                    call.request.queryParameters["lives"]?.toIntOrNull()?.let { _dixCordLives.value = it.coerceIn(2, 6) }
                    startDixCord()
                    val mode = call.request.queryParameters["mode"]
                    if (!mode.isNullOrBlank()) {
                        dixCordEngine.seedDemoShowcase(mode)
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/dixcord/state") {
                    val pid = call.request.queryParameters["pid"]
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "dix_cord") {
                        call.respondText(json.encodeToString(dixCordEngine.getStateFor(pid)), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/tv/bancal_tv.html") {
                    serveAsset(call, "tv/bancal_tv.html", ContentType.Text.Html)
                }
                get("/bancal_mobile.html") {
                    serveAsset(call, "web/bancal_mobile.html", ContentType.Text.Html)
                }
                get("/api/bancal/state") {
                    val pid = call.request.queryParameters["pid"]
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                        call.respondText(json.encodeToString(bancalEngine.getStateFor(pid, includeSelfies = true)), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/bancal/qr.png") {
                    val url = NetworkUtils.getServerUrl(8080)
                    val androidBmp = QrCodeGenerator.generateAndroidBitmap(url, 256)
                    val baos = java.io.ByteArrayOutputStream()
                    androidBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
                    call.response.headers.append("Cache-Control", "no-store")
                    call.respond(io.ktor.http.content.ByteArrayContent(baos.toByteArray(), ContentType.Image.PNG))
                }
                get("/api/player/{id}/avatar") {
                    val pid = call.parameters["id"] ?: ""
                    val player = _players.value.find { it.id == pid }
                    val b64 = player?.selfieBase64
                    if (!b64.isNullOrBlank()) {
                        val ct = when {
                            b64.startsWith("data:image/png") -> ContentType.Image.PNG
                            b64.startsWith("data:image/webp") -> ContentType.parse("image/webp")
                            else -> ContentType.Image.JPEG
                        }
                        val rawB64 = b64.substringAfter("base64,", b64)
                        val bytes = runCatching { android.util.Base64.decode(rawB64, android.util.Base64.DEFAULT) }.getOrNull()
                        if (bytes != null) {
                            call.response.headers.append("Cache-Control", "no-store")
                            call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                            return@get
                        }
                    }
                    val av = player?.avatar?.takeIf { it.startsWith("avatar_") } ?: "avatar_1"
                    val avBytes = runCatching { this@PartyServer.context.assets.open("tv/tex/$av.jpg").readBytes() }.getOrNull()
                    if (avBytes != null) {
                        call.response.headers.append("Cache-Control", "public, max-age=3600")
                        call.respond(io.ktor.http.content.ByteArrayContent(avBytes, ContentType.Image.JPEG))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/api/demo/select_bancal") {
                    _selectedGameId.value = "bancal"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/mieux_avant/state") {
                    val pid = call.request.queryParameters["pid"]
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                        call.respondText(json.encodeToString(mieuxAvantEngine.getStateFor(pid, includeSelfies = false)), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"phase\":\"NONE\"}", ContentType.Application.Json)
                    }
                }
                get("/api/demo/select_mieux_avant") {
                    _selectedGameId.value = "mieux_avant"
                    broadcastLobbyState()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/mieux_avant_advance") {
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                        mieuxAvantEngine.advanceForTest()
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/mieux_avant") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.BLUE, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Chloé", PlayerColor.RED, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Lucas", PlayerColor.YELLOW, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Léa", PlayerColor.GREEN, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Maman", PlayerColor.PURPLE, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Papa", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "mieux_avant"
                    call.request.queryParameters["decade"]?.toIntOrNull()?.let { if (it in listOf(1960, 1970, 1980, 1990, 2000, 2010)) _maDecade.value = it }
                    call.request.queryParameters["clipSeconds"]?.toIntOrNull()?.let { if (it in listOf(10, 15, 20)) _maClipSeconds.value = it }
                    startMieuxAvant()
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/bancal_advance") {
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                        bancalEngine.advanceRoundForTest()
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/demo/bancal") {
                    val demoPlayers = listOf(
                        Player("p1", "Alex", PlayerColor.BLUE, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                        Player("bot_1", "Chloé", PlayerColor.RED, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_2", "Lucas", PlayerColor.YELLOW, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_3", "Léa", PlayerColor.GREEN, "avatar_5", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_4", "Maman", PlayerColor.PURPLE, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                        Player("bot_5", "Papa", PlayerColor.WHITE, "avatar_6", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                    )
                    _players.value = demoPlayers
                    _selectedGameId.value = "bancal"
                    call.request.queryParameters["mode"]?.let { if (it in listOf("race30", "survival")) _bancalMode.value = it }
                    call.request.queryParameters["difficulty"]?.let { if (it in listOf("normal", "unstable")) _bancalDifficulty.value = it }
                    call.request.queryParameters["attacks"]?.toBooleanStrictOrNull()?.let { _bancalAttacks.value = it }
                    call.request.queryParameters["rounds"]?.toIntOrNull()?.let { if (it in listOf(1, 3, 5)) _bancalRounds.value = it }
                    startBancal()
                    val phaseParam = call.request.queryParameters["phase"]
                    if (!phaseParam.isNullOrBlank()) {
                        bancalEngine.seedDemoShowcase(phaseParam)
                    }
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/api/picasso/img") {
                    val c = call.request.queryParameters["c"]?.toIntOrNull() ?: -1
                    val s = call.request.queryParameters["s"]?.toIntOrNull() ?: -1
                    val dataUrl = picassoEngine.getStepImageDataUrl(c, s)
                    if (!dataUrl.isNullOrBlank()) {
                        val ct = when {
                            dataUrl.startsWith("data:image/webp") -> ContentType.parse("image/webp")
                            dataUrl.startsWith("data:image/jpeg") -> ContentType.Image.JPEG
                            else -> ContentType.Image.PNG
                        }
                        val b64 = dataUrl.substringAfter("base64,", dataUrl)
                        val bytes = runCatching { android.util.Base64.decode(b64, android.util.Base64.DEFAULT) }.getOrNull()
                        if (bytes != null) {
                            call.response.headers.append("Cache-Control", "no-store")
                            call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                        } else {
                            call.respondText("Bad image", ContentType.Text.Plain, HttpStatusCode.NotFound)
                        }
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/api/soif/tiles") {
                    call.respondText(json.encodeToString(com.partytv.app.games.soifdepouvoir.SoifDePouvoirBoard.tiles), ContentType.Application.Json)
                }
                get("/api/soif/state") {
                    val st = _soifTvState.value
                    if (st != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "soif_de_pouvoir") {
                        val payloadJson = kotlinx.serialization.json.Json.encodeToString(SoifStatePayload.serializer(), st)
                        call.respondText("""{"type":"soif_state","payload":$payloadJson}""", ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/rules/bundle") {
                    val gid = call.request.queryParameters["gameId"] ?: _activeGameId.value
                    val bundle = GameRulesCatalog.buildBundle(gid, buildRulesConfigSnapshot())
                    if (bundle != null) {
                        call.respondText(json.encodeToString(bundle), ContentType.Application.Json)
                    } else {
                        call.respondText("{\"type\":\"none\"}", ContentType.Application.Json)
                    }
                }
                get("/api/rules/state") {
                    val st = _rulesTvState.value ?: RulesStatePayload(activeOnTv = false)
                    call.respondText(json.encodeToString(st), ContentType.Application.Json)
                }
                get("/api/demo/rules") {
                    val gid = call.request.queryParameters["game"] ?: "casse_royal"
                    val pageIdx = call.request.queryParameters["page"]?.toIntOrNull() ?: 0
                    call.request.queryParameters["stacking"]?.toBooleanStrictOrNull()?.let { _soloStacking.value = it }
                    call.request.queryParameters["zeroSeven"]?.toBooleanStrictOrNull()?.let { _soloZeroSeven.value = it }
                    call.request.queryParameters["mrwhite"]?.toBooleanStrictOrNull()?.let { _ucMrWhite.value = it }
                    call.request.queryParameters["soifMode"]?.let { _soifMode.value = it }
                    call.request.queryParameters["casseApero"]?.toBooleanStrictOrNull()?.let { _casseAperoMode.value = it }
                    call.request.queryParameters["sgFreeCard"]?.toBooleanStrictOrNull()?.let { _sgFreeCard.value = it }
                    call.request.queryParameters["drunkAlcootest"]?.toBooleanStrictOrNull()?.let { _drunkAlcootest.value = it }
                    if (_players.value.size < 4) {
                        _players.value = listOf(
                            Player("p1", "Alex", PlayerColor.RED, "avatar_1", null, PokerAvatar(), isHost = true, isBot = false, connected = true),
                            Player("bot_1", "Léa", PlayerColor.BLUE, "avatar_2", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                            Player("bot_2", "Max", PlayerColor.GREEN, "avatar_3", null, PokerAvatar(), isHost = false, isBot = true, connected = true),
                            Player("bot_3", "Chloé", PlayerColor.YELLOW, "avatar_4", null, PokerAvatar(), isHost = false, isBot = true, connected = true)
                        )
                    }
                    _selectedGameId.value = gid
                    openRulesOverlay(gid, pageIdx = pageIdx, blockingStart = true)
                    call.respondText("{\"ok\":true}", ContentType.Application.Json)
                }
                get("/tv/soif_de_pouvoir/{path...}") {
                    val rel = call.parameters.getAll("path")?.joinToString("/")?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("tv/soif_de_pouvoir/$rel").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.response.headers.append("Cache-Control", "public, max-age=86400")
                        val ct = when {
                            rel.endsWith(".png", ignoreCase = true) -> ContentType.Image.PNG
                            rel.endsWith(".webp", ignoreCase = true) -> ContentType.parse("image/webp")
                            else -> ContentType.Image.JPEG
                        }
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/tv/tex/{name}") {
                    val name = call.parameters["name"] ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("tv/tex/$name").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.response.headers.append("Cache-Control", "public, max-age=86400")
                        val ct = when {
                            name.endsWith(".png", ignoreCase = true) -> ContentType.Image.PNG
                            name.endsWith(".webp", ignoreCase = true) -> ContentType.parse("image/webp")
                            else -> ContentType.Image.JPEG
                        }
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/drunkopoly/{name}") {
                    val name = call.parameters["name"]?.replace("..", "") ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("drunkopoly/$name").readBytes() }.getOrNull()
                    if (bytes != null) {
                        call.response.headers.append("Cache-Control", "public, max-age=86400")
                        val ct = if (name.endsWith(".webp", ignoreCase = true)) ContentType.parse("image/webp") else ContentType.Application.Json
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/tv/sfx/{name}") {
                    val name = call.parameters["name"] ?: ""
                    val bytes = runCatching { this@PartyServer.context.assets.open("tv/sfx/$name").readBytes() }.getOrNull()
                    if (bytes != null) {
                        val ct = if (name.endsWith(".ogg")) ContentType("audio", "ogg") else ContentType("audio", "wav")
                        call.respond(io.ktor.http.content.ByteArrayContent(bytes, ct))
                    } else {
                        call.respondText("Not found", ContentType.Text.Plain, HttpStatusCode.NotFound)
                    }
                }
                get("/api/drunkopoly/tiles") {
                    call.respondText(json.encodeToString(DrunkopolyBoard.tiles), ContentType.Application.Json)
                }
                get("/api/drunkopoly/state") {
                    if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "drunkopoly") {
                        call.respondText(json.encodeToString(drunkopolyEngine.state.value), ContentType.Application.Json)
                    } else {
                        call.respondText("{}", ContentType.Application.Json)
                    }
                }
                webSocket("/ws") {
                    var boundPlayerId: String? = null
                    openClients.add(this)
                    runCatching { send(Frame.Text(json.encodeToString(buildLobbyPayload(null)))) }
                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                val text = frame.readText()
                                val msg = runCatching { json.decodeFromString<ClientMessage>(text) }.getOrNull()
                                    ?: continue
                                when (msg.type) {
                                    "tv_watch" -> {
                                        tvObservers.add(this)
                                        if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "poker") {
                                            send(Frame.Text(json.encodeToString(pokerEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "undercover") {
                                            send(Frame.Text(json.encodeToString(undercoverEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "solo") {
                                            send(Frame.Text(json.encodeToString(soloEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "casse_royal") {
                                            send(Frame.Text(json.encodeToString(casseRoyalEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "sans_gene") {
                                            send(Frame.Text(json.encodeToString(sansGeneEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "picasso") {
                                            send(Frame.Text(json.encodeToString(picassoEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "dix_cord") {
                                            send(Frame.Text(json.encodeToString(dixCordEngine.getStateFor(null))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                                            send(Frame.Text(json.encodeToString(bancalEngine.getStateFor(null, includeSelfies = true))))
                                        } else if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            send(Frame.Text(json.encodeToString(mieuxAvantEngine.getStateFor(null, includeSelfies = true))))
                                        } else {
                                            send(Frame.Text(json.encodeToString(drunkopolyEngine.state.value)))
                                        }
                                    }
                                    "join" -> {
                                        val player = handleJoin(msg, this)
                                        if (player != null) {
                                            boundPlayerId = player.id
                                            if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "soif_de_pouvoir") {
                                                _soifTvState.value?.let { st ->
                                                    val payloadJson = kotlinx.serialization.json.Json.encodeToString(SoifStatePayload.serializer(), st)
                                                    send(Frame.Text("""{"type":"soif_state","payload":$payloadJson}"""))
                                                }
                                            }
                                        }
                                    }
                                    "reclaim_player" -> {
                                        val targetId = msg.playerId ?: msg.choice ?: continue
                                        val player = handleReclaim(targetId, this)
                                        if (player != null) {
                                            boundPlayerId = player.id
                                        }
                                    }
                                    "update_profile" -> {
                                        val pid = boundPlayerId
                                        if (pid != null) {
                                            val current = _players.value
                                            val updated = current.map { p ->
                                                if (p.id == pid) {
                                                    val cleanName = msg.name?.trim()?.take(16)?.ifBlank { p.name } ?: p.name
                                                    val validColor = msg.color?.takeIf { c -> current.none { it.id != pid && it.color == c } } ?: p.color
                                                    p.copy(
                                                        name = cleanName,
                                                        color = validColor,
                                                        avatar = msg.avatar ?: p.avatar,
                                                        pokerAvatar = msg.pokerAvatar ?: p.pokerAvatar
                                                    )
                                                } else p
                                            }
                                            _players.value = updated
                                            broadcastLobbyState()
                                        }
                                    }
                                    "select_game" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId) && msg.gameId in listOf("drunkopoly", "poker", "undercover", "solo", "casse_royal", "soif_de_pouvoir", "blindtest", "sans_gene", "picasso", "dix_cord", "bancal", "mieux_avant")) {
                                            _selectedGameId.value = msg.gameId!!
                                            broadcastLobbyState()
                                        }
                                    }
                                    "mieux_avant_config" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) {
                                            msg.maDecade?.let { if (it in listOf(1960, 1970, 1980, 1990, 2000, 2010)) _maDecade.value = it }
                                            msg.maClipSeconds?.let { if (it in listOf(10, 15, 20)) _maClipSeconds.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "mieux_avant_select" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        val idx = msg.maTrackIndex
                                        if (pid != null && idx != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.selectTrack(pid, idx)
                                        }
                                    }
                                    "mieux_avant_vote" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.lockVote(pid, msg.maTrackIndex)
                                        }
                                    }
                                    "mieux_avant_skip_track" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.skipTrack(pid)
                                        }
                                    }
                                    "mieux_avant_skip_vote" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.skipVote(pid)
                                        }
                                    }
                                    "mieux_avant_skip_reveal" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.skipReveal(pid)
                                        }
                                    }
                                    "mieux_avant_finale_preview" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        val idx = msg.maTrackIndex
                                        if (pid != null && idx != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "mieux_avant") {
                                            mieuxAvantEngine.previewFinaleTrack(pid, idx)
                                        }
                                    }
                                    "bancal_config" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) {
                                            msg.bancalMode?.let { if (it in listOf("race30", "survival")) _bancalMode.value = it }
                                            msg.bancalDifficulty?.let { if (it in listOf("normal", "unstable")) _bancalDifficulty.value = it }
                                            msg.bancalAttacks?.let { _bancalAttacks.value = it }
                                            msg.bancalRounds?.let { if (it in listOf(1, 3, 5)) _bancalRounds.value = it }
                                            if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                                                bancalEngine.updateConfig(
                                                    mode = msg.bancalMode,
                                                    difficulty = msg.bancalDifficulty,
                                                    attacksEnabled = msg.bancalAttacks,
                                                    totalRounds = msg.bancalRounds
                                                )
                                            }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "bancal_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                                            bancalEngine.handleAction(pid, msg.action ?: "", isHostOverride = isHost(pid))
                                        }
                                    }
                                    "bancal_push", "bancal_state_push" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                                            bancalEngine.handleStatePush(
                                                playerId = pid,
                                                height = msg.height ?: msg.bancalHeight ?: 0f,
                                                lives = msg.lives ?: 3,
                                                state = msg.state,
                                                nextType = msg.nextType,
                                                blocks = msg.blocks
                                            )
                                        }
                                    }
                                    "sendAttack", "bancal_attack" -> {
                                        val pid = boundPlayerId ?: msg.playerId ?: msg.from
                                        val toId = msg.to ?: msg.targetId
                                        val atk = msg.attackType ?: msg.choice
                                        if (pid != null && toId != null && atk != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
                                            bancalEngine.handleAttack(pid, toId, atk)
                                        }
                                    }
                                    "dix_cord_config" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) {
                                            msg.dixCordRounds?.let { if (it in listOf(3, 5, 7)) _dixCordRounds.value = it }
                                            msg.dixCordWriteSeconds?.let { if (it in listOf(0, 45, 60, 90)) _dixCordWriteSeconds.value = it }
                                            msg.dixCordLives?.let { if (it in listOf(3, 4, 5)) _dixCordLives.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "dix_cord_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "dix_cord") {
                                            val payload = msg.text ?: msg.targetId ?: msg.choice
                                            dixCordEngine.handleAction(pid, msg.action ?: "", payload, isHostOverride = isHost(pid))
                                        }
                                    }
                                    "picasso_config" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) {
                                            msg.picassoDifficulty?.let {
                                                if (it in listOf("classique", "facile", "moyen", "difficile")) {
                                                    _picassoDifficulty.value = it
                                                }
                                            }
                                            msg.picassoDrawSeconds?.let {
                                                if (it in listOf(30, 45, 60, 90, 120)) {
                                                    _picassoDrawSeconds.value = it
                                                }
                                            }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "picasso_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "picasso") {
                                            val payload = msg.imageData ?: msg.text ?: msg.choice
                                            picassoEngine.handleAction(pid, msg.action ?: "", payload, isHostOverride = isHost(pid))
                                        }
                                    }
                                    "sans_gene_config" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) {
                                            msg.sgTargetScore?.let { if (it in listOf(5, 7, 10)) _sgTargetScore.value = it }
                                            msg.sgFreeCard?.let { _sgFreeCard.value = it }
                                            msg.sgHandSize?.let { if (it in 7..10) _sgHandSize.value = it }
                                            msg.sgMode?.let { if (it in listOf("famille", "adulte", "mixte")) _sgMode.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "sans_gene_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "sans_gene") {
                                            val payload = msg.cardId ?: msg.choice ?: msg.text
                                            sansGeneEngine.handleAction(pid, msg.action ?: "", payload, isHostOverride = isHost(pid))
                                        }
                                    }
                                    "blindtest_config" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.btTheme?.let { _btTheme.value = it }
                                            msg.btCustomQuery?.let { _btCustomQuery.value = it.take(40) }
                                            msg.btRoundCount?.let { if (it in listOf(10, 15, 20, 30)) _btRoundCount.value = it }
                                            msg.btDifficulty?.let { _btDifficulty.value = it }
                                            msg.btClipSeconds?.let { if (it in listOf(5, 10, 15, 30)) _btClipSeconds.value = it }
                                            msg.btMode?.let { _btMode.value = it }
                                            msg.btAperoMode?.let { _btAperoMode.value = it }
                                            if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "blindtest") {
                                                blindTestEngine.updateConfig(
                                                    playerId = boundPlayerId!!,
                                                    themeId = msg.btTheme,
                                                    customQuery = msg.btCustomQuery,
                                                    roundCount = msg.btRoundCount,
                                                    difficulty = msg.btDifficulty,
                                                    clipSeconds = msg.btClipSeconds,
                                                    mode = msg.btMode,
                                                    aperoMode = msg.btAperoMode
                                                )
                                            }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "blindtest_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "blindtest") {
                                            blindTestEngine.handleAction(pid, msg.action ?: "", msg.choice, msg.text)
                                        }
                                    }
                                    "select_soif_mode" -> {
                                        if (isHost(boundPlayerId) && msg.soifMode in listOf("turbo", "vip_rush", "classic")) {
                                            _soifMode.value = msg.soifMode!!
                                            broadcastLobbyState()
                                        }
                                    }
                                    "solo_config" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.soloStacking?.let { _soloStacking.value = it }
                                            msg.soloZeroSeven?.let { _soloZeroSeven.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "uc_config" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.packs?.let { _ucPacks.value = it }
                                            msg.mrWhite?.let { _ucMrWhite.value = it }
                                            msg.undercoverCount?.let { _ucUndercoverCount.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "uc_reset_words" -> {
                                        if (isHost(boundPlayerId)) {
                                            undercoverEngine.wordBank.resetHistory()
                                            broadcastLobbyState()
                                        }
                                    }
                                    "select_poker_format" -> {
                                        if (isHost(boundPlayerId) && msg.format in listOf("normal", "flash", "cash")) {
                                            _pokerFormat.value = msg.format!!
                                            _pokerTurnSeconds.value = if (msg.format == "flash") 30 else 0
                                            broadcastLobbyState()
                                        }
                                    }
                                    "select_poker_timer" -> {
                                        if (isHost(boundPlayerId) && msg.turnSeconds in listOf(0, 20, 30, 45, 60)) {
                                            _pokerTurnSeconds.value = msg.turnSeconds!!
                                            broadcastLobbyState()
                                        }
                                    }
                                    "add_bot" -> {
                                        if (isHost(boundPlayerId)) addVirtualPlayer()
                                    }
                                    "remove_bot" -> {
                                        if (isHost(boundPlayerId)) removeVirtualPlayer(msg.playerId)
                                    }
                                    "set_casse_apero" -> {
                                        if (isHost(boundPlayerId)) {
                                            _casseAperoMode.value = msg.casseAperoMode ?: false
                                            broadcastLobbyState()
                                        }
                                    }
                                    "drunk_config" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.drunkAlcootest?.let { _drunkAlcootest.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "rules_config" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.showRulesOnStart?.let { _showRulesOnStart.value = it }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "rules_nav" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (isHost(pid)) {
                                            handleRulesNav(
                                                action = msg.rulesNavAction ?: "",
                                                requestedPage = msg.rulesPageIndex,
                                                requestedGameId = msg.rulesGameId
                                            )
                                        }
                                    }
                                    "casse_hack" -> {
                                        val pid = boundPlayerId ?: msg.playerId ?: ""
                                        if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "casse_royal") {
                                            casseRoyalEngine.hackTerminal(
                                                attackerId = pid,
                                                targetId = msg.targetId ?: "",
                                                terminalIndex = msg.terminalIndex ?: -1
                                            )
                                        }
                                    }
                                    "casse_force_resume" -> {
                                        val pid = boundPlayerId ?: msg.playerId ?: ""
                                        if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "casse_royal") {
                                            casseRoyalEngine.forceResumeIfHost(pid)
                                        }
                                    }
                                    "start_game" -> {
                                        val hostId = boundPlayerId ?: msg.playerId
                                        if (isHost(hostId)) {
                                            val targetGame = msg.gameId ?: _selectedGameId.value
                                            val activeCount = _players.value.count { it.connected }
                                            val maxAllowed = maxPlayersFor(targetGame)
                                            if (activeCount > maxAllowed) {
                                                val err = "Trop de joueurs connectés ($activeCount / $maxAllowed max pour ce jeu). Choisis un autre jeu ou retire des joueurs."
                                                hostId?.let { id ->
                                                    scope.launch {
                                                        sendToPlayer(id, json.encodeToString(buildLobbyPayload(id, err)))
                                                    }
                                                }
                                            } else if (_showRulesOnStart.value && targetGame != "poker" && hasEnoughPlayersFor(targetGame)) {
                                                openRulesOverlay(targetGame, pageIdx = 0, blockingStart = true)
                                            } else {
                                                launchGameNow(targetGame)
                                            }
                                        }
                                    }
                                    "solo_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "solo") {
                                            soloEngine.handleAction(pid, msg.action ?: "", msg.cardId, msg.soloColor, msg.targetId, isHostOverride = isHost(pid))
                                        }
                                    }
                                    "soif_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "soif_de_pouvoir") {
                                            when (msg.action) {
                                                "roll" -> soifEngine.rollDice(pid)
                                                "bus_move" -> msg.amount?.let { soifEngine.chooseBusMove(pid, it) }
                                                "triple_preview" -> msg.amount?.let { soifEngine.previewTripleTile(pid, it) }
                                                "triple_tile" -> msg.amount?.let { soifEngine.chooseTripleTile(pid, it) }
                                                "pay_bail" -> soifEngine.payBail(pid)
                                                "buy" -> soifEngine.buyProperty(pid)
                                                "decline" -> soifEngine.declineProperty(pid)
                                                "bid" -> soifEngine.placeBid(pid, msg.amount ?: 10)
                                                "upgrade" -> msg.amount?.let { soifEngine.upgradeProperty(pid, it) }
                                                "sell_upgrade" -> msg.amount?.let { soifEngine.sellUpgrade(pid, it) }
                                                "mortgage" -> msg.amount?.let { soifEngine.mortgageProperty(pid, it) }
                                                "unmortgage" -> msg.amount?.let { soifEngine.unmortgageProperty(pid, it) }
                                                "pay_debt" -> soifEngine.payDebt(pid)
                                                "declare_bankrupt" -> soifEngine.surrenderBankrupt(pid)
                                                "end_turn" -> soifEngine.endTurn(pid)
                                                "trade_propose" -> msg.targetId?.let { target ->
                                                    soifEngine.proposeTrade(
                                                        pid, target,
                                                        msg.offeredTiles ?: emptyList(), msg.offeredCash ?: 0,
                                                        msg.requestedTiles ?: emptyList(), msg.requestedCash ?: 0
                                                    )
                                                }
                                                "trade_accept" -> msg.targetId?.let { soifEngine.respondTrade(pid, it, true) }
                                                "trade_decline" -> msg.targetId?.let { soifEngine.respondTrade(pid, it, false) }
                                            }
                                        }
                                    }
                                    "uc_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "undercover") {
                                            val payload = msg.targetId ?: msg.text ?: msg.choice
                                            undercoverEngine.handleAction(pid, msg.action ?: "", payload, isHostOverride = isHost(pid))
                                        }
                                    }
                                    "poker_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "poker") {
                                            if (boundPlayerId == null) {
                                                boundPlayerId = pid
                                                sessions[pid] = this
                                            }
                                            pokerEngine.handleAction(pid, msg.action, msg.amount ?: 0)
                                        }
                                    }
                                    "poker_rebuy" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "poker") {
                                            if (boundPlayerId == null) {
                                                boundPlayerId = pid
                                                sessions[pid] = this
                                            }
                                            pokerEngine.rebuy(pid)
                                        }
                                    }
                                    "return_lobby" -> {
                                        if (isHost(boundPlayerId ?: msg.playerId)) returnToLobby()
                                    }
                                    "toggle_sfx" -> {
                                        if (isHost(boundPlayerId)) {
                                            audioManager.toggleSfx()
                                            drunkopolyEngine.updateAudioFlags(audioManager.sfxEnabled, audioManager.musicEnabled)
                                            broadcastLobbyState()
                                        }
                                    }
                                    "toggle_music" -> {
                                        if (isHost(boundPlayerId)) {
                                            audioManager.toggleMusic()
                                            drunkopolyEngine.updateAudioFlags(audioManager.sfxEnabled, audioManager.musicEnabled, audioManager.sfxVolume, audioManager.musicVolume)
                                            broadcastLobbyState()
                                        }
                                    }
                                    "disqualify_player" -> {
                                        if (isHost(boundPlayerId)) {
                                            val targetId = msg.choice ?: continue
                                            _players.value = _players.value.filterNot { it.id == targetId }
                                            if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "drunkopoly") {
                                                drunkopolyEngine.disqualifyPlayer(targetId)
                                            }
                                            broadcastLobbyState()
                                        }
                                    }
                                    "set_audio" -> {
                                        if (isHost(boundPlayerId)) {
                                            msg.sfxVolume?.let { audioManager.setSfxVolume(it) }
                                            msg.musicVolume?.let { audioManager.setMusicVolume(it) }
                                            drunkopolyEngine.updateAudioFlags(audioManager.sfxEnabled, audioManager.musicEnabled, audioManager.sfxVolume, audioManager.musicVolume)
                                            broadcastLobbyState()
                                        }
                                    }
                                    "toggle_mute" -> {
                                        if (isHost(boundPlayerId)) {
                                            val anyOn = audioManager.sfxEnabled || audioManager.musicEnabled
                                            if (anyOn) {
                                                if (audioManager.sfxEnabled) audioManager.toggleSfx()
                                                if (audioManager.musicEnabled) audioManager.toggleMusic()
                                            } else {
                                                audioManager.toggleSfx()
                                                audioManager.toggleMusic()
                                            }
                                            drunkopolyEngine.updateAudioFlags(audioManager.sfxEnabled, audioManager.musicEnabled, audioManager.sfxVolume, audioManager.musicVolume)
                                            broadcastLobbyState()
                                        }
                                    }
                                    "next_music" -> {
                                        if (isHost(boundPlayerId)) {
                                            audioManager.playNextTrack()
                                        }
                                    }
                                    "check_update" -> {
                                        if (isHost(boundPlayerId)) {
                                            updateManager.checkForUpdates(manual = true)
                                        }
                                    }
                                    "install_update" -> {
                                        if (isHost(boundPlayerId)) {
                                            updateManager.downloadAndInstall()
                                        }
                                    }
                                    "dismiss_update" -> {
                                        if (isHost(boundPlayerId)) {
                                            updateManager.dismissModal()
                                        }
                                    }
                                    "game_action" -> {
                                        val pid = boundPlayerId ?: msg.playerId
                                        if (pid != null && _phase.value == AppPhase.IN_GAME && _activeGameId.value == "drunkopoly") {
                                            drunkopolyEngine.handleAction(pid, msg.action ?: "", msg.choice)
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        openClients.remove(this)
                        tvObservers.remove(this)
                        boundPlayerId?.let { handleDisconnect(it, this) }
                    }
                }
            }
        }.start(wait = false)
    }

    fun onAppBackground() = audioManager.onAppBackground()

    fun onAppForeground() = audioManager.onAppForeground()

    fun stop() {
        audioManager.release()
        server?.stop(500, 1000)
        server = null
    }

    private suspend fun serveAsset(
        call: io.ktor.server.application.ApplicationCall,
        assetPath: String,
        contentType: ContentType
    ) {
        val content = runCatching {
            context.assets.open(assetPath).bufferedReader().use { it.readText() }
        }.getOrNull()
        if (content != null) {
            call.response.headers.append("Cache-Control", "no-store, must-revalidate")
            call.respondText(content, contentType)
        } else {
            call.respondText("Not found: $assetPath", ContentType.Text.Plain, HttpStatusCode.NotFound)
        }
    }

    private suspend fun handleJoin(msg: ClientMessage, session: DefaultWebSocketServerSession): Player? {
        val existingId = msg.playerId
        if (existingId != null) {
            disconnectGraceJobs.remove(existingId)?.cancel()
        }
        val current = _players.value.toMutableList()
        val existing = existingId?.let { id -> current.find { it.id == id } }

        val player: Player
        if (existing != null) {
            val newColor = msg.color?.takeIf { c -> current.none { it.id != existing.id && it.color == c } } ?: existing.color
            val newSelfie = if (msg.clearSelfie) null else (msg.selfieBase64 ?: existing.selfieBase64)
            val canBeHost = existing.isHost || current.none { !it.isBot && it.connected && it.isHost }
            player = existing.copy(
                name = msg.name?.take(16)?.ifBlank { existing.name } ?: existing.name,
                color = newColor,
                avatar = msg.avatar ?: existing.avatar,
                selfieBase64 = newSelfie,
                isHost = canBeHost,
                connected = true
            )
            current[current.indexOf(existing)] = player
        } else {
            val inBancalLobby = _phase.value == AppPhase.IN_GAME &&
                _activeGameId.value == "bancal" &&
                bancalEngine.getStateFor(null, includeSelfies = false).phase == BancalPhase.LOBBY
            if (_phase.value == AppPhase.IN_GAME && !inBancalLobby) {
                runCatching {
                    session.send(
                        Frame.Text(
                            json.encodeToString(
                                buildLobbyPayload(null, "Partie en cours — sélectionne ton profil ci-dessous pour reprendre ta place.")
                            )
                        )
                    )
                }
                return null
            }
            val maxLobbyCapacity = 16
            if (current.size >= maxLobbyCapacity) {
                runCatching {
                    session.send(
                        Frame.Text(
                            json.encodeToString(
                                buildLobbyPayload(null, "Le salon est complet ($maxLobbyCapacity joueurs max).")
                            )
                        )
                    )
                }
                return null
            }
            val usedColors = current.map { it.color }.toSet()
            val chosenColor = msg.color?.takeIf { it !in usedColors }
                ?: PlayerColor.entries.firstOrNull { it !in usedColors }
                ?: PlayerColor.entries[current.size % PlayerColor.entries.size]
            val hasActiveHost = current.any { !it.isBot && it.connected && it.isHost }
            player = Player(
                id = existingId ?: UUID.randomUUID().toString().take(8),
                name = (msg.name ?: "Joueur ${current.size + 1}").trim().take(16).ifBlank { "Joueur" },
                color = chosenColor,
                avatar = msg.avatar ?: "avatar_1",
                selfieBase64 = msg.selfieBase64,
                isHost = !hasActiveHost,
                isBot = false,
                connected = true
            )
            current.add(player)
        }

        _players.value = current
        sessions[player.id] = session
        if (existing == null) audioManager.playSfx("player_join")
        broadcastLobbyState()
        if (_phase.value == AppPhase.IN_GAME) {
            if (_activeGameId.value == "bancal" && bancalEngine.getStateFor(null, includeSelfies = false).phase == BancalPhase.LOBBY) {
                bancalEngine.syncLobbyPlayers(current)
            }
            syncHostAcrossEngines(current.firstOrNull { !it.isBot && it.isHost }?.id)
            sendActiveGameStateToPlayer(player.id)
        }
        return player
    }

    private suspend fun handleReclaim(targetId: String, session: DefaultWebSocketServerSession): Player? {
        disconnectGraceJobs.remove(targetId)?.cancel()
        val current = _players.value.toMutableList()
        val idx = current.indexOfFirst { it.id == targetId && !it.isBot }
        if (idx < 0) return null
        val existing = current[idx]
        val canBeHost = existing.isHost || current.none { !it.isBot && it.connected && it.isHost }
        val restored = existing.copy(isHost = canBeHost, connected = true)
        current[idx] = restored
        _players.value = current
        sessions[targetId] = session
        broadcastLobbyState()
        if (_phase.value == AppPhase.IN_GAME) {
            syncHostAcrossEngines(current.firstOrNull { !it.isBot && it.isHost }?.id)
            sendActiveGameStateToPlayer(targetId)
        }
        return restored
    }

    private suspend fun sendActiveGameStateToPlayer(playerId: String) {
        when (_activeGameId.value) {
            "poker" -> {
                pokerEngine.setPlayerConnected(playerId, true)
                sendToPlayer(playerId, json.encodeToString(pokerEngine.getStateFor(playerId)))
            }
            "undercover" -> sendToPlayer(playerId, json.encodeToString(undercoverEngine.getStateFor(playerId)))
            "solo" -> {
                soloEngine.setPlayerConnected(playerId, true)
                sendToPlayer(playerId, json.encodeToString(soloEngine.getStateFor(playerId)))
            }
            "casse_royal" -> {
                casseRoyalEngine.setPlayerConnected(playerId, true)
                sendToPlayer(playerId, json.encodeToString(casseRoyalEngine.getStateFor(playerId)))
            }
            "blindtest" -> sendToPlayer(playerId, json.encodeToString(blindTestEngine.getStateFor(playerId)))
            "sans_gene" -> sendToPlayer(playerId, json.encodeToString(sansGeneEngine.getStateFor(playerId)))
            "picasso" -> sendToPlayer(playerId, json.encodeToString(picassoEngine.getStateFor(playerId)))
            "dix_cord" -> sendToPlayer(playerId, json.encodeToString(dixCordEngine.getStateFor(playerId)))
            "bancal" -> sendToPlayer(playerId, json.encodeToString(bancalEngine.getStateFor(playerId, includeSelfies = true)))
            "soif_de_pouvoir" -> {
                _soifTvState.value?.let { st ->
                    val payloadJson = kotlinx.serialization.json.Json.encodeToString(SoifStatePayload.serializer(), st)
                    sendToPlayer(playerId, """{"type":"soif_state","payload":$payloadJson}""")
                }
            }
            else -> {
                drunkopolyEngine.setPlayerConnected(playerId, true)
                sendToPlayer(playerId, json.encodeToString(drunkopolyEngine.state.value))
            }
        }
        _rulesTvState.value?.takeIf { it.activeOnTv }?.let { rs ->
            sendToPlayer(playerId, json.encodeToString(rs))
        }
    }

    private fun handleDisconnect(playerId: String, session: DefaultWebSocketServerSession) {
        if (sessions[playerId] !== session) return
        sessions.remove(playerId)
        disconnectGraceJobs.remove(playerId)?.cancel()
        disconnectGraceJobs[playerId] = scope.launch {
            delay(10_000)
            if (sessions.containsKey(playerId)) return@launch
            val current = _players.value.toMutableList()
            val idx = current.indexOfFirst { it.id == playerId }
            if (idx >= 0) {
                val wasHost = current[idx].isHost
                if (_phase.value == AppPhase.LOBBY) {
                    current.removeAt(idx)
                } else {
                    current[idx] = current[idx].copy(connected = false, isHost = false)
                }
                if (wasHost) {
                    val nextHumanIdx = current.indexOfFirst { !it.isBot && it.connected }
                    if (nextHumanIdx >= 0) {
                        current[nextHumanIdx] = current[nextHumanIdx].copy(isHost = true)
                    }
                }
                _players.value = current
                if (_phase.value == AppPhase.IN_GAME) {
                    val newHostId = current.firstOrNull { !it.isBot && it.isHost }?.id
                    syncHostAcrossEngines(newHostId)
                    when (_activeGameId.value) {
                        "drunkopoly" -> drunkopolyEngine.setPlayerConnected(playerId, false)
                        "solo" -> soloEngine.setPlayerConnected(playerId, false)
                        "poker" -> pokerEngine.setPlayerConnected(playerId, false)
                        "casse_royal" -> casseRoyalEngine.setPlayerConnected(playerId, false)
                        "bancal" -> bancalEngine.setPlayerConnected(playerId, false)
                    }
                }
                broadcastLobbyState()
            }
        }
    }

    private fun isHost(playerId: String?): Boolean {
        if (playerId == null) return false
        return _players.value.any { it.id == playerId && it.isHost }
    }

    private suspend fun addVirtualPlayer() {
        val current = _players.value.toMutableList()
        val maxPlayers = maxPlayersFor(_selectedGameId.value)
        if (current.size >= maxPlayers) return
        val usedColors = current.map { it.color }.toSet()
        val color = PlayerColor.entries.firstOrNull { it !in usedColors } ?: PlayerColor.entries[current.size % PlayerColor.entries.size]
        val botAvatars = listOf(
            "avatar_1", "avatar_2", "avatar_3", "avatar_4", "avatar_5", "avatar_6",
            "avatar_7", "avatar_8", "avatar_9", "avatar_10", "avatar_11"
        )
        val usedAvatars = current.map { it.avatar }.toSet()
        val chosenAvatar = botAvatars.firstOrNull { it !in usedAvatars } ?: botAvatars[(current.size + current.size / 6) % botAvatars.size]
        val botNames = listOf("Maxime", "Chloé", "Lucas", "Sarah", "Théo", "Léa", "Hugo", "Camille", "Emma", "Nathan", "Inès", "Louis")
        val usedNames = current.map { it.name.lowercase() }.toSet()
        val chosenName = botNames.firstOrNull { it.lowercase() !in usedNames } ?: "Joueur ${botCounter++}"
        val pokerPresets = listOf(
            PokerAvatar("cowboy", "short", "#3a2414", "#c9936b", "#a63c2b"),
            PokerAvatar("bowler", "wavy", "#e0b75e", "#f5d4bc", "#c74c5b"),
            PokerAvatar("bandana", "curly", "#1d1a18", "#8d5837", "#3a6b4c"),
            PokerAvatar("cow", "bun", "#9c622c", "#e8be9e", "#6a4c93"),
            PokerAvatar("sheriff", "short", "#1d1a18", "#f5d4bc", "#2b3a4a"),
            PokerAvatar("none", "mohawk", "#b84225", "#f5d4bc", "#2f6f7e")
        )
        val bot = Player(
            id = "bot_${UUID.randomUUID().toString().take(6)}",
            name = chosenName,
            color = color,
            avatar = chosenAvatar,
            pokerAvatar = pokerPresets[current.size % pokerPresets.size],
            isHost = false,
            isBot = true,
            connected = true
        )
        current.add(bot)
        _players.value = current
        if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
            bancalEngine.syncLobbyPlayers(current)
        }
        broadcastLobbyState()
    }

    private suspend fun removeVirtualPlayer(botId: String?) {
        val current = _players.value.toMutableList()
        val target = if (botId != null) {
            current.find { it.id == botId && it.isBot }
        } else {
            current.lastOrNull { it.isBot }
        } ?: return
        current.remove(target)
        _players.value = current
        if (_phase.value == AppPhase.IN_GAME && _activeGameId.value == "bancal") {
            bancalEngine.syncLobbyPlayers(current)
        }
        broadcastLobbyState()
    }

    private fun clearRulesOverlayForStart() {
        pendingGameStartId = null
        val hadActive = _rulesTvState.value?.activeOnTv == true
        _rulesTvState.value = RulesStatePayload(activeOnTv = false)
        setEnginesRulesPaused(false)
        if (hadActive) broadcastRulesState()
    }

    private suspend fun startDrunkopoly() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(6)
        if (activePlayers.isEmpty()) return
        // Initialise l'état du plateau avant d'afficher l'écran TV pour éviter une frame vide
        drunkopolyEngine.startGame(activePlayers, alcootestMode = _drunkAlcootest.value)
        _activeGameId.value = "drunkopoly"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.DRUNKOPOLY)
        broadcastLobbyState()
        broadcastGameState()
    }

    private suspend fun startPoker() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.size < 2) return
        pokerEngine.start(activePlayers, _pokerFormat.value, _pokerTurnSeconds.value)
        _activeGameId.value = "poker"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.POKER, 0)
        broadcastLobbyState()
        broadcastPokerState()
    }

    private suspend fun startUndercover() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.size < 3) return
        _activeGameId.value = "undercover"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.UNDERCOVER, 0)
        undercoverEngine.startGame(
            players = activePlayers,
            packs = _ucPacks.value.toSet(),
            mrWhite = _ucMrWhite.value,
            ucCount = _ucUndercoverCount.value
        )
        broadcastLobbyState()
        broadcastUndercoverState()
    }

    private suspend fun startCasseRoyal() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(8)
        if (activePlayers.size < 4) return
        _activeGameId.value = "casse_royal"
        casseRoyalEngine.startGame(
            lobbyPlayers = activePlayers,
            aperoEnabled = _casseAperoMode.value
        )
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.CASSE_ROYAL, 0)
        broadcastLobbyState()
        broadcastCasseRoyalState()
    }

    private suspend fun startSoifDePouvoir() {
        clearRulesOverlayForStart()
        val currentPlayers = _players.value
        if (currentPlayers.size < 2) return
        _activeGameId.value = "soif_de_pouvoir"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.SOIF_DE_POUVOIR)
        soifEngine.startGame(currentPlayers, SoifMode.fromId(_soifMode.value))
        broadcastLobbyState()
    }

    private fun broadcastSoifState(state: SoifStatePayload) {
        val payloadJson = kotlinx.serialization.json.Json.encodeToString(SoifStatePayload.serializer(), state)
        val json = """{"type":"soif_state","payload":$payloadJson}"""
        scope.launch {
            sessions.values.forEach { session ->
                runCatching { session.send(Frame.Text(json)) }
            }
        }
    }

    private suspend fun startSolo() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(8)
        if (activePlayers.size < 2) return
        soloEngine.startGame(
            players = activePlayers,
            stacking = _soloStacking.value,
            zeroSeven = _soloZeroSeven.value
        )
        _activeGameId.value = "solo"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.SOLO, 0)
        broadcastLobbyState()
        broadcastSoloState()
    }

    private suspend fun startBlindTest(demoForceMode: String? = null, openSetupOnly: Boolean = true) {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.isEmpty()) return
        _activeGameId.value = "blindtest"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.BLINDTEST)
        val cfg = BlindTestConfig(
            themeId = _btTheme.value,
            customQuery = _btCustomQuery.value,
            roundCount = _btRoundCount.value,
            difficulty = BlindTestDifficulty.fromId(_btDifficulty.value),
            clipSeconds = _btClipSeconds.value,
            mode = BlindTestMode.fromId(_btMode.value),
            aperoMode = _btAperoMode.value
        )
        if (openSetupOnly) {
            blindTestEngine.enterSetup(activePlayers, cfg)
        } else {
            blindTestEngine.startGame(activePlayers, cfg, demoForceMode)
        }
        broadcastLobbyState()
        broadcastBlindTestState()
    }

    private suspend fun startSansGene() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.size < 3) return
        sansGeneEngine.startGame(
            players = activePlayers,
            targetScore = _sgTargetScore.value,
            freeCardEnabled = _sgFreeCard.value,
            handSize = _sgHandSize.value,
            gameMode = _sgMode.value
        )
        _activeGameId.value = "sans_gene"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.SANS_GENE, 0)
        broadcastLobbyState()
        broadcastSansGeneState()
    }

    private suspend fun startPicasso() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.size < 2) return
        _activeGameId.value = "picasso"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.PICASSO, 0)
        picassoEngine.startGame(
            players = activePlayers,
            difficultyId = _picassoDifficulty.value,
            drawSeconds = _picassoDrawSeconds.value
        )
        broadcastLobbyState()
        broadcastPicassoState()
    }

    private suspend fun startDixCord() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(11)
        if (activePlayers.size < 3) return
        _activeGameId.value = "dix_cord"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.DIX_CORD, 0)
        dixCordEngine.startGame(
            players = activePlayers,
            totalRounds = _dixCordRounds.value,
            writeSeconds = _dixCordWriteSeconds.value,
            maxLives = _dixCordLives.value
        )
        broadcastLobbyState()
        broadcastDixCordState()
    }

    private suspend fun startBancal() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(8)
        if (activePlayers.size < 2) return
        _activeGameId.value = "bancal"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.BANCAL, 0)
        bancalEngine.openLobby(
            players = activePlayers,
            mode = _bancalMode.value,
            difficulty = _bancalDifficulty.value,
            attacksEnabled = _bancalAttacks.value,
            totalRounds = _bancalRounds.value,
            serverUrl = NetworkUtils.getServerUrl(8080)
        )
        broadcastLobbyState()
    }

    private suspend fun startMieuxAvant() {
        clearRulesOverlayForStart()
        val activePlayers = _players.value.filter { it.connected }.take(12)
        if (activePlayers.size < 2) return
        _activeGameId.value = "mieux_avant"
        _phase.value = AppPhase.IN_GAME
        audioManager.setMusicMode(PartyAudioManager.MusicMode.MIEUX_AVANT)
        mieuxAvantEngine.startGame(
            lobbyPlayers = activePlayers,
            cfg = MieuxAvantConfig(
                genre = "variete_fr",
                decade = _maDecade.value,
                clipSeconds = _maClipSeconds.value,
                voteSeconds = 20
            )
        )
        broadcastLobbyState()
    }

    fun selectGameFromTv(gameId: String) {
        if (gameId in listOf("drunkopoly", "poker", "undercover", "solo", "casse_royal", "soif_de_pouvoir", "blindtest", "sans_gene", "picasso", "dix_cord", "bancal", "mieux_avant")) {
            _selectedGameId.value = gameId
            scope.launch { broadcastLobbyState() }
        }
    }

    fun navigateRulesFromTv(action: String) {
        scope.launch {
            handleRulesNav(action = action, requestedPage = null, requestedGameId = null)
        }
    }

    private fun buildRulesConfigSnapshot(): RulesConfigSnapshot {
        val count = _players.value.count { it.connected }.coerceAtLeast(1)
        return RulesConfigSnapshot(
            playerCount = count,
            soloStacking = _soloStacking.value,
            soloZeroSeven = _soloZeroSeven.value,
            ucMrWhite = _ucMrWhite.value,
            ucUndercoverCount = _ucUndercoverCount.value,
            casseAperoMode = _casseAperoMode.value,
            soifMode = _soifMode.value,
            btMode = _btMode.value,
            btTheme = _btTheme.value,
            btRoundCount = _btRoundCount.value,
            btAperoMode = _btAperoMode.value,
            drunkAlcootest = _drunkAlcootest.value,
            sgTargetScore = _sgTargetScore.value,
            sgFreeCard = _sgFreeCard.value,
            sgMode = _sgMode.value,
            picassoDifficulty = _picassoDifficulty.value,
            picassoDrawSeconds = _picassoDrawSeconds.value,
            dixCordRounds = _dixCordRounds.value,
            dixCordWriteSeconds = _dixCordWriteSeconds.value,
            dixCordLives = _dixCordLives.value,
            bancalMode = _bancalMode.value,
            bancalDifficulty = _bancalDifficulty.value,
            bancalAttacks = _bancalAttacks.value,
            bancalRounds = _bancalRounds.value
        )
    }

    private fun maxPlayersFor(gameId: String): Int = when (gameId) {
        "poker", "undercover", "blindtest", "sans_gene", "picasso", "mieux_avant" -> 12
        "dix_cord" -> 11
        "solo", "casse_royal", "bancal" -> 8
        "drunkopoly", "soif_de_pouvoir" -> 6
        else -> 12
    }

    private fun broadcastToAllSessions(tvJson: String, perPlayerJson: (String) -> String) {
        tvObservers.forEach { observer ->
            scope.launch {
                kotlinx.coroutines.withTimeoutOrNull(2000L) {
                    runCatching { observer.send(Frame.Text(tvJson)) }
                }
            }
        }
        sessions.forEach { (pid, session) ->
            scope.launch {
                kotlinx.coroutines.withTimeoutOrNull(2000L) {
                    runCatching { session.send(Frame.Text(perPlayerJson(pid))) }
                }
            }
        }
    }

    private fun hasEnoughPlayersFor(gameId: String): Boolean {
        val connectedCount = _players.value.count { it.connected }
        return when (gameId) {
            "casse_royal" -> connectedCount >= 4
            "undercover", "sans_gene", "dix_cord" -> connectedCount >= 3
            "poker", "solo", "picasso", "bancal" -> connectedCount >= 2
            "soif_de_pouvoir" -> _players.value.size >= 2
            else -> connectedCount >= 1
        }
    }

    private fun setEnginesRulesPaused(paused: Boolean) {
        soloEngine.setRulesPaused(paused)
        undercoverEngine.setRulesPaused(paused)
        casseRoyalEngine.setRulesPaused(paused)
        sansGeneEngine.setRulesPaused(paused)
        soifEngine.setRulesPaused(paused)
        picassoEngine.setRulesPaused(paused)
        dixCordEngine.setRulesPaused(paused)
        bancalEngine.setRulesPaused(paused)
    }

    private suspend fun openRulesOverlay(gameId: String, pageIdx: Int = 0, blockingStart: Boolean) {
        val bundle = GameRulesCatalog.buildBundle(gameId, buildRulesConfigSnapshot())
        if (bundle == null || bundle.pages.isEmpty()) {
            if (blockingStart) launchGameNow(gameId)
            return
        }
        if (gameId == "bancal") {
            com.partytv.app.ui.AssetBitmapCache.loadAssetBitmap(context, "tv/tex/rules_bancal_build.jpg", 360, 360)
            com.partytv.app.ui.AssetBitmapCache.loadAssetBitmap(context, "tv/tex/rules_bancal_attacks.jpg", 360, 360)
        }
        val safeIdx = pageIdx.coerceIn(0, bundle.pages.lastIndex)
        if (blockingStart) {
            pendingGameStartId = gameId
            _activeGameId.value = gameId
            _phase.value = AppPhase.IN_GAME
            broadcastLobbyState()
        } else {
            setEnginesRulesPaused(true)
        }
        _rulesTvState.value = RulesStatePayload(
            activeOnTv = true,
            blockingStart = blockingStart,
            gameId = gameId,
            pageIndex = safeIdx,
            bundle = bundle
        )
        broadcastRulesState()
    }

    private suspend fun closeRulesOverlayAndMaybeStart(action: String) {
        val cur = _rulesTvState.value
        val toStart = if (cur?.blockingStart == true) (pendingGameStartId ?: cur.gameId) else null
        pendingGameStartId = null
        _rulesTvState.value = RulesStatePayload(activeOnTv = false, blockingStart = false, gameId = cur?.gameId ?: "")
        setEnginesRulesPaused(false)
        broadcastRulesStateNow()
        if (!toStart.isNullOrBlank()) {
            launchGameNow(toStart)
        }
    }

    private suspend fun handleRulesNav(action: String, requestedPage: Int?, requestedGameId: String?) {
        val cur = _rulesTvState.value
        when (action) {
            "open_tv" -> {
                val targetId = requestedGameId ?: _activeGameId.value
                openRulesOverlay(targetId, pageIdx = requestedPage ?: 0, blockingStart = false)
            }
            "prev" -> {
                if (cur != null && cur.activeOnTv && cur.bundle != null) {
                    val prevIdx = (cur.pageIndex - 1).coerceAtLeast(0)
                    _rulesTvState.value = cur.copy(pageIndex = prevIdx)
                    broadcastRulesState()
                }
            }
            "next" -> {
                if (cur != null && cur.activeOnTv && cur.bundle != null) {
                    if (cur.pageIndex < cur.bundle.pages.lastIndex) {
                        _rulesTvState.value = cur.copy(pageIndex = cur.pageIndex + 1)
                        broadcastRulesState()
                    } else {
                        closeRulesOverlayAndMaybeStart("next")
                    }
                }
            }
            "set_page" -> {
                if (cur != null && cur.activeOnTv && cur.bundle != null && requestedPage != null) {
                    _rulesTvState.value = cur.copy(pageIndex = requestedPage.coerceIn(0, cur.bundle.pages.lastIndex))
                    broadcastRulesState()
                }
            }
            "skip", "close_tv" -> closeRulesOverlayAndMaybeStart(action)
        }
    }

    private suspend fun launchGameNow(targetGame: String) {
        val activeCount = _players.value.count { it.connected }
        val maxAllowed = maxPlayersFor(targetGame)
        if (activeCount > maxAllowed) {
            val hostId = _players.value.firstOrNull { !it.isBot && it.isHost }?.id
            val err = "Trop de joueurs connectés ($activeCount / $maxAllowed max pour ce jeu). Choisis un autre jeu ou retire des joueurs."
            hostId?.let { id -> sendToPlayer(id, json.encodeToString(buildLobbyPayload(id, err))) }
            return
        }
        when (targetGame) {
            "poker" -> startPoker()
            "undercover" -> startUndercover()
            "solo" -> startSolo()
            "casse_royal" -> startCasseRoyal()
            "soif_de_pouvoir" -> startSoifDePouvoir()
            "blindtest" -> startBlindTest(openSetupOnly = true)
            "sans_gene" -> startSansGene()
            "picasso" -> startPicasso()
            "dix_cord" -> startDixCord()
            "bancal" -> startBancal()
            "mieux_avant" -> startMieuxAvant()
            else -> startDrunkopoly()
        }
    }

    private suspend fun broadcastRulesStateNow() {
        val st = _rulesTvState.value ?: RulesStatePayload(activeOnTv = false)
        val payloadJson = json.encodeToString(st)
        sessions.values.forEach { session ->
            runCatching { session.send(Frame.Text(payloadJson)) }
        }
        val deadObservers = mutableListOf<DefaultWebSocketServerSession>()
        tvObservers.forEach { observer ->
            val ok = runCatching {
                kotlinx.coroutines.withTimeoutOrNull(300L) { observer.send(Frame.Text(payloadJson)) } != null
            }.getOrDefault(false)
            if (!ok) deadObservers.add(observer)
        }
        if (deadObservers.isNotEmpty()) tvObservers.removeAll(deadObservers.toSet())
    }

    private fun broadcastRulesState() {
        scope.launch { broadcastRulesStateNow() }
    }

    fun returnToLobbyFromTv() {
        scope.launch { returnToLobby() }
    }

    private fun syncHostAcrossEngines(hostId: String?) {
        when (_activeGameId.value) {
            "drunkopoly" -> drunkopolyEngine.syncHost(hostId)
            "solo" -> soloEngine.syncHost(hostId)
            "undercover" -> undercoverEngine.syncHost(hostId)
            "casse_royal" -> casseRoyalEngine.syncHost(hostId)
            "blindtest" -> blindTestEngine.syncHost(hostId)
            "sans_gene" -> sansGeneEngine.syncHost(hostId)
            "picasso" -> picassoEngine.syncHost(hostId)
            "dix_cord" -> dixCordEngine.syncHost(hostId)
            "bancal" -> bancalEngine.syncHost(hostId)
        }
    }

    private suspend fun returnToLobby() {
        pendingGameStartId = null
        _rulesTvState.value = RulesStatePayload(activeOnTv = false)
        setEnginesRulesPaused(false)
        broadcastRulesState()
        drunkopolyEngine.stopGame()
        pokerEngine.stop()
        undercoverEngine.stopGame()
        soloEngine.stopGame()
        casseRoyalEngine.stop()
        soifEngine.stop()
        blindTestEngine.stopGame()
        sansGeneEngine.stopGame()
        picassoEngine.stopGame()
        dixCordEngine.stopGame()
        bancalEngine.stopGame()
        mieuxAvantEngine.stopGame()
        _pokerTvState.value = null
        _soloTvState.value = null
        _undercoverTvState.value = null
        _casseRoyalTvState.value = null
        _soifTvState.value = null
        _blindTestTvState.value = null
        _sansGeneTvState.value = null
        _picassoTvState.value = null
        _dixCordTvState.value = null
        _bancalTvState.value = null
        _phase.value = AppPhase.LOBBY
        audioManager.setMusicMode(PartyAudioManager.MusicMode.LOBBY)
        broadcastLobbyState()
    }

    private fun buildLobbyPayload(yourPlayerId: String?, error: String? = null): LobbyStatePayload {
        val list = _players.value
        val used = list.map { it.color }.toSet()
        val available = PlayerColor.entries.filter { it !in used }
        return LobbyStatePayload(
            phase = _phase.value,
            players = list,
            availableColors = available,
            yourPlayerId = yourPlayerId,
            error = error,
            sfxEnabled = audioManager.sfxEnabled,
            musicEnabled = audioManager.musicEnabled,
            sfxVolume = audioManager.sfxVolume,
            musicVolume = audioManager.musicVolume,
            selectedGameId = _selectedGameId.value,
            pokerFormat = _pokerFormat.value,
            ucPacks = _ucPacks.value,
            ucMrWhite = _ucMrWhite.value,
            ucUndercoverCount = _ucUndercoverCount.value,
            ucRemainingWords = undercoverEngine.wordBank.getStats(_ucPacks.value.toSet()).first,
            ucTotalWords = undercoverEngine.wordBank.getStats(_ucPacks.value.toSet()).second,
            soloStacking = _soloStacking.value,
            soloZeroSeven = _soloZeroSeven.value,
            pokerTurnSeconds = _pokerTurnSeconds.value,
            casseAperoMode = _casseAperoMode.value,
            soifMode = _soifMode.value,
            btTheme = _btTheme.value,
            btCustomQuery = _btCustomQuery.value,
            btRoundCount = _btRoundCount.value,
            btDifficulty = _btDifficulty.value,
            btClipSeconds = _btClipSeconds.value,
            btMode = _btMode.value,
            btAperoMode = _btAperoMode.value,
            drunkAlcootest = _drunkAlcootest.value,
            sgTargetScore = _sgTargetScore.value,
            sgFreeCard = _sgFreeCard.value,
            sgHandSize = _sgHandSize.value,
            sgMode = _sgMode.value,
            picassoDifficulty = _picassoDifficulty.value,
            picassoDrawSeconds = _picassoDrawSeconds.value,
            dixCordRounds = _dixCordRounds.value,
            dixCordWriteSeconds = _dixCordWriteSeconds.value,
            dixCordLives = _dixCordLives.value,
            bancalMode = _bancalMode.value,
            bancalDifficulty = _bancalDifficulty.value,
            bancalAttacks = _bancalAttacks.value,
            bancalRounds = _bancalRounds.value,
            maDecade = _maDecade.value,
            maClipSeconds = _maClipSeconds.value,
            showRulesOnStart = _showRulesOnStart.value,
            updateStatus = updateManager.state.value.status.name,
            updateCurrentVersion = updateManager.state.value.currentVersion,
            updateRemoteVersion = updateManager.state.value.remoteVersion,
            updateChangelog = updateManager.state.value.changelog,
            updateProgress = updateManager.state.value.downloadProgress,
            updateMessage = updateManager.state.value.message
        )
    }

    private suspend fun broadcastLobbyState() {
        sessions.forEach { (pid, session) ->
            runCatching {
                session.send(Frame.Text(json.encodeToString(buildLobbyPayload(pid))))
            }
        }
        val activeSessions = sessions.values.toSet()
        val anonPayload = json.encodeToString(buildLobbyPayload(null))
        openClients.forEach { client ->
            if (client !in activeSessions && client !in tvObservers) {
                runCatching { client.send(Frame.Text(anonPayload)) }
            }
        }
    }

    private fun broadcastSoloState() {
        val tvState = soloEngine.getStateFor(null)
        _soloTvState.value = tvState
        val minCards = tvState.players.minOfOrNull { it.cardCount } ?: 7
        val soloStage = when {
            tvState.phase == SoloPhase.GAME_OVER || minCards <= 2 -> 2
            minCards <= 3 -> 1
            else -> 0
        }
        if (_activeGameId.value == "solo") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.SOLO, soloStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(soloEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastBlindTestState() {
        val tvState = blindTestEngine.getStateFor(null)
        _blindTestTvState.value = tvState
        val tvJson = json.encodeToString(tvState)
        tvObservers.forEach { observer ->
            scope.launch {
                kotlinx.coroutines.withTimeoutOrNull(2000L) {
                    runCatching { observer.send(Frame.Text(tvJson)) }
                }
            }
        }
        sessions.forEach { (pid, session) ->
            scope.launch {
                kotlinx.coroutines.withTimeoutOrNull(2000L) {
                    val pJson = json.encodeToString(blindTestEngine.getStateFor(pid))
                    runCatching { session.send(Frame.Text(pJson)) }
                }
            }
        }
    }

    private fun broadcastSansGeneState() {
        val tvState = sansGeneEngine.getStateFor(null)
        _sansGeneTvState.value = tvState
        val nearVictory = tvState.players.any { it.score >= (tvState.targetScore - 1).coerceAtLeast(1) }
        val sgStage = when (tvState.phase) {
            SansGenePhase.CHOOSING -> if (nearVictory) 2 else 0
            SansGenePhase.REVEALING, SansGenePhase.PATRON_PICKING -> if (nearVictory) 2 else 1
            SansGenePhase.ROUND_RESULT, SansGenePhase.GAME_OVER -> 2
        }
        if (_activeGameId.value == "sans_gene") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.SANS_GENE, sgStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(sansGeneEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastPicassoState() {
        val tvState = picassoEngine.getStateFor(null)
        _picassoTvState.value = tvState
        val picStage = when (tvState.phase) {
            PicassoPhase.WRITING_INITIAL -> 0
            PicassoPhase.PLAYING_TURN -> if (tvState.timerRemainingSec in 1..12) 2 else 1
            PicassoPhase.REVEALING, PicassoPhase.GAME_OVER -> 2
        }
        if (_activeGameId.value == "picasso") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.PICASSO, picStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(picassoEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastDixCordState() {
        val tvState = dixCordEngine.getStateFor(null)
        _dixCordTvState.value = tvState
        val dcStage = when (tvState.phase) {
            DixCordPhase.WRITING -> 0
            DixCordPhase.REVEALING -> 1
            DixCordPhase.ROUND_RESULT, DixCordPhase.GAME_OVER -> 2
        }
        if (_activeGameId.value == "dix_cord") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.DIX_CORD, dcStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(dixCordEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastMieuxAvantState() {
        val tvState = mieuxAvantEngine.getStateFor(null, includeSelfies = true)
        _mieuxAvantTvState.value = tvState
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(mieuxAvantEngine.getStateFor(pid, includeSelfies = false))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastBancalState(includeSelfies: Boolean = false) {
        val tvState = bancalEngine.getStateFor(null, includeSelfies = includeSelfies)
        _bancalTvState.value = tvState
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(bancalEngine.getStateFor(pid, includeSelfies = includeSelfies))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun sendBancalAttack(targetPlayerId: String, attackEvent: com.partytv.app.games.bancal.BancalAttackEvent) {
        val payload = json.encodeToString(attackEvent)
        scope.launch {
            sendToPlayer(targetPlayerId, payload)
        }
    }

    private fun broadcastCasseRoyalState() {
        val tvState = casseRoyalEngine.getStateFor(null)
        _casseRoyalTvState.value = tvState
        val casseStage = when (tvState.phase) {
            CassePhase.OBSERVATION -> 0
            CassePhase.ACTION, CassePhase.HACK_SUSPENSE -> if (tvState.round >= 3) 2 else 1
            CassePhase.ROUND_END -> if (tvState.round >= 3) 2 else 1
            CassePhase.GAME_OVER -> 2
        }
        if (_activeGameId.value == "casse_royal") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.CASSE_ROYAL, casseStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(casseRoyalEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastUndercoverState() {
        val tvState = undercoverEngine.getStateFor(null)
        _undercoverTvState.value = tvState
        val ucStage = when (tvState.phase) {
            UndercoverPhase.BRIEFING -> 0
            UndercoverPhase.CLUE_TURN -> 1
            UndercoverPhase.DISCUSSION_VOTE,
            UndercoverPhase.VOTE_REVEAL,
            UndercoverPhase.ELIMINATION_REVEAL,
            UndercoverPhase.MR_WHITE_GUESS,
            UndercoverPhase.GAME_OVER -> 2
        }
        if (_activeGameId.value == "undercover") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.UNDERCOVER, ucStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(undercoverEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastPokerState() {
        val tvState = pokerEngine.getStateFor(null)
        _pokerTvState.value = tvState
        val anyAllIn = tvState.players.any { it.allIn }
        val activePlayers = tvState.players.count { it.stack > 0 || !it.folded }
        val pokerStage = when {
            anyAllIn || tvState.phase == "SHOWDOWN" || tvState.phase == "GAME_OVER" || activePlayers <= 2 -> 2
            tvState.phase == "TURN" || tvState.phase == "RIVER" || tvState.pot >= 400 -> 1
            else -> 0
        }
        if (_activeGameId.value == "poker") {
            audioManager.setMusicMode(PartyAudioManager.MusicMode.POKER, pokerStage)
        }
        scope.launch {
            val tvJson = json.encodeToString(tvState)
            tvObservers.forEach { observer ->
                runCatching { observer.send(Frame.Text(tvJson)) }
            }
            sessions.forEach { (pid, session) ->
                val pJson = json.encodeToString(pokerEngine.getStateFor(pid))
                runCatching { session.send(Frame.Text(pJson)) }
            }
        }
    }

    private fun broadcastGameState() {
        val stateJson = json.encodeToString(drunkopolyEngine.state.value)
        scope.launch {
            sessions.values.forEach { session ->
                runCatching {
                    session.send(Frame.Text(stateJson))
                }
            }
            tvObservers.forEach { session ->
                runCatching {
                    session.send(Frame.Text(stateJson))
                }
            }
        }
    }

    private suspend fun sendToPlayer(playerId: String, payload: String) {
        sessions[playerId]?.let { session ->
            runCatching { session.send(Frame.Text(payload)) }
        }
    }
}
