package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.model.AppScreen
import com.example.game.ui.MobaGameViewModel
import com.example.game.ui.screens.*
import com.example.ui.theme.DueloMagicoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
        setContent {
            DueloMagicoTheme {
                val vm: MobaGameViewModel = viewModel()
                val view = LocalView.current
                LaunchedEffect(view) { vm.attachView(view) }

                val screen by vm.screen.collectAsStateWithLifecycle()
                val selectedChampion by vm.selectedChampion.collectAsStateWithLifecycle()
                val hud by vm.hud.collectAsStateWithLifecycle()
                val isMuted by vm.isMuted.collectAsStateWithLifecycle()
                val stats by vm.careerStats.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val showScoreboard by vm.showScoreboard.collectAsStateWithLifecycle()
                val showSettings by vm.showSettings.collectAsStateWithLifecycle()

                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent live 3D OpenGL ES HD arena powering Home, Champion Select turntable, and Battle
                    MobaGlSurface(
                        simulation = vm.simulation,
                        modifier = Modifier.fillMaxSize()
                    )

                    when (screen) {
                        AppScreen.HOME -> HomeScreen(
                            selectedChampion = selectedChampion,
                            stats = stats,
                            isMuted = isMuted,
                            onPlayClick = { vm.startBattle() },
                            onChampionsClick = { vm.openChampionSelect() },
                            onToggleMute = { vm.toggleMute() }
                        )

                        AppScreen.CHAMPION_SELECT -> ChampionSelectScreen(
                            selectedChampion = selectedChampion,
                            onSelect = { vm.selectChampion(it) },
                            onStartBattle = { vm.startBattle() },
                            onBack = { vm.backToHome() }
                        )

                        AppScreen.PLAYING -> {
                            BattleHudOverlay(
                                hud = hud,
                                settings = settings,
                                isMuted = isMuted,
                                onJoystickChange = { x, y -> vm.setJoystick(x, y) },
                                onAttackHoldChange = { held -> vm.setBasicAttackHeld(held) },
                                onAttackWithMode = { mode -> vm.triggerTargetedAttack(mode) },
                                onSkillAimChange = { slot, dx, dy, cancel -> vm.updateSkillAim(slot, dx, dy, cancel) },
                                onSkillAimRelease = { slot -> vm.releaseSkillAim(slot) },
                                onCastFlash = { vm.castFlash() },
                                onCastHeal = { vm.castHealSpell() },
                                onRecall = { vm.recallToBase() },
                                onBuyUpgrade = { id -> vm.buyUpgrade(id) },
                                onSendPing = { type -> vm.sendPing(type) },
                                onMinimapPing = { nx, nz -> vm.sendMinimapPing(nx, nz) },
                                onOpenScoreboard = { vm.toggleScoreboard() },
                                onOpenSettings = { vm.toggleSettings() },
                                onTogglePause = { vm.togglePause() },
                                onToggleMute = { vm.toggleMute() }
                            )
                            if (showScoreboard) {
                                LiveScoreboardOverlay(
                                    hud = hud,
                                    onClose = { vm.toggleScoreboard() }
                                )
                            }
                            if (hud.isPaused && !showSettings) {
                                PauseDialog(
                                    onResume = { vm.togglePause() },
                                    onRestart = { vm.startBattle() },
                                    onOpenSettings = { vm.toggleSettings() },
                                    onQuitToMenu = { vm.backToHome() }
                                )
                            }
                        }

                        AppScreen.MATCH_END -> MatchEndOverlay(
                            hud = hud,
                            onPlayAgain = { vm.startBattle() },
                            onChooseChampion = { vm.openChampionSelect() }
                        )
                    }

                    if (showSettings) {
                        SettingsModalOverlay(
                            settings = settings,
                            isMuted = isMuted,
                            stats = stats,
                            onToggleHd = { vm.toggleHdUltra() },
                            onToggleFps = { vm.toggleShowFps() },
                            onSelectZoom = { zoom -> vm.setCameraZoom(zoom) },
                            onToggleMute = { vm.toggleMute() },
                            onClose = { vm.toggleSettings() }
                        )
                    }
                }
            }
        }
    }
}
