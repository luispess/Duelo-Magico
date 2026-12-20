package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.HudSnapshot
import com.example.game.model.Team
import com.example.ui.theme.*

@Composable
fun PauseDialog(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuitToMenu: () -> Unit
) {
    BackHandler { onResume() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CastleSlate.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.65f)),
            modifier = Modifier.widthIn(min = 280.dp, max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_paused),
                    style = MaterialTheme.typography.headlineMedium,
                    color = RelicGoldBright
                )
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RelicGold,
                        contentColor = MidnightObsidian
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_resume_button")
                ) {
                    Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, RelicGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_settings_button")
                ) {
                    Text(stringResource(R.string.label_settings), style = MaterialTheme.typography.labelLarge, color = RelicGoldBright)
                }
                OutlinedButton(
                    onClick = onRestart,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ShadowBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_restart_button")
                ) {
                    Text("REINICIAR", style = MaterialTheme.typography.labelLarge, color = ParchmentWhite)
                }
                TextButton(
                    onClick = onQuitToMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_quit_button")
                ) {
                    Text(stringResource(R.string.btn_quit_match), color = DangerRed)
                }
            }
        }
    }
}

@Composable
fun MatchEndOverlay(
    hud: HudSnapshot,
    onPlayAgain: () -> Unit,
    onChooseChampion: () -> Unit
) {
    BackHandler { onChooseChampion() }

    val victory = hud.winnerTeam == Team.ORDER
    val accent = if (victory) RelicGoldBright else DangerRed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CastleSlate.copy(alpha = 0.96f),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.78f)),
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (victory) stringResource(R.string.label_victory) else stringResource(R.string.label_defeat),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp),
                        color = accent
                    )
                }

                Text(
                    text = "Placar ${hud.orderKills} x ${hud.darkKills}  •  Torres ${hud.towersDestroyedByOrder}/${hud.towersDestroyedByDark}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MistGrey
                )

                // Compact Scoreboard table
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    hud.scoreboard.forEach { row ->
                        val bg = when {
                            row.isPlayer -> RelicGold.copy(alpha = 0.16f)
                            row.team == Team.ORDER -> RavenclawSapphire.copy(alpha = 0.12f)
                            else -> SlytherinEmerald.copy(alpha = 0.10f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bg, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text(
                                    text = if (row.isPlayer) "${row.name} (Você)" else row.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (row.isPlayer) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (row.team == Team.ORDER) ParchmentWhite else SlytherinGlow
                                )
                                if (row.isMvp) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = "MVP",
                                        tint = RelicGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${row.kills}/${row.deaths}",
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentWhite,
                                modifier = Modifier.weight(0.55f)
                            )
                            Text(
                                text = "${row.cs} CS",
                                style = MaterialTheme.typography.labelSmall,
                                color = HealGreen,
                                modifier = Modifier.weight(0.5f)
                            )
                            Text(
                                text = "${row.damageDealt} dano",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGrey,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = "${row.gold}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = RelicGold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onChooseChampion,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, RelicGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("end_choose_champion_button")
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = RelicGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_choose_champion), color = ParchmentWhite)
                    }
                    Button(
                        onClick = onPlayAgain,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RelicGold,
                            contentColor = MidnightObsidian
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("end_play_again_button")
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_play_again), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
