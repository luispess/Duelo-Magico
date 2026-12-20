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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
    settings: GameSettings,
    isMuted: Boolean,
    onJoystickChange: (Float, Float) -> Unit,
    onAttackHoldChange: (Boolean) -> Unit,
    onAttackWithMode: (AttackTargetMode) -> Unit,
    onSkillAimChange: (SkillSlot, Float, Float, Boolean) -> Unit,
    onSkillAimRelease: (SkillSlot) -> Unit,
    onCastFlash: () -> Unit,
    onCastHeal: () -> Unit,
    onRecall: () -> Unit,
    onBuyUpgrade: (String) -> Unit,
    onSendPing: (PingType) -> Unit,
    onMinimapPing: (Float, Float) -> Unit,
    onOpenScoreboard: () -> Unit,
    onOpenSettings: () -> Unit,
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

        // 3. Top Scoreboard + Timer + CS + Dragon Buff + Gold + Utility icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Interactive Minimap + Quick Tactical Pings
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.Start
            ) {
                MinimapWidget(
                    dots = hud.minimapDots,
                    pings = hud.minimapPings,
                    onTapMap = onMinimapPing,
                    modifier = Modifier.size(106.dp)
                )
                // Quick Tactical Ping Bar (Attack / Caution / Dragon)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickPingMiniButton(
                        icon = Icons.Rounded.GpsFixed,
                        contentDesc = stringResource(R.string.desc_ping_attack),
                        tint = GryffindorGlow,
                        onClick = { onSendPing(PingType.ATTACK) },
                        testTag = "ping_attack_button"
                    )
                    QuickPingMiniButton(
                        icon = Icons.Rounded.Warning,
                        contentDesc = stringResource(R.string.desc_ping_caution),
                        tint = RelicGoldBright,
                        onClick = { onSendPing(PingType.CAUTION) },
                        testTag = "ping_caution_button"
                    )
                    QuickPingMiniButton(
                        icon = Icons.Rounded.LocalFireDepartment,
                        contentDesc = stringResource(R.string.desc_ping_dragon),
                        tint = if (hud.dragonAlive) GryffindorGlow else MistGrey,
                        onClick = { onSendPing(PingType.DRAGON) },
                        testTag = "ping_dragon_button"
                    )
                }
            }

            // Center: Clickable Scoreboard Pill + Dragon Status
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MidnightObsidian.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, RelicGold.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clickable { onOpenScoreboard() }
                        .testTag("hud_scoreboard_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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
                                text = "K/D ${hud.playerKills}/${hud.playerDeaths} • CS ${hud.playerCs}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGrey
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${hud.darkKills}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SlytherinGlow
                            )
                            Box(Modifier.size(8.dp).clip(CircleShape).background(SlytherinEmerald))
                        }
                    }
                }

                // Dragon Soul Buff / Respawn Chip
                val showDragonPill = hud.orderHasDragonBuff || hud.darkHasDragonBuff || hud.dragonRespawnSec > 0f
                if (showDragonPill) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hud.orderHasDragonBuff) {
                            DragonStatusChip(
                                label = "DRAGÃO +20%",
                                accent = RelicGoldBright,
                                container = MidnightObsidian.copy(alpha = 0.84f)
                            )
                        }
                        if (hud.darkHasDragonBuff) {
                            DragonStatusChip(
                                label = "TREVAS +20%",
                                accent = SlytherinGlow,
                                container = MidnightObsidian.copy(alpha = 0.84f)
                            )
                        }
                        if (hud.dragonRespawnSec > 0f) {
                            DragonStatusChip(
                                label = "Dragão ${ceil(hud.dragonRespawnSec).toInt()}s",
                                accent = GryffindorGlow,
                                container = MidnightObsidian.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }

            // Right: Gold chip + Settings + Mute + Pause + optional HD/FPS badge
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MidnightObsidian.copy(alpha = 0.78f))
                            .testTag("hud_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.desc_settings),
                            tint = if (settings.hdUltra) RelicGoldBright else MistGrey,
                            modifier = Modifier.size(20.dp)
                        )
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
                if (settings.showFps) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MidnightObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, ShadowBorder.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "${if (settings.hdUltra) "HD" else "PERF"} • ${hud.fps} FPS",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = if (hud.fps >= 45) HealGreen else RelicGoldBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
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
                .padding(top = 68.dp)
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

        // 4b. Wild Rift Aim-Cancel Pill while dragging a skill orb
        AnimatedVisibility(
            visible = hud.activeAimSlot != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 176.dp, bottom = 212.dp)
        ) {
            val cancelling = hud.aimCancelling
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = (if (cancelling) DangerRed else MidnightObsidian).copy(alpha = if (cancelling) 0.92f else 0.80f),
                border = BorderStroke(
                    width = if (cancelling) 2.dp else 1.2.dp,
                    color = if (cancelling) ParchmentWhite else DangerRed.copy(alpha = 0.8f)
                ),
                modifier = Modifier
                    .scale(if (cancelling) 1.08f else 1f)
                    .testTag("skill_cancel_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.desc_cancel_skill),
                        tint = if (cancelling) ParchmentWhite else DangerRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "CANCELAR",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (cancelling) ParchmentWhite else DangerRed
                    )
                }
            }
        }

        // 5. Bottom Control Deck: Adaptive Row so Joystick, Vitals, and Wild Rift Deck never overlap
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Virtual Joystick
            VirtualJoystick(
                onVectorChange = onJoystickChange,
                modifier = Modifier
                    .padding(bottom = 4.dp, start = 4.dp)
                    .testTag("virtual_joystick")
            )

            // Center: Compact Vitals + Quick Upgrade Chips (fluidly sized between controls)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Quick Upgrade Chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                            Column(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${up.def.label.take(6)} ${up.currentLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (up.canAfford) RelicGoldBright else MistGrey,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isMax) "MAX" else "${up.cost}g",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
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
                    border = BorderStroke(1.dp, ShadowBorder.copy(alpha = 0.65f)),
                    modifier = Modifier.widthIn(max = 260.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(StoneSurfaceHigh)
                                .border(1.5.dp, RelicGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hud.playerLevel}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = RelicGoldBright
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(min = 96.dp, max = 148.dp),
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

            // Right: Wild Rift Action Deck (Recall, Heal, Flash, Target Triad, Q/W/E Aim-on-Drag)
            Box(
                modifier = Modifier.size(width = 258.dp, height = 192.dp)
            ) {
                // Recall mini button (Bottom-left corner of right deck)
                SummonerSpellButton(
                    icon = Icons.Rounded.Home,
                    contentDesc = stringResource(R.string.desc_recall_base),
                    accentColor = RavenclawSapphire,
                    cooldownLeft = 0f,
                    cooldownTotal = 1f,
                    activeHighlight = hud.playerRecalling,
                    onClick = onRecall,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 0.dp, y = (-2).dp)
                        .testTag("recall_button")
                )

                // Summoner Spell: Curar (Heal)
                SummonerSpellButton(
                    icon = Icons.Rounded.Healing,
                    contentDesc = stringResource(R.string.desc_spell_heal),
                    accentColor = HealGreen,
                    cooldownLeft = hud.healCooldownLeft,
                    cooldownTotal = 24f,
                    activeHighlight = false,
                    onClick = onCastHeal,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 52.dp, y = (-2).dp)
                        .testTag("spell_heal_button")
                )

                // Summoner Spell: Aparatar (Flash)
                SummonerSpellButton(
                    icon = Icons.Rounded.Bolt,
                    contentDesc = stringResource(R.string.desc_spell_flash),
                    accentColor = RelicGoldBright,
                    cooldownLeft = hud.flashCooldownLeft,
                    cooldownTotal = 18f,
                    activeHighlight = false,
                    onClick = onCastFlash,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 52.dp, y = (-56).dp)
                        .testTag("spell_flash_button")
                )

                // Q Skill (Left of arc, Aim-on-Drag)
                hud.skills.getOrNull(0)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        isAiming = hud.activeAimSlot == SkillSlot.Q,
                        isCancelling = hud.activeAimSlot == SkillSlot.Q && hud.aimCancelling,
                        onAimChange = { dx, dy, cancel -> onSkillAimChange(SkillSlot.Q, dx, dy, cancel) },
                        onAimRelease = { onSkillAimRelease(SkillSlot.Q) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-92).dp, y = (-56).dp)
                            .testTag("skill_q_button")
                    )
                }
                // W Skill (Top of arc, Aim-on-Drag)
                hud.skills.getOrNull(1)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        isAiming = hud.activeAimSlot == SkillSlot.W,
                        isCancelling = hud.activeAimSlot == SkillSlot.W && hud.aimCancelling,
                        onAimChange = { dx, dy, cancel -> onSkillAimChange(SkillSlot.W, dx, dy, cancel) },
                        onAimRelease = { onSkillAimRelease(SkillSlot.W) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-78).dp, y = (-116).dp)
                            .testTag("skill_w_button")
                    )
                }
                // E Ultimate (Top-Right of arc, Aim-on-Drag)
                hud.skills.getOrNull(2)?.let { sk ->
                    SkillOrbButton(
                        skill = sk,
                        isAiming = hud.activeAimSlot == SkillSlot.E,
                        isCancelling = hud.activeAimSlot == SkillSlot.E && hud.aimCancelling,
                        onAimChange = { dx, dy, cancel -> onSkillAimChange(SkillSlot.E, dx, dy, cancel) },
                        onAimRelease = { onSkillAimRelease(SkillSlot.E) },
                        sizeDp = 62,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-10).dp, y = (-128).dp)
                            .testTag("skill_e_button")
                    )
                }

                // Wild Rift Target Triad: Minion Target button (left of basic attack)
                TargetModeButton(
                    icon = Icons.Rounded.Groups,
                    contentDesc = stringResource(R.string.desc_target_minion),
                    accentColor = HealGreen,
                    onClick = { onAttackWithMode(AttackTargetMode.MINION) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-78).dp, y = (-4).dp)
                        .testTag("attack_minion_button")
                )

                // Wild Rift Target Triad: Tower Target button (above basic attack)
                TargetModeButton(
                    icon = Icons.Rounded.AccountBalance,
                    contentDesc = stringResource(R.string.desc_target_tower),
                    accentColor = GryffindorGlow,
                    onClick = { onAttackWithMode(AttackTargetMode.TOWER) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-78).dp)
                        .testTag("attack_tower_button")
                )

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
private fun DragonStatusChip(
    label: String,
    accent: Color,
    container: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SummonerSpellButton(
    icon: ImageVector,
    contentDesc: String,
    accentColor: Color,
    cooldownLeft: Float,
    cooldownTotal: Float,
    activeHighlight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ready = cooldownLeft <= 0f
    val cdFraction = if (cooldownTotal > 0f && !ready) (cooldownLeft / cooldownTotal).coerceIn(0f, 1f) else 0f

    IconButton(
        onClick = onClick,
        enabled = ready,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        activeHighlight -> accentColor.copy(alpha = 0.78f)
                        ready -> CastleSlate.copy(alpha = 0.90f)
                        else -> MidnightObsidian.copy(alpha = 0.88f)
                    }
                )
                .border(
                    width = if (ready) 1.8.dp else 1.dp,
                    color = if (ready) accentColor.copy(alpha = 0.92f) else ShadowBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (cdFraction > 0f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color.Black.copy(alpha = 0.70f),
                        startAngle = -90f,
                        sweepAngle = cdFraction * 360f,
                        useCenter = true
                    )
                }
            }
            if (ready) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDesc,
                    tint = if (activeHighlight) MidnightObsidian else accentColor,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = "${ceil(cooldownLeft).toInt()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = ParchmentWhite
                )
            }
        }
    }
}

