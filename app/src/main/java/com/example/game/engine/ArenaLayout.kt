package com.example.game.engine

import com.example.game.model.Lane
import com.example.game.model.Team
import kotlin.math.sqrt

data class Vec2(val x: Float, val z: Float)

data class ArenaProp(
    val x: Float,
    val z: Float,
    val radius: Float,
    val height: Float,
    val kind: PropKind
)

enum class PropKind {
    PINE_TREE,
    STONE_PILLAR,
    TORCH_BRAZIER,
    GLOW_CRYSTAL,
    RUIN_ARCH
}

data class TowerSpawn(
    val idSuffix: String,
    val team: Team,
    val lane: Lane,
    val pos: Vec2,
    val maxHp: Float,
    val damage: Float
)

object ArenaLayout {
    // Greatly expanded 104 x 104 arena (2.34x larger area than original 68 x 68!)
    const val HALF_SIZE = 52f
    const val PLAYABLE_BOUND = 48.2f

    val ORDER_FOUNTAIN = Vec2(-44.5f, -44.5f)
    val DARK_FOUNTAIN = Vec2(44.5f, 44.5f)

    val ORDER_NEXUS = Vec2(-37.5f, -37.5f)
    val DARK_NEXUS = Vec2(37.5f, 37.5f)

    // Epic Wild Rift-style River Dragon Pit & Jungle Troll Camps
    val DRAGON_PIT = Vec2(16.0f, -16.0f)
    val JUNGLE_CAMPS = listOf(
        Vec2(-22.0f, 10.5f),
        Vec2(-10.5f, 22.0f),
        Vec2(22.0f, -10.5f),
        Vec2(-19.0f, -2.5f)
    )

    // 12 Defensive Towers total (Outer + Inner on every lane per team!)
    val TOWER_SPAWNS = listOf(
        // ORDER Outer (higher HP) & Inner (even sturdier!)
        TowerSpawn("top_outer", Team.ORDER, Lane.TOP, Vec2(-40.5f, 12.0f), maxHp = 2400f, damage = 78f),
        TowerSpawn("top_inner", Team.ORDER, Lane.TOP, Vec2(-40.5f, -15.5f), maxHp = 3000f, damage = 92f),
        TowerSpawn("mid_outer", Team.ORDER, Lane.MID, Vec2(-15.5f, -15.5f), maxHp = 2500f, damage = 80f),
        TowerSpawn("mid_inner", Team.ORDER, Lane.MID, Vec2(-27.0f, -27.0f), maxHp = 3200f, damage = 95f),
        TowerSpawn("bot_outer", Team.ORDER, Lane.BOT, Vec2(12.0f, -40.5f), maxHp = 2400f, damage = 78f),
        TowerSpawn("bot_inner", Team.ORDER, Lane.BOT, Vec2(-15.5f, -40.5f), maxHp = 3000f, damage = 92f),

        // DARK Outer & Inner
        TowerSpawn("top_outer", Team.DARK, Lane.TOP, Vec2(-12.0f, 40.5f), maxHp = 2400f, damage = 78f),
        TowerSpawn("top_inner", Team.DARK, Lane.TOP, Vec2(15.5f, 40.5f), maxHp = 3000f, damage = 92f),
        TowerSpawn("mid_outer", Team.DARK, Lane.MID, Vec2(15.5f, 15.5f), maxHp = 2500f, damage = 80f),
        TowerSpawn("mid_inner", Team.DARK, Lane.MID, Vec2(27.0f, 27.0f), maxHp = 3200f, damage = 95f),
        TowerSpawn("bot_outer", Team.DARK, Lane.BOT, Vec2(40.5f, -12.0f), maxHp = 2400f, damage = 78f),
        TowerSpawn("bot_inner", Team.DARK, Lane.BOT, Vec2(40.5f, 15.5f), maxHp = 3000f, damage = 92f)
    )

    val ORDER_MID_PATH = listOf(
        Vec2(-31f, -31f),
        Vec2(-20f, -20f),
        Vec2(-9f, -9f),
        Vec2(0f, 0f),
        Vec2(9f, 9f),
        Vec2(20f, 20f),
        Vec2(37.5f, 37.5f)
    )

    val ORDER_TOP_PATH = listOf(
        Vec2(-40.5f, -28f),
        Vec2(-40.5f, -10f),
        Vec2(-40.5f, 12f),
        Vec2(-40.5f, 34f),
        Vec2(-33f, 40.5f),
        Vec2(-12f, 40.5f),
        Vec2(14f, 40.5f),
        Vec2(32f, 40.5f),
        Vec2(37.5f, 37.5f)
    )

    val ORDER_BOT_PATH = listOf(
        Vec2(-28f, -40.5f),
        Vec2(-10f, -40.5f),
        Vec2(12f, -40.5f),
        Vec2(34f, -40.5f),
        Vec2(40.5f, -33f),
        Vec2(40.5f, -12f),
        Vec2(40.5f, 14f),
        Vec2(40.5f, 32f),
        Vec2(37.5f, 37.5f)
    )

    fun lanePath(lane: Lane, team: Team): List<Vec2> {
        val base = when (lane) {
            Lane.TOP -> ORDER_TOP_PATH
            Lane.MID -> ORDER_MID_PATH
            Lane.BOT -> ORDER_BOT_PATH
        }
        return if (team == Team.ORDER) base else base.reversed().dropLast(1) + listOf(ORDER_NEXUS)
    }

