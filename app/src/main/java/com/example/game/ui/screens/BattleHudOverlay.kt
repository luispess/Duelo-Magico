package com.example.game.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.*
import com.example.ui.theme.*
import kotlin.math.*

@Composable
fun BattleHudOverlay(
    hud: HudSnapshot,
    isMuted: Boolean,
    onJoystickChange: (Float, Float) -> Unit,
    onAttackHoldChange: (Boolean) -> Unit,
    onCastSkill: (SkillSlot) -> Unit,
    onRecall: () -> Unit,
    onBuyUpgrade: (String) -> Unit,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit
) {
    BackHandler { onTogglePause() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Tower aggro crimson vignette
        if (hud.towerWarning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 6.dp,
                        brush = Brush.radialGradient(listOf(Color.Transparent, DangerRed.copy(alpha = 0.65f))),
                        shape = RoundedCornerShape(0.dp)
                    )
            )
        }

        // 1. World-Projected HP/Shield Bars
        WorldProjectedBars(hud.bars)

        // 2. World-Projected Floating Damage & Gold Numbers
        WorldFloatingTexts(hud.floatingTexts)

        // 3. Top Scoreboard + Timer + Gold + Utility icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Minimap
            MinimapWidget(
                dots = hud.minimapDots,
                modifier = Modifier.size(108.dp)
            )

            // Center: Scoreboard Pill
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightObsidian.copy(alpha = 0.80f),
                border = BorderStroke(1.dp, RelicGold.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(RelicGold))
                        Text(
                            text = "${hud.orderKills}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = RelicGoldBright
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatMatchTime(hud.matchTimeSec),
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentWhite
                        )
                        Text(
                            text = "K/D ${hud.playerKills}/${hud.playerDeaths}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGrey
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${hud.darkKills}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SlytherinGlow
                        )
                        Box(Modifier.size(8.dp).clip(CircleShape).background(SlytherinEmerald))
                    }
                }
            }

            // Right: Gold chip + Mute + Pause
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MidnightObsidian.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, RelicGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = RelicGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${hud.playerGold}",
                            style = MaterialTheme.typography.labelLarge,
                            color = RelicGoldBright
                        )
                    }
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MidnightObsidian.copy(alpha = 0.78f))
                        .testTag("hud_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.desc_mute_audio),
                        tint = ParchmentWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MidnightObsidian.copy(alpha = 0.78f))
                        .testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.desc_pause_game),
                        tint = RelicGoldBright,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 4. Center Announcer Banner
        AnimatedVisibility(
            visible = hud.bannerText != null,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 56.dp)
        ) {
            val isEnemy = hud.bannerIsEnemy
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = (if (isEnemy) Color(0xFF280E16) else Color(0xFF1A1E2F)).copy(alpha = 0.90f),
                border = BorderStroke(1.5.dp, if (isEnemy) DangerRed else RelicGold)
            ) {
                Text(
                    text = hud.bannerText ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isEnemy) DangerRed else RelicGoldBright,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 7.dp)
                )
            }
        }

        // 5. Bottom Control Deck: Joystick (Left), Player Bar + Upgrades (Center), Skills (Right)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Left: Virtual Joystick
            VirtualJoystick(
                onVectorChange = onJoystickChange,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 2.dp, start = 4.dp)
                    .testTag("virtual_joystick")
            )

            // Center: Compact Vitals + Quick Upgrade Chips
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 310.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Quick Upgrade Chips
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hud.upgrades.forEach { up ->
                        val isMax = up.currentLevel >= up.def.maxLevel
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                up.canAfford -> RelicGold.copy(alpha = 0.24f)
                                else -> MidnightObsidian.copy(alpha = 0.72f)
                            },
                            border = BorderStroke(
                                width = if (up.canAfford) 1.5.dp else 1.dp,
                                color = if (up.canAfford) RelicGoldBright else ShadowBorder.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = up.canAfford) { onBuyUpgrade(up.def.id) }
                                .testTag("upgrade_${up.def.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${up.def.label} ${up.currentLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (up.canAfford) RelicGoldBright else MistGrey,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isMax) "MAX" else "${up.cost}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMax) HealGreen else if (up.canAfford) RelicGold else MistGrey.copy(alpha = 0.7f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Player HP / Mana / Level strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightObsidian.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, ShadowBorder.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(StoneSurfaceHigh)
                                .border(1.5.dp, RelicGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hud.playerLevel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = RelicGoldBright
                            )
                        }
                        Column(
                            modifier = Modifier.width(156.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            // HP Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFF28131A))
                            ) {
                                val hpFrac = (hud.playerHp / hud.playerMaxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(hpFrac)
                                        .fillMaxHeight()
                                        .background(HealGreen)
                                )
                                if (hud.playerShield > 0f) {
                                    val shFrac = (hud.playerShield / hud.playerMaxHp.coerceAtLeast(1f)).coerceIn(0f, 0.6f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(shFrac)
                                            .fillMaxHeight()
                                            .background(PatronusSilver.copy(alpha = 0.72f))
                                    )
                                }
                            }
                            // Mana Bar
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFF10203A))
                            ) {
                                val mFrac = (hud.playerMana / hud.playerMaxMana.coerceAtLeast(1f)).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(mFrac)
                                        .fillMaxHeight()
                                        .background(ManaBlue)
                                )
                            }
                        }
                        Text(
                            text = "${hud.playerHp.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            // Right: Basic Attack + Q / W / E Arc + Recall
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 216.dp, height = 170.dp)
            ) {
                // Recall mini button
                IconButton(
                    onClick = onRecall,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 6.dp, y = (-4).dp)
                        .clip(CircleShape)
                        .background(
                            if (hud.playerRecalling) RavenclawSapphire.copy(alpha = 0.78f)
                            else CastleSlate.copy(alpha = 0.85f)
                        )
                        .border(1.5.dp, RavenclawSapphire.copy(alpha = 0.8f), CircleShape)
                        .testTag("recall_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = stringResource(R.string.desc_recall_base),
                        tint = PatronusSilver,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Q Skill (Left of arc)
                hud.skills.getOrNull(0)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        onClick = { onCastSkill(SkillSlot.Q) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(x = (-32).dp, y = (-12).dp)
                            .testTag("skill_q_button")
                    )
                }
                // W Skill (Top-Left of arc)
                hud.skills.getOrNull(1)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        onClick = { onCastSkill(SkillSlot.W) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(x = (-10).dp, y = 26.dp)
                            .testTag("skill_w_button")
                    )
                }
                // E Ultimate (Top-Right of arc)
                hud.skills.getOrNull(2)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        onClick = { onCastSkill(SkillSlot.E) },
                        sizeDp = 62,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-6).dp, y = 2.dp)
                            .testTag("skill_e_button")
                    )
                }

                // Primary Basic Attack Orb (Holdable)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(RelicGoldBright.copy(alpha = 0.9f), RelicGoldDeep)
                            )
                        )
                        .border(2.5.dp, ParchmentWhite.copy(alpha = 0.85f), CircleShape)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                onAttackHoldChange(true)
                                waitForUpOrCancellation()
                                onAttackHoldChange(false)
                            }
                        }
                        .testTag("basic_attack_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = stringResource(R.string.desc_basic_attack),
                        tint = MidnightObsidian,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        // 6. Respawn Overlay if defeated
        if (!hud.playerAlive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MidnightObsidian.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CastleSlate.copy(alpha = 0.92f),
                    border = BorderStroke(1.5.dp, DangerRed)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "RENASCENDO EM",
                            style = MaterialTheme.typography.labelLarge,
                            color = MistGrey
                        )
                        Text(
                            text = "${ceil(hud.playerRespawnSec).toInt()}s",
                            style = MaterialTheme.typography.displaySmall,
                            color = DangerRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillOrbButton(
    skill: SkillHudState,
    onClick: () -> Unit,
    sizeDp: Int = 56,
    modifier: Modifier = Modifier
) {
    val color = Color(skill.colorArgb)
    val cdFraction = if (skill.cooldownTotal > 0f) (skill.cooldownLeft / skill.cooldownTotal).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                if (skill.canCast) CastleSlate.copy(alpha = 0.92f)
                else MidnightObsidian.copy(alpha = 0.85f)
            )
            .border(
                width = if (skill.canCast) 2.dp else 1.2.dp,
                color = if (skill.canCast) color else ShadowBorder,
                shape = CircleShape
            )
            .clickable(enabled = skill.canCast, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (cdFraction > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.Black.copy(alpha = 0.65f),
                    startAngle = -90f,
                    sweepAngle = cdFraction * 360f,
                    useCenter = true
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (skill.cooldownLeft > 0f) "${ceil(skill.cooldownLeft).toInt()}" else skill.slot.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (skill.cooldownLeft > 0f) 17.sp else 15.sp
                ),
                color = if (skill.canCast) ParchmentWhite else MistGrey
            )
            if (skill.cooldownLeft <= 0f) {
                Text(
                    text = skill.name.take(7),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = if (skill.canCast) color else MistGrey.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onVectorChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val baseSize = 118.dp
    val knobSize = 48.dp
    val maxRadiusPx = with(density) { 40.dp.toPx() }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(baseSize)
            .clip(CircleShape)
            .background(MidnightObsidian.copy(alpha = 0.42f))
            .border(1.5.dp, RelicGold.copy(alpha = 0.45f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var current = Offset.Zero
                    drag(down.id) { change ->
                        change.consume()
                        current += change.position - change.previousPosition
                        val dist = current.getDistance()
                        val clamped = if (dist > maxRadiusPx) {
                            current * (maxRadiusPx / dist)
                        } else current
                        knobOffset = clamped
                        // Invert Y so dragging UP gives positive joyY
                        onVectorChange(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                    }
                    knobOffset = Offset.Zero
                    onVectorChange(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Subtle compass ring ticks
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            drawCircle(
                color = RelicGold.copy(alpha = 0.18f),
                style = Stroke(width = 1.5f)
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(knobSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(RelicGoldBright.copy(alpha = 0.92f), RelicGoldDeep.copy(alpha = 0.85f))
                    )
                )
                .border(1.5.dp, ParchmentWhite.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
private fun MinimapWidget(dots: List<MinimapDot>, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightObsidian.copy(alpha = 0.84f),
        border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val w = size.width
            val h = size.height

            // Background meadow
            drawRoundRect(
                color = Color(0xFF10201A),
                cornerRadius = CornerRadius(6f, 6f)
            )

            // Horizontal river across middle matching diagonal camera
            drawLine(
                color = Color(0xFF2872AA),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = w * 0.08f
            )

            // Diamond lane outline (Top right, Bot left, Mid vertical)
            val laneColor = Color(0xFF474C5D)
            drawLine(laneColor, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.12f, h * 0.5f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(laneColor, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.88f, h * 0.5f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(laneColor, Offset(w * 0.12f, h * 0.5f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(laneColor, Offset(w * 0.88f, h * 0.5f), Offset(w * 0.5f, h * 0.88f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(laneColor, Offset(w * 0.5f, h * 0.88f), Offset(w * 0.5f, h * 0.12f), strokeWidth = 5f, cap = StrokeCap.Round)

            // Units & structures
            for (d in dots) {
                val px = d.nx * w
                val py = d.nz * h
                val col = when {
                    d.kind == 4 -> RelicGoldBright
                    d.team == Team.ORDER -> Color(0xFF5FA8FF)
                    else -> Color(0xFF2CF296)
                }
                when (d.kind) {
                    0 -> drawCircle(col.copy(alpha = 0.7f), radius = 2.4f, center = Offset(px, py))
                    1 -> drawCircle(col, radius = 4.8f, center = Offset(px, py))
                    2 -> drawRect(col, topLeft = Offset(px - 3.6f, py - 3.6f), size = Size(7.2f, 7.2f))
                    3 -> drawCircle(col, radius = 6.2f, center = Offset(px, py))
                    4 -> {
                        drawCircle(Color.White, radius = 6.2f, center = Offset(px, py))
                        drawCircle(col, radius = 4.5f, center = Offset(px, py))
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldProjectedBars(bars: List<ProjectedBar>) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        for (b in bars) {
            val bw = when {
                b.isStructure -> 68f
                b.isHero -> 64f
                else -> 34f
            }
            val bh = when {
                b.isStructure -> 9f
                b.isHero -> 8f
                else -> 4.5f
            }
            val x = b.screenX - bw / 2f
            val y = b.screenY - bh / 2f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.72f),
                topLeft = Offset(x - 1.5f, y - 1.5f),
                size = Size(bw + 3f, bh + 3f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            val fillCol = when {
                b.isPlayer -> HealGreen
                b.team == Team.ORDER -> Color(0xFF4CA8FF)
                else -> DangerRed
            }
            drawRoundRect(
                color = fillCol,
                topLeft = Offset(x, y),
                size = Size(bw * b.hpFraction, bh),
                cornerRadius = CornerRadius(3f, 3f)
            )
            if (b.shieldFraction > 0f) {
                drawRoundRect(
                    color = PatronusSilver.copy(alpha = 0.85f),
                    topLeft = Offset(x, y),
                    size = Size(bw * b.shieldFraction.coerceAtMost(1f), bh),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
            if (b.isStunned) {
                drawCircle(RelicGoldBright, radius = 5f, center = Offset(b.screenX, y - 8f))
            }
        }
    }
}

@Composable
private fun WorldFloatingTexts(items: List<FloatingTextItem>) {
    val density = LocalDensity.current
    Box(modifier = Modifier.fillMaxSize()) {
        for (ft in items) {
            Text(
                text = ft.text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (13f * ft.scale).sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color(ft.colorArgb).copy(alpha = ft.alpha),
                modifier = Modifier.offset {
                    IntOffset(
                        (ft.screenX - with(density) { 26.dp.toPx() }).roundToInt(),
                        (ft.screenY - with(density) { 12.dp.toPx() }).roundToInt()
                    )
                }
            )
        }
    }
}

private fun formatMatchTime(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%02d:%02d".format(m, s)
}
