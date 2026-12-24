package com.partytv.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.partytv.app.core.AppPhase
import com.partytv.app.core.NetworkUtils
import com.partytv.app.core.PartyServer
import com.partytv.app.games.blindtest.BlindTestPhase
import com.partytv.app.games.casseroyal.CassePhase
import com.partytv.app.games.drunkopoly.DrunkopolyPhase
import com.partytv.app.games.picasso.PicassoPhase
import com.partytv.app.games.sansgene.SansGenePhase
import com.partytv.app.games.dixcord.DixCordPhase
import com.partytv.app.games.bancal.BancalPhase
import com.partytv.app.games.mieuxavant.MieuxAvantPhase
import com.partytv.app.games.solo.SoloPhase
import com.partytv.app.games.undercover.UndercoverPhase
import com.partytv.app.ui.BlindTestTvScreen
import com.partytv.app.ui.BancalTvScreen
import com.partytv.app.ui.MieuxAvantTvScreen
import com.partytv.app.ui.CasseRoyalTvScreen
import com.partytv.app.ui.DixCordTvScreen
import com.partytv.app.ui.GameRulesTvOverlay
import com.partytv.app.ui.SoifDePouvoirTvScreen
import com.partytv.app.ui.DrunkopolyTvScreen
import com.partytv.app.ui.LobbyScreen
import com.partytv.app.ui.PartyFireworksOverlay
import com.partytv.app.ui.PicassoTvScreen
import com.partytv.app.ui.PokerTvScreen
import com.partytv.app.ui.SansGeneTvScreen
import com.partytv.app.ui.SoloTvScreen
import com.partytv.app.ui.UndercoverTvScreen

class MainActivity : ComponentActivity() {
    private lateinit var partyServer: PartyServer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        partyServer = PartyServer(applicationContext)
        partyServer.start(8080)
        partyServer.updateManager.checkForUpdates(manual = false)
        val serverUrl = NetworkUtils.getServerUrl(8080)