    val PROPS: List<ArenaProp> = listOf(
        // === NORTH-WEST FORBIDDEN FOREST ===
        ArenaProp(-24f, 6f, 1.6f, 5.2f, PropKind.PINE_TREE),
        ArenaProp(-28f, 12f, 1.8f, 6.2f, PropKind.PINE_TREE),
        ArenaProp(-19f, 16f, 1.5f, 4.9f, PropKind.PINE_TREE),
        ArenaProp(-26f, 22f, 1.9f, 6.4f, PropKind.PINE_TREE),
        ArenaProp(-13f, 24f, 1.6f, 5.4f, PropKind.PINE_TREE),
        ArenaProp(-31f, 28f, 1.7f, 5.8f, PropKind.PINE_TREE),
        ArenaProp(-21f, 29f, 1.5f, 5.0f, PropKind.PINE_TREE),
        ArenaProp(-8f, 28f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(-29f, 2f, 1.45f, 4.7f, PropKind.PINE_TREE),
        ArenaProp(-15f, 8f, 1.35f, 4.6f, PropKind.PINE_TREE),
        ArenaProp(-31f, -6f, 1.5f, 5.1f, PropKind.PINE_TREE),
        ArenaProp(-24f, 14f, 0.7f, 2.0f, PropKind.GLOW_CRYSTAL),
        ArenaProp(-17f, 21f, 0.65f, 1.8f, PropKind.GLOW_CRYSTAL),
        ArenaProp(-28f, 24f, 1.1f, 4.2f, PropKind.RUIN_ARCH),

        // === SOUTH-EAST FORBIDDEN FOREST ===
        ArenaProp(24f, -6f, 1.6f, 5.2f, PropKind.PINE_TREE),
        ArenaProp(28f, -12f, 1.8f, 6.2f, PropKind.PINE_TREE),
        ArenaProp(19f, -16f, 1.5f, 4.9f, PropKind.PINE_TREE),
        ArenaProp(26f, -22f, 1.9f, 6.4f, PropKind.PINE_TREE),
        ArenaProp(13f, -24f, 1.6f, 5.4f, PropKind.PINE_TREE),
        ArenaProp(31f, -28f, 1.7f, 5.8f, PropKind.PINE_TREE),
        ArenaProp(21f, -29f, 1.5f, 5.0f, PropKind.PINE_TREE),
        ArenaProp(8f, -28f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(29f, -2f, 1.45f, 4.7f, PropKind.PINE_TREE),
        ArenaProp(15f, -8f, 1.35f, 4.6f, PropKind.PINE_TREE),
        ArenaProp(31f, 6f, 1.5f, 5.1f, PropKind.PINE_TREE),
        ArenaProp(24f, -14f, 0.7f, 2.0f, PropKind.GLOW_CRYSTAL),
        ArenaProp(17f, -21f, 0.65f, 1.8f, PropKind.GLOW_CRYSTAL),
        ArenaProp(28f, -24f, 1.1f, 4.2f, PropKind.RUIN_ARCH),

        // === WEST & SOUTH WOODS NEAR ORDER BASE ===
        ArenaProp(-16f, -28f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(-28f, -16f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(-20f, -31f, 0.65f, 1.9f, PropKind.GLOW_CRYSTAL),

        // === EAST & NORTH WOODS NEAR DARK BASE ===
        ArenaProp(16f, 28f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(28f, 16f, 1.4f, 4.8f, PropKind.PINE_TREE),
        ArenaProp(20f, 31f, 0.65f, 1.9f, PropKind.GLOW_CRYSTAL),

        // === CENTRAL COURTYARD GOTHIC PILLARS ===
        ArenaProp(-9.2f, 0.8f, 0.95f, 4.8f, PropKind.STONE_PILLAR),
        ArenaProp(9.2f, -0.8f, 0.95f, 4.8f, PropKind.STONE_PILLAR),
        ArenaProp(-0.8f, -9.2f, 0.95f, 4.8f, PropKind.STONE_PILLAR),
        ArenaProp(0.8f, 9.2f, 0.95f, 4.8f, PropKind.STONE_PILLAR),

        // === TORCH BRAZIERS LIGHTING ALL 3 LANES, BRIDGES & BASES ===
        ArenaProp(-5.2f, -5.2f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(5.2f, 5.2f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-12f, -12f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(12f, 12f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-22f, -22f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(22f, 22f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-33f, -33f, 0.45f, 2.0f, PropKind.TORCH_BRAZIER),
        ArenaProp(33f, 33f, 0.45f, 2.0f, PropKind.TORCH_BRAZIER),
        // Top & Bot bridge lanterns
        ArenaProp(-44.5f, 2.0f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-36.5f, 2.0f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(44.5f, -2.0f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(36.5f, -2.0f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-2.0f, -44.5f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-2.0f, -36.5f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(2.0f, 44.5f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(2.0f, 36.5f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        // Corner river glowing beacons
        ArenaProp(-35f, 35f, 0.45f, 2.0f, PropKind.TORCH_BRAZIER),
        ArenaProp(35f, -35f, 0.45f, 2.0f, PropKind.TORCH_BRAZIER),
        ArenaProp(-22f, 35f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(22f, -35f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER)
    )

    fun resolveCollision(x: Float, z: Float, unitRadius: Float): Vec2 {
        var nx = x.coerceIn(-PLAYABLE_BOUND, PLAYABLE_BOUND)
        var nz = z.coerceIn(-PLAYABLE_BOUND, PLAYABLE_BOUND)

        for (prop in PROPS) {
            if (prop.kind == PropKind.TORCH_BRAZIER || prop.kind == PropKind.GLOW_CRYSTAL) continue
            val dx = nx - prop.x
            val dz = nz - prop.z
            val minDist = prop.radius + unitRadius
            val distSq = dx * dx + dz * dz
            if (distSq < minDist * minDist) {
                val dist = sqrt(distSq).coerceAtLeast(0.001f)
                nx = prop.x + (dx / dist) * minDist
                nz = prop.z + (dz / dist) * minDist
            }
        }
        return Vec2(nx, nz)
    }
}