@Composable
private fun TargetModeButton(
    icon: ImageVector,
    contentDesc: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MidnightObsidian.copy(alpha = 0.86f))
                .border(1.6.dp, accentColor.copy(alpha = 0.88f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = accentColor,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SkillOrbButton(
    skill: SkillHudState,
    isAiming: Boolean,
    isCancelling: Boolean,
    onAimChange: (Float, Float, Boolean) -> Unit,
    onAimRelease: () -> Unit,
    sizeDp: Int = 56,
    modifier: Modifier = Modifier
) {
    val color = Color(skill.colorArgb)
    val cdFraction = if (skill.cooldownTotal > 0f) (skill.cooldownLeft / skill.cooldownTotal).coerceIn(0f, 1f) else 0f
    val density = LocalDensity.current
    val maxAimDragPx = with(density) { 46.dp.toPx() }
    val cancelDistPx = with(density) { 74.dp.toPx() }
    var dragKnob by remember { mutableStateOf(Offset.Zero) }

    val currentOnAimChange by rememberUpdatedState(onAimChange)
    val currentOnAimRelease by rememberUpdatedState(onAimRelease)
    val currentCanCast by rememberUpdatedState(skill.canCast)

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                when {
                    isCancelling -> DangerRed.copy(alpha = 0.50f)
                    isAiming -> color.copy(alpha = 0.35f)
                    skill.canCast -> CastleSlate.copy(alpha = 0.92f)
                    else -> MidnightObsidian.copy(alpha = 0.85f)
                }
            )
            .border(
                width = if (isAiming) 2.8.dp else if (skill.canCast) 2.dp else 1.2.dp,
                color = when {
                    isCancelling -> DangerRed
                    isAiming -> ParchmentWhite
                    skill.canCast -> color
                    else -> ShadowBorder
                },
                shape = CircleShape
            )
            .pointerInput(skill.slot) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentCanCast) {
                        waitForUpOrCancellation()
                        return@awaitEachGesture
                    }
                    var current = Offset.Zero
                    currentOnAimChange(0f, 0f, false)
                    drag(down.id) { change ->
                        change.consume()
                        current += change.position - change.previousPosition
                        val dist = current.getDistance()
                        val cancelling = dist > cancelDistPx ||
                            (current.x < -maxAimDragPx * 0.72f && current.y < -maxAimDragPx * 0.95f)
                        val knobRadius = with(density) { 14.dp.toPx() }
                        dragKnob = if (dist > knobRadius && dist > 0f) {
                            current * (knobRadius / dist)
                        } else {
                            current
                        }
                        val normX = (current.x / maxAimDragPx).coerceIn(-1f, 1f)
                        val normY = (-current.y / maxAimDragPx).coerceIn(-1f, 1f)
                        currentOnAimChange(normX, normY, cancelling)
                    }
                    dragKnob = Offset.Zero
                    currentOnAimRelease()
                }
            },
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
        // Subtle inner aiming pip when dragged
        if (isAiming) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(dragKnob.x.roundToInt(), dragKnob.y.roundToInt()) }
                    .size(14.dp)
                    .clip(CircleShape)
                    .background((if (isCancelling) DangerRed else color).copy(alpha = 0.9f))
                    .border(1.dp, ParchmentWhite, CircleShape)
            )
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
    val baseSize = 112.dp
    val knobSize = 46.dp
    val maxRadiusPx = with(density) { 38.dp.toPx() }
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
private fun QuickPingMiniButton(
    icon: ImageVector,
    contentDesc: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(CircleShape)
            .background(MidnightObsidian.copy(alpha = 0.80f))
            .border(1.dp, tint.copy(alpha = 0.65f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun MinimapWidget(
    dots: List<MinimapDot>,
    pings: List<MinimapDot>,
    onTapMap: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnTap by rememberUpdatedState(onTapMap)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MidnightObsidian.copy(alpha = 0.84f),
        border = BorderStroke(1.5.dp, RelicGold.copy(alpha = 0.45f)),
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val nx = (offset.x / size.width).coerceIn(0f, 1f)
                    val nz = (offset.y / size.height).coerceIn(0f, 1f)
                    currentOnTap(nx, nz)
                }
            }
            .testTag("hud_minimap")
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

            // Units, structures & neutral jungle objectives
            for (d in dots) {
                val px = d.nx * w
                val py = d.nz * h
                val col = when {
                    d.kind == 4 -> RelicGoldBright
                    d.kind == 5 -> GryffindorGlow
                    d.kind == 6 -> Color(0xFFA8D46A)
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
                    5 -> {
                        val r = 6.2f
                        val path = Path().apply {
                            moveTo(px, py - r)
                            lineTo(px + r, py)
                            lineTo(px, py + r)
                            lineTo(px - r, py)
                            close()
                        }
                        drawPath(path, color = col)
                        drawPath(path, color = RelicGoldBright, style = Stroke(width = 1.4f))
                    }
                    6 -> drawCircle(col, radius = 3.2f, center = Offset(px, py))
                }
            }

            // Tactical Ping Rings on Minimap
            for (p in pings) {
                val px = p.nx * w
                val py = p.nz * h
                val pCol = when (p.kind) {
                    7 -> GryffindorGlow
                    9 -> Color(0xFFFF9233)
                    else -> RelicGoldBright
                }
                drawCircle(pCol, radius = 10f, center = Offset(px, py), style = Stroke(width = 2.2f))
                drawCircle(pCol.copy(alpha = 0.35f), radius = 5.5f, center = Offset(px, py))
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
