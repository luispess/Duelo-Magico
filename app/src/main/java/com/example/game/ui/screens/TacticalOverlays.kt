package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.*
import com.example.ui.theme.*
import kotlin.math.ceil

@Composable
fun LiveScoreboardOverlay(
    hud: HudSnapshot,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian.copy(alpha = 0.74f))
            .clickable { onClose() }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CastleSlate.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 640.dp)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .clickable(enabled = false) {}
                .testTag("live_scoreboard_panel")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.label_scoreboard),
                            style = MaterialTheme.typography.titleLarge,
                            color = RelicGoldBright
                        )
                        Text(
                            text = "Ordem ${hud.orderKills} x ${hud.darkKills} Trevas  •  Torres ${hud.towersDestroyedByOrder}/${hud.towersDestroyedByDark}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGrey
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("scoreboard_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_back), tint = ParchmentWhite)
                    }
                }

                // Column header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bruxo", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(1.5f))
                    Text("NV", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.4f))
                    Text("K/D/A", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.8f))
                    Text("CS", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.45f))
                    Text("Dano", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.65f))
                    Text("Ouro", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.55f))
                }

                hud.scoreboard.forEach { row ->
                    val bg = when {
                        row.isPlayer -> RelicGold.copy(alpha = 0.20f)
                        row.team == Team.ORDER -> RavenclawSapphire.copy(alpha = 0.14f)
                        else -> SlytherinEmerald.copy(alpha = 0.12f)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (row.isAlive) (if (row.team == Team.ORDER) RavenclawSapphire else SlytherinGlow) else DangerRed)
                            )
                            Text(
                                text = if (row.isPlayer) "${row.name} (Você)" else row.name,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (row.isPlayer) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (row.isAlive) ParchmentWhite else MistGrey,
                                maxLines = 1
                            )
                            if (!row.isAlive) {
                                Text(
                                    text = "${ceil(row.respawnSec).toInt()}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DangerRed
                                )
                            } else if (row.isMvp) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "MVP",
                                    tint = RelicGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text("${row.level}", style = MaterialTheme.typography.labelSmall, color = RelicGoldBright, modifier = Modifier.weight(0.4f))
                        Text("${row.kills}/${row.deaths}/${row.assists}", style = MaterialTheme.typography.labelSmall, color = ParchmentWhite, modifier = Modifier.weight(0.8f))
                        Text("${row.cs}", style = MaterialTheme.typography.labelSmall, color = HealGreen, modifier = Modifier.weight(0.45f))
                        Text("${row.damageDealt}", style = MaterialTheme.typography.labelSmall, color = MistGrey, modifier = Modifier.weight(0.65f))
                        Text("${row.gold}g", style = MaterialTheme.typography.labelSmall, color = RelicGold, modifier = Modifier.weight(0.55f))
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsModalOverlay(
    settings: GameSettings,
    isMuted: Boolean,
    stats: PlayerCareerStats,
    onToggleHd: () -> Unit,
    onToggleFps: () -> Unit,
    onSelectZoom: (CameraZoomLevel) -> Unit,
    onToggleMute: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian.copy(alpha = 0.74f))
            .clickable { onClose() }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CastleSlate.copy(alpha = 0.96f),
            border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.65f)),
            modifier = Modifier
                .widthIn(min = 300.dp, max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clickable(enabled = false) {}
                .testTag("settings_modal_panel")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RelicGoldBright, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.label_settings),
                            style = MaterialTheme.typography.titleLarge,
                            color = RelicGoldBright
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("settings_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.desc_back), tint = ParchmentWhite)
                    }
                }

                // HD Quality Toggle
                SettingSwitchRow(
                    title = "Gráfico HD Ultra",
                    subtitle = "Especular, água cáustica, runas e partículas",
                    checked = settings.hdUltra,
                    onCheckedChange = { onToggleHd() },
                    testTag = "toggle_hd_ultra"
                )

                // Camera Zoom Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Distância da Câmera",
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraZoomLevel.entries.forEach { level ->
                            val selected = settings.cameraZoom == level
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) RelicGold.copy(alpha = 0.25f) else StoneSurface,
                                border = BorderStroke(1.2.dp, if (selected) RelicGoldBright else ShadowBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onSelectZoom(level) }
                                    .testTag("camera_zoom_${level.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = level.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) RelicGoldBright else MistGrey
                                    )
                                }
                            }
                        }
                    }
                }

                // FPS Counter Toggle
                SettingSwitchRow(
                    title = "Contador de FPS",
                    subtitle = "Exibir quadros por segundo na tela",
                    checked = settings.showFps,
                    onCheckedChange = { onToggleFps() },
                    testTag = "toggle_show_fps"
                )

                // Audio Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StoneSurface, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = if (isMuted) MistGrey else RelicGoldBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Efeitos Sonoros", style = MaterialTheme.typography.bodyMedium, color = ParchmentWhite)
                    }
                    Switch(
                        checked = !isMuted,
                        onCheckedChange = { onToggleMute() },
                        colors = SwitchDefaults.colors(checkedThumbColor = MidnightObsidian, checkedTrackColor = RelicGold),
                        modifier = Modifier.testTag("toggle_sound_settings")
                    )
                }

                // Career Summary Bar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MidnightObsidian.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, ShadowBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        MiniStat("Partidas", "${stats.matchesPlayed}")
                        MiniStat("Vitórias", "${stats.wins}")
                        MiniStat("Abates", "${stats.totalKills}")
                        MiniStat("Recorde", "${stats.bestKills}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StoneSurface, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = ParchmentWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = MistGrey)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MidnightObsidian, checkedTrackColor = RelicGold),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = RelicGoldBright)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MistGrey)
    }
}
