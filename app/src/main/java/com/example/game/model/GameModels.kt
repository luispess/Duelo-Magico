package com.example.game.model

import androidx.compose.runtime.Immutable

enum class AppScreen {
    HOME,
    CHAMPION_SELECT,
    PLAYING,
    MATCH_END
}

enum class Team {
    ORDER,
    DARK
}

enum class Lane {
    TOP,
    MID,
    BOT
}

enum class SkillSlot {
    Q, W, E
}

enum class SkillEffectType {
    PROJECTILE,
    BEAM,
    AOE_BURST,
    SHIELD_HEAL,
    DASH_BLAST,
    GROUND_ZONE
}

@Immutable
data class SkillDef(
    val slot: SkillSlot,
    val name: String,
    val shortDesc: String,
    val cooldown: Float,
    val manaCost: Float,
    val range: Float,
    val radius: Float,
    val baseDamage: Float,
    val healAmount: Float = 0f,
    val shieldAmount: Float = 0f,
    val speedBoost: Float = 0f,
    val stunDuration: Float = 0f,
    val slowDuration: Float = 0f,
    val effectType: SkillEffectType,
    val colorRgb: Int
)

@Immutable
data class ChampionDef(
    val id: String,
    val name: String,
    val shortName: String,
    val title: String,
    val role: String,
    val house: String,
    val defaultTeam: Team,
    val maxHp: Float,
    val maxMana: Float,
    val moveSpeed: Float,
    val attackDamage: Float,
    val attackRange: Float,
    val attackCooldown: Float,
    val statAttack: Int,   // 1..10
    val statMagic: Int,    // 1..10
    val statDefense: Int,  // 1..10
    val robeColor: Int,
    val robeAccentColor: Int,
    val hairColor: Int,
    val skinColor: Int,
    val wandGlowColor: Int,
    val hasGlasses: Boolean = false,
    val hasWizardHat: Boolean = false,
    val hasLongBeard: Boolean = false,
    val hasFloatingBook: Boolean = false,
    val isHooded: Boolean = false,
    val skills: List<SkillDef>
)

@Immutable
data class UpgradeDef(
    val id: String,
    val label: String,
    val bonusLabel: String,
    val baseCost: Int,
    val maxLevel: Int = 3
)

val SHOP_UPGRADES = listOf(
    UpgradeDef("wand", "Varinha", "+22% Dano", 120),
    UpgradeDef("cloak", "Manto", "+180 Vida", 120),
    UpgradeDef("boots", "Nimbus", "+12% Vel.", 100)
)

class HeroEntity(
    val id: String,
    val def: ChampionDef,
    val team: Team,
    val isPlayer: Boolean,
    val lane: Lane,
    var x: Float,
    var z: Float
) {
    var y: Float = 0f
    var facingAngle: Float = if (team == Team.ORDER) 0.78f else -2.35f
    var level: Int = 1
    var xp: Float = 0f
    var xpToNext: Float = 120f
    var gold: Int = 80
    var maxHp: Float = def.maxHp
    var hp: Float = def.maxHp
    var maxMana: Float = def.maxMana
    var mana: Float = def.maxMana
    var shield: Float = 0f
    var shieldTimer: Float = 0f
    var stunTimer: Float = 0f
    var slowTimer: Float = 0f
    var speedBuffTimer: Float = 0f
    var speedBuffFactor: Float = 1f
    var burnTimer: Float = 0f
    var burnDps: Float = 0f
    var burnSourceId: String? = null
    var hitFlash: Float = 0f
    var castAnim: Float = 0f
    var walkPhase: Float = 0f
    var isMoving: Boolean = false
    var attackTimer: Float = 0f
    val skillCooldowns = FloatArray(3)
    var isAlive: Boolean = true
    var respawnTimer: Float = 0f
    var kills: Int = 0
    var deaths: Int = 0
    var assists: Int = 0
    var cs: Int = 0
    var towersDestroyed: Int = 0
    var damageDealt: Float = 0f
    var lastAttackerId: String? = null
    var lastAttackedTimer: Float = 0f
    var recallTimer: Float = 0f
    var flashCooldown: Float = 0f
    var healCooldown: Float = 0f
    var wandLevel: Int = 0
    var cloakLevel: Int = 0
    var bootsLevel: Int = 0
    var aiRetreating: Boolean = false
    var waypointIndex: Int = 0

    val damageMultiplier: Float
        get() = 1f + (level - 1) * 0.12f + wandLevel * 0.22f

    val effectiveMoveSpeed: Float
        get() {
            var s = def.moveSpeed * (1f + bootsLevel * 0.12f)
            if (speedBuffTimer > 0f) s *= speedBuffFactor
            if (slowTimer > 0f) s *= 0.62f
            return s
        }
}

