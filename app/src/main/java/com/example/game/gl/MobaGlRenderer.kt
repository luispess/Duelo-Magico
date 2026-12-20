package com.example.game.gl

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.R
import com.example.game.engine.ArenaLayout
import com.example.game.engine.MobaSimulation
import com.example.game.engine.PropKind
import com.example.game.model.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*
import kotlin.random.Random

class MobaGlRenderer(
    private val context: Context,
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

    private var texGrass = 0
    private var texStone = 0
    private var texRobe = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1280
    private var viewportH = 720
    private var lastFrameNs = 0L
    private var fpsAccumSec = 0f
    private var fpsFrames = 0

    private var camTargetX = 0f
    private var camTargetZ = 0f
    private var camEyeX = -13.5f
    private var camEyeY = 22.0f
    private var camEyeZ = -13.5f

    // 56 ambient golden & emerald fireflies drifting across the expanded 104x104 courtyard
    private val fireflySeeds = FloatArray(56 * 3) { i ->
        when (i % 3) {
            0 -> (Random.nextFloat() - 0.5f) * 86f
            1 -> 0.8f + Random.nextFloat() * 5.2f
            else -> (Random.nextFloat() - 0.5f) * 86f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.042f, 0.064f, 0.132f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        shader = GlShader()
        // High-definition smoother geometry tessellation
        box = GlPrimitives.createBox()
        cylinder = GlPrimitives.createCylinder(24, 1f)
        taperedCyl = GlPrimitives.createCylinder(24, 0.62f)
        cone = GlPrimitives.createCone(20)
        sphere = GlPrimitives.createSphere(14, 22)
        disc = GlPrimitives.createDisc(40)
        ring = GlPrimitives.createRing(48, 0.84f)

        // Load Nano Banana generated painted textures into OpenGL ES with anisotropic filtering
        texGrass = GlShader.loadTexture(context, R.drawable.img_arena_ground_tex_1797725699300)
        texStone = GlShader.loadTexture(context, R.drawable.img_stone_brick_tex_1797725698532)
        texRobe = GlShader.loadTexture(context, R.drawable.img_hero_robes_tex_1797725698923)

        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 45f, aspect, 0.5f, 190f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0.016f else ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        fpsAccumSec += dt
        fpsFrames++
        if (fpsAccumSec >= 0.45f) {
            simulation.currentFps = (fpsFrames / fpsAccumSec).roundToInt().coerceIn(1, 144)
            fpsAccumSec = 0f
            fpsFrames = 0
        }

        simulation.step(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        shader.use()

        val time = simulation.elapsedGlobalTime
        updateCamera(time, dt)

        Matrix.setLookAtM(viewMatrix, 0, camEyeX, camEyeY, camEyeZ, camTargetX, 0.9f, camTargetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        simulation.updateViewProjection(vpMatrix, viewportW, viewportH)

        GLES20.glUniform3f(shader.uLightDir, -0.45f, 0.86f, -0.32f)
        GLES20.glUniform3f(shader.uFogColor, 0.048f, 0.074f, 0.148f)
        GLES20.glUniform3f(shader.uCamPos, camEyeX, camEyeY, camEyeZ)
        GLES20.glUniform1f(shader.uHdMode, if (simulation.hdUltra) 1f else 0f)
        GLES20.glUniform1f(shader.uTime, time)
        GLES20.glUniform1f(shader.uIsWater, 0f)
        GLES20.glUniform1f(shader.uSpecStrength, 0.18f)
        GLES20.glUniform1f(shader.uSpecPower, 24f)
        GLES20.glUniform1i(shader.uTexture, 0)

        synchronized(simulation) {
            if (simulation.mode == AppScreen.CHAMPION_SELECT) {
                drawChampionPedestalScene(time)
            } else {
                drawArena(time)
                drawStructures(time)
                drawAmbientLife(time)
                drawNeutralMonsters(time)
                drawMinions(time)
                drawHeroes(time)
                drawTacticalOverlays(time)
                drawEffects(time)
            }
        }
    }

    private fun updateCamera(time: Float, dt: Float) {
        val shake = simulation.screenShake
        val sx = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.95f else 0f
        val sz = if (shake > 0f) (Random.nextFloat() - 0.5f) * shake * 0.95f else 0f

        when (simulation.mode) {
            AppScreen.HOME -> {
                val a = time * 0.16f + 0.5f
                camTargetX = 0f
                camTargetZ = 0f
                camEyeX = cos(a) * 24f
                camEyeY = 14.5f + sin(time * 0.35f) * 1.4f
                camEyeZ = sin(a) * 24f
            }
            AppScreen.CHAMPION_SELECT -> {
                camTargetX = 1.45f
                camTargetZ = 0f
                camEyeX = 1.45f
                camEyeY = 3.2f
                camEyeZ = 6.8f
            }
            else -> {
                val p = simulation.playerHero
                val aim = simulation.aimPreview
                // Smooth Wild Rift Camera Look-Ahead toward active aim or movement direction
                val lookX = if (aim.active) aim.dirX * 3.8f else (simulation.joyY * 0.707f - simulation.joyX * 0.707f) * 2.2f
                val lookZ = if (aim.active) aim.dirZ * 3.8f else (simulation.joyY * 0.707f + simulation.joyX * 0.707f) * 2.2f
                val goalX = (p?.x ?: 0f) + lookX
                val goalZ = (p?.z ?: 0f) + lookZ
                val lerp = (dt * 7.5f).coerceIn(0f, 1f)
                camTargetX += (goalX - camTargetX) * lerp
                camTargetZ += (goalZ - camTargetZ) * lerp
                val zoom = simulation.cameraZoom
                val goalEyeX = camTargetX - zoom.eyeDist + sx
                val goalEyeY = zoom.eyeHeight
                val goalEyeZ = camTargetZ - zoom.eyeDist + sz
                camEyeX += (goalEyeX - camEyeX) * (dt * 8f).coerceIn(0f, 1f)
                camEyeY += (goalEyeY - camEyeY) * (dt * 8f).coerceIn(0f, 1f)
                camEyeZ += (goalEyeZ - camEyeZ) * (dt * 8f).coerceIn(0f, 1f)
            }
        }
    }

    private fun drawChampionPedestalScene(time: Float) {
        drawMesh(disc, 0f, -0.02f, 0f, 9.2f, 1f, 9.2f, 0f, 0.25f, 0.28f, 0.38f, 1f, 0f, 0f, texStone, 3f, 3f)
        drawMesh(cylinder, 0f, -0.25f, 0f, 5.2f, 0.55f, 5.2f, 0f, 0.36f, 0.38f, 0.48f, 1f, 0f, 0f, texStone, 4f, 1f)
        drawMesh(ring, 0f, 0.04f, 0f, 5.4f, 1f, 5.4f, time * 14f, 0.96f, 0.78f, 0.35f, 0.92f, 0.7f, 0f)

        val hero = simulation.heroes.firstOrNull() ?: return
        val c = hero.def.wandGlowColor
        drawMesh(ring, 0f, 0.06f, 0f, 3.8f, 1f, 3.8f, -time * 24f, red(c), green(c), blue(c), 0.88f, 0.9f, 0f)

        // Textured stone pillars & floating braziers behind hero
        drawMesh(cylinder, -4.0f, 2.5f, -3.6f, 1.0f, 5.0f, 1.0f, 0f, 0.35f, 0.38f, 0.48f, 1f, 0f, 0f, texStone, 2f, 3f)
        drawMesh(cylinder, 4.0f, 2.5f, -3.6f, 1.0f, 5.0f, 1.0f, 0f, 0.35f, 0.38f, 0.48f, 1f, 0f, 0f, texStone, 2f, 3f)
        val f = 0.9f + sin(time * 8f) * 0.14f
        drawMesh(sphere, -4.0f, 5.3f, -3.6f, 0.55f * f, 0.75f * f, 0.55f * f, 0f, 1f, 0.72f, 0.22f, 0.95f, 1f, 0f)
        drawMesh(sphere, 4.0f, 5.3f, -3.6f, 0.55f * f, 0.75f * f, 0.55f * f, 0f, 1f, 0.72f, 0.22f, 0.95f, 1f, 0f)

        drawHeroModel(hero, 0f, 0.02f, 0f, simulation.previewTurntableAngle, 1.52f, time)

        GLES20.glDepthMask(false)
        for (pt in simulation.particles) {
            val a = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val pc = pt.colorRgb
            drawMesh(sphere, pt.x, pt.y, pt.z, pt.size * 1.5f, pt.size * 1.5f, pt.size * 1.5f, 0f, red(pc), green(pc), blue(pc), a, 1f, 0f)
        }
        GLES20.glDepthMask(true)
    }

    private fun drawArena(time: Float) {
        // Massive hand-painted mossy grass ground (114 x 114 with repeated tile texture!)
        drawMesh(box, 0f, -0.55f, 0f, 114f, 1.0f, 114f, 0f, 0.58f, 0.68f, 0.60f, 1f, 0f, 0f, texGrass, 14f, 14f)

        // Enchanted diagonal river (x + z = 0) with HD procedural caustic wave normals & moonlit specular
        val riverPulse = sin(time * 2.2f) * 0.04f
        drawMesh(box, 0f, -0.01f, 0f, 134f, 0.08f, 8.2f, 45f, 0.11f, 0.42f + riverPulse, 0.72f + riverPulse, 0.96f, 0.25f, 0f, specStrength = 0.95f, specPower = 48f, isWater = true)
        drawMesh(box, 0f, 0.035f, 0f, 132f, 0.02f, 3.0f, 45f, 0.30f, 0.74f, 0.98f, 0.44f, 0.75f, 0f, specStrength = 0.8f, specPower = 60f, isWater = true)
        // Animated river water foam ripples drifting gently along river
        for (i in -4..4) {
            val drift = ((time * 2.6f + i * 11f) % 88f) - 44f
            val rx = drift * 0.707f
            val rz = -drift * 0.707f
            drawMesh(box, rx, 0.05f, rz, 4.2f, 0.02f, 0.45f, 45f, 0.65f, 0.92f, 1.0f, 0.35f, 0.9f, 0f)
        }

        // Textured stone cobblestone lanes (TOP, BOT, MID)
        drawMesh(box, 0f, 0.01f, 40.5f, 90f, 0.09f, 7.6f, 0f, 0.68f, 0.70f, 0.76f, 1f, 0f, 0f, texStone, 14f, 1.5f)
        drawMesh(box, -40.5f, 0.01f, 0f, 7.6f, 0.09f, 90f, 0f, 0.68f, 0.70f, 0.76f, 1f, 0f, 0f, texStone, 1.5f, 14f)
        drawMesh(box, 0f, 0.01f, -40.5f, 90f, 0.09f, 7.6f, 0f, 0.68f, 0.70f, 0.76f, 1f, 0f, 0f, texStone, 14f, 1.5f)
        drawMesh(box, 40.5f, 0.01f, 0f, 7.6f, 0.09f, 90f, 0f, 0.68f, 0.70f, 0.76f, 1f, 0f, 0f, texStone, 1.5f, 14f)

        // Grand diagonal MID cobblestone avenue + central bridge & arcane courtyard
        drawMesh(box, 0f, 0.02f, 0f, 114f, 0.10f, 8.6f, -45f, 0.72f, 0.74f, 0.80f, 1f, 0f, 0f, texStone, 18f, 1.6f)
        drawMesh(disc, 0f, 0.075f, 0f, 17.5f, 1f, 17.5f, 0f, 0.74f, 0.76f, 0.84f, 1f, 0f, 0f, texStone, 3.5f, 3.5f)
        drawMesh(ring, 0f, 0.095f, 0f, 17.6f, 1f, 17.6f, time * 5f, 0.94f, 0.78f, 0.36f, 0.72f, 0.45f, 0f)
        drawMesh(ring, 0f, 0.098f, 0f, 8.4f, 1f, 8.4f, -time * 10f, 0.45f, 0.82f, 1f, 0.50f, 0.65f, 0f)

        // Two extra arched bridge parapets at TOP/BOT river crossings (-40.5, 40.5) & (40.5, -40.5)
        drawBridgeParapets(-37.5f, 37.5f, 45f)
        drawBridgeParapets(37.5f, -37.5f, 45f)

        // Textured base plazas + glowing healing fountains
        drawMesh(disc, ArenaLayout.ORDER_NEXUS.x, 0.06f, ArenaLayout.ORDER_NEXUS.z, 26f, 1f, 26f, 0f, 0.78f, 0.66f, 0.56f, 1f, 0f, 0f, texStone, 5f, 5f)
        drawMesh(ring, ArenaLayout.ORDER_FOUNTAIN.x, 0.11f, ArenaLayout.ORDER_FOUNTAIN.z, 7.6f, 1f, 7.6f, time * 20f, 1.0f, 0.84f, 0.34f, 0.9f, 0.85f, 0f)
        drawMesh(disc, ArenaLayout.ORDER_FOUNTAIN.x, 0.09f, ArenaLayout.ORDER_FOUNTAIN.z, 6.2f, 1f, 6.2f, 0f, 1.0f, 0.82f, 0.38f, 0.25f, 1f, 0f)

        drawMesh(disc, ArenaLayout.DARK_NEXUS.x, 0.06f, ArenaLayout.DARK_NEXUS.z, 26f, 1f, 26f, 0f, 0.44f, 0.64f, 0.62f, 1f, 0f, 0f, texStone, 5f, 5f)
        drawMesh(ring, ArenaLayout.DARK_FOUNTAIN.x, 0.11f, ArenaLayout.DARK_FOUNTAIN.z, 7.6f, 1f, 7.6f, -time * 20f, 0.18f, 0.98f, 0.62f, 0.9f, 0.85f, 0f)
        drawMesh(disc, ArenaLayout.DARK_FOUNTAIN.x, 0.09f, ArenaLayout.DARK_FOUNTAIN.z, 6.2f, 1f, 6.2f, 0f, 0.16f, 0.96f, 0.60f, 0.25f, 1f, 0f)

        // Towering textured gothic perimeter castle walls + battlements
        val wallLen = 108f
        val wallPos = 52.2f
        drawMesh(box, 0f, 2.2f, wallPos, wallLen, 4.4f, 2.2f, 0f, 0.48f, 0.50f, 0.58f, 1f, 0f, 0f, texStone, 18f, 1.4f)
        drawMesh(box, 0f, 2.2f, -wallPos, wallLen, 4.4f, 2.2f, 0f, 0.48f, 0.50f, 0.58f, 1f, 0f, 0f, texStone, 18f, 1.4f)
        drawMesh(box, wallPos, 2.2f, 0f, 2.2f, 4.4f, wallLen, 0f, 0.48f, 0.50f, 0.58f, 1f, 0f, 0f, texStone, 1.4f, 18f)
        drawMesh(box, -wallPos, 2.2f, 0f, 2.2f, 4.4f, wallLen, 0f, 0.48f, 0.50f, 0.58f, 1f, 0f, 0f, texStone, 1.4f, 18f)

        // Castle corner spires with glowing beacons
        val corners = listOf(-51f to -51f, -51f to 51f, 51f to -51f, 51f to 51f)
        for ((cx, cz) in corners) {
            drawMesh(cylinder, cx, 5.5f, cz, 5.4f, 11f, 5.4f, 0f, 0.46f, 0.49f, 0.58f, 1f, 0f, 0f, texStone, 3f, 3f)
            drawMesh(cone, cx, 13.8f, cz, 6.2f, 6.2f, 6.2f, 0f, 0.16f, 0.20f, 0.34f, 1f, 0f, 0f)
            val isOrder = cx < 0 && cz < 0
            val isDark = cx > 0 && cz > 0
            if (isOrder || isDark) {
                drawMesh(
                    sphere, cx, 17.2f, cz, 1.3f, 1.3f, 1.3f, 0f,
                    if (isOrder) 1f else 0.16f, if (isOrder) 0.78f else 0.98f, if (isOrder) 0.28f else 0.60f,
                    1f, 1f, 0f
                )
            }
        }

        // Rich Forbidden Forest & Courtyard Props
        for (prop in ArenaLayout.PROPS) {
            when (prop.kind) {
                PropKind.PINE_TREE -> {
                    val sway = sin(time * 1.4f + prop.x * 0.6f + prop.z * 0.4f) * 2.2f
                    drawMesh(disc, prop.x, 0.06f, prop.z, prop.radius * 2.7f, 1f, prop.radius * 2.7f, 0f, 0.02f, 0.04f, 0.05f, 0.46f, 0f, 0f)
                    drawMesh(cylinder, prop.x, 1.05f, prop.z, 0.6f, 2.1f, 0.6f, 0f, 0.28f, 0.18f, 0.13f, 1f, 0f, 0f)
                    drawMesh(cone, prop.x, 2.5f, prop.z, prop.radius * 2.2f, 2.6f, prop.radius * 2.2f, sway, 0.14f, 0.34f, 0.25f, 1f, 0f, 0f, texGrass, 1.5f, 1.5f)
                    drawMesh(cone, prop.x, 3.9f, prop.z, prop.radius * 1.7f, 2.3f, prop.radius * 1.7f, -sway, 0.18f, 0.42f, 0.30f, 1f, 0f, 0f, texGrass, 1.3f, 1.3f)
                    drawMesh(cone, prop.x, 5.1f, prop.z, prop.radius * 1.2f, 1.9f, prop.radius * 1.2f, sway, 0.24f, 0.50f, 0.35f, 1f, 0f, 0f, texGrass, 1.0f, 1.0f)
                }
                PropKind.STONE_PILLAR -> {
                    drawMesh(box, prop.x, 0.3f, prop.z, 1.9f, 0.6f, 1.9f, 0f, 0.55f, 0.57f, 0.64f, 1f, 0f, 0f, texStone, 1.5f, 1.5f)
                    drawMesh(cylinder, prop.x, 2.5f, prop.z, 1.3f, 4.4f, 1.3f, 0f, 0.62f, 0.64f, 0.72f, 1f, 0f, 0f, texStone, 2f, 3f)
                    drawMesh(box, prop.x, 4.85f, prop.z, 1.85f, 0.5f, 1.85f, 0f, 0.66f, 0.68f, 0.76f, 1f, 0f, 0f, texStone, 1.5f, 1.5f)
                }
                PropKind.RUIN_ARCH -> {
                    drawMesh(box, prop.x - 1.5f, 2.0f, prop.z, 0.85f, 4.0f, 0.85f, 0f, 0.54f, 0.56f, 0.62f, 1f, 0f, 0f, texStone, 1f, 2.5f)
                    drawMesh(box, prop.x + 1.5f, 2.0f, prop.z, 0.85f, 4.0f, 0.85f, 0f, 0.54f, 0.56f, 0.62f, 1f, 0f, 0f, texStone, 1f, 2.5f)
                    drawMesh(box, prop.x, 4.2f, prop.z, 4.2f, 0.75f, 1.0f, 0f, 0.58f, 0.60f, 0.68f, 1f, 0f, 0f, texStone, 2.5f, 1f)
                }
                PropKind.GLOW_CRYSTAL -> {
                    val pulse = 0.75f + sin(time * 2.8f + prop.x) * 0.2f
                    val isBlue = prop.x < 0f
                    val cr = if (isBlue) 0.35f else 0.18f
                    val cg = if (isBlue) 0.80f else 0.98f
                    val cb = if (isBlue) 1.0f else 0.65f
                    drawMesh(cone, prop.x, 0.95f, prop.z, 0.7f, 1.9f, 0.7f, 18f, cr, cg, cb, 0.92f, 0.9f, 0f)
                    drawMesh(cone, prop.x + 0.45f, 0.65f, prop.z - 0.3f, 0.48f, 1.3f, 0.48f, -25f, cr, cg, cb, 0.85f, 0.85f, 0f)
                    drawMesh(disc, prop.x, 0.08f, prop.z, 3.0f * pulse, 1f, 3.0f * pulse, 0f, cr, cg, cb, 0.22f, 1f, 0f)
                }
                PropKind.TORCH_BRAZIER -> {
                    val flicker = 0.88f + sin(time * 9.5f + prop.x * 1.7f) * 0.18f
                    drawMesh(cylinder, prop.x, 0.9f, prop.z, 0.42f, 1.8f, 0.42f, 0f, 0.36f, 0.38f, 0.44f, 1f, 0f, 0f, texStone, 1f, 2f)
                    drawMesh(cylinder, prop.x, 1.8f, prop.z, 0.78f, 0.32f, 0.78f, 0f, 0.45f, 0.36f, 0.26f, 1f, 0f, 0f)
                    drawMesh(sphere, prop.x, 2.22f, prop.z, 0.52f * flicker, 0.76f * flicker, 0.52f * flicker, 0f, 1.0f, 0.68f, 0.18f, 0.96f, 1f, 0f)
                    drawMesh(disc, prop.x, 0.08f, prop.z, 3.2f * flicker, 1f, 3.2f * flicker, 0f, 1.0f, 0.62f, 0.20f, 0.20f, 1f, 0f)
                }
            }
        }
    }

    private fun drawBridgeParapets(cx: Float, cz: Float, yaw: Float) {
        drawMesh(box, cx, 0.5f, cz, 8.8f, 1.0f, 0.75f, yaw, 0.56f, 0.58f, 0.66f, 1f, 0f, 0f, texStone, 4f, 1f)
    }

    private fun drawAmbientLife(time: Float) {
        GLES20.glDepthMask(false)
        // Ambient golden & emerald floating fireflies (56 in HD Ultra, 20 in Performance)
        val fireflyCount = if (simulation.hdUltra) 56 else 20
        for (i in 0 until fireflyCount) {
            val fx = fireflySeeds[i * 3] + sin(time * 0.5f + i) * 1.4f
            val fy = fireflySeeds[i * 3 + 1] + sin(time * 1.6f + i) * 0.6f
            val fz = fireflySeeds[i * 3 + 2] + cos(time * 0.45f + i) * 1.4f
            val pulse = 0.45f + 0.48f * sin(time * 2.8f + i * 1.3f)
            val isGold = i % 2 == 0
            drawMesh(
                sphere, fx, fy, fz, 0.20f, 0.20f, 0.20f, 0f,
                if (isGold) 1f else 0.26f, if (isGold) 0.86f else 0.98f, if (isGold) 0.42f else 0.72f,
                pulse * 0.72f, 1f, 0f
            )
        }
        // 3 soaring enchanted owl / phoenix wisps circling overhead
        for (k in 0 until 3) {
            val a = time * (0.42f + k * 0.11f) + k * 2.1f
            val rad = 11f + k * 7f
            val bx = cos(a) * rad
            val bz = sin(a) * rad
            val by = 7.2f + sin(time * 2.2f + k) * 0.9f
            val flap = sin(time * 12f + k) * 0.35f
            val yaw = Math.toDegrees((-a).toDouble()).toFloat()
            val isGold = k != 1
            val r = if (isGold) 1f else 0.55f
            val g = if (isGold) 0.85f else 0.94f
            val b = if (isGold) 0.45f else 1f
            drawMesh(sphere, bx, by, bz, 0.5f, 0.28f, 0.75f, yaw, r, g, b, 0.9f, 1f, 0f)
            drawMesh(box, bx + cos(a) * 0.55f, by + flap * 0.2f, bz + sin(a) * 0.55f, 1.0f, 0.08f, 0.36f, yaw, r, g, b, 0.82f, 1f, 0f)
            drawMesh(box, bx - cos(a) * 0.55f, by + flap * 0.2f, bz - sin(a) * 0.55f, 1.0f, 0.08f, 0.36f, yaw, r, g, b, 0.82f, 1f, 0f)
        }
        GLES20.glDepthMask(true)
    }

    private fun drawStructures(time: Float) {
        val player = simulation.playerHero
        for (tw in simulation.towers) {
            if (!tw.isAlive) {
                drawMesh(cylinder, tw.x, 0.35f, tw.z, 2.8f, 0.7f, 2.8f, 0f, 0.34f, 0.36f, 0.42f, 1f, 0f, 0f, texStone, 2f, 1f)
                continue
            }
            val isOrder = tw.team == Team.ORDER
            val isTargetingPlayer = player != null && tw.targetId == player.id && !isOrder
            val r = if (isOrder) 0.98f else 0.18f
            val g = if (isOrder) 0.74f else 0.96f
            val b = if (isOrder) 0.28f else 0.60f

            if (!isOrder && player != null) {
                val d = hypot(player.x - tw.x, player.z - tw.z)
                if (d < tw.attackRange + 5.5f) {
                    drawMesh(
                        ring, tw.x, 0.08f, tw.z, tw.attackRange * 2f, 1f, tw.attackRange * 2f, 0f,
                        if (isTargetingPlayer) 1f else 0.96f,
                        if (isTargetingPlayer) 0.20f else 0.55f,
                        if (isTargetingPlayer) 0.20f else 0.35f,
                        if (isTargetingPlayer) 0.72f else 0.26f, 1f, 0f
                    )
                }
            }

            // Textured fortified tower masonry
            drawMesh(cylinder, tw.x, 0.45f, tw.z, 3.4f, 0.9f, 3.4f, 0f, 0.52f, 0.54f, 0.62f, 1f, 0f, tw.hitFlash, texStone, 3f, 1f)
            drawMesh(taperedCyl, tw.x, 2.5f, tw.z, 2.35f, 3.8f, 2.35f, 0f, 0.62f, 0.64f, 0.72f, 1f, 0f, tw.hitFlash, texStone, 2.5f, 3f)
            drawMesh(cylinder, tw.x, 4.45f, tw.z, 2.75f, 0.65f, 2.75f, 0f, r * 0.72f, g * 0.72f, b * 0.72f, 1f, 0.1f, tw.hitFlash, texRobe, 2f, 1f)

            // Waving house banner hanging from tower!
            val flutter = sin(time * 4.5f + tw.x) * 8f
            drawMesh(box, tw.x + 1.15f, 2.9f, tw.z + 0.15f, 0.12f, 1.85f, 0.85f, flutter, if (isOrder) 0.78f else 0.12f, if (isOrder) 0.18f else 0.58f, if (isOrder) 0.20f else 0.36f, 1f, 0f, 0f, texRobe, 1f, 2f)

            val bob = sin(time * 3.0f + tw.x) * 0.25f
            drawMesh(sphere, tw.x, 5.4f + bob, tw.z, 1.25f, 1.6f, 1.25f, time * 40f, r, g, b, 0.96f, 1f, tw.hitFlash)
            drawMesh(ring, tw.x, 5.3f + bob, tw.z, 2.5f, 1f, 2.5f, time * 55f, r, g, b, 0.76f, 1f, 0f)
        }

        for (nx in simulation.nexuses) {
            if (!nx.isAlive) continue
            val isOrder = nx.team == Team.ORDER
            val r = if (isOrder) 1.0f else 0.14f
            val g = if (isOrder) 0.78f else 0.98f
            val b = if (isOrder) 0.28f else 0.58f
            val bob = sin(time * 2.2f) * 0.35f

            drawMesh(cylinder, nx.x, 0.5f, nx.z, 5.8f, 1.0f, 5.8f, 0f, 0.58f, 0.60f, 0.68f, 1f, 0f, nx.hitFlash, texStone, 4f, 1f)
            drawMesh(cylinder, nx.x, 1.25f, nx.z, 4.2f, 0.7f, 4.2f, 0f, r * 0.72f, g * 0.72f, b * 0.72f, 1f, 0.1f, nx.hitFlash, texRobe, 3f, 1f)
            drawMesh(sphere, nx.x, 4.0f + bob, nx.z, 2.7f, 3.6f, 2.7f, time * 25f, r, g, b, 0.97f, 0.95f, nx.hitFlash, specStrength = 0.85f, specPower = 48f)
            drawMesh(ring, nx.x, 3.9f + bob, nx.z, 5.5f, 1f, 5.5f, time * 45f, r, g, b, 0.88f, 1f, 0f)
            drawMesh(ring, nx.x, 2.0f, nx.z, 7.2f, 1f, 7.2f, -time * 22f, r, g, b, 0.58f, 1f, 0f)
            // Orbiting glowing arcane rune satellites around each Nexus
            if (simulation.hdUltra) {
                for (s in 0 until 4) {
                    val sa = time * 1.15f + s * (PI.toFloat() / 2f)
                    val sx = nx.x + cos(sa) * 4.4f
                    val sz = nx.z + sin(sa) * 4.4f
                    val sy = 3.2f + sin(time * 3.0f + s) * 0.65f
                    drawMesh(cone, sx, sy, sz, 0.52f, 1.05f, 0.52f, time * 70f, r, g, b, 0.92f, 1f, 0f)
                }
            }
        }
    }

    private fun drawMinions(time: Float) {
        for (m in simulation.minions) {
            val isOrder = m.team == Team.ORDER
            val r = if (isOrder) 0.85f else 0.15f
            val g = if (isOrder) 0.26f else 0.72f
            val b = if (isOrder) 0.25f else 0.46f
            val deg = Math.toDegrees(m.facingAngle.toDouble()).toFloat()
            val bob = abs(sin(m.walkPhase)) * 0.14f

            drawMesh(disc, m.x, 0.06f, m.z, 1.05f, 1f, 1.05f, 0f, 0.02f, 0.03f, 0.05f, 0.45f, 0f, 0f)
            drawMesh(taperedCyl, m.x, 0.64f + bob, m.z, 0.75f, 1.18f, 0.75f, deg, r, g, b, 1f, 0f, m.hitFlash, texRobe, 1.5f, 1.5f)
            drawMesh(sphere, m.x, 1.38f + bob, m.z, 0.48f, 0.48f, 0.48f, 0f, 0.90f, 0.77f, 0.66f, 1f, 0f, m.hitFlash)
            if (m.isCaster) {
                drawMesh(cone, m.x, 1.84f + bob, m.z, 0.66f, 0.66f, 0.66f, 0f, r * 0.75f, g * 0.75f, b * 0.75f, 1f, 0f, 0f, texRobe, 1f, 1f)
                val gx = sin(m.facingAngle) * 0.46f
                val gz = cos(m.facingAngle) * 0.46f
                drawMesh(sphere, m.x + gx, 1.04f + bob, m.z + gz, 0.25f, 0.25f, 0.25f, 0f, if (isOrder) 1f else 0.28f, if (isOrder) 0.84f else 1f, 0.34f, 1f, 1f, 0f)
            } else {
                val sx = sin(m.facingAngle + 0.5f) * 0.44f
                val sz = cos(m.facingAngle + 0.5f) * 0.44f
                drawMesh(box, m.x + sx, 0.80f + bob, m.z + sz, 0.22f, 0.68f, 0.56f, deg, 0.88f, 0.75f, 0.35f, 1f, 0f, 0f)
            }
        }
    }

    private fun drawHeroes(time: Float) {
        for (h in simulation.heroes) {
            if (!h.isAlive) continue
            drawHeroModel(h, h.x, 0f, h.z, h.facingAngle, 1.12f, time)
        }
    }

    private fun drawHeroModel(h: HeroEntity, x: Float, yBase: Float, z: Float, angleRad: Float, scale: Float, time: Float) {
        val def = h.def
        val deg = Math.toDegrees(angleRad.toDouble()).toFloat()
        val bob = if (h.isMoving) abs(sin(h.walkPhase)) * 0.17f * scale else sin(time * 2.5f + x) * 0.04f * scale
        val robeR = red(def.robeColor); val robeG = green(def.robeColor); val robeB = blue(def.robeColor)
        val accR = red(def.robeAccentColor); val accG = green(def.robeAccentColor); val accB = blue(def.robeAccentColor)
        val skinR = red(def.skinColor); val skinG = green(def.skinColor); val skinB = blue(def.skinColor)
        val hairR = red(def.hairColor); val hairG = green(def.hairColor); val hairB = blue(def.hairColor)
        val wandR = red(def.wandGlowColor); val wandG = green(def.wandGlowColor); val wandB = blue(def.wandGlowColor)
        val isOrder = h.team == Team.ORDER

        val fwdX = sin(angleRad)
        val fwdZ = cos(angleRad)
        val rightX = cos(angleRad)
        val rightZ = -sin(angleRad)

        if (simulation.mode != AppScreen.CHAMPION_SELECT) {
            drawMesh(disc, x, 0.06f, z, 1.65f * scale, 1f, 1.65f * scale, 0f, 0.02f, 0.03f, 0.05f, 0.56f, 0f, 0f)
            drawMesh(
                ring, x, 0.08f, z, (if (h.isPlayer) 2.35f else 1.85f) * scale, 1f, (if (h.isPlayer) 2.35f else 1.85f) * scale, 0f,
                if (h.isPlayer) 1f else if (isOrder) 0.45f else 0.18f,
                if (h.isPlayer) 0.85f else if (isOrder) 0.72f else 0.94f,
                if (h.isPlayer) 0.30f else if (isOrder) 1f else 0.56f,
                if (h.isPlayer) 0.94f else 0.64f, 0.9f, 0f
            )
        }

        val flash = h.hitFlash

        // Embroidered textured lower robe skirt + animated stride boots
        val stride = if (h.isMoving) sin(h.walkPhase) * 0.22f * scale else 0f
        drawMesh(box, x + rightX * 0.16f * scale + fwdX * stride, yBase + 0.16f * scale, z + rightZ * 0.16f * scale + fwdZ * stride, 0.22f * scale, 0.32f * scale, 0.34f * scale, deg, 0.14f, 0.12f, 0.14f, 1f, 0f, flash)
        drawMesh(box, x - rightX * 0.16f * scale - fwdX * stride, yBase + 0.16f * scale, z - rightZ * 0.16f * scale - fwdZ * stride, 0.22f * scale, 0.32f * scale, 0.34f * scale, deg, 0.14f, 0.12f, 0.14f, 1f, 0f, flash)

        drawMesh(taperedCyl, x, yBase + 0.64f * scale + bob, z, 1.08f * scale, 1.28f * scale, 0.98f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash, texRobe, 2f, 2f)

        // Billowing animated back cape!
        val capeSway = if (h.isMoving) 0.30f + abs(sin(h.walkPhase)) * 0.14f else 0.14f + sin(time * 2.8f) * 0.04f
        drawMesh(box, x - fwdX * capeSway * scale, yBase + 1.05f * scale + bob, z - fwdZ * capeSway * scale, 0.78f * scale, 1.32f * scale, 0.14f * scale, deg, robeR * 0.85f, robeG * 0.85f, robeB * 0.85f, 1f, 0f, flash, texRobe, 1.5f, 2f)

        // Gold / Emerald belt sash & embroidered torso
        drawMesh(cylinder, x, yBase + 1.18f * scale + bob, z, 0.78f * scale, 0.18f * scale, 0.68f * scale, deg, accR, accG, accB, 1f, 0.18f, flash)
        drawMesh(box, x, yBase + 1.52f * scale + bob, z, 0.86f * scale, 0.78f * scale, 0.56f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash, texRobe, 1.8f, 1.8f)

        // Ornate shoulder pauldrons & house collar/scarf
        drawMesh(sphere, x + rightX * 0.44f * scale, yBase + 1.76f * scale + bob, z + rightZ * 0.44f * scale, 0.34f * scale, 0.28f * scale, 0.34f * scale, deg, accR, accG, accB, 1f, 0.1f, flash)
        drawMesh(sphere, x - rightX * 0.44f * scale, yBase + 1.76f * scale + bob, z - rightZ * 0.44f * scale, 0.34f * scale, 0.28f * scale, 0.34f * scale, deg, accR, accG, accB, 1f, 0.1f, flash)
        drawMesh(cylinder, x, yBase + 1.86f * scale + bob, z, 0.66f * scale, 0.24f * scale, 0.66f * scale, deg, accR, accG, accB, 1f, 0.12f, flash)

        // Head
        val headY = yBase + 2.22f * scale + bob
        drawMesh(sphere, x, headY, z, 0.64f * scale, 0.68f * scale, 0.64f * scale, deg, skinR, skinG, skinB, 1f, 0f, flash)

        // Hair / Hood / Wizard Hat
        if (def.isHooded) {
            drawMesh(sphere, x - fwdX * 0.08f * scale, headY + 0.10f * scale, z - fwdZ * 0.08f * scale, 0.76f * scale, 0.76f * scale, 0.76f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash, texRobe, 1.5f, 1.5f)
        } else {
            drawMesh(sphere, x - fwdX * 0.06f * scale, headY + 0.20f * scale, z - fwdZ * 0.06f * scale, 0.70f * scale, 0.50f * scale, 0.68f * scale, deg, hairR, hairG, hairB, 1f, 0f, flash)
        }

        if (def.hasWizardHat) {
            drawMesh(cylinder, x, headY + 0.36f * scale, z, 1.12f * scale, 0.10f * scale, 1.12f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash, texRobe, 2f, 2f)
            drawMesh(cone, x, headY + 0.90f * scale, z, 0.66f * scale, 1.08f * scale, 0.66f * scale, deg, robeR, robeG, robeB, 1f, 0f, flash, texRobe, 1.5f, 1.5f)
        }

        if (def.hasLongBeard) {
            drawMesh(cone, x + fwdX * 0.25f * scale, headY - 0.48f * scale, z + fwdZ * 0.25f * scale, 0.40f * scale, 0.90f * scale, 0.34f * scale, deg, hairR, hairG, hairB, 1f, 0f, flash)
        }

        if (def.hasGlasses) {
            drawMesh(box, x + fwdX * 0.31f * scale + rightX * 0.12f * scale, headY + 0.02f * scale, z + fwdZ * 0.31f * scale + rightZ * 0.12f * scale, 0.18f * scale, 0.14f * scale, 0.05f * scale, deg, 0.98f, 0.84f, 0.36f, 1f, 0.55f, 0f)
            drawMesh(box, x + fwdX * 0.31f * scale - rightX * 0.12f * scale, headY + 0.02f * scale, z + fwdZ * 0.31f * scale - rightZ * 0.12f * scale, 0.18f * scale, 0.14f * scale, 0.05f * scale, deg, 0.98f, 0.84f, 0.36f, 1f, 0.55f, 0f)
        }

        // Harry's faint glowing lightning scar mark on forehead!
        if (def.id == "harry") {
            drawMesh(box, x + fwdX * 0.31f * scale + rightX * 0.05f * scale, headY + 0.16f * scale, z + fwdZ * 0.31f * scale + rightZ * 0.05f * scale, 0.05f * scale, 0.12f * scale, 0.04f * scale, deg, 1f, 0.85f, 0.35f, 0.95f, 0.9f, 0f)
        }

        // Hermione's orbiting golden spellbook
        if (def.hasFloatingBook) {
            val ba = time * 2.5f
            val bx = x + cos(ba) * 0.96f * scale
            val bz = z + sin(ba) * 0.96f * scale
            drawMesh(box, bx, yBase + 1.60f * scale + sin(time * 4f) * 0.16f, bz, 0.36f * scale, 0.44f * scale, 0.12f * scale, time * 55f, 0.98f, 0.80f, 0.28f, 1f, 0.55f, 0f)
        }

        // Wand arm & glowing wand tip orb
        val castReach = 0.58f + h.castAnim * 0.46f
        val wx = x + rightX * 0.54f * scale + fwdX * (castReach * scale)
        val wy = yBase + (1.46f + h.castAnim * 0.26f) * scale + bob
        val wz = z + rightZ * 0.54f * scale + fwdZ * (castReach * scale)
        drawMesh(box, x + rightX * 0.50f * scale + fwdX * 0.24f * scale, wy - 0.06f * scale, z + rightZ * 0.50f * scale + fwdZ * 0.24f * scale, 0.14f * scale, 0.14f * scale, 0.72f * scale, deg, 0.38f, 0.24f, 0.14f, 1f, 0f, 0f)
        val tipPulse = 0.26f + h.castAnim * 0.26f + sin(time * 7.5f) * 0.05f
        drawMesh(sphere, wx, wy, wz, tipPulse * scale, tipPulse * scale, tipPulse * scale, 0f, wandR, wandG, wandB, 0.96f, 1f, 0f)

        // Shield bubble when active
        if (h.shield > 0f) {
            drawMesh(sphere, x, yBase + 1.40f * scale, z, 2.4f * scale, 2.75f * scale, 2.4f * scale, 0f, 0.65f, 0.94f, 1f, 0.28f, 1f, 0f)
        }

        // Stun halo
        if (h.stunTimer > 0f) {
            drawMesh(ring, x, yBase + 3.05f * scale, z, 1.1f * scale, 1f, 1.1f * scale, time * 260f, 1f, 0.92f, 0.3f, 0.92f, 1f, 0f)
        }

        // Golden / Emerald Dragon Soul Buff Aura circling hero feet!
        val hasDragon = (h.team == Team.ORDER && simulation.orderHasDragonBuff) ||
            (h.team == Team.DARK && simulation.darkHasDragonBuff)
        if (hasDragon && simulation.mode == AppScreen.PLAYING) {
            drawMesh(
                ring, x, yBase + 0.14f, z, 2.75f * scale, 1f, 2.75f * scale, -time * 95f,
                if (isOrder) 1f else 0.2f, if (isOrder) 0.72f else 1f, if (isOrder) 0.18f else 0.55f,
                0.78f, 1f, 0f
            )
        }

        // Recall sapphire vortex ring rising around hero
        if (h.recallTimer > 0f) {
            val ry = ((time * 2.4f) % 2.4f)
            drawMesh(ring, x, yBase + 0.2f + ry, z, 2.1f * scale, 1f, 2.1f * scale, time * 180f, 0.35f, 0.80f, 1.0f, 0.85f, 1f, 0f)
            drawMesh(ring, x, yBase + 0.10f, z, 2.6f * scale, 1f, 2.6f * scale, -time * 90f, 0.55f, 0.90f, 1.0f, 0.72f, 1f, 0f)
        }
    }

    private fun drawNeutralMonsters(time: Float) {
        // Epic Dragon Pit stone circle marker
        drawMesh(ring, com.example.game.engine.ArenaLayout.DRAGON_PIT.x, 0.08f, com.example.game.engine.ArenaLayout.DRAGON_PIT.z, 9.6f, 1f, 9.6f, time * 12f, 1f, 0.52f, 0.16f, 0.48f, 0.9f, 0f)

        for (mon in simulation.monsters) {
            if (!mon.isAlive) continue
            val deg = Math.toDegrees(mon.facingAngle.toDouble()).toFloat()
            val fwdX = sin(mon.facingAngle)
            val fwdZ = cos(mon.facingAngle)
            val rightX = cos(mon.facingAngle)
            val rightZ = -sin(mon.facingAngle)

            if (mon.kind == MonsterKind.RIVER_DRAGON) {
                val hover = 1.65f + sin(mon.animPhase) * 0.45f
                val wingFlap = sin(mon.animPhase * 1.4f) * 0.45f
                drawMesh(disc, mon.x, 0.08f, mon.z, 3.8f, 1f, 3.8f, 0f, 0.02f, 0.02f, 0.04f, 0.55f, 0f, 0f)
                // Body & glowing magma chest
                drawMesh(sphere, mon.x, hover, mon.z, 2.1f, 1.55f, 2.8f, deg, 0.58f, 0.14f, 0.12f, 1f, 0.1f, mon.hitFlash, texRobe, 2f, 2f)
                drawMesh(sphere, mon.x + fwdX * 1.45f, hover + 0.85f, mon.z + fwdZ * 1.45f, 1.15f, 1.05f, 1.45f, deg, 0.72f, 0.18f, 0.12f, 1f, 0.12f, mon.hitFlash)
                // Golden horns & glowing fire eyes
                drawMesh(cone, mon.x + fwdX * 1.15f + rightX * 0.42f, hover + 1.55f, mon.z + fwdZ * 1.15f + rightZ * 0.42f, 0.25f, 0.95f, 0.25f, deg, 0.98f, 0.82f, 0.35f, 1f, 0.3f, 0f)
                drawMesh(cone, mon.x + fwdX * 1.15f - rightX * 0.42f, hover + 1.55f, mon.z + fwdZ * 1.15f - rightZ * 0.42f, 0.25f, 0.95f, 0.25f, deg, 0.98f, 0.82f, 0.35f, 1f, 0.3f, 0f)
                // Fiery articulated sweeping wings
                drawMesh(box, mon.x + rightX * 2.25f, hover + 0.55f + wingFlap, mon.z + rightZ * 2.25f, 3.2f, 0.18f, 1.6f, deg - 18f, 0.88f, 0.32f, 0.12f, 0.96f, 0.35f, mon.hitFlash)
                drawMesh(box, mon.x - rightX * 2.25f, hover + 0.55f + wingFlap, mon.z - rightZ * 2.25f, 3.2f, 0.18f, 1.6f, deg + 18f, 0.88f, 0.32f, 0.12f, 0.96f, 0.35f, mon.hitFlash)
                // Tail & ember core glow
                drawMesh(cone, mon.x - fwdX * 2.15f, hover - 0.15f, mon.z - fwdZ * 2.15f, 0.85f, 2.2f, 0.85f, deg, 0.48f, 0.12f, 0.10f, 1f, 0f, mon.hitFlash)
                drawMesh(sphere, mon.x + fwdX * 1.8f, hover + 0.72f, mon.z + fwdZ * 1.8f, 0.42f, 0.42f, 0.42f, 0f, 1.0f, 0.76f, 0.22f, 0.95f, 1f, 0f)
            } else {
                // Rocky Forest Troll jungle camp
                val bob = abs(sin(mon.animPhase)) * 0.16f
                drawMesh(disc, mon.x, 0.06f, mon.z, 2.0f, 1f, 2.0f, 0f, 0.02f, 0.03f, 0.04f, 0.5f, 0f, 0f)
                drawMesh(taperedCyl, mon.x, 0.95f + bob, mon.z, 1.55f, 1.85f, 1.35f, deg, 0.36f, 0.44f, 0.34f, 1f, 0f, mon.hitFlash, texStone, 2f, 2f)
                drawMesh(sphere, mon.x, 2.05f + bob, mon.z, 0.88f, 0.88f, 0.88f, deg, 0.42f, 0.50f, 0.38f, 1f, 0f, mon.hitFlash, texStone, 1.5f, 1.5f)
                drawMesh(sphere, mon.x + fwdX * 0.42f, 2.12f + bob, mon.z + fwdZ * 0.42f, 0.20f, 0.20f, 0.20f, 0f, 0.35f, 1.0f, 0.58f, 1f, 1f, 0f)
                drawMesh(box, mon.x + rightX * 0.95f, 1.15f + bob, mon.z + rightZ * 0.95f, 0.45f, 1.25f, 0.45f, deg, 0.32f, 0.24f, 0.18f, 1f, 0f, mon.hitFlash)
            }
        }
    }

    private fun drawTacticalOverlays(time: Float) {
        if (simulation.mode != AppScreen.PLAYING) return
        val player = simulation.playerHero ?: return
        if (!player.isAlive) return

        GLES20.glDepthMask(false)

        // 1. Target Lock Reticle Ring beneath player's active target (Wild Rift clarity!)
        val lockId = simulation.lockedTargetId
        if (lockId != null) {
            val tx: Float; val tz: Float; val rad: Float
            val hTarget = simulation.heroes.firstOrNull { it.id == lockId && it.isAlive }
            val mTarget = simulation.minions.firstOrNull { it.id == lockId && it.isAlive }
            val monTarget = simulation.monsters.firstOrNull { it.id == lockId && it.isAlive }
            val twTarget = simulation.towers.firstOrNull { it.id == lockId && it.isAlive }
            val nxTarget = simulation.nexuses.firstOrNull { it.id == lockId && it.isAlive }
            when {
                hTarget != null -> { tx = hTarget.x; tz = hTarget.z; rad = 2.65f }
                mTarget != null -> { tx = mTarget.x; tz = mTarget.z; rad = 1.6f }
                monTarget != null -> { tx = monTarget.x; tz = monTarget.z; rad = if (monTarget.kind == MonsterKind.RIVER_DRAGON) 4.4f else 2.6f }
                twTarget != null -> { tx = twTarget.x; tz = twTarget.z; rad = 4.2f }
                nxTarget != null -> { tx = nxTarget.x; tz = nxTarget.z; rad = 6.4f }
                else -> { tx = 0f; tz = 0f; rad = 0f }
            }
            if (rad > 0f) {
                drawMesh(ring, tx, 0.12f, tz, rad, 1f, rad, time * 85f, 1.0f, 0.25f, 0.28f, 0.90f, 1f, 0f)
            }
        }

        // 2. Pulsing Crimson Tower Aggro Laser Line from attacking enemy tower to player!
        for (tw in simulation.towers) {
            if (tw.team == Team.DARK && tw.isAlive && tw.targetId == player.id) {
                val dx = player.x - tw.x
                val dz = player.z - tw.z
                val len = hypot(dx, dz).coerceAtLeast(0.1f)
                val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val pulse = 0.72f + sin(time * 18f) * 0.25f
                drawMesh(box, (tw.x + player.x) * 0.5f, 2.8f, (tw.z + player.z) * 0.5f, 0.14f, 0.14f, len, yaw, 1f, 0.15f, 0.20f, pulse, 1f, 0f)
            }
        }

        // 3. Live 3D Aim-on-Drag Skill Reticle!
        val aim = simulation.aimPreview
        if (aim.active) {
            val c = if (aim.cancelling) 0xFFFF3344.toInt() else aim.colorRgb
            val r = red(c); val g = green(c); val b = blue(c)
            // Outer range halo around player
            drawMesh(ring, player.x, 0.11f, player.z, aim.range * 2f, 1f, aim.range * 2f, 0f, r, g, b, 0.42f, 1f, 0f)

            when (aim.effectType) {
                SkillEffectType.AOE_BURST, SkillEffectType.GROUND_ZONE -> {
                    val d = aim.range * aim.distFraction
                    val cx = player.x + aim.dirX * d
                    val cz = player.z + aim.dirZ * d
                    drawMesh(disc, cx, 0.12f, cz, aim.radius * 2f, 1f, aim.radius * 2f, 0f, r, g, b, 0.26f, 1f, 0f)
                    drawMesh(ring, cx, 0.15f, cz, aim.radius * 2f, 1f, aim.radius * 2f, time * 45f, r, g, b, 0.92f, 1f, 0f)
                }
                SkillEffectType.SHIELD_HEAL -> {
                    drawMesh(disc, player.x, 0.12f, player.z, aim.radius * 2f, 1f, aim.radius * 2f, 0f, r, g, b, 0.22f, 1f, 0f)
                    drawMesh(ring, player.x, 0.15f, player.z, aim.radius * 2f, 1f, aim.radius * 2f, -time * 35f, r, g, b, 0.88f, 1f, 0f)
                }
                else -> {
                    // Directional skillshot arrow beam on the ground!
                    val len = aim.range.coerceAtLeast(3f)
                    val cx = player.x + aim.dirX * (len * 0.5f)
                    val cz = player.z + aim.dirZ * (len * 0.5f)
                    val yaw = Math.toDegrees(atan2(aim.dirX.toDouble(), aim.dirZ.toDouble())).toFloat()
                    drawMesh(box, cx, 0.13f, cz, aim.radius * 0.8f, 0.04f, len, yaw, r, g, b, 0.34f, 1f, 0f)
                    drawMesh(box, cx, 0.15f, cz, 0.18f, 0.04f, len, yaw, 1f, 1f, 1f, 0.85f, 1f, 0f)
                    val tipX = player.x + aim.dirX * len
                    val tipZ = player.z + aim.dirZ * len
                    drawMesh(sphere, tipX, 0.20f, tipZ, 0.65f, 0.3f, 0.65f, 0f, r, g, b, 0.92f, 1f, 0f)
                }
            }
        }

        // 4. Expanding 3D Tactical Ping Beacons (Attack / Caution / Dragon)
        for (ping in simulation.tacticalPings) {
            val ratio = (ping.life / ping.maxLife).coerceIn(0f, 1f)
            val pulse = ((time * 2.4f) % 1f)
            val c = ping.type.colorArgb
            val r = red(c); val g = green(c); val b = blue(c)
            drawMesh(ring, ping.x, 0.16f, ping.z, 2.5f + pulse * 6.5f, 1f, 2.5f + pulse * 6.5f, time * 40f, r, g, b, (1f - pulse) * ratio * 0.95f, 1f, 0f)
            drawMesh(cylinder, ping.x, 3.6f * ratio, ping.z, 0.34f, 7.2f * ratio, 0.34f, 0f, r, g, b, 0.42f * ratio, 1f, 0f)
            drawMesh(sphere, ping.x, 7.2f * ratio + sin(time * 8f) * 0.3f, ping.z, 0.72f, 0.72f, 0.72f, 0f, r, g, b, 0.95f * ratio, 1f, 0f)
        }

        // Faint basic attack range indicator while holding attack button
        if (simulation.basicAttackHeld && !aim.active) {
            drawMesh(ring, player.x, 0.09f, player.z, player.def.attackRange * 2f, 1f, player.def.attackRange * 2f, 0f, 1f, 0.85f, 0.45f, 0.22f, 1f, 0f)
        }

        GLES20.glDepthMask(true)
    }

    private fun drawEffects(time: Float) {
        GLES20.glDepthMask(false)
        for (z in simulation.effectZones) {
            val ratio = (z.life / z.maxLife).coerceIn(0f, 1f)
            val r = red(z.colorRgb); val g = green(z.colorRgb); val b = blue(z.colorRgb)
            if (z.isRingOnly) {
                val expand = z.radius * (1.28f - ratio * 0.55f) * 2f
                drawMesh(ring, z.x, 0.14f, z.z, expand, 1f, expand, time * 40f, r, g, b, ratio * 0.88f, 1f, 0f)
            } else {
                drawMesh(disc, z.x, 0.11f, z.z, z.radius * 2f, 1f, z.radius * 2f, 0f, r, g, b, ratio * 0.36f, 1f, 0f)
                drawMesh(ring, z.x, 0.13f, z.z, z.radius * 2f, 1f, z.radius * 2f, time * 45f, r, g, b, ratio * 0.82f, 1f, 0f)
            }
        }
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
            drawMesh(box, cx, 1.35f, cz, w, w * 0.7f, len, yaw, red(c), green(c), blue(c), ratio * 0.94f, 1f, 0f)
            drawMesh(box, cx, 1.35f, cz, w * 0.42f, w * 0.42f, len, yaw, 1f, 1f, 1f, ratio * 0.9f, 1f, 0f)
        }
        for (p in simulation.projectiles) {
            val c = p.colorRgb
            val s = p.radius * 0.86f
            drawMesh(sphere, p.x, p.y, p.z, s * 1.45f, s * 1.45f, s * 1.45f, 0f, red(c), green(c), blue(c), 0.58f, 1f, 0f)
            drawMesh(sphere, p.x, p.y, p.z, s * 0.78f, s * 0.78f, s * 0.78f, 0f, 1f, 1f, 1f, 0.96f, 1f, 0f)
        }
        for (pt in simulation.particles) {
            val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
            val c = pt.colorRgb
            val s = pt.size * (0.62f + ratio * 0.72f)
            drawMesh(sphere, pt.x, pt.y, pt.z, s, s, s, 0f, red(c), green(c), blue(c), ratio * 0.92f, 1f, 0f)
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
        flash: Float,
        textureId: Int = 0,
        uvScaleX: Float = 1f,
        uvScaleY: Float = 1f,
        specStrength: Float = 0.22f,
        specPower: Float = 26f,
        isWater: Boolean = false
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
        GLES20.glUniform1f(shader.uSpecStrength, specStrength)
        GLES20.glUniform1f(shader.uSpecPower, specPower)
        GLES20.glUniform1f(shader.uIsWater, if (isWater) 1f else 0f)

        if (textureId != 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLES20.glUniform1f(shader.uUseTex, 1f)
            GLES20.glUniform2f(shader.uTexScale, uvScaleX, uvScaleY)
        } else {
            GLES20.glUniform1f(shader.uUseTex, 0f)
            GLES20.glUniform2f(shader.uTexScale, 1f, 1f)
        }
        mesh.draw(shader)
    }

    private fun red(c: Int) = ((c shr 16) and 0xFF) / 255f
    private fun green(c: Int) = ((c shr 8) and 0xFF) / 255f
    private fun blue(c: Int) = (c and 0xFF) / 255f
}
