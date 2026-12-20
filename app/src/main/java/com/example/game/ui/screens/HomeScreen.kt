package com.example.game.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.ChampionDef
import com.example.game.model.PlayerCareerStats
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    selectedChampion: ChampionDef,
    stats: PlayerCareerStats,
    isMuted: Boolean,
    onPlayClick: () -> Unit,
    onChampionsClick: () -> Unit,
    onToggleMute: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "title_glow")
    val glowScale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Subtle moody vignette over the live 3D rotating duel arena
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightObsidian.copy(alpha = 0.52f),
                            MidnightObsidian.copy(alpha = 0.24f),
                            MidnightObsidian.copy(alpha = 0.72f)
                        )
                    )
                )
        )

        // Subtle side atmospheric frame
        Image(
            painter = painterResource(id = R.drawable.img_arena_backdrop_1797724464248),
            contentDescription = stringResource(R.string.desc_arena_art),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.18f)
        )

        // Top HUD strip: Career pill & Audio toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CastleSlate.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, RelicGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = RelicGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${stats.wins} Vitórias  •  ${stats.totalKills} Abates",
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentWhite
                    )
                }
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CastleSlate.copy(alpha = 0.78f))
                    .testTag("home_mute_button")
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.desc_mute_audio),
                    tint = RelicGoldBright,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Main Hero Title & Actions
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MidnightObsidian.copy(alpha = 0.72f),
                border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.65f)),
                modifier = Modifier
                    .size(58.dp)
                    .scale(glowScale)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = RelicGoldBright,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "DUELO MÁGICO",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 42.sp,
                    letterSpacing = 4.sp
                ),
                color = RelicGoldBright,
                textAlign = TextAlign.Center
            )

            Text(
                text = "ARENA MOBA 3D  •  3 vs 3",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.6.sp),
                color = MistGrey,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPlayClick,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RelicGold,
                        contentColor = MidnightObsidian
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 188.dp)
                        .testTag("play_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_play),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = onChampionsClick,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CastleSlate.copy(alpha = 0.76f),
                        contentColor = ParchmentWhite
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("champions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = RelicGold,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_champions),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Active wizard chip
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StoneSurface.copy(alpha = 0.76f),
                border = BorderStroke(1.dp, Color(selectedChampion.wandGlowColor).copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(selectedChampion.wandGlowColor))
                    )
                    Text(
                        text = "Bruxo selecionado: ${selectedChampion.name} (${selectedChampion.house})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ParchmentWhite
                    )
                }
            }
        }
    }
}
