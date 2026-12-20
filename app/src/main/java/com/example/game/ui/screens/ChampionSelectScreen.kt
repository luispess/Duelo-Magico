package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.ChampionDef
import com.example.game.model.ChampionsData
import com.example.game.model.Team
import com.example.ui.theme.*

@Composable
fun ChampionSelectScreen(
    selectedChampion: ChampionDef,
    onSelect: (ChampionDef) -> Unit,
    onStartBattle: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val accentColor = Color(selectedChampion.wandGlowColor)

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft directional gradient keeping the left 3D hero pedestal crystal clear
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MidnightObsidian.copy(alpha = 0.25f),
                            MidnightObsidian.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CastleSlate.copy(alpha = 0.82f))
                            .testTag("select_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.desc_back),
                            tint = ParchmentWhite,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "ESCOLHA SEU BRUXO",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RelicGoldBright
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selectedChampion.defaultTeam == Team.ORDER)
                        GryffindorCrimson.copy(alpha = 0.35f) else SlytherinEmerald.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (selectedChampion.defaultTeam == Team.ORDER) GryffindorGlow else SlytherinGlow
                    )
                ) {
                    Text(
                        text = selectedChampion.house.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = ParchmentWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Middle: transparent left for 3D turntable, glass info card on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.weight(0.95f))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = CastleSlate.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedChampion.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = ParchmentWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = selectedChampion.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RelicGoldBright
                                )
                            }
                            Text(
                                text = selectedChampion.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistGrey
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Compact 3-stat row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatMeter("Ataque", selectedChampion.statAttack, GryffindorGlow, Modifier.weight(1f))
                                StatMeter("Magia", selectedChampion.statMagic, ManaBlue, Modifier.weight(1f))
                                StatMeter("Defesa", selectedChampion.statDefense, HealGreen, Modifier.weight(1f))
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // 3 skills
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                selectedChampion.skills.forEach { sk ->
                                    val skColor = Color(sk.colorRgb)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StoneSurface.copy(alpha = 0.85f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(skColor.copy(alpha = 0.25f))
                                                .border(1.dp, skColor, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = sk.slot.name,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = ParchmentWhite
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${sk.name}  •  ${sk.cooldown.toInt()}s",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ParchmentWhite,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = sk.shortDesc,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MistGrey,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onStartBattle,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RelicGold,
                                contentColor = MidnightObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("enter_battle_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_enter_battle),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp)
                            )
                        }
                    }
                }
            }

            // Bottom champion selector carousel
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(ChampionsData.ALL, key = { it.id }) { champ ->
                    val isSelected = champ.id == selectedChampion.id
                    val cGlow = Color(champ.wandGlowColor)
                    val cRobe = Color(champ.robeColor)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) StoneSurfaceHigh else CastleSlate.copy(alpha = 0.85f),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) RelicGoldBright else ShadowBorder.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .height(54.dp)
                            .clickable { onSelect(champ) }
                            .testTag("champ_card_${champ.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(cGlow.copy(alpha = 0.85f), cRobe))
                                    )
                                    .border(1.dp, RelicGold.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        champ.hasFloatingBook -> Icons.Rounded.AutoFixHigh
                                        champ.statDefense >= 8 -> Icons.Rounded.Shield
                                        else -> Icons.Rounded.Bolt
                                    },
                                    contentDescription = null,
                                    tint = ParchmentWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = champ.shortName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) RelicGoldBright else ParchmentWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = champ.house.split(" ").first(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGrey,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMeter(label: String, value: Int, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MistGrey)
            Text("$value", style = MaterialTheme.typography.labelSmall, color = ParchmentWhite)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MidnightObsidian)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = (value / 10f).coerceIn(0.1f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}