class MinionEntity(
    val id: String,
    val team: Team,
    val lane: Lane,
    val isCaster: Boolean,
    var x: Float,
    var z: Float,
    var waypointIndex: Int
) {
    var facingAngle: Float = 0f
    var maxHp: Float = if (isCaster) 150f else 220f
    var hp: Float = maxHp
    var attackDamage: Float = if (isCaster) 18f else 14f
    var attackRange: Float = if (isCaster) 5.2f else 2.1f
    var attackTimer: Float = 0f
    var hitFlash: Float = 0f
    var walkPhase: Float = 0f
    var stunTimer: Float = 0f
    var slowTimer: Float = 0f
    var isAlive: Boolean = true
}

class TowerEntity(
    val id: String,
    val team: Team,
    val lane: Lane,
    val x: Float,
    val z: Float,
    val maxHp: Float = 2400f,
    var attackDamage: Float = 78f
) {
    var hp: Float = maxHp
    var attackRange: Float = 10.2f
    var attackTimer: Float = 0f
    var targetId: String? = null
    var hitFlash: Float = 0f
    var pulsePhase: Float = 0f
    var isAlive: Boolean = true
}

class NexusEntity(
    val id: String,
    val team: Team,
    val x: Float,
    val z: Float,
    val maxHp: Float = 4800f
) {
    var hp: Float = maxHp
    var attackRange: Float = 12.0f
    var attackDamage: Float = 96f
    var attackTimer: Float = 0f
    var targetId: String? = null
    var hitFlash: Float = 0f
    var isAlive: Boolean = true
}

class ProjectileEntity(
    val id: String,
    val team: Team,
    val sourceId: String,
    var x: Float,
    var y: Float,
    var z: Float,
    var targetId: String?,
    var dirX: Float,
    var dirZ: Float,
    val speed: Float,
    val damage: Float,
    val radius: Float,
    val colorRgb: Int,
    var life: Float,
    val isSkillShot: Boolean,
    val stunDuration: Float = 0f,
    val slowDuration: Float = 0f,
    val aoeRadius: Float = 0f,
    val burnDps: Float = 0f,
    val isBeam: Boolean = false
) {
    var alive: Boolean = true
}

class EffectZoneEntity(
    val x: Float,
    val z: Float,
    val radius: Float,
    val maxLife: Float,
    var life: Float,
    val colorRgb: Int,
    val team: Team,
    val sourceId: String,
    val dps: Float = 0f,
    val healPerSec: Float = 0f,
    val slowDuration: Float = 0f,
    val isRingOnly: Boolean = false
) {
    var tickAccum: Float = 0f
}

class BeamVisual(
    val x1: Float,
    val z1: Float,
    val x2: Float,
    val z2: Float,
    val colorRgb: Int,
    val width: Float,
    val maxLife: Float,
    var life: Float
)

class ParticleEntity(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var size: Float,
    val colorRgb: Int,
    val maxLife: Float,
    var life: Float
)

data class ProjectedBar(
    val id: String,
    val screenX: Float,
    val screenY: Float,
    val hpFraction: Float,
    val shieldFraction: Float,
    val team: Team,
    val isHero: Boolean,
    val isPlayer: Boolean,
    val isStructure: Boolean,
    val label: String,
    val level: Int,
    val isStunned: Boolean = false
)

data class FloatingTextItem(
    val id: Long,
    val screenX: Float,
    val screenY: Float,
    val text: String,
    val colorArgb: Int,
    val alpha: Float,
    val scale: Float
)

data class MinimapDot(
    val nx: Float, // 0..1
    val nz: Float, // 0..1
    val team: Team,
    val kind: Int // 0 = minion, 1 = hero, 2 = tower, 3 = nexus, 4 = player
)

data class SkillHudState(
    val slot: SkillSlot,
    val name: String,
    val cooldownLeft: Float,
    val cooldownTotal: Float,
    val manaCost: Float,
    val canCast: Boolean,
    val colorArgb: Int
)

data class UpgradeHudState(
    val def: UpgradeDef,
    val currentLevel: Int,
    val cost: Int,
    val canAfford: Boolean
)

