package com.example.game.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.engine.ArenaLayout
import com.example.game.engine.MobaSimulation
import com.example.game.engine.PropKind
import com.example.game.model.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
import kotlin.random.Random

class MobaGlRenderer(
    private val simulation: MobaSimulation
) : GLSurfaceView.Renderer {

    private lateinit var shader: GlShader
    private lateinit var box: GlMesh
    private lateinit var cylinder: GlMesh
    private lateinit var taperedCyl: GlMesh
    private lateinit var cone: GlMesh
    private lateinit var sphere: GlMesh
    private lateinit var disc: GlMesh
    private lateinit var ring: GlMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1280
    private var viewportH = 720
    private var lastFrameNs = 0L

    private var camTargetX = 0f
    private var camTargetZ = 0f
    private var camEyeX = -12f
    private var camEyeY = 19f
    private var camEyeZ = -12f

    // Reusable floating ambient firefly seeds
    private val fireflySeeds = FloatArray(36 * 3) { i ->
        when (i % 3) {
            0 -> (Random.nextFloat() - 0.5f) * 56f
            1 -> 0.8f + Random.nextFloat() * 4.5f
            else -> (Random.nextFloat() - 0.5f) * 56f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.045f, 0.068f, 0.135f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        shader = GlShader()
        box = GlPrimitives.createBox()
        cylinder = GlPrimitives.createCylinder(14, 1f)
        taperedCyl = GlPrimitives.createCylinder(14, 0.62f)
        cone = GlPrimitives.createCone(12)
        sphere = GlPrimitives.createSphere(8, 12)
        disc = GlPrimitives.createDisc(24)
        ring = GlPrimitives.createRing(28, 0.82f)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 0.5f, 150f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0.016f else ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        simulation.step(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()

        val time = simulation.elapsedGlobalTime
        updateCamera(time, dt)

        Matrix.setLookAtM(viewMatrix, 0, camEyeX, camEyeY, camEyeZ, camTargetX, 0.9f, camTargetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        simulation.updateViewProjection(vpMatrix, viewportW, viewportH)

        // Shared shader uniforms
        GLES20.glUniform3f(shader.uLightDir, -0.45f, 0.82f, -0.35f)
        GLES20.glUniform3f(shader.uFogColor, 0.05f, 0.075f, 0.145f)
        GLES20.glUniform3f(shader.uCamPos, camEyeX, camEyeY, camEyeZ)

        synchronized(simulation) {
            if (simulation.mode == AppScreen.CHAMPION_SELECT) {
                drawChampionPedestalScene(time)
            } else {
                drawArena(time)
                drawStructures(time)
                drawMinions(time)
                drawHeroes(time)
                drawEffects(time)
            }
        }
    }

    private fun updateCamera(time: Float, dt: Float) {
        val shake = simulation.screenShake
        val sx = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.9f else 0f
        val sz = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.9f else 0f

        when (simulation.mode) {
            AppScreen.HOME -> {
                val a = time * 0.18f + 0.6f
                camTargetX = 0f
                camTargetZ = 0f
                camEyeX = cos(a) * 19f
                camEyeY = 12.2f + sin(time * 0.35f) * 1.1f
                camEyeZ = sin(a) * 19f
            }
            AppScreen.CHAMPION_SELECT -> {
                camTargetX = 1.4f
                camTargetZ = 0f
                camEyeX = 1.4f
                camEyeY = 3.1f
                camEyeZ = 6.9f
            }
            else -> {
                val p = simulation.playerHero
                val goalX = p?.x ?: 0f
                val goalZ = p?.z ?: 0f
                val lerp = (dt * 7.5f).coerceIn(0f, 1f)
                camTargetX += (goalX - camTargetX) * lerp
                camTargetZ += (goalZ - camTargetZ) * lerp
                camEyeX = camTargetX - 11.8f + sx
                camEyeY = 19.2f
                camEyeZ = camTargetZ - 11.8f + sz
            }
        }
    }

    private fun drawChampionPedestalScene(time: Float) {
        // Grand stone podium in twilight
        drawMesh(disc, 0f, -0.02f, 0f, 8.2f, 1f, 8.2f, 0f, 0.10f, 0.13f, 0.21f, 1f, 0f, 0f)
        drawMesh(cylinder, 0f, -0.25f, 0f, 5.0f, 0.5f, 5.0f, 0f, 0.17f, 0.21f, 0.32f, 1f, 0f, 0f)
        drawMesh(ring, 0f, 0.04f, 0f, 5.2f, 1f, 5.2f, time * 14f, 0.94f, 0.77f, 0.35f, 0.9f, 0.65f, 0f)

        val hero = simulation.heroes.firstOrNull() ?: return
        val accentR = ((hero.def.wandGlowColor shr 16) and 0xFF) / 255f
        val accentG = ((hero.def.wandGlowColor shr 8) and 0xFF) / 255f
        val accentB = (hero.def.wandGlowColor and 0xFF) / 255f
        drawMesh(ring, 0f, 0.06f, 0f, 3.6f, 1f, 3.6f, -time * 24f, accentR, accentG, accentB, 0.85f, 0.9f, 0f)

        // Subtle stone pillars behind hero
        drawMesh(cylinder, -3.6f, 2.2f, -3.2f, 0.9f, 4.4f, 0.9f, 0f, 0.18f, 0.21f, 0.30f, 1f, 0f, 0f)
        drawMesh(cylinder, 3.6f, 2.2f, -3.2f, 0.9f, 4.4f, 0.9f, 0f, 0.18f, 0.21f, 0.30f, 1f, 0f, 0f)

        // Draw hero scaled up slightly for showcase!
        drawHeroModel(hero, 0f, 0.02f, 0f, simulation.previewTurntableAngle, 1.48f, time)

        // Rising aura particles
        GLES20.glDepthMask(false)
        for (pt in simulation.particles) {
            val a = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val c = pt.colorRgb
            drawMesh(
                sphere, pt.x, pt.y, pt.z, pt.size * 1.4f, pt.size * 1.4f, pt.size * 1.4f, 0f,
                red(c), green(c), blue(c), a, 1f, 0f
            )
        }
        GLES20.glDepthMask(true)
    }

    private fun drawArena(time: Float) {
        // Outer twilight grass base
        drawMesh(box, 0f, -0.55f, 0f, 76f, 1.0f, 76f, 0f, 0.10f, 0.19f, 0.15f, 1f, 0f, 0f)

        // Diagonal mossy patches
        drawMesh(box, -15f, -0.04f, 15f, 24f, 0.06f, 24f, 0f, 0.11f, 0.23f, 0.17f, 1f, 0f, 0f)
        drawMesh(box, 15f, -0.04f, -15f, 24f, 0.06f, 24f, 0f, 0.11f, 0.23f, 0.17f, 1f, 0f, 0f)

        // Enchanted diagonal river (x + z = 0)
        val riverPulse = sin(time * 2.2f) * 0.03f
        drawMesh(box, 0f, -0.01f, 0f, 90f, 0.08f, 6.2f, 45f, 0.09f, 0.36f + riverPulse, 0.62f + riverPulse, 0.96f, 0.45f, 0f)
        drawMesh(box, 0f, 0.035f, 0f, 88f, 0.02f, 2.2f, 45f, 0.24f, 0.62f, 0.92f, 0.45f, 0.85f, 0f)

        // Stone lanes: TOP, BOT, MID
        drawMesh(box, 0f, 0.01f, 26f, 58f, 0.08f, 6.8f, 0f, 0.24f, 0.25f, 0.30f, 1f, 0f, 0f)
        drawMesh(box, -26f, 0.01f, 0f, 6.8f, 0.08f, 58f, 0f, 0.24f, 0.25f, 0.30f, 1f, 0f, 0f)
        drawMesh(box, 0f, 0.01f, -26f, 58f, 0.08f, 6.8f, 0f, 0.24f, 0.25f, 0.30f, 1f, 0f, 0f)
        drawMesh(box, 26f, 0.01f, 0f, 6.8f, 0.08f, 58f, 0f, 0.24f, 0.25f, 0.30f, 1f, 0f, 0f)

        // Mid diagonal stone avenue + ornate central bridge
        drawMesh(box, 0f, 0.02f, 0f, 74f, 0.09f, 7.6f, -45f, 0.27f, 0.28f, 0.34f, 1f, 0f, 0f)
        drawMesh(disc, 0f, 0.075f, 0f, 13.5f, 1f, 13.5f, 0f, 0.31f, 0.33f, 0.40f, 1f, 0f, 0f)
        drawMesh(ring, 0f, 0.09f, 0f, 13.6f, 1f, 13.6f, time * 5f, 0.85f, 0.72f, 0.38f, 0.65f, 0.35f, 0f)
        drawMesh(ring, 0f, 0.09f, 0f, 6.5f, 1f, 6.5f, -time * 8f, 0.50f, 0.78f, 1f, 0.45f, 0.55f, 0f)

        // Base plazas + glowing healing fountains
        drawMesh(disc, ArenaLayout.ORDER_NEXUS.x, 0.05f, ArenaLayout.ORDER_NEXUS.z, 19f, 1f, 19f, 0f, 0.29f, 0.24f, 0.22f, 1f, 0f, 0f)
        drawMesh(ring, ArenaLayout.ORDER_FOUNTAIN.x, 0.09f, ArenaLayout.ORDER_FOUNTAIN.z, 6.2f, 1f, 6.2f, time * 20f, 1.0f, 0.82f, 0.32f, 0.85f, 0.8f, 0f)

        drawMesh(disc, ArenaLayout.DARK_NEXUS.x, 0.05f, ArenaLayout.DARK_NEXUS.z, 19f, 1f, 19f, 0f, 0.16f, 0.24f, 0.24f, 1f, 0f, 0f)
        drawMesh(ring, ArenaLayout.DARK_FOUNTAIN.x, 0.09f, ArenaLayout.DARK_FOUNTAIN.z, 6.2f, 1f, 6.2f, -time * 20f, 0.20f, 0.96f, 0.60f, 0.85f, 0.8f, 0f)

        // Castle battlement perimeter walls
        val wallLen = 70f
        val wallPos = 34.5f
        drawMesh(box, 0f, 1.8f, wallPos, wallLen, 3.6f, 1.8f, 0f, 0.16f, 0.18f, 0.26f, 1f, 0f, 0f)
        drawMesh(box, 0f, 1.8f, -wallPos, wallLen, 3.6f, 1.8f, 0f, 0.16f, 0.18f, 0.26f, 1f, 0f, 0f)
        drawMesh(box, wallPos, 1.8f, 0f, 1.8f, 3.6f, wallLen, 0f, 0.16f, 0.18f, 0.26f, 1f, 0f, 0f)
        drawMesh(box, -wallPos, 1.8f, 0f, 1.8f, 3.6f, wallLen, 0f, 0.16f, 0.18f, 0.26f, 1f, 0f, 0f)

        // Corner castle spires
        val corners = listOf(-34f to -34f, -34f to 34f, 34f to -34f, 34f to 34f)
        for ((cx, cz) in corners) {
            drawMesh(cylinder, cx, 4.5f, cz, 4.2f, 9f, 4.2f, 0f, 0.19f, 0.22f, 0.31f, 1f, 0f, 0f)
            drawMesh(cone, cx, 11.2f, cz, 4.8f, 5.2f, 4.8f, 0f, 0.14f, 0.17f, 0.29f, 1f, 0f, 0f)
            val isOrder = cx < 0 && cz < 0
            val isDark = cx > 0 && cz > 0
            if (isOrder || isDark) {
                drawMesh(
                    sphere, cx, 13.8f, cz, 0.9f, 0.9f, 0.9f, 0f,
                    if (isOrder) 1f else 0.15f, if (isOrder) 0.78f else 0.96f, if (isOrder) 0.25f else 0.58f,
                    1f, 1f, 0f
                )
            }
        }

        // Environment props: Pine trees, Gothic pillars, Torch braziers
        for (prop in ArenaLayout.PROPS) {
            when (prop.kind) {
                PropKind.PINE_TREE -> {
                    drawMesh(disc, prop.x, 0.06f, prop.z, prop.radius * 2.5f, 1f, prop.radius * 2.5f, 0f, 0.02f, 0.04f, 0.06f, 0.45f, 0f, 0f)
                    drawMesh(cylinder, prop.x, 0.95f, prop.z, 0.55f, 1.9f, 0.55f, 0f, 0.24f, 0.16f, 0.12f, 1f, 0f, 0f)
                    drawMesh(cone, prop.x, 2.3f, prop.z, prop.radius * 2.1f, 2.4f, prop.radius * 2.1f, 0f, 0.09f, 0.26f, 0.20f, 1f, 0f, 0f)
                    drawMesh(cone, prop.x, 3.6f, prop.z, prop.radius * 1.65f, 2.2f, prop.radius * 1.65f, 0f, 0.11f, 0.32f, 0.24f, 1f, 0f, 0f)
                    drawMesh(cone, prop.x, 4.7f, prop.z, prop.radius * 1.15f, 1.8f, prop.radius * 1.15f, 0f, 0.15f, 0.38f, 0.28f, 1f, 0f, 0f)
                }
                PropKind.STONE_PILLAR -> {
                    drawMesh(box, prop.x, 0.25f, prop.z, 1.7f, 0.5f, 1.7f, 0f, 0.29f, 0.31f, 0.38f, 1f, 0f, 0f)
                    drawMesh(cylinder, prop.x, 2.2f, prop.z, 1.15f, 3.9f, 1.15f, 0f, 0.31f, 0.33f, 0.41f, 1f, 0f, 0f)
                    drawMesh(box, prop.x, 4.25f, prop.z, 1.6f, 0.45f, 1.6f, 0f, 0.34f, 0.36f, 0.44f, 1f, 0f, 0f)
                }
                PropKind.TORCH_BRAZIER -> {
                    val flicker = 0.85f + sin(time * 9f + prop.x * 1.7f) * 0.18f
                    drawMesh(cylinder, prop.x, 0.85f, prop.z, 0.38f, 1.7f, 0.38f, 0f, 0.20f, 0.21f, 0.26f, 1f, 0f, 0f)
                    drawMesh(cylinder, prop.x, 1.72f, prop.z, 0.72f, 0.3f, 0.72f, 0f, 0.32f, 0.26f, 0.20f, 1f, 0f, 0f)
                    drawMesh(sphere, prop.x, 2.1f, prop.z, 0.48f * flicker, 0.68f * flicker, 0.48f * flicker, 0f, 1.0f, 0.68f, 0.18f, 0.95f, 1f, 0f)
                    drawMesh(disc, prop.x, 0.08f, prop.z, 2.6f * flicker, 1f, 2.6f * flicker, 0f, 1.0f, 0.60f, 0.18f, 0.18f, 1f, 0f)
                }
            }
        }

        // Ambient floating golden fireflies across the courtyard
        GLES20.glDepthMask(false)
        for (i in 0 until 28) {
            val fx = fireflySeeds[i * 3]
            val fy = fireflySeeds[i * 3 + 1] + sin(time * 1.4f + i) * 0.55f
            val fz = fireflySeeds[i * 3 + 2]
            val pulse = 0.45f + 0.45f * sin(time * 2.5f + i * 1.3f)
            val isGold = i % 2 == 0
            drawMesh(
                sphere, fx, fy, fz, 0.16f, 0.16f, 0.16f, 0f,
                if (isGold) 1f else 0.3f, if (isGold) 0.85f else 0.95f, if (isGold) 0.4f else 0.7f,
                pulse * 0.65f, 1f, 0f
            )
        }
        GLES20.glDepthMask(true)
    }

    private fun drawStructures(time: Float) {
        val player = simulation.playerHero
        for (tw in simulation.towers) {
            if (!tw.isAlive) {
                // Collapsed rubble mound
                drawMesh(cylinder, tw.x, 0.3f, tw.z, 2.5f, 0.6f, 2.5f, 0f, 0.18f, 0.19f, 0.24f, 1f, 0f, 0f)
                continue
            }
            val isOrder = tw.team == Team.ORDER
            val isTargetingPlayer = player != null && tw.targetId == player.id && !isOrder
            val r = if (isOrder) 0.96f else 0.18f
            val g = if (isOrder) 0.72f else 0.95f
            val b = if (isOrder) 0.28f else 0.58f

            // Warning attack range ring for enemy towers near player
            if (!isOrder && player != null) {
                val d = hypot(player.x - tw.x, player.z - tw.z)
                if (d < tw.attackRange + 5f) {
                    drawMesh(
                        ring, tw.x, 0.08f, tw.z, tw.attackRange * 2f, 1f, tw.attackRange * 2f, 0f,
                        if (isTargetingPlayer) 1f else 0.95f,
                        if (isTargetingPlayer) 0.2f else 0.55f,
                        if (isTargetingPlayer) 0.2f else 0.35f,
                        if (isTargetingPlayer) 0.68f else 0.26f, 1f, 0f
                    )
                }
            }

            // Stone stepped turret body
            drawMesh(cylinder, tw.x, 0.4f, tw.z, 3.0f, 0.8f, 3.0f, 0f, 0.22f, 0.24f, 0.32f, 1f, 0f, tw.hitFlash)
            drawMesh(taperedCyl, tw.x, 2.2f, tw.z, 2.1f, 3.2f, 2.1f, 0f, 0.28f, 0.30f, 0.39f, 1f, 0f, tw.hitFlash)
            drawMesh(cylinder, tw.x, 3.8f, tw.z, 2.4f, 0.55f, 2.4f, 0f, r * 0.55f, g * 0.55f, b * 0.55f, 1f, 0f, tw.hitFlash)

            // Floating arcane crystal
            val bob = sin(time * 3.0f + tw.x) * 0.22f
            drawMesh(sphere, tw.x, 4.7f + bob, tw.z, 1.1f, 1.4f, 1.1f, time * 40f, r, g, b, 0.96f, 1f, tw.hitFlash)
            drawMesh(ring, tw.x, 4.6f + bob, tw.z, 2.2f, 1f, 2.2f, time * 55f, r, g, b, 0.7f, 1f, 0f)
        }

        for (nx in simulation.nexuses) {
            if (!nx.isAlive) continue
            val isOrder = nx.team == Team.ORDER
            val r = if (isOrder) 1.0f else 0.14f
            val g = if (isOrder) 0.76f else 0.96f
            val b = if (isOrder) 0.26f else 0.56f
            val bob = sin(time * 2.2f) * 0.3f

            drawMesh(cylinder, nx.x, 0.45f, nx.z, 5.2f, 0.9f, 5.2f, 0f, 0.24f, 0.26f, 0.35f, 1f, 0f, nx.hitFlash)
            drawMesh(cylinder, nx.x, 1.1f, nx.z, 3.8f, 0.6f, 3.8f, 0f, r * 0.6f, g * 0.6f, b * 0.6f, 1f, 0f, nx.hitFlash)
            // Towering core crystal
            drawMesh(sphere, nx.x, 3.5f + bob, nx.z, 2.4f, 3.2f, 2.4f, time * 25f, r, g, b, 0.96f, 0.95f, nx.hitFlash)
            drawMesh(ring, nx.x, 3.4f + bob, nx.z, 4.8f, 1f, 4.8f, time * 45f, r, g, b, 0.85f, 1f, 0f)
            drawMesh(ring, nx.x, 1.8f, nx.z, 6.4f, 1f, 6.4f, -time * 22f, r, g, b, 0.55f, 1f, 0f)
        }
    }

    private fun drawMinions(time: Float) {
        for (m in simulation.minions) {
            val isOrder = m.team == Team.ORDER
            val r = if (isOrder) 0.82f else 0.15f
            val g = if (isOrder) 0.26f else 0.68f
            val b = if (isOrder) 0.25f else 0.45f
            val deg = Math.toDegrees(m.facingAngle.toDouble()).toFloat()
            val bob = abs(sin(m.walkPhase)) * 0.12f

            drawMesh(disc, m.x, 0.06f, m.z, 1.0f, 1f, 1.0f, 0f, 0.02f, 0.03f, 0.05f, 0.45f, 0f, 0f)
            // Minion cloak & head
            drawMesh(taperedCyl, m.x, 0.62f + bob, m.z, 0.72f, 1.15f, 0.72f, deg, r, g, b, 1f, 0f, m.hitFlash)
            drawMesh(sphere, m.x, 1.35f + bob, m.z, 0.48f, 0.48f, 0.48f, 0f, 0.88f, 0.76f, 0.66f, 1f, 0f, m.hitFlash)
            if (m.isCaster) {
                drawMesh(cone, m.x, 1.78f + bob, m.z, 0.62f, 0.62f, 0.62f, 0f, r * 0.7f, g * 0.7f, b * 0.7f, 1f, 0f, 0f)
                val gx = sin(m.facingAngle) * 0.45f
                val gz = cos(m.facingAngle) * 0.45f
                drawMesh(sphere, m.x + gx, 1.0f + bob, m.z + gz, 0.24f, 0.24f, 0.24f, 0f, if (isOrder) 1f else 0.3f, if (isOrder) 0.82f else 1f, 0.3f, 1f, 1f, 0f)
            } else {
                val sx = sin(m.facingAngle + 0.5f) * 0.42f
                val sz = cos(m.facingAngle + 0.5f) * 0.42f
                drawMesh(box, m.x + sx, 0.78f + bob, m.z + sz, 0.2f, 0.65f, 0.52f, deg, 0.86f, 0.74f, 0.36f, 1f, 0f, 0f)
            }
        }
    }

    private fun drawHeroes(time: Float) {
        for (h in simulation.heroes) {
            if (!h.isAlive) continue
            drawHeroModel(h, h.x, 0f, h.z, h.facingAngle, 1.08f, time)
        }
    }

    private fun drawHeroModel(h: HeroEntity, x: Float, yBase: Float, z: Float, angleRad: Float, scale: Float, time: Float) {
        val def = h.def
        val deg = Math.toDegrees(angleRad.toDouble()).toFloat()
        val bob = if (h.isMoving) abs(sin(h.walkPhase)) * 0.16f * scale else sin(time * 2.5f + x) * 0.04f * scale
        val robeR = red(def.robeColor); val robeG = green(def.robeColor); val robeB = blue(def.robeColor)
        val accR = red(def.robeAccentColor); val accG = green(def.robeAccentColor); val accB = blue(def.robeAccentColor)
        val skinR = red(def.skinColor); val skinG = green(def.skinColor); val skinB = blue(def.skinColor)
        val hairR = red(def.hairColor); val hairG = green(def.hairColor); val hairB = blue(def.hairColor)
        val wandR = red(def.wandGlowColor); val wandG = green(def.wandGlowColor); val wandB = blue(def.wandGlowColor)
        val isOrder = h.team == Team.ORDER

        // Contact shadow & team ring
        if (simulation.mode != AppScreen.CHAMPION_SELECT) {
            drawMesh(disc, x, 0.06f, z, 1.55f * scale, 1f, 1.55f * scale, 0f, 0.02f, 0.03f, 0.05f, 0.55f, 0f, 0f)
            drawMesh(
                ring, x, 0.08f, z, (if (h.isPlayer) 2.2f else 1.8f) * scale, 1f, (if (h.isPlayer) 2.2f else 1.8f) * scale, 0f,
                if (h.isPlayer) 1f else if (isOrder) 0.45f else 0.18f,
                if (h.isPlayer) 0.85f else if (isOrder) 0.72f else 0.92f,
                if (h.isPlayer) 0.30f else if (isOrder) 1f else 0.56f,
                if (h.isPlayer) 0.92f else 0.62f, 0.9f, 0f
            )
        }

        val flash = h.hitFlash
        // Lower flowing robe skirt
        drawMesh(taperedCyl, x, yBase + 0.62f * scale + bob, z, 1.05f * scale, 1.24f * scale, 0.95f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash)
        // Gold / Emerald belt sash
        drawMesh(cylinder, x, yBase + 1.15f * scale + bob, z, 0.74f * scale, 0.16f * scale, 0.66f * scale, deg, accR, accG, accB, 1f, 0.1f, flash)
        // Upper torso & cloak shoulders
        drawMesh(box, x, yBase + 1.48f * scale + bob, z, 0.82f * scale, 0.76f * scale, 0.54f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash)
        // House collar / scarf accent
        drawMesh(cylinder, x, yBase + 1.82f * scale + bob, z, 0.62f * scale, 0.22f * scale, 0.62f * scale, deg, accR, accG, accB, 1f, 0.1f, flash)

        // Head
        val headY = yBase + 2.18f * scale + bob
        drawMesh(sphere, x, headY, z, 0.62f * scale, 0.66f * scale, 0.62f * scale, deg, skinR, skinG, skinB, 1f, 0f, flash)

        // Hair / Hood / Hat silhouettes
        val fwdX = sin(angleRad)
        val fwdZ = cos(angleRad)
        val rightX = cos(angleRad)
        val rightZ = -sin(angleRad)

        if (def.isHooded) {
            drawMesh(sphere, x - fwdX * 0.08f * scale, headY + 0.1f * scale, z - fwdZ * 0.08f * scale, 0.72f * scale, 0.72f * scale, 0.72f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash)
        } else {
            drawMesh(sphere, x - fwdX * 0.06f * scale, headY + 0.18f * scale, z - fwdZ * 0.06f * scale, 0.68f * scale, 0.48f * scale, 0.66f * scale, deg, hairR, hairG, hairB, 1f, 0f, flash)
        }

        if (def.hasWizardHat) {
            drawMesh(cylinder, x, headY + 0.34f * scale, z, 1.05f * scale, 0.09f * scale, 1.05f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash)
            drawMesh(cone, x, headY + 0.85f * scale, z, 0.64f * scale, 1.0f * scale, 0.64f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash)
        }

        if (def.hasLongBeard) {
            drawMesh(cone, x + fwdX * 0.24f * scale, headY - 0.45f * scale, z + fwdZ * 0.24f * scale, 0.38f * scale, 0.85f * scale, 0.32f * scale, deg, hairR, hairG, hairB, 1f, 0f, flash)
        }

        if (def.hasGlasses) {
            drawMesh(box, x + fwdX * 0.30f * scale + rightX * 0.12f * scale, headY + 0.02f * scale, z + fwdZ * 0.30f * scale + rightZ * 0.12f * scale, 0.17f * scale, 0.14f * scale, 0.05f * scale, deg, 0.96f, 0.82f, 0.35f, 1f, 0.5f, 0f)
            drawMesh(box, x + fwdX * 0.30f * scale - rightX * 0.12f * scale, headY + 0.02f * scale, z + fwdZ * 0.30f * scale - rightZ * 0.12f * scale, 0.17f * scale, 0.14f * scale, 0.05f * scale, deg, 0.96f, 0.82f, 0.35f, 1f, 0.5f, 0f)
        }

        // Hermione's orbiting golden spellbook
        if (def.hasFloatingBook) {
            val ba = time * 2.5f
            val bx = x + cos(ba) * 0.88f * scale
            val bz = z + sin(ba) * 0.88f * scale
            drawMesh(box, bx, yBase + 1.55f * scale + sin(time * 4f) * 0.14f, bz, 0.34f * scale, 0.42f * scale, 0.12f * scale, time * 55f, 0.96f, 0.78f, 0.26f, 1f, 0.45f, 0f)
        }

        // Wand arm extending forward + glowing wand tip!
        val castReach = 0.55f + h.castAnim * 0.42f
        val wx = x + rightX * 0.52f * scale + fwdX * (castReach * scale)
        val wy = yBase + (1.42f + h.castAnim * 0.25f) * scale + bob
        val wz = z + rightZ * 0.52f * scale + fwdZ * (castReach * scale)
        drawMesh(box, x + rightX * 0.48f * scale + fwdX * 0.22f * scale, wy - 0.06f * scale, z + rightZ * 0.48f * scale + fwdZ * 0.22f * scale, 0.20f * scale, 0.20f * scale, 0.65f * scale, deg, 0.36f, 0.23f, 0.13f, 1f, 0f, 0f)
        val tipPulse = 0.22f + h.castAnim * 0.22f + sin(time * 7f) * 0.04f
        drawMesh(sphere, wx, wy, wz, tipPulse * scale, tipPulse * scale, tipPulse * scale, 0f, wandR, wandG, wandB, 0.96f, 1f, 0f)

        // Shield dome visual when active
        if (h.shield > 0f) {
            drawMesh(sphere, x, yBase + 1.35f * scale, z, 2.3f * scale, 2.65f * scale, 2.3f * scale, 0f, 0.65f, 0.94f, 1f, 0.26f, 1f, 0f)
        }

        // Stun swirling ring above head
        if (h.stunTimer > 0f) {
            drawMesh(ring, x, yBase + 2.95f * scale, z, 1.05f * scale, 1f, 1.05f * scale, time * 260f, 1f, 0.92f, 0.3f, 0.92f, 1f, 0f)
        }
    }

    private fun drawEffects(time: Float) {
        // Active ground effect zones (Incendio, Nagini, Elixir, Shockwave rings)
        GLES20.glDepthMask(false)
        for (z in simulation.effectZones) {
            val ratio = (z.life / z.maxLife).coerceIn(0f, 1f)
            val r = red(z.colorRgb); val g = green(z.colorRgb); val b = blue(z.colorRgb)
            if (z.isRingOnly) {
                val expand = z.radius * (1.25f - ratio * 0.55f) * 2f
                drawMesh(ring, z.x, 0.14f, z.z, expand, 1f, expand, time * 40f, r, g, b, ratio * 0.85f, 1f, 0f)
            } else {
                drawMesh(disc, z.x, 0.11f, z.z, z.radius * 2f, 1f, z.radius * 2f, 0f, r, g, b, ratio * 0.34f, 1f, 0f)
                drawMesh(ring, z.x, 0.13f, z.z, z.radius * 2f, 1f, z.radius * 2f, time * 45f, r, g, b, ratio * 0.8f, 1f, 0f)
            }
        }

        // Beams (Expelliarmus/Avada Kedavra/Sectumsempra/Estupefaça)
        for (bm in simulation.beams) {
            val ratio = (bm.life / bm.maxLife).coerceIn(0f, 1f)
            val cx = (bm.x1 + bm.x2) * 0.5f
            val cz = (bm.z1 + bm.z2) * 0.5f
            val dx = bm.x2 - bm.x1
            val dz = bm.z2 - bm.z1
            val len = hypot(dx, dz).coerceAtLeast(0.1f)
            val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val w = bm.width * (0.65f + ratio * 0.6f)
            val c = bm.colorRgb
            drawMesh(box, cx, 1.32f, cz, w, w * 0.7f, len, yaw, red(c), green(c), blue(c), ratio * 0.92f, 1f, 0f)
            drawMesh(box, cx, 1.32f, cz, w * 0.42f, w * 0.42f, len, yaw, 1f, 1f, 1f, ratio * 0.9f, 1f, 0f)
        }

        // Projectiles
        for (p in simulation.projectiles) {
            val c = p.colorRgb
            val s = p.radius * 0.82f
            drawMesh(sphere, p.x, p.y, p.z, s * 1.4f, s * 1.4f, s * 1.4f, 0f, red(c), green(c), blue(c), 0.55f, 1f, 0f)
            drawMesh(sphere, p.x, p.y, p.z, s * 0.75f, s * 0.75f, s * 0.75f, 0f, 1f, 1f, 1f, 0.95f, 1f, 0f)
        }

        // Burst Particles
        for (pt in simulation.particles) {
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val c = pt.colorRgb
            val s = pt.size * (0.6f + ratio * 0.7f)
            drawMesh(sphere, pt.x, pt.y, pt.z, s, s, s, 0f, red(c), green(c), blue(c), ratio * 0.9f, 1f, 0f)
        }
        GLES20.glDepthMask(true)
    }

    private fun drawMesh(
        mesh: GlMesh,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        rotYDeg: Float,
        r: Float, g: Float, b: Float, a: Float,
        emissive: Float,
        flash: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(shader.uColor, r, g, b, a)
        GLES20.glUniform1f(shader.uEmissive, emissive)
        GLES20.glUniform1f(shader.uFlash, flash)
        mesh.draw(shader)
    }

    private fun red(c: Int) = ((c shr 16) and 0xFF) / 255f
    private fun green(c: Int) = ((c shr 8) and 0xFF) / 255f
    private fun blue(c: Int) = (c and 0xFF) / 255f
}
