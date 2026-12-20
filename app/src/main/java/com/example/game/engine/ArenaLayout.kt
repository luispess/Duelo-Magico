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
    TORCH_BRAZIER
}

object ArenaLayout {
    const val HALF_SIZE = 34f
    const val PLAYABLE_BOUND = 31.8f

    val ORDER_FOUNTAIN = Vec2(-29.5f, -29.5f)
    val DARK_FOUNTAIN = Vec2(29.5f, 29.5f)

    val ORDER_NEXUS = Vec2(-24.5f, -24.5f)
    val DARK_NEXUS = Vec2(24.5f, 24.5f)

    val TOWER_POSITIONS = listOf(
        // Order towers
        Triple(Team.ORDER, Lane.TOP, Vec2(-25.5f, 0.5f)),
        Triple(Team.ORDER, Lane.MID, Vec2(-11.5f, -11.5f)),
        Triple(Team.ORDER, Lane.BOT, Vec2(0.5f, -25.5f)),
        // Dark towers
        Triple(Team.DARK, Lane.TOP, Vec2(-0.5f, 25.5f)),
        Triple(Team.DARK, Lane.MID, Vec2(11.5f, 11.5f)),
        Triple(Team.DARK, Lane.BOT, Vec2(25.5f, -0.5f))
    )

    val ORDER_MID_PATH = listOf(
        Vec2(-21f, -21f),
        Vec2(-12f, -12f),
        Vec2(0f, 0f),
        Vec2(12f, 12f),
        Vec2(24.5f, 24.5f)
    )

    val ORDER_TOP_PATH = listOf(
        Vec2(-26f, -18f),
        Vec2(-26f, 0f),
        Vec2(-26f, 22f),
        Vec2(-20f, 26f),
        Vec2(0f, 26f),
        Vec2(20f, 26f),
        Vec2(24.5f, 24.5f)
    )

    val ORDER_BOT_PATH = listOf(
        Vec2(-18f, -26f),
        Vec2(0f, -26f),
        Vec2(22f, -26f),
        Vec2(26f, -20f),
        Vec2(26f, 0f),
        Vec2(26f, 20f),
        Vec2(24.5f, 24.5f)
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
        // Jungle NW pines
        ArenaProp(-16f, 8f, 1.35f, 4.5f, PropKind.PINE_TREE),
        ArenaProp(-19f, 12f, 1.45f, 5.2f, PropKind.PINE_TREE),
        ArenaProp(-12f, 15f, 1.30f, 4.2f, PropKind.PINE_TREE),
        ArenaProp(-17f, 18f, 1.50f, 5.4f, PropKind.PINE_TREE),
        ArenaProp(-7f, 17f, 1.30f, 4.6f, PropKind.PINE_TREE),
        ArenaProp(-19f, 2f, 1.25f, 4.1f, PropKind.PINE_TREE),
        ArenaProp(-11f, 6f, 1.20f, 4.3f, PropKind.PINE_TREE),

        // Jungle SE pines
        ArenaProp(16f, -8f, 1.35f, 4.5f, PropKind.PINE_TREE),
        ArenaProp(19f, -12f, 1.45f, 5.2f, PropKind.PINE_TREE),
        ArenaProp(12f, -15f, 1.30f, 4.2f, PropKind.PINE_TREE),
        ArenaProp(17f, -18f, 1.50f, 5.4f, PropKind.PINE_TREE),
        ArenaProp(7f, -17f, 1.30f, 4.6f, PropKind.PINE_TREE),
        ArenaProp(19f, -2f, 1.25f, 4.1f, PropKind.PINE_TREE),
        ArenaProp(11f, -6f, 1.20f, 4.3f, PropKind.PINE_TREE),

        // Gothic pillars framing mid courtyard
        ArenaProp(-7.2f, 0.5f, 0.85f, 4.2f, PropKind.STONE_PILLAR),
        ArenaProp(7.2f, -0.5f, 0.85f, 4.2f, PropKind.STONE_PILLAR),
        ArenaProp(-0.5f, -7.2f, 0.85f, 4.2f, PropKind.STONE_PILLAR),
        ArenaProp(0.5f, 7.2f, 0.85f, 4.2f, PropKind.STONE_PILLAR),

        // Torch braziers lighting the lanes and bridges (small passable base)
        ArenaProp(-4.2f, -4.2f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(4.2f, 4.2f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(-16f, -16f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(16f, 16f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(-22f, -22f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(22f, 22f, 0.45f, 1.9f, PropKind.TORCH_BRAZIER),
        ArenaProp(-28.5f, -5.0f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(28.5f, 5.0f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(-5.0f, -28.5f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(5.0f, 28.5f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(-21f, 21f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER),
        ArenaProp(21f, -21f, 0.45f, 1.8f, PropKind.TORCH_BRAZIER)
    )

    fun resolveCollision(x: Float, z: Float, unitRadius: Float): Vec2 {
        var nx = x.coerceIn(-PLAYABLE_BOUND, PLAYABLE_BOUND)
        var nz = z.coerceIn(-PLAYABLE_BOUND, PLAYABLE_BOUND)

        for (prop in PROPS) {
            if (prop.kind == PropKind.TORCH_BRAZIER) continue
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

    fun worldToMinimap(x: Float, z: Float): Vec2 {
        val u = ((x + HALF_SIZE) / (HALF_SIZE * 2f)).coerceIn(0f, 1f)
        val v = (1f - (z + HALF_SIZE) / (HALF_SIZE * 2f)).coerceIn(0f, 1f)
        return Vec2(u, v)
    }
}