data class HeroScoreRow(
    val id: String,
    val name: String,
    val team: Team,
    val isPlayer: Boolean,
    val kills: Int,
    val deaths: Int,
    val assists: Int,
    val damageDealt: Int,
    val gold: Int,
    val isMvp: Boolean,
    val level: Int = 1,
    val cs: Int = 0,
    val isAlive: Boolean = true,
    val respawnSec: Float = 0f
)

enum class PingType(val label: String, val colorArgb: Int) {
    ATTACK("ATACAR!", 0xFFFF5A5F.toInt()),
    CAUTION("CUIDADO!", 0xFFFFD166.toInt()),
    DRAGON("DRAGÃO!", 0xFFFF9233.toInt())
}

data class TacticalPing(
    val id: Long,
    val x: Float,
    val z: Float,
    val type: PingType,
    var life: Float,
    val maxLife: Float
)

enum class CameraZoomLevel(val label: String, val eyeDist: Float, val eyeHeight: Float) {
    CLOSE("Perto", 11.2f, 18.2f),
    DEFAULT("Padrão", 13.5f, 22.0f),
    WIDE("Ampla", 16.8f, 26.8f)
}

data class GameSettings(
    val hdUltra: Boolean = true,
    val showFps: Boolean = true,
    val cameraZoom: CameraZoomLevel = CameraZoomLevel.DEFAULT,
    val autoTargetMinionFirst: Boolean = false
)

enum class AttackTargetMode {
    AUTO,
    MINION,
    TOWER
}

enum class MonsterKind {
    FOREST_TROLL,
    RIVER_DRAGON
}

class NeutralMonsterEntity(
    val id: String,
    val kind: MonsterKind,
    val homeX: Float,
    val homeZ: Float,
    val maxHp: Float,
    val attackDamage: Float,
    val goldReward: Int,
    val xpReward: Float
) {
    var x: Float = homeX
    var z: Float = homeZ
    var hp: Float = maxHp
    var facingAngle: Float = 0f
    var attackTimer: Float = 0f
    var hitFlash: Float = 0f
    var animPhase: Float = 0f
    var isAlive: Boolean = true
    var respawnTimer: Float = 0f
}

data class AimPreviewState(
    val active: Boolean = false,
    val slot: SkillSlot = SkillSlot.Q,
    val dirX: Float = 0f,
    val dirZ: Float = 1f,
    val range: Float = 10f,
    val radius: Float = 2f,
    val distFraction: Float = 1f,
    val effectType: SkillEffectType = SkillEffectType.PROJECTILE,
    val colorRgb: Int = 0xFFFFD166.toInt(),
    val cancelling: Boolean = false
)

data class HudSnapshot(
    val matchTimeSec: Float = 0f,
    val orderKills: Int = 0,
    val darkKills: Int = 0,
    val playerHp: Float = 100f,
    val playerMaxHp: Float = 100f,
    val playerShield: Float = 0f,
    val playerMana: Float = 100f,
    val playerMaxMana: Float = 100f,
    val playerLevel: Int = 1,
    val playerXpFraction: Float = 0f,
    val playerGold: Int = 0,
    val playerKills: Int = 0,
    val playerDeaths: Int = 0,
    val playerCs: Int = 0,
    val playerAlive: Boolean = true,
    val playerRespawnSec: Float = 0f,
    val playerRecalling: Boolean = false,
    val flashCooldownLeft: Float = 0f,
    val healCooldownLeft: Float = 0f,
    val orderHasDragonBuff: Boolean = false,
    val darkHasDragonBuff: Boolean = false,
    val dragonRespawnSec: Float = 0f,
    val aimCancelling: Boolean = false,
    val activeAimSlot: SkillSlot? = null,
    val skills: List<SkillHudState> = emptyList(),
    val upgrades: List<UpgradeHudState> = emptyList(),
    val bars: List<ProjectedBar> = emptyList(),
    val floatingTexts: List<FloatingTextItem> = emptyList(),
    val minimapDots: List<MinimapDot> = emptyList(),
    val playerMinimapX: Float = 0.5f,
    val playerMinimapZ: Float = 0.5f,
    val bannerText: String? = null,
    val bannerIsEnemy: Boolean = false,
    val towerWarning: Boolean = false,
    val isPaused: Boolean = false,
    val winnerTeam: Team? = null,
    val scoreboard: List<HeroScoreRow> = emptyList(),
    val towersDestroyedByOrder: Int = 0,
    val towersDestroyedByDark: Int = 0,
    val fps: Int = 60,
    val minimapPings: List<MinimapDot> = emptyList(),
    val dragonAlive: Boolean = true
)

data class PlayerCareerStats(
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val totalKills: Int = 0,
    val bestKills: Int = 0
)