        setContent {
            val phase by partyServer.phase.collectAsState()
            val selectedGameId by partyServer.selectedGameId.collectAsState()
            val pokerFormat by partyServer.pokerFormat.collectAsState()
            val activeGameId by partyServer.activeGameId.collectAsState()
            val players by partyServer.players.collectAsState()
            val updateState by partyServer.updateManager.state.collectAsState()
            val gameState by partyServer.drunkopolyEngine.state.collectAsState()
            val pokerState by partyServer.pokerTvState.collectAsState()
            val soloState by partyServer.soloTvState.collectAsState()
            val undercoverState by partyServer.undercoverTvState.collectAsState()
            val casseRoyalState by partyServer.casseRoyalTvState.collectAsState()
            val blindTestState by partyServer.blindTestTvState.collectAsState()
            val soifState by partyServer.soifTvState.collectAsState()
            val sansGeneState by partyServer.sansGeneTvState.collectAsState()
            val picassoState by partyServer.picassoTvState.collectAsState()
            val dixCordState by partyServer.dixCordTvState.collectAsState()
            val bancalState by partyServer.bancalTvState.collectAsState()
            val mieuxAvantState by partyServer.mieuxAvantTvState.collectAsState()
            val rulesState by partyServer.rulesTvState.collectAsState()
            var showExitConfirm by remember { mutableStateOf(false) }

            val isVictoryOverlay = phase == AppPhase.IN_GAME && when (activeGameId) {
                "poker" -> pokerState?.phase == "GAME_OVER"
                "undercover" -> undercoverState?.phase == UndercoverPhase.GAME_OVER
                "solo" -> soloState?.phase == SoloPhase.GAME_OVER
                "casse_royal" -> casseRoyalState?.phase == CassePhase.GAME_OVER && casseRoyalState?.winnerCamp == "BRAQUEURS"
                "blindtest" -> blindTestState?.phase == BlindTestPhase.GAME_OVER
                "soif_de_pouvoir" -> soifState?.phase == "GAME_OVER"
                "sans_gene" -> sansGeneState?.phase == SansGenePhase.GAME_OVER
                "picasso" -> picassoState?.phase == PicassoPhase.GAME_OVER
                "mieux_avant" -> mieuxAvantState?.phase == MieuxAvantPhase.GAME_OVER
                // Bancal, DixCordTvScreen & DrunkopolyTvScreen gèrent déjà leurs effets festifs derrière le podium
                else -> false
            }

            BackHandler(enabled = phase == AppPhase.IN_GAME) {
                val activeRules = rulesState
                if (activeRules?.activeOnTv == true) {
                    partyServer.navigateRulesFromTv(if (activeRules.blockingStart) "skip" else "close_tv")
                } else {
                    showExitConfirm = true
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (phase) {
                    AppPhase.LOBBY -> {
                        showExitConfirm = false
                        LobbyScreen(
                            serverUrl = serverUrl,
                            players = players,
                            selectedGameId = selectedGameId,
                            pokerFormat = pokerFormat,
                            onSelectGame = { partyServer.selectGameFromTv(it) },
                            updateState = updateState,
                            onOpenUpdateModal = { partyServer.updateManager.openModal() },
                            onCheckUpdate = { partyServer.updateManager.checkForUpdates(manual = true) },
                            onInstallUpdate = { partyServer.updateManager.downloadAndInstall() },
                            onDismissUpdateModal = { partyServer.updateManager.dismissModal() }
                        )
                    }
                    AppPhase.IN_GAME -> {
                        when (activeGameId) {
                            "poker" -> PokerTvScreen(state = pokerState)
                            "undercover" -> UndercoverTvScreen(state = undercoverState)
                            "solo" -> SoloTvScreen(state = soloState)
                            "casse_royal" -> CasseRoyalTvScreen(state = casseRoyalState)
                            "soif_de_pouvoir" -> SoifDePouvoirTvScreen(state = soifState)
                            "blindtest" -> BlindTestTvScreen(state = blindTestState)
                            "sans_gene" -> SansGeneTvScreen(state = sansGeneState)
                            "picasso" -> PicassoTvScreen(state = picassoState)
                            "dix_cord" -> DixCordTvScreen(state = dixCordState)
                            "bancal" -> BancalTvScreen(state = bancalState)
                            "mieux_avant" -> MieuxAvantTvScreen(state = mieuxAvantState)
                            else -> DrunkopolyTvScreen(state = gameState)
                        }
                        if (isVictoryOverlay) {
                            PartyFireworksOverlay(
                                luxuryGoldOnly = (activeGameId == "poker" || activeGameId == "casse_royal")
                            )
                        }
                        val activeRules = rulesState
                        if (activeRules != null && activeRules.activeOnTv && activeRules.bundle != null) {
                            GameRulesTvOverlay(
                                rulesState = activeRules,
                                onPrev = { partyServer.navigateRulesFromTv("prev") },
                                onNext = { partyServer.navigateRulesFromTv("next") },
                                onSkipOrClose = {
                                    partyServer.navigateRulesFromTv(if (activeRules.blockingStart) "skip" else "close_tv")
                                }
                            )
                        }
                    }
                }

                if (showExitConfirm && phase == AppPhase.IN_GAME) {
                    Dialog(onDismissRequest = { showExitConfirm = false }) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF0E1525),
                            border = BorderStroke(2.dp, Color(0xFFD4AF37)),
                            modifier = Modifier.widthIn(min = 380.dp, max = 520.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Quitter la partie ?",
                                    color = Color(0xFFF3D27A),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tous les joueurs seront ramenés dans le salon principal.",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 15.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    OutlinedButton(
                                        onClick = { showExitConfirm = false },
                                        border = BorderStroke(1.5.dp, Color(0xFF64748B))
                                    ) {
                                        Text("Continuer", color = Color(0xFFE2E8F0))
                                    }
                                    Button(
                                        onClick = {
                                            showExitConfirm = false
                                            partyServer.returnToLobbyFromTv()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFD4AF37),
                                            contentColor = Color(0xFF090D16)
                                        )
                                    ) {
                                        Text("Retour au Salon", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (::partyServer.isInitialized) {
            partyServer.onAppForeground()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::partyServer.isInitialized) {
            partyServer.onAppBackground()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::partyServer.isInitialized) {
            partyServer.stop()
        }
    }
}
