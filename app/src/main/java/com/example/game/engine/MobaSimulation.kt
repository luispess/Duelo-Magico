package com.example.game.engine

import com.example.game.audio.MagicAudioEngine
import com.example.game.model.*
import kotlin.math.*
import kotlin.random.Random

class MobaSimulation(
    private val audio: MagicAudioEngine
) {
    // Camera-aligned XZ movement basis (set by renderer / fixed diagonal view from SW looking NE)
    // Eye = target + (-11.5, 19.5, -11.5), forward = (+0.7071, +0.7071), right = (-0.7071, +0.7071)
    private val camFwdX = 0.70710677f
    private val camFwdZ = 0.70710677f
    private val camRightX = -0.70710677f
    private val camRightZ = 0.70710677f

    var mode: AppScreen = AppScreen.HOME
        private set
    var selectedChampionId: String = ChampionsData.HARRY.id
        private set
    var isPaused: Boolean = false
    var matchTimeSec: Float = 0f
        private set
    var elapsedGlobalTime: Float = 0f
        private set

    val heroes = mutableListOf<HeroEntity>()
    val minions = mutableListOf<MinionEntity>()
    val towers = mutableListOf<TowerEntity>()
    val nexuses = mutableListOf<NexusEntity>()
    val monsters = mutableListOf<NeutralMonsterEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val effectZones = mutableListOf<EffectZoneEntity>()
    val beams = mutableListOf<BeamVisual>()
    val particles = mutableListOf<ParticleEntity>()
    val tacticalPings = mutableListOf<TacticalPing>()

    // Wild Rift Dragon Buff & Aim Preview & Target Lock
    var orderHasDragonBuff: Boolean = false
        private set
    var darkHasDragonBuff: Boolean = false
        private set
    var lockedTargetId: String? = null
        private set
    @Volatile var aimPreview: AimPreviewState = AimPreviewState()
        private set
    @Volatile var hdUltra: Boolean = true
    @Volatile var cameraZoom: CameraZoomLevel = CameraZoomLevel.DEFAULT
    @Volatile var autoTargetMinionFirst: Boolean = false
    @Volatile var currentFps: Int = 60
    private var orderKillStreak = 0
    private var orderStreakTimer = 0f
    private var nextPingId = 1L

    private data class WorldFloatingText(
        val id: Long,
        var x: Float,
        var y: Float,
        var z: Float,
        val text: String,
        val colorArgb: Int,
        var life: Float,
        val maxLife: Float,
        val scale: Float
    )

    private val floatingTexts = mutableListOf<WorldFloatingText>()
    private var nextTextId = 1L
    private var nextEntityId = 1L

    private var waveTimer = 2.0f
    private var firstBloodDone = false
    var orderKills = 0
        private set
    var darkKills = 0
        private set
    var winnerTeam: Team? = null
        private set

    var bannerText: String? = null
        private set
    var bannerIsEnemy: Boolean = false
        private set
    private var bannerTimer = 0f

    var screenShake = 0f
        private set

    // Input state from Compose controls
    @Volatile var joyX = 0f
    @Volatile var joyY = 0f
    @Volatile var basicAttackHeld = false

    // Preview / Demo state
    var previewTurntableAngle = 0f
    private var demoCastTimer = 1.5f

    // Projected matrices passed from renderer thread
    @Volatile private var lastViewProj = FloatArray(16)
    @Volatile private var lastViewportW = 1280
    @Volatile private var lastViewportH = 720
    @Volatile private var hasViewProj = false

    // Callback for haptics / career stats
    var onHaptic: ((Int) -> Unit)? = null
    var onMatchFinished: ((won: Boolean, kills: Int) -> Unit)? = null

    private var matchEndNotified = false

    val playerHero: HeroEntity?
        get() = heroes.firstOrNull { it.isPlayer }

    val selectedChampionDef: ChampionDef
        get() = ChampionsData.byId(selectedChampionId)

    init {
        setupHomeDemo()
    }

    fun selectChampion(id: String) {
        selectedChampionId = id
        if (mode == AppScreen.CHAMPION_SELECT) {
            setupChampionPreview()
        }
    }

    fun setScreenMode(newMode: AppScreen) {
        mode = newMode
        isPaused = false
        when (newMode) {
            AppScreen.HOME -> setupHomeDemo()
            AppScreen.CHAMPION_SELECT -> setupChampionPreview()
            AppScreen.PLAYING -> startMatch(selectedChampionId)
            AppScreen.MATCH_END -> {}
        }
    }

    private fun clearEntities() {
        heroes.clear()
        minions.clear()
        towers.clear()
        nexuses.clear()
        monsters.clear()
        projectiles.clear()
        effectZones.clear()
        beams.clear()
        particles.clear()
        tacticalPings.clear()
        floatingTexts.clear()
        orderHasDragonBuff = false
        darkHasDragonBuff = false
        lockedTargetId = null
        aimPreview = AimPreviewState()
        orderKillStreak = 0
        orderStreakTimer = 0f
    }

    private fun setupHomeDemo() {
        clearEntities()
        spawnArenaStructures()
        val harry = HeroEntity("demo_harry", ChampionsData.HARRY, Team.ORDER, false, Lane.MID, -4.5f, -4.5f)
        val voldy = HeroEntity("demo_voldy", ChampionsData.VOLDEMORT, Team.DARK, false, Lane.MID, 4.5f, 4.5f)
        harry.facingAngle = atan2(9f, 9f)
        voldy.facingAngle = atan2(-9f, -9f)
        heroes.add(harry)
        heroes.add(voldy)
        demoCastTimer = 1.2f
    }

    private fun setupChampionPreview() {
        clearEntities()
        previewTurntableAngle = 0.25f
        val def = ChampionsData.byId(selectedChampionId)
        val preview = HeroEntity("preview", def, def.defaultTeam, true, Lane.MID, 0f, 0f)
        preview.facingAngle = 0f
        heroes.add(preview)
    }

    fun startMatch(playerChampId: String) {
        synchronized(this) {
            clearEntities()
            mode = AppScreen.PLAYING
            isPaused = false
            matchTimeSec = 0f
            orderKills = 0
            darkKills = 0
            winnerTeam = null
            firstBloodDone = false
            matchEndNotified = false
            waveTimer = 1.8f
            joyX = 0f
            joyY = 0f
            basicAttackHeld = false
            spawnArenaStructures()

            val playerDef = ChampionsData.byId(playerChampId)
            val remaining = ChampionsData.ALL.filter { it.id != playerDef.id }.toMutableList()

            // Pick 2 allies favoring Order lore when possible, then 3 enemies
            val alliesPool = remaining.sortedByDescending { if (it.defaultTeam == Team.ORDER) 1 else 0 }.take(2)
            remaining.removeAll(alliesPool)
            val enemiesPool = remaining.take(3)

            // Order team (Player in MID)
            heroes.add(HeroEntity("h_player", playerDef, Team.ORDER, true, Lane.MID, -32.5f, -32.5f))
            heroes.add(HeroEntity("h_ally_top", alliesPool[0], Team.ORDER, false, Lane.TOP, -39.5f, -29.0f))
            heroes.add(HeroEntity("h_ally_bot", alliesPool[1], Team.ORDER, false, Lane.BOT, -29.0f, -39.5f))

            // Dark team
            heroes.add(HeroEntity("h_enemy_mid", enemiesPool[0], Team.DARK, false, Lane.MID, 32.5f, 32.5f))
            heroes.add(HeroEntity("h_enemy_top", enemiesPool[1], Team.DARK, false, Lane.TOP, 29.0f, 39.5f))
            heroes.add(HeroEntity("h_enemy_bot", enemiesPool[2], Team.DARK, false, Lane.BOT, 39.5f, 29.0f))

            showBanner("A BATALHA COMEÇOU!", false, 2.8f)
            audio.playCast(0.9f)
        }
    }

    private fun spawnArenaStructures() {
        nexuses.add(NexusEntity("nexus_order", Team.ORDER, ArenaLayout.ORDER_NEXUS.x, ArenaLayout.ORDER_NEXUS.z))
        nexuses.add(NexusEntity("nexus_dark", Team.DARK, ArenaLayout.DARK_NEXUS.x, ArenaLayout.DARK_NEXUS.z))
        for (tw in ArenaLayout.TOWER_SPAWNS) {
            towers.add(
                TowerEntity(
                    id = "tower_${tw.team.name}_${tw.idSuffix}",
                    team = tw.team,
                    lane = tw.lane,
                    x = tw.pos.x,
                    z = tw.pos.z,
                    maxHp = tw.maxHp,
                    attackDamage = tw.damage
                )
            )
        }
        // Spawn Epic River Dragon & 4 Forest Troll jungle camps
        monsters.add(
            NeutralMonsterEntity(
                id = "boss_dragon",
                kind = MonsterKind.RIVER_DRAGON,
                homeX = ArenaLayout.DRAGON_PIT.x,
                homeZ = ArenaLayout.DRAGON_PIT.z,
                maxHp = 2100f,
                attackDamage = 72f,
                goldReward = 220,
                xpReward = 220f
            )
        )
        ArenaLayout.JUNGLE_CAMPS.forEachIndexed { idx, pos ->
            monsters.add(
                NeutralMonsterEntity(
                    id = "camp_troll_$idx",
                    kind = MonsterKind.FOREST_TROLL,
                    homeX = pos.x,
                    homeZ = pos.z,
                    maxHp = 620f,
                    attackDamage = 32f,
                    goldReward = 85,
                    xpReward = 95f
                )
            )
        }
    }

    private fun showBanner(text: String, isEnemy: Boolean, duration: Float = 2.6f) {
        bannerText = text
        bannerIsEnemy = isEnemy
        bannerTimer = duration
    }

    fun updateViewProjection(viewProj: FloatArray, width: Int, height: Int) {
        if (viewProj.size == 16 && width > 0 && height > 0) {
            System.arraycopy(viewProj, 0, lastViewProj, 0, 16)
            lastViewportW = width
            lastViewportH = height
            hasViewProj = true
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(this) {
            elapsedGlobalTime += dt
            if (screenShake > 0f) screenShake = (screenShake - dt * 2.8f).coerceAtLeast(0f)

            when (mode) {
                AppScreen.HOME -> stepHomeDemo(dt)
                AppScreen.CHAMPION_SELECT -> stepChampionPreview(dt)
                AppScreen.PLAYING -> if (!isPaused) stepMatch(dt)
                AppScreen.MATCH_END -> stepParticles(dt)
            }
        }
    }

    private fun stepHomeDemo(dt: Float) {
        demoCastTimer -= dt
        val angle = elapsedGlobalTime * 0.45f
        val harry = heroes.getOrNull(0)
        val voldy = heroes.getOrNull(1)
        if (harry != null && voldy != null) {
            harry.x = cos(angle) * 5.2f
            harry.z = sin(angle) * 5.2f
            voldy.x = cos(angle + PI.toFloat()) * 5.2f
            voldy.z = sin(angle + PI.toFloat()) * 5.2f
            harry.facingAngle = atan2(voldy.x - harry.x, voldy.z - harry.z)
            voldy.facingAngle = atan2(harry.x - voldy.x, harry.z - voldy.z)
            harry.walkPhase += dt * 7f
            voldy.walkPhase += dt * 7f
            harry.castAnim = (harry.castAnim - dt * 2.4f).coerceAtLeast(0f)
            voldy.castAnim = (voldy.castAnim - dt * 2.4f).coerceAtLeast(0f)

            if (demoCastTimer <= 0f) {
                demoCastTimer = 1.45f
                harry.castAnim = 1f
                voldy.castAnim = 1f
                spawnBeam(harry.x, harry.z, voldy.x, voldy.z, 0xFFFF3A3A.toInt(), 0.28f, 0.45f)
                spawnBeam(voldy.x, voldy.z, 0f, 0f, 0xFF1BF282.toInt(), 0.30f, 0.45f)
                spawnBurst(0f, 1.3f, 0f, 0xFFFFDF7A.toInt(), 16, 4.5f)
                effectZones.add(
                    EffectZoneEntity(0f, 0f, 2.8f, 0.9f, 0.9f, 0xFFFFC85A.toInt(), Team.ORDER, "demo", isRingOnly = true)
                )
            }
        }
        stepBeams(dt)
        stepZones(dt, dealEffects = false)
        stepParticles(dt)
    }

    private fun stepChampionPreview(dt: Float) {
        previewTurntableAngle += dt * 0.65f
        val hero = heroes.firstOrNull() ?: return
        hero.walkPhase += dt * 2.2f
        hero.castAnim = (sin(elapsedGlobalTime * 1.4f) * 0.25f + 0.25f)
        if (Random.nextFloat() < dt * 7f) {
            val a = Random.nextFloat() * PI.toFloat() * 2f
            val r = 0.8f + Random.nextFloat() * 0.8f
            particles.add(
                ParticleEntity(
                    cos(a) * r, 0.2f + Random.nextFloat() * 0.6f, sin(a) * r,
                    0f, 0.9f + Random.nextFloat() * 0.8f, 0f,
                    0.12f, hero.def.wandGlowColor, 1.1f, 1.1f
                )
            )
        }
        stepParticles(dt)
    }

    private fun stepMatch(dt: Float) {
        matchTimeSec += dt
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }

        // Spawn larger, more frequent minion waves (up to 68 active!)
        waveTimer -= dt
        if (waveTimer <= 0f && minions.size < 68) {
            waveTimer = 15.5f
            spawnMinionWave()
        }

        // Update heroes
        for (hero in heroes) {
            stepHero(hero, dt)
        }

        // Update minions
        for (minion in minions) {
            stepMinion(minion, dt)
        }
        minions.removeAll { !it.isAlive }

        // Update kill streak timer
        if (orderStreakTimer > 0f) {
            orderStreakTimer -= dt
            if (orderStreakTimer <= 0f) orderKillStreak = 0
        }

        // Update towers, nexuses & neutral jungle/Dragon camps
        for (tower in towers) stepTower(tower, dt)
        for (nexus in nexuses) stepNexus(nexus, dt)
        for (monster in monsters) stepMonster(monster, dt)

        // Keep lockedTargetId pointing to best enemy in player attack range for crisp Wild Rift reticle
        playerHero?.let { p ->
            lockedTargetId = if (p.isAlive) findBestEnemyTarget(p, p.def.attackRange + 1.2f)?.id else null
        }

        // Update projectiles, zones, beams, particles, pings, floating text
        stepProjectiles(dt)
        stepZones(dt, dealEffects = true)
        stepBeams(dt)
        stepParticles(dt)
        stepFloatingTexts(dt)
        for (ping in tacticalPings) ping.life -= dt
        tacticalPings.removeAll { it.life <= 0f }

        // Check win condition
        val orderNexus = nexuses.firstOrNull { it.team == Team.ORDER }
        val darkNexus = nexuses.firstOrNull { it.team == Team.DARK }
        if (orderNexus != null && !orderNexus.isAlive) {
            finishMatch(Team.DARK)
        } else if (darkNexus != null && !darkNexus.isAlive) {
            finishMatch(Team.ORDER)
        }
    }

    private fun finishMatch(winner: Team) {
        if (winnerTeam != null) return
        winnerTeam = winner
        mode = AppScreen.MATCH_END
        val won = winner == Team.ORDER
        if (won) audio.playVictory() else audio.playDefeat()
        if (!matchEndNotified) {
            matchEndNotified = true
            val p = playerHero
            onMatchFinished?.invoke(won, p?.kills ?: 0)
        }
    }

    private fun spawnMinionWave() {
        val lanes = listOf(Lane.TOP, Lane.MID, Lane.BOT)
        for (team in Team.entries) {
            val base = if (team == Team.ORDER) ArenaLayout.ORDER_NEXUS else ArenaLayout.DARK_NEXUS
            for (lane in lanes) {
                val offsetSign = if (team == Team.ORDER) 1f else -1f
                // 5 minions per lane per team: 3 melee vanguard + 2 ranged magic casters
                for (i in 0 until 5) {
                    val isCaster = i >= 3
                    val row = if (isCaster) i - 3 else i
                    val lateral = if (isCaster) (row - 0.5f) * 1.9f else (row - 1f) * 1.75f
                    val forward = if (isCaster) 2.6f else 5.2f
                    val ox = when (lane) {
                        Lane.TOP -> base.x + lateral - offsetSign * 2.2f
                        Lane.BOT -> base.x + offsetSign * forward
                        Lane.MID -> base.x + offsetSign * forward + lateral * 0.7f
                    }
                    val oz = when (lane) {
                        Lane.TOP -> base.z + offsetSign * forward
                        Lane.BOT -> base.z + lateral - offsetSign * 2.2f
                        Lane.MID -> base.z + offsetSign * forward - lateral * 0.7f
                    }
                    minions.add(
                        MinionEntity(
                            id = "m_${nextEntityId++}",
                            team = team,
                            lane = lane,
                            isCaster = isCaster,
                            x = ox,
                            z = oz,
                            waypointIndex = 0
                        )
                    )
                }
            }
        }
    }

    private fun stepHero(hero: HeroEntity, dt: Float) {
        if (!hero.isAlive) {
            hero.respawnTimer -= dt
            if (hero.respawnTimer <= 0f) {
                val fountain = if (hero.team == Team.ORDER) ArenaLayout.ORDER_FOUNTAIN else ArenaLayout.DARK_FOUNTAIN
                hero.x = fountain.x + (Random.nextFloat() - 0.5f) * 2.5f
                hero.z = fountain.z + (Random.nextFloat() - 0.5f) * 2.5f
                hero.hp = hero.maxHp
                hero.mana = hero.maxMana
                hero.shield = 0f
                hero.stunTimer = 0f
                hero.slowTimer = 0f
                hero.burnTimer = 0f
                hero.isAlive = true
                spawnBurst(hero.x, 1.0f, hero.z, if (hero.team == Team.ORDER) 0xFFFFD86B.toInt() else 0xFF42F5A7.toInt(), 16, 4f)
            }
            return
        }

        // Passive gold & regen
        if (Random.nextFloat() < dt * 2.5f) hero.gold += 1
        hero.mana = (hero.mana + (12f + hero.level * 1.4f) * dt).coerceAtMost(hero.maxMana)
        hero.hp = (hero.hp + (4.5f + hero.level * 0.6f) * dt).coerceAtMost(hero.maxHp)

        // Cooldowns & timers
        for (i in 0..2) {
            if (hero.skillCooldowns[i] > 0f) hero.skillCooldowns[i] = (hero.skillCooldowns[i] - dt).coerceAtLeast(0f)
        }
        if (hero.flashCooldown > 0f) hero.flashCooldown = (hero.flashCooldown - dt).coerceAtLeast(0f)
        if (hero.healCooldown > 0f) hero.healCooldown = (hero.healCooldown - dt).coerceAtLeast(0f)
        if (hero.attackTimer > 0f) hero.attackTimer -= dt
        if (hero.stunTimer > 0f) hero.stunTimer -= dt
        if (hero.slowTimer > 0f) hero.slowTimer -= dt
        if (hero.speedBuffTimer > 0f) hero.speedBuffTimer -= dt
        if (hero.hitFlash > 0f) hero.hitFlash = (hero.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (hero.castAnim > 0f) hero.castAnim = (hero.castAnim - dt * 3.5f).coerceAtLeast(0f)
        if (hero.lastAttackedTimer > 0f) hero.lastAttackedTimer -= dt
        if (hero.shieldTimer > 0f) {
            hero.shieldTimer -= dt
            if (hero.shieldTimer <= 0f) hero.shield = 0f
        }

        // Burn DoT
        if (hero.burnTimer > 0f) {
            hero.burnTimer -= dt
            applyDamageToHero(hero, hero.burnDps * dt, hero.burnSourceId, if (hero.team == Team.ORDER) Team.DARK else Team.ORDER, showText = false)
        }

        // Fountain rapid heal
        val fountain = if (hero.team == Team.ORDER) ArenaLayout.ORDER_FOUNTAIN else ArenaLayout.DARK_FOUNTAIN
        if (dist(hero.x, hero.z, fountain.x, fountain.z) < 5.5f) {
            hero.hp = (hero.hp + hero.maxHp * 0.25f * dt).coerceAtMost(hero.maxHp)
            hero.mana = (hero.mana + hero.maxMana * 0.35f * dt).coerceAtMost(hero.maxMana)
        }

        // Recall channeling
        if (hero.recallTimer > 0f) {
            hero.recallTimer -= dt
            if (Random.nextFloat() < dt * 16f) {
                particles.add(
                    ParticleEntity(
                        hero.x + (Random.nextFloat() - 0.5f) * 1.4f, 0.2f, hero.z + (Random.nextFloat() - 0.5f) * 1.4f,
                        0f, 3.2f, 0f, 0.14f, 0xFF66C7FF.toInt(), 0.7f, 0.7f
                    )
                )
            }
            if (hero.recallTimer <= 0f) {
                hero.x = fountain.x
                hero.z = fountain.z
                hero.hp = (hero.hp + hero.maxHp * 0.35f).coerceAtMost(hero.maxHp)
                spawnBurst(hero.x, 1.0f, hero.z, 0xFF66D9FF.toInt(), 18, 4.5f)
                if (hero.isPlayer) audio.playHeal()
            }
        }

        if (hero.stunTimer > 0f) {
            hero.isMoving = false
            return
        }

        if (hero.isPlayer) {
            stepPlayerControl(hero, dt)
        } else {
            stepAiHero(hero, dt)
        }
    }

    private fun stepPlayerControl(hero: HeroEntity, dt: Float) {
        val jx = joyX
        val jy = joyY
        val mag = sqrt(jx * jx + jy * jy)
        if (mag > 0.10f) {
            hero.recallTimer = 0f
            val nx = jx / max(mag, 1f)
            val ny = jy / max(mag, 1f)
            // Joystick up (+ny) moves forward in camera space; right (+nx) moves right in camera space
            val worldDx = ny * camFwdX + nx * camRightX
            val worldDz = ny * camFwdZ + nx * camRightZ
            val speed = hero.effectiveMoveSpeed * min(mag, 1f)
            val resolved = ArenaLayout.resolveCollision(hero.x + worldDx * speed * dt, hero.z + worldDz * speed * dt, 0.75f)
            hero.x = resolved.x
            hero.z = resolved.z
            hero.facingAngle = atan2(worldDx, worldDz)
            hero.isMoving = true
            hero.walkPhase += dt * 11f
        } else {
            hero.isMoving = false
        }

        if (basicAttackHeld) {
            tryBasicAttack(hero)
        }
    }

    private fun stepAiHero(hero: HeroEntity, dt: Float) {
        // AI auto-buys upgrades when rich
        tryAutoUpgrade(hero)

        val hpRatio = hero.hp / hero.maxHp
        val fountain = if (hero.team == Team.ORDER) ArenaLayout.ORDER_FOUNTAIN else ArenaLayout.DARK_FOUNTAIN
        if (hpRatio < 0.28f) hero.aiRetreating = true
        if (hpRatio > 0.78f) hero.aiRetreating = false

        if (hero.aiRetreating) {
            moveHeroToward(hero, fountain.x, fountain.z, dt)
            return
        }

        val target = findBestEnemyTarget(hero, 12.5f)
        if (target != null) {
            val d = dist(hero.x, hero.z, target.x, target.z)
            hero.facingAngle = atan2(target.x - hero.x, target.z - hero.z)

            // Try casting skills tactically
            if (d <= 9.5f && Random.nextFloat() < dt * 1.4f) {
                val slotIdx = listOf(2, 0, 1).firstOrNull { idx ->
                    val sk = hero.def.skills[idx]
                    hero.skillCooldowns[idx] <= 0f && hero.mana >= sk.manaCost
                }
                if (slotIdx != null) {
                    castSkill(hero, SkillSlot.entries[slotIdx])
                }
            }

            // Avoid diving enemy tower solo at low HP
            val underEnemyTower = isInsideEnemyTower(hero.x, hero.z, hero.team) && !hasAlliedMinionUnderTower(hero.x, hero.z, hero.team)
            if (underEnemyTower && hpRatio < 0.72f) {
                moveHeroToward(hero, fountain.x, fountain.z, dt)
                return
            }

            if (d <= hero.def.attackRange * 0.92f) {
                hero.isMoving = false
                tryBasicAttack(hero)
            } else {
                moveHeroToward(hero, target.x, target.z, dt)
            }
        } else {
            // Allied AI responds to active ATTACK or DRAGON tactical pings!
            val rallyPing = if (hero.team == Team.ORDER) {
                tacticalPings.lastOrNull { it.type == PingType.ATTACK || it.type == PingType.DRAGON }
            } else null
            if (rallyPing != null && dist(hero.x, hero.z, rallyPing.x, rallyPing.z) < 42f && dist(hero.x, hero.z, rallyPing.x, rallyPing.z) > 3.5f) {
                moveHeroToward(hero, rallyPing.x, rallyPing.z, dt)
            } else {
                // March down assigned lane
                val path = ArenaLayout.lanePath(hero.lane, hero.team)
                val wp = path[hero.waypointIndex.coerceIn(0, path.lastIndex)]
                if (dist(hero.x, hero.z, wp.x, wp.z) < 3.2f && hero.waypointIndex < path.lastIndex) {
                    hero.waypointIndex++
                }
                moveHeroToward(hero, wp.x, wp.z, dt)
            }
        }
    }

    private fun tryAutoUpgrade(hero: HeroEntity) {
        if (hero.gold >= 160 && hero.wandLevel < 3) {
            purchaseUpgrade(hero, "wand")
        } else if (hero.gold >= 160 && hero.cloakLevel < 3) {
            purchaseUpgrade(hero, "cloak")
        } else if (hero.gold >= 140 && hero.bootsLevel < 3) {
            purchaseUpgrade(hero, "boots")
        }
    }

    private fun moveHeroToward(hero: HeroEntity, tx: Float, tz: Float, dt: Float) {
        val dx = tx - hero.x
        val dz = tz - hero.z
        val d = sqrt(dx * dx + dz * dz)
        if (d < 0.35f) {
            hero.isMoving = false
            return
        }
        val nx = dx / d
        val nz = dz / d
        val resolved = ArenaLayout.resolveCollision(hero.x + nx * hero.effectiveMoveSpeed * dt, hero.z + nz * hero.effectiveMoveSpeed * dt, 0.75f)
        hero.x = resolved.x
        hero.z = resolved.z
        hero.facingAngle = atan2(nx, nz)
        hero.isMoving = true
        hero.walkPhase += dt * 9.5f
    }

    private fun stepMinion(m: MinionEntity, dt: Float) {
        if (!m.isAlive) return
        if (m.hitFlash > 0f) m.hitFlash = (m.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (m.attackTimer > 0f) m.attackTimer -= dt
        if (m.slowTimer > 0f) m.slowTimer -= dt
        if (m.stunTimer > 0f) {
            m.stunTimer -= dt
            return
        }

        val target = findBestMinionTarget(m, 8.5f)
        if (target != null) {
            val d = dist(m.x, m.z, target.x, target.z)
            m.facingAngle = atan2(target.x - m.x, target.z - m.z)
            if (d <= m.attackRange) {
                if (m.attackTimer <= 0f) {
                    m.attackTimer = 1.05f
                    if (m.isCaster) {
                        projectiles.add(
                            ProjectileEntity(
                                id = "p_${nextEntityId++}",
                                team = m.team,
                                sourceId = m.id,
                                x = m.x, y = 0.9f, z = m.z,
                                targetId = target.id,
                                dirX = (target.x - m.x) / d.coerceAtLeast(0.1f),
                                dirZ = (target.z - m.z) / d.coerceAtLeast(0.1f),
                                speed = 15f,
                                damage = m.attackDamage,
                                radius = 0.6f,
                                colorRgb = if (m.team == Team.ORDER) 0xFFFFB74D.toInt() else 0xFF4BE3A1.toInt(),
                                life = 1.3f,
                                isSkillShot = false
                            )
                        )
                    } else {
                        dealDirectDamage(target.id, m.attackDamage, m.id, m.team)
                        spawnBurst(target.x, 0.8f, target.z, if (m.team == Team.ORDER) 0xFFFFD180.toInt() else 0xFF56F0A8.toInt(), 4, 2.2f)
                    }
                }
            } else {
                val spd = if (m.slowTimer > 0f) 2.5f else 4.1f
                val dx = (target.x - m.x) / d
                val dz = (target.z - m.z) / d
                val res = ArenaLayout.resolveCollision(m.x + dx * spd * dt, m.z + dz * spd * dt, 0.48f)
                m.x = res.x
                m.z = res.z
                m.walkPhase += dt * 8f
            }
        } else {
            val path = ArenaLayout.lanePath(m.lane, m.team)
            val wp = path[m.waypointIndex.coerceIn(0, path.lastIndex)]
            val d = dist(m.x, m.z, wp.x, wp.z)
            if (d < 2.2f && m.waypointIndex < path.lastIndex) m.waypointIndex++
            if (d > 0.3f) {
                val spd = if (m.slowTimer > 0f) 2.5f else 4.2f
                val dx = (wp.x - m.x) / d
                val dz = (wp.z - m.z) / d
                m.facingAngle = atan2(dx, dz)
                val res = ArenaLayout.resolveCollision(m.x + dx * spd * dt, m.z + dz * spd * dt, 0.48f)
                m.x = res.x
                m.z = res.z
                m.walkPhase += dt * 8f
            }
        }

        // Soft separation force so large 5-minion waves form wide living battle lines
        var sepX = 0f
        var sepZ = 0f
        for (other in minions) {
            if (other === m || !other.isAlive) continue
            val dx = m.x - other.x
            val dz = m.z - other.z
            val dSq = dx * dx + dz * dz
            if (dSq > 0.001f && dSq < 1.96f) {
                val d = sqrt(dSq)
                val push = (1.4f - d) * 1.8f
                sepX += (dx / d) * push
                sepZ += (dz / d) * push
            }
        }
        if (sepX != 0f || sepZ != 0f) {
            val res = ArenaLayout.resolveCollision(m.x + sepX * dt, m.z + sepZ * dt, 0.48f)
            m.x = res.x
            m.z = res.z
        }
    }

    private fun stepTower(tower: TowerEntity, dt: Float) {
        if (!tower.isAlive) return
        tower.pulsePhase += dt * 3.2f
        if (tower.hitFlash > 0f) tower.hitFlash = (tower.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (tower.attackTimer > 0f) tower.attackTimer -= dt

        // Prioritize enemy minions over heroes
        val target = findStructureTarget(tower.x, tower.z, tower.team, tower.attackRange)
        tower.targetId = target?.id
        if (target != null && tower.attackTimer <= 0f) {
            tower.attackTimer = 1.25f
            val d = dist(tower.x, tower.z, target.x, target.z).coerceAtLeast(0.1f)
            projectiles.add(
                ProjectileEntity(
                    id = "p_${nextEntityId++}",
                    team = tower.team,
                    sourceId = tower.id,
                    x = tower.x, y = 4.2f, z = tower.z,
                    targetId = target.id,
                    dirX = (target.x - tower.x) / d,
                    dirZ = (target.z - tower.z) / d,
                    speed = 19f,
                    damage = tower.attackDamage,
                    radius = 0.85f,
                    colorRgb = if (tower.team == Team.ORDER) 0xFFFFAE42.toInt() else 0xFF1EFF8E.toInt(),
                    life = 1.4f,
                    isSkillShot = false
                )
            )
            spawnBurst(tower.x, 4.3f, tower.z, if (tower.team == Team.ORDER) 0xFFFFC14D.toInt() else 0xFF28FF9C.toInt(), 5, 2.5f)
        }
    }

    private fun stepNexus(nexus: NexusEntity, dt: Float) {
        if (!nexus.isAlive) return
        if (nexus.hitFlash > 0f) nexus.hitFlash = (nexus.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (nexus.attackTimer > 0f) nexus.attackTimer -= dt
        val target = findStructureTarget(nexus.x, nexus.z, nexus.team, nexus.attackRange)
        nexus.targetId = target?.id
        if (target != null && nexus.attackTimer <= 0f) {
            nexus.attackTimer = 1.1f
            val d = dist(nexus.x, nexus.z, target.x, target.z).coerceAtLeast(0.1f)
            projectiles.add(
                ProjectileEntity(
                    id = "p_${nextEntityId++}",
                    team = nexus.team,
                    sourceId = nexus.id,
                    x = nexus.x, y = 4.8f, z = nexus.z,
                    targetId = target.id,
                    dirX = (target.x - nexus.x) / d,
                    dirZ = (target.z - nexus.z) / d,
                    speed = 21f,
                    damage = nexus.attackDamage,
                    radius = 0.9f,
                    colorRgb = if (nexus.team == Team.ORDER) 0xFFFFD54F.toInt() else 0xFF00FFA0.toInt(),
                    life = 1.5f,
                    isSkillShot = false
                )
            )
        }
    }

    fun playerTriggerBasicAttack(mode: AttackTargetMode = AttackTargetMode.AUTO) {
        synchronized(this) {
            val hero = playerHero ?: return
            if (this.mode != AppScreen.PLAYING || isPaused || !hero.isAlive) return
            tryBasicAttack(hero, mode)
        }
    }

    fun playerCastFlash() {
        synchronized(this) {
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused || !hero.isAlive || hero.flashCooldown > 0f) return
            hero.flashCooldown = 18f
            val mag = sqrt(joyX * joyX + joyY * joyY)
            val dx: Float
            val dz: Float
            if (mag > 0.12f) {
                val nx = joyX / mag
                val ny = joyY / mag
                dx = ny * camFwdX + nx * camRightX
                dz = ny * camFwdZ + nx * camRightZ
            } else {
                dx = sin(hero.facingAngle)
                dz = cos(hero.facingAngle)
            }
            spawnBurst(hero.x, 1.2f, hero.z, 0xFFFFE57F.toInt(), 16, 4.8f)
            val res = ArenaLayout.resolveCollision(hero.x + dx * 7.8f, hero.z + dz * 7.8f, 0.75f)
            hero.x = res.x
            hero.z = res.z
            hero.facingAngle = atan2(dx, dz)
            hero.recallTimer = 0f
            spawnBurst(hero.x, 1.2f, hero.z, 0xFFFFF59D.toInt(), 20, 5.2f)
            audio.playCast(1.5f)
            onHaptic?.invoke(1)
            addFloatingText(hero.x, 2.7f, hero.z, "Aparatar!", 0xFFFFE57F.toInt(), 1.05f)
        }
    }

    fun playerCastHealSpell() {
        synchronized(this) {
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused || !hero.isAlive || hero.healCooldown > 0f) return
            hero.healCooldown = 24f
            val healAmt = hero.maxHp * 0.28f + 90f
            for (ally in heroes) {
                if (ally.team == hero.team && ally.isAlive && dist(hero.x, hero.z, ally.x, ally.z) <= 8.5f) {
                    ally.hp = (ally.hp + healAmt).coerceAtMost(ally.maxHp)
                    ally.speedBuffFactor = 1.32f
                    ally.speedBuffTimer = 2.6f
                    spawnBurst(ally.x, 1.2f, ally.z, 0xFF47F59E.toInt(), 16, 4.2f)
                    addFloatingText(ally.x, 2.6f, ally.z, "+${healAmt.toInt()}", 0xFF47F59E.toInt(), 1.15f)
                }
            }
            effectZones.add(
                EffectZoneEntity(hero.x, hero.z, 4.2f, 0.75f, 0.75f, 0xFF47F59E.toInt(), hero.team, hero.id, isRingOnly = true)
            )
            audio.playHeal()
            onHaptic?.invoke(1)
        }
    }

    fun updateSkillAim(slot: SkillSlot, screenDragX: Float, screenDragY: Float, cancelling: Boolean) {
        synchronized(this) {
            val hero = playerHero ?: return
            val sk = hero.def.skills.getOrNull(slot.ordinal) ?: return
            if (mode != AppScreen.PLAYING || !hero.isAlive || hero.skillCooldowns[slot.ordinal] > 0f || hero.mana < sk.manaCost) {
                aimPreview = AimPreviewState()
                return
            }
            val mag = sqrt(screenDragX * screenDragX + screenDragY * screenDragY)
            val dx: Float
            val dz: Float
            if (mag > 0.12f) {
                val nx = screenDragX / max(mag, 1f)
                val ny = screenDragY / max(mag, 1f)
                dx = ny * camFwdX + nx * camRightX
                dz = ny * camFwdZ + nx * camRightZ
            } else {
                val target = findBestEnemyTarget(hero, sk.range + 1.5f)
                if (target != null) {
                    val d = dist(hero.x, hero.z, target.x, target.z).coerceAtLeast(0.1f)
                    dx = (target.x - hero.x) / d
                    dz = (target.z - hero.z) / d
                } else {
                    dx = sin(hero.facingAngle)
                    dz = cos(hero.facingAngle)
                }
            }
            aimPreview = AimPreviewState(
                active = true,
                slot = slot,
                dirX = dx,
                dirZ = dz,
                range = if (sk.range > 0f) sk.range else sk.radius,
                radius = sk.radius,
                distFraction = if (mag > 0.12f) mag.coerceIn(0.25f, 1f) else 0.72f,
                effectType = sk.effectType,
                colorRgb = sk.colorRgb,
                cancelling = cancelling
            )
        }
    }

    fun releaseSkillAim(slot: SkillSlot) {
        synchronized(this) {
            val preview = aimPreview
            aimPreview = AimPreviewState()
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused || !hero.isAlive) return
            if (preview.active && preview.cancelling) return
            if (preview.active && preview.slot == slot) {
                castSkill(hero, slot, preview.dirX, preview.dirZ, preview.distFraction)
            } else {
                castSkill(hero, slot)
            }
        }
    }

    fun playerCastSkill(slot: SkillSlot) {
        synchronized(this) {
            aimPreview = AimPreviewState()
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused || !hero.isAlive) return
            castSkill(hero, slot)
        }
    }

    fun playerRecall() {
        synchronized(this) {
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused || !hero.isAlive) return
            hero.recallTimer = 2.6f
            addFloatingText(hero.x, 2.5f, hero.z, "Retornando...", 0xFF82D4FF.toInt(), 1.0f)
            audio.playCast(1.3f)
        }
    }

    fun sendPing(type: PingType, worldX: Float? = null, worldZ: Float? = null) {
        synchronized(this) {
            if (mode != AppScreen.PLAYING) return
            val hero = playerHero
            val tx: Float
            val tz: Float
            when {
                worldX != null && worldZ != null -> {
                    tx = worldX.coerceIn(-48f, 48f)
                    tz = worldZ.coerceIn(-48f, 48f)
                }
                type == PingType.DRAGON -> {
                    tx = ArenaLayout.DRAGON_PIT.x
                    tz = ArenaLayout.DRAGON_PIT.z
                }
                else -> {
                    tx = hero?.x ?: 0f
                    tz = hero?.z ?: 0f
                }
            }
            if (tacticalPings.size >= 4) tacticalPings.removeAt(0)
            tacticalPings.add(TacticalPing(nextPingId++, tx, tz, type, life = 4.2f, maxLife = 4.2f))
            showBanner("SINAL: ${type.label}", isEnemy = type == PingType.CAUTION, duration = 2.0f)
            audio.playPing(urgent = type != PingType.CAUTION)
            onHaptic?.invoke(1)
        }
    }

    fun sendMinimapPing(nx: Float, nz: Float) {
        // Inverse of toMinimap(x, z): u = 0.5 + (-x + z)/184, v = 0.5 - (x + z)/184
        val du = (nx.coerceIn(0.05f, 0.95f) - 0.5f) * 184f
        val dv = (0.5f - nz.coerceIn(0.05f, 0.95f)) * 184f
        val wx = (dv - du) * 0.5f
        val wz = (dv + du) * 0.5f
        val nearDragon = dist(wx, wz, ArenaLayout.DRAGON_PIT.x, ArenaLayout.DRAGON_PIT.z) < 11f
        sendPing(if (nearDragon) PingType.DRAGON else PingType.CAUTION, wx, wz)
    }

    fun playerBuyUpgrade(id: String) {
        synchronized(this) {
            val hero = playerHero ?: return
            if (mode != AppScreen.PLAYING || isPaused) return
            if (purchaseUpgrade(hero, id)) {
                audio.playUpgrade()
                onHaptic?.invoke(1)
                addFloatingText(hero.x, 2.6f, hero.z, "Melhoria!", 0xFFFFE066.toInt(), 1.15f)
                spawnBurst(hero.x, 1.0f, hero.z, 0xFFFFD85A.toInt(), 16, 4.2f)
            }
        }
    }

    private fun purchaseUpgrade(hero: HeroEntity, id: String): Boolean {
        val def = SHOP_UPGRADES.firstOrNull { it.id == id } ?: return false
        val current = when (id) {
            "wand" -> hero.wandLevel
            "cloak" -> hero.cloakLevel
            "boots" -> hero.bootsLevel
            else -> 3
        }
        if (current >= def.maxLevel) return false
        val cost = def.baseCost + current * 90
        if (hero.gold < cost) return false
        hero.gold -= cost
        when (id) {
            "wand" -> hero.wandLevel++
            "cloak" -> {
                hero.cloakLevel++
                hero.maxHp += 180f
                hero.hp = (hero.hp + 180f).coerceAtMost(hero.maxHp)
            }
            "boots" -> hero.bootsLevel++
        }
        return true
    }

    private fun tryBasicAttack(hero: HeroEntity, targetMode: AttackTargetMode = AttackTargetMode.AUTO) {
        if (hero.attackTimer > 0f || hero.stunTimer > 0f) return
        val target = findBestEnemyTarget(hero, hero.def.attackRange, targetMode)
        hero.attackTimer = hero.def.attackCooldown
        hero.castAnim = 1.0f
        hero.recallTimer = 0f

        val dirX: Float
        val dirZ: Float
        if (target != null) {
            val d = dist(hero.x, hero.z, target.x, target.z).coerceAtLeast(0.1f)
            dirX = (target.x - hero.x) / d
            dirZ = (target.z - hero.z) / d
            hero.facingAngle = atan2(dirX, dirZ)
            if (hero.isPlayer) lockedTargetId = target.id
        } else {
            dirX = sin(hero.facingAngle)
            dirZ = cos(hero.facingAngle)
        }

        val buffMult = if ((hero.team == Team.ORDER && orderHasDragonBuff) || (hero.team == Team.DARK && darkHasDragonBuff)) 1.20f else 1.0f
        val dmg = hero.def.attackDamage * hero.damageMultiplier * buffMult
        projectiles.add(
            ProjectileEntity(
                id = "p_${nextEntityId++}",
                team = hero.team,
                sourceId = hero.id,
                x = hero.x + dirX * 0.7f,
                y = 1.3f,
                z = hero.z + dirZ * 0.7f,
                targetId = target?.id,
                dirX = dirX,
                dirZ = dirZ,
                speed = 24f,
                damage = dmg,
                radius = 0.65f,
                colorRgb = hero.def.wandGlowColor,
                life = 0.9f,
                isSkillShot = target == null
            )
        )
        if (hero.isPlayer) audio.playCast(1.1f + Random.nextFloat() * 0.15f)
    }

    private fun castSkill(
        hero: HeroEntity,
        slot: SkillSlot,
        overrideDirX: Float? = null,
        overrideDirZ: Float? = null,
        distFraction: Float = 1f
    ) {
        val idx = slot.ordinal
        val sk = hero.def.skills.getOrNull(idx) ?: return
        if (hero.skillCooldowns[idx] > 0f || hero.mana < sk.manaCost || hero.stunTimer > 0f) return

        hero.skillCooldowns[idx] = sk.cooldown
        hero.mana -= sk.manaCost
        hero.castAnim = 1.0f
        hero.recallTimer = 0f

        val aimTarget = if (overrideDirX == null && sk.range > 0f) findBestEnemyTarget(hero, sk.range + 1.5f) else null
        val dirX: Float
        val dirZ: Float
        val targetX: Float
        val targetZ: Float
        if (overrideDirX != null && overrideDirZ != null) {
            dirX = overrideDirX
            dirZ = overrideDirZ
            val d = (sk.range * distFraction).coerceIn(1.5f, sk.range.coerceAtLeast(1.5f))
            targetX = hero.x + dirX * d
            targetZ = hero.z + dirZ * d
            hero.facingAngle = atan2(dirX, dirZ)
        } else if (aimTarget != null) {
            val d = dist(hero.x, hero.z, aimTarget.x, aimTarget.z).coerceAtLeast(0.1f)
            dirX = (aimTarget.x - hero.x) / d
            dirZ = (aimTarget.z - hero.z) / d
            val clampedDist = min(d, sk.range)
            targetX = hero.x + dirX * clampedDist
            targetZ = hero.z + dirZ * clampedDist
            hero.facingAngle = atan2(dirX, dirZ)
        } else {
            dirX = sin(hero.facingAngle)
            dirZ = cos(hero.facingAngle)
            targetX = hero.x + dirX * min(sk.range, 6.5f)
            targetZ = hero.z + dirZ * min(sk.range, 6.5f)
        }

        val scaledDmg = sk.baseDamage * hero.damageMultiplier
        if (hero.isPlayer) {
            if (slot == SkillSlot.E) audio.playSpellHeavy() else audio.playCast(0.85f)
            onHaptic?.invoke(if (slot == SkillSlot.E) 2 else 1)
            screenShake = max(screenShake, if (slot == SkillSlot.E) 0.45f else 0.2f)
        }

        when (sk.effectType) {
            SkillEffectType.PROJECTILE -> {
                projectiles.add(
                    ProjectileEntity(
                        id = "p_${nextEntityId++}",
                        team = hero.team,
                        sourceId = hero.id,
                        x = hero.x + dirX * 0.8f, y = 1.35f, z = hero.z + dirZ * 0.8f,
                        targetId = aimTarget?.id,
                        dirX = dirX, dirZ = dirZ,
                        speed = 25f,
                        damage = scaledDmg,
                        radius = sk.radius,
                        colorRgb = sk.colorRgb,
                        life = sk.range / 22f + 0.15f,
                        isSkillShot = aimTarget == null,
                        stunDuration = sk.stunDuration,
                        slowDuration = sk.slowDuration
                    )
                )
                spawnBurst(hero.x + dirX, 1.3f, hero.z + dirZ, sk.colorRgb, 10, 3.6f)
            }

            SkillEffectType.BEAM -> {
                val endX = hero.x + dirX * sk.range
                val endZ = hero.z + dirZ * sk.range
                spawnBeam(hero.x, hero.z, endX, endZ, sk.colorRgb, if (slot == SkillSlot.E) 0.52f else 0.34f, 0.48f)
                damageAlongLine(hero, hero.x, hero.z, endX, endZ, sk.radius, scaledDmg, sk.stunDuration, sk.slowDuration, sk.colorRgb)
                spawnBurst(endX, 1.2f, endZ, sk.colorRgb, 18, 5.2f)
            }

            SkillEffectType.AOE_BURST -> {
                val cx = if (sk.range > 0f) targetX else hero.x
                val cz = if (sk.range > 0f) targetZ else hero.z
                effectZones.add(
                    EffectZoneEntity(cx, cz, sk.radius, 0.9f, 0.9f, sk.colorRgb, hero.team, hero.id, isRingOnly = true)
                )
                damageInCircle(hero, cx, cz, sk.radius, scaledDmg, sk.stunDuration, sk.slowDuration, sk.colorRgb)
                spawnBurst(cx, 1.1f, cz, sk.colorRgb, 24, 6.0f)
            }

            SkillEffectType.SHIELD_HEAL -> {
                effectZones.add(
                    EffectZoneEntity(hero.x, hero.z, sk.radius, 0.95f, 0.95f, sk.colorRgb, hero.team, hero.id, isRingOnly = true)
                )
                for (ally in heroes) {
                    if (ally.team == hero.team && ally.isAlive && dist(hero.x, hero.z, ally.x, ally.z) <= sk.radius) {
                        if (sk.healAmount > 0f) {
                            val heal = sk.healAmount * (1f + (hero.level - 1) * 0.1f)
                            ally.hp = (ally.hp + heal).coerceAtMost(ally.maxHp)
                            addFloatingText(ally.x, 2.4f, ally.z, "+${heal.toInt()}", 0xFF47F59E.toInt(), 1.05f)
                        }
                        if (sk.shieldAmount > 0f) {
                            ally.shield = max(ally.shield, sk.shieldAmount * (1f + (hero.level - 1) * 0.08f))
                            ally.shieldTimer = 4.2f
                        }
                        if (sk.speedBoost > 1f) {
                            ally.speedBuffFactor = sk.speedBoost
                            ally.speedBuffTimer = 3.5f
                        }
                    }
                }
                if (scaledDmg > 0f) {
                    damageInCircle(hero, hero.x, hero.z, sk.radius, scaledDmg, sk.stunDuration, sk.slowDuration, sk.colorRgb)
                }
                spawnBurst(hero.x, 1.2f, hero.z, sk.colorRgb, 24, 5.5f)
                if (hero.isPlayer) audio.playHeal()
            }

            SkillEffectType.DASH_BLAST -> {
                val res = ArenaLayout.resolveCollision(targetX, targetZ, 0.75f)
                spawnBurst(hero.x, 1.0f, hero.z, sk.colorRgb, 14, 4.2f)
                hero.x = res.x
                hero.z = res.z
                if (sk.shieldAmount > 0f) {
                    hero.shield = max(hero.shield, sk.shieldAmount)
                    hero.shieldTimer = 3.2f
                }
                if (sk.speedBoost > 1f) {
                    hero.speedBuffFactor = sk.speedBoost
                    hero.speedBuffTimer = 2.6f
                }
                effectZones.add(
                    EffectZoneEntity(hero.x, hero.z, sk.radius, 0.85f, 0.85f, sk.colorRgb, hero.team, hero.id, isRingOnly = true)
                )
                damageInCircle(hero, hero.x, hero.z, sk.radius, scaledDmg, sk.stunDuration, sk.slowDuration, sk.colorRgb)
                spawnBurst(hero.x, 1.1f, hero.z, sk.colorRgb, 20, 5.2f)
            }

            SkillEffectType.GROUND_ZONE -> {
                val cx = if (sk.range > 0f) targetX else hero.x
                val cz = if (sk.range > 0f) targetZ else hero.z
                effectZones.add(
                    EffectZoneEntity(
                        x = cx, z = cz, radius = sk.radius,
                        maxLife = 4.0f, life = 4.0f,
                        colorRgb = sk.colorRgb, team = hero.team, sourceId = hero.id,
                        dps = scaledDmg / 3.2f,
                        healPerSec = sk.healAmount / 3.5f,
                        slowDuration = sk.slowDuration,
                        isRingOnly = false
                    )
                )
                spawnBurst(cx, 0.8f, cz, sk.colorRgb, 18, 4.4f)
            }
        }
    }

    private fun damageAlongLine(
        source: HeroEntity, x1: Float, z1: Float, x2: Float, z2: Float,
        halfWidth: Float, damage: Float, stun: Float, slow: Float, color: Int
    ) {
        val lx = x2 - x1
        val lz = z2 - z1
        val lenSq = (lx * lx + lz * lz).coerceAtLeast(0.01f)
        for (h in heroes) {
            if (h.team == source.team || !h.isAlive) continue
            val t = (((h.x - x1) * lx + (h.z - z1) * lz) / lenSq).coerceIn(0f, 1f)
            val px = x1 + t * lx
            val pz = z1 + t * lz
            if (dist(h.x, h.z, px, pz) <= halfWidth + 0.8f) {
                applyDamageToHero(h, damage, source.id, source.team)
                if (stun > 0f) h.stunTimer = max(h.stunTimer, stun)
                if (slow > 0f) h.slowTimer = max(h.slowTimer, slow)
                spawnBurst(h.x, 1.2f, h.z, color, 8, 3.8f)
            }
        }
        for (m in minions) {
            if (m.team == source.team || !m.isAlive) continue
            val t = (((m.x - x1) * lx + (m.z - z1) * lz) / lenSq).coerceIn(0f, 1f)
            if (dist(m.x, m.z, x1 + t * lx, z1 + t * lz) <= halfWidth + 0.6f) {
                applyDamageToMinion(m, damage, source.id, source.team)
                if (stun > 0f) m.stunTimer = max(m.stunTimer, stun)
            }
        }
        for (mon in monsters) {
            if (!mon.isAlive) continue
            val t = (((mon.x - x1) * lx + (mon.z - z1) * lz) / lenSq).coerceIn(0f, 1f)
            if (dist(mon.x, mon.z, x1 + t * lx, z1 + t * lz) <= halfWidth + 1.1f) {
                applyDamageToMonster(mon, damage, source.id, source.team)
            }
        }
    }

    private fun damageInCircle(
        source: HeroEntity, cx: Float, cz: Float, radius: Float,
        damage: Float, stun: Float, slow: Float, color: Int
    ) {
        for (h in heroes) {
            if (h.team == source.team || !h.isAlive) continue
            if (dist(h.x, h.z, cx, cz) <= radius + 0.7f) {
                applyDamageToHero(h, damage, source.id, source.team)
                if (stun > 0f) h.stunTimer = max(h.stunTimer, stun)
                if (slow > 0f) h.slowTimer = max(h.slowTimer, slow)
                spawnBurst(h.x, 1.2f, h.z, color, 8, 3.5f)
            }
        }
        for (m in minions) {
            if (m.team == source.team || !m.isAlive) continue
            if (dist(m.x, m.z, cx, cz) <= radius + 0.5f) {
                applyDamageToMinion(m, damage, source.id, source.team)
            }
        }
        for (mon in monsters) {
            if (!mon.isAlive) continue
            if (dist(mon.x, mon.z, cx, cz) <= radius + 1.2f) {
                applyDamageToMonster(mon, damage, source.id, source.team)
            }
        }
        for (tw in towers) {
            if (tw.team != source.team && tw.isAlive && dist(tw.x, tw.z, cx, cz) <= radius + 1.2f) {
                applyDamageToTower(tw, damage * 0.65f, source.id, source.team)
            }
        }
        for (nx in nexuses) {
            if (nx.team != source.team && nx.isAlive && dist(nx.x, nx.z, cx, cz) <= radius + 1.6f) {
                applyDamageToNexus(nx, damage * 0.6f, source.id, source.team)
            }
        }
    }

    private fun stepProjectiles(dt: Float) {
        for (p in projectiles) {
            if (!p.alive) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.alive = false
                continue
            }

            if (!p.isSkillShot && p.targetId != null) {
                val pos = findEntityPos(p.targetId!!)
                if (pos != null) {
                    val d = dist(p.x, p.z, pos.x, pos.z).coerceAtLeast(0.01f)
                    p.dirX = (pos.x - p.x) / d
                    p.dirZ = (pos.z - p.z) / d
                    if (d < 0.95f) {
                        dealDirectDamage(p.targetId!!, p.damage, p.sourceId, p.team, p.stunDuration, p.slowDuration)
                        spawnBurst(p.x, p.y, p.z, p.colorRgb, 7, 3.4f)
                        p.alive = false
                        continue
                    }
                }
            }

            p.x += p.dirX * p.speed * dt
            p.z += p.dirZ * p.speed * dt
            if (Random.nextFloat() < 0.5f) {
                particles.add(
                    ParticleEntity(p.x, p.y, p.z, 0f, 0.4f, 0f, 0.16f, p.colorRgb, 0.25f, 0.25f)
                )
            }

            if (p.isSkillShot) {
                // Check hit against enemy heroes, minions, towers, nexuses
                val hitHero = heroes.firstOrNull { it.team != p.team && it.isAlive && dist(p.x, p.z, it.x, it.z) <= p.radius + 0.6f }
                if (hitHero != null) {
                    applyDamageToHero(hitHero, p.damage, p.sourceId, p.team)
                    if (p.stunDuration > 0f) hitHero.stunTimer = max(hitHero.stunTimer, p.stunDuration)
                    if (p.slowDuration > 0f) hitHero.slowTimer = max(hitHero.slowTimer, p.slowDuration)
                    spawnBurst(p.x, p.y, p.z, p.colorRgb, 12, 4.2f)
                    p.alive = false
                    continue
                }
                val hitMinion = minions.firstOrNull { it.team != p.team && it.isAlive && dist(p.x, p.z, it.x, it.z) <= p.radius + 0.4f }
                if (hitMinion != null) {
                    applyDamageToMinion(hitMinion, p.damage, p.sourceId, p.team)
                    spawnBurst(p.x, p.y, p.z, p.colorRgb, 8, 3.2f)
                    p.alive = false
                    continue
                }
                val hitMonster = monsters.firstOrNull { it.isAlive && dist(p.x, p.z, it.x, it.z) <= p.radius + 1.2f }
                if (hitMonster != null) {
                    applyDamageToMonster(hitMonster, p.damage, p.sourceId, p.team)
                    spawnBurst(p.x, p.y, p.z, p.colorRgb, 10, 3.8f)
                    p.alive = false
                    continue
                }
                val hitTower = towers.firstOrNull { it.team != p.team && it.isAlive && dist(p.x, p.z, it.x, it.z) <= p.radius + 1.1f }
                if (hitTower != null) {
                    applyDamageToTower(hitTower, p.damage * 0.75f, p.sourceId, p.team)
                    spawnBurst(p.x, p.y, p.z, p.colorRgb, 8, 3.2f)
                    p.alive = false
                    continue
                }
            }
        }
        projectiles.removeAll { !it.alive }
    }

    private fun stepZones(dt: Float, dealEffects: Boolean) {
        for (z in effectZones) {
            z.life -= dt
            if (!dealEffects || z.isRingOnly) continue
            z.tickAccum += dt
            if (z.tickAccum >= 0.45f) {
                z.tickAccum = 0f
                if (z.dps > 0f) {
                    val dmg = z.dps * 0.45f
                    for (h in heroes) {
                        if (h.team != z.team && h.isAlive && dist(h.x, h.z, z.x, z.z) <= z.radius) {
                            applyDamageToHero(h, dmg, z.sourceId, z.team)
                            if (z.slowDuration > 0f) h.slowTimer = max(h.slowTimer, 0.8f)
                        }
                    }
                    for (m in minions) {
                        if (m.team != z.team && m.isAlive && dist(m.x, m.z, z.x, z.z) <= z.radius) {
                            applyDamageToMinion(m, dmg, z.sourceId, z.team)
                        }
                    }
                }
                if (z.healPerSec > 0f) {
                    val heal = z.healPerSec * 0.45f
                    for (h in heroes) {
                        if (h.team == z.team && h.isAlive && dist(h.x, h.z, z.x, z.z) <= z.radius) {
                            h.hp = (h.hp + heal).coerceAtMost(h.maxHp)
                            addFloatingText(h.x, 2.2f, h.z, "+${heal.toInt()}", 0xFF47F59E.toInt(), 0.9f)
                        }
                    }
                }
            }
        }
        effectZones.removeAll { it.life <= 0f }
    }

    private fun stepBeams(dt: Float) {
        for (b in beams) b.life -= dt
        beams.removeAll { it.life <= 0f }
    }

    private fun stepParticles(dt: Float) {
        for (p in particles) {
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 4.2f * dt
        }
        particles.removeAll { it.life <= 0f }
    }

    private fun stepFloatingTexts(dt: Float) {
        for (ft in floatingTexts) {
            ft.life -= dt
            ft.y += 1.6f * dt
        }
        floatingTexts.removeAll { it.life <= 0f }
    }

    private fun dealDirectDamage(targetId: String, damage: Float, sourceId: String, sourceTeam: Team, stun: Float = 0f, slow: Float = 0f) {
        heroes.firstOrNull { it.id == targetId && it.isAlive }?.let {
            applyDamageToHero(it, damage, sourceId, sourceTeam)
            if (stun > 0f) it.stunTimer = max(it.stunTimer, stun)
            if (slow > 0f) it.slowTimer = max(it.slowTimer, slow)
            return
        }
        minions.firstOrNull { it.id == targetId && it.isAlive }?.let {
            applyDamageToMinion(it, damage, sourceId, sourceTeam)
            return
        }
        towers.firstOrNull { it.id == targetId && it.isAlive }?.let {
            applyDamageToTower(it, damage, sourceId, sourceTeam)
            return
        }
        monsters.firstOrNull { it.id == targetId && it.isAlive }?.let {
            applyDamageToMonster(it, damage, sourceId, sourceTeam)
            return
        }
        nexuses.firstOrNull { it.id == targetId && it.isAlive }?.let {
            applyDamageToNexus(it, damage, sourceId, sourceTeam)
        }
    }

    private fun stepMonster(mon: NeutralMonsterEntity, dt: Float) {
        mon.animPhase += dt * (if (mon.kind == MonsterKind.RIVER_DRAGON) 5.5f else 3.2f)
        if (!mon.isAlive) {
            mon.respawnTimer -= dt
            if (mon.respawnTimer <= 0f) {
                mon.isAlive = true
                mon.hp = mon.maxHp
                mon.x = mon.homeX
                mon.z = mon.homeZ
            }
            return
        }
        if (mon.hitFlash > 0f) mon.hitFlash = (mon.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (mon.attackTimer > 0f) mon.attackTimer -= dt

        // Attack nearest hero inside pit aggro radius
        val aggro = if (mon.kind == MonsterKind.RIVER_DRAGON) 10.5f else 7.2f
        val target = heroes.filter { it.isAlive && dist(it.x, it.z, mon.homeX, mon.homeZ) <= aggro }
            .minByOrNull { dist(it.x, it.z, mon.x, mon.z) }
        if (target != null && mon.hp < mon.maxHp) {
            val d = dist(mon.x, mon.z, target.x, target.z).coerceAtLeast(0.1f)
            mon.facingAngle = atan2(target.x - mon.x, target.z - mon.z)
            if (d <= (if (mon.kind == MonsterKind.RIVER_DRAGON) 6.5f else 2.8f)) {
                if (mon.attackTimer <= 0f) {
                    mon.attackTimer = if (mon.kind == MonsterKind.RIVER_DRAGON) 1.35f else 1.25f
                    applyDamageToHero(target, mon.attackDamage, mon.id, if (target.team == Team.ORDER) Team.DARK else Team.ORDER)
                    spawnBurst(target.x, 1.3f, target.z, if (mon.kind == MonsterKind.RIVER_DRAGON) 0xFFFF9100.toInt() else 0xFF7BE085.toInt(), 8, 3.4f)
                }
            } else {
                val spd = 4.0f
                mon.x += ((target.x - mon.x) / d) * spd * dt
                mon.z += ((target.z - mon.z) / d) * spd * dt
            }
        } else {
            // Return smoothly home & regen slowly
            val dh = dist(mon.x, mon.z, mon.homeX, mon.homeZ)
            if (dh > 0.35f) {
                mon.x += ((mon.homeX - mon.x) / dh) * 4.5f * dt
                mon.z += ((mon.homeZ - mon.z) / dh) * 4.5f * dt
            } else {
                mon.hp = (mon.hp + mon.maxHp * 0.06f * dt).coerceAtMost(mon.maxHp)
            }
        }
    }

    private fun applyDamageToMonster(mon: NeutralMonsterEntity, amount: Float, sourceId: String?, sourceTeam: Team) {
        if (!mon.isAlive) return
        mon.hp -= amount
        mon.hitFlash = 1f
        val attacker = heroes.firstOrNull { it.id == sourceId }
        if (attacker != null) {
            attacker.damageDealt += amount
            if (attacker.isPlayer) {
                addFloatingText(mon.x, 2.8f, mon.z, "-${amount.toInt()}", 0xFFFFE57F.toInt(), 1.0f)
            }
        }
        if (mon.hp <= 0f) {
            mon.hp = 0f
            mon.isAlive = false
            mon.respawnTimer = if (mon.kind == MonsterKind.RIVER_DRAGON) 75f else 38f
            spawnBurst(mon.x, 1.8f, mon.z, if (mon.kind == MonsterKind.RIVER_DRAGON) 0xFFFFB74D.toInt() else 0xFF66F29B.toInt(), 30, 7.2f)
            if (attacker != null) {
                attacker.gold += mon.goldReward
                attacker.cs++
                grantXp(attacker, mon.xpReward)
                attacker.hp = (attacker.hp + attacker.maxHp * 0.22f).coerceAtMost(attacker.maxHp)
                attacker.mana = (attacker.mana + attacker.maxMana * 0.35f).coerceAtMost(attacker.maxMana)
                if (attacker.isPlayer) {
                    addFloatingText(attacker.x, 2.9f, attacker.z, "+${mon.goldReward}g!", 0xFFFFDA5E.toInt(), 1.25f)
                }
            }
            if (mon.kind == MonsterKind.RIVER_DRAGON) {
                if (sourceTeam == Team.ORDER) orderHasDragonBuff = true else darkHasDragonBuff = true
                for (h in heroes) {
                    if (h.team == sourceTeam) h.gold += 110
                }
                audio.playKill()
                screenShake = max(screenShake, 0.75f)
                showBanner(
                    if (sourceTeam == Team.ORDER) "DRAGÃO ABATIDO! (+20% DANO)" else "INIMIGOS ABATERAM O DRAGÃO!",
                    sourceTeam == Team.DARK,
                    3.6f
                )
            } else if (attacker?.isPlayer == true) {
                audio.playUpgrade()
            }
        }
    }

    private fun applyDamageToHero(victim: HeroEntity, amount: Float, sourceId: String?, sourceTeam: Team, showText: Boolean = true) {
        if (!victim.isAlive) return
        var rem = amount
        if (victim.shield > 0f) {
            val absorbed = min(victim.shield, rem)
            victim.shield -= absorbed
            rem -= absorbed
        }
        victim.hp -= rem
        victim.hitFlash = 1f
        victim.recallTimer = 0f

        val attacker = heroes.firstOrNull { it.id == sourceId }
        if (attacker != null) {
            attacker.damageDealt += amount
            victim.lastAttackerId = attacker.id
            victim.lastAttackedTimer = 5f
        }

        if (showText && (attacker?.isPlayer == true || victim.isPlayer)) {
            val color = if (victim.isPlayer) 0xFFFF5566.toInt() else 0xFFFFE57F.toInt()
            addFloatingText(victim.x + (Random.nextFloat() - 0.5f) * 0.5f, 2.5f, victim.z, "-${amount.toInt()}", color, if (amount > 120f) 1.25f else 1.0f)
            if (attacker?.isPlayer == true) audio.playHit(amount > 120f)
        }

        if (victim.hp <= 0f) {
            victim.hp = 0f
            victim.isAlive = false
            victim.deaths++
            victim.respawnTimer = 6.0f + victim.level * 1.1f
            spawnBurst(victim.x, 1.4f, victim.z, if (victim.team == Team.ORDER) 0xFFFF6666.toInt() else 0xFF3EF5A2.toInt(), 28, 6.5f)

            val killer = heroes.firstOrNull { it.id == victim.lastAttackerId }
            if (killer != null) {
                killer.kills++
                killer.gold += 140
                grantXp(killer, 130f)
                addFloatingText(killer.x, 2.9f, killer.z, "+140 Galeões", 0xFFFFDA5E.toInt(), 1.2f)
            }
            if (sourceTeam == Team.ORDER) orderKills++ else darkKills++
            audio.playKill()
            screenShake = max(screenShake, 0.55f)
            onHaptic?.invoke(2)

            if (!firstBloodDone) {
                firstBloodDone = true
                showBanner("PRIMEIRO SANGUE!", sourceTeam == Team.DARK, 3.0f)
            } else if (sourceTeam == Team.ORDER) {
                orderKillStreak++
                orderStreakTimer = 10f
                val msg = when {
                    orderKillStreak >= 3 -> "ABATE TRIPLO!"
                    orderKillStreak == 2 -> "ABATE DUPLO!"
                    else -> "BRUXO INIMIGO ELIMINADO!"
                }
                showBanner(msg, false, 2.8f)
            } else {
                val msg = if (victim.isPlayer) "VOCÊ FOI DERROTADO" else "ALIADO ABATIDO"
                showBanner(msg, true, 2.4f)
            }
        }
    }

    private fun applyDamageToMinion(m: MinionEntity, amount: Float, sourceId: String?, sourceTeam: Team) {
        if (!m.isAlive) return
        m.hp -= amount
        m.hitFlash = 1f
        val attacker = heroes.firstOrNull { it.id == sourceId }
        if (attacker != null) attacker.damageDealt += amount
        if (m.hp <= 0f) {
            m.isAlive = false
            spawnBurst(m.x, 0.7f, m.z, 0xFFFFE599.toInt(), 8, 3f)
            if (attacker != null) {
                // Bonus last-hit gold like Wild Rift!
                val gold = if (attacker.isPlayer) 42 else 28
                attacker.gold += gold
                attacker.cs++
                grantXp(attacker, 46f)
                if (attacker.isPlayer) {
                    addFloatingText(m.x, 1.7f, m.z, "+${gold}g", 0xFFFFDF6B.toInt(), 1.0f)
                    audio.playUpgrade()
                }
            }
            // Share minor XP with nearby allied heroes
            for (h in heroes) {
                if (h.team == sourceTeam && h.isAlive && h.id != sourceId && dist(h.x, h.z, m.x, m.z) < 9.5f) {
                    grantXp(h, 24f)
                }
            }
        }
    }

    private fun applyDamageToTower(tw: TowerEntity, amount: Float, sourceId: String?, sourceTeam: Team) {
        if (!tw.isAlive) return
        tw.hp -= amount
        tw.hitFlash = 1f
        val attacker = heroes.firstOrNull { it.id == sourceId }
        if (attacker != null) attacker.damageDealt += amount
        if (tw.hp <= 0f) {
            tw.hp = 0f
            tw.isAlive = false
            if (attacker != null) {
                attacker.towersDestroyed++
                attacker.gold += 160
                grantXp(attacker, 150f)
            }
            for (h in heroes) {
                if (h.team == sourceTeam) h.gold += 75
            }
            spawnBurst(tw.x, 3.0f, tw.z, if (tw.team == Team.ORDER) 0xFFFFB74D.toInt() else 0xFF39F5A5.toInt(), 32, 7.5f)
            screenShake = max(screenShake, 0.65f)
            audio.playTowerDown()
            onHaptic?.invoke(2)
            showBanner(
                if (sourceTeam == Team.ORDER) "TORRE INIMIGA DESTRUÍDA!" else "SUA TORRE CAIU!",
                sourceTeam == Team.DARK,
                3.0f
            )
        }
    }

    private fun applyDamageToNexus(nx: NexusEntity, amount: Float, sourceId: String?, sourceTeam: Team) {
        if (!nx.isAlive) return
        nx.hp -= amount
        nx.hitFlash = 1f
        val attacker = heroes.firstOrNull { it.id == sourceId }
        if (attacker != null) attacker.damageDealt += amount
        if (nx.hp <= 0f) {
            nx.hp = 0f
            nx.isAlive = false
            spawnBurst(nx.x, 3.2f, nx.z, 0xFFFFF0A0.toInt(), 42, 9f)
            screenShake = 1.0f
            audio.playTowerDown()
        }
    }

    private fun grantXp(hero: HeroEntity, amount: Float) {
        if (hero.level >= 10) return
        hero.xp += amount
        while (hero.xp >= hero.xpToNext && hero.level < 10) {
            hero.xp -= hero.xpToNext
            hero.level++
            hero.xpToNext = 120f + hero.level * 55f
            hero.maxHp += 85f
            hero.hp = (hero.hp + 130f).coerceAtMost(hero.maxHp)
            hero.maxMana += 30f
            hero.mana = (hero.mana + 50f).coerceAtMost(hero.maxMana)
            if (hero.isPlayer) {
                addFloatingText(hero.x, 2.9f, hero.z, "NÍVEL ${hero.level}!", 0xFFFFE57F.toInt(), 1.3f)
                spawnBurst(hero.x, 1.0f, hero.z, 0xFFFFE066.toInt(), 20, 4.8f)
                audio.playUpgrade()
            }
        }
    }

    private data class TargetRef(val id: String, val x: Float, val z: Float, val priority: Int)

    private fun findBestEnemyTarget(
        hero: HeroEntity,
        range: Float,
        mode: AttackTargetMode = AttackTargetMode.AUTO
    ): TargetRef? {
        if (mode == AttackTargetMode.MINION) {
            var bestMin: TargetRef? = null
            var bestHp = Float.MAX_VALUE
            for (m in minions) {
                if (m.team == hero.team || !m.isAlive) continue
                if (dist(hero.x, hero.z, m.x, m.z) <= range && m.hp < bestHp) {
                    bestHp = m.hp; bestMin = TargetRef(m.id, m.x, m.z, 1)
                }
            }
            for (mon in monsters) {
                if (!mon.isAlive) continue
                if (dist(hero.x, hero.z, mon.x, mon.z) <= range + 1.0f && mon.hp < bestHp) {
                    bestHp = mon.hp; bestMin = TargetRef(mon.id, mon.x, mon.z, 1)
                }
            }
            if (bestMin != null) return bestMin
        }
        if (mode == AttackTargetMode.TOWER) {
            var bestStruct: TargetRef? = null
            var bestD = Float.MAX_VALUE
            for (tw in towers) {
                if (tw.team == hero.team || !tw.isAlive) continue
                val d = dist(hero.x, hero.z, tw.x, tw.z)
                if (d <= range + 1.2f && d < bestD) { bestD = d; bestStruct = TargetRef(tw.id, tw.x, tw.z, 1) }
            }
            for (nx in nexuses) {
                if (nx.team == hero.team || !nx.isAlive) continue
                val d = dist(hero.x, hero.z, nx.x, nx.z)
                if (d <= range + 2.0f && d < bestD) { bestD = d; bestStruct = TargetRef(nx.id, nx.x, nx.z, 1) }
            }
            if (bestStruct != null) return bestStruct
        }

        var best: TargetRef? = null
        var bestScore = Float.MAX_VALUE
        for (h in heroes) {
            if (h.team == hero.team || !h.isAlive) continue
            val d = dist(hero.x, hero.z, h.x, h.z)
            if (d <= range) {
                val score = d * 0.85f + (h.hp / h.maxHp) * 2.5f
                if (score < bestScore) { bestScore = score; best = TargetRef(h.id, h.x, h.z, 1) }
            }
        }
        if (best != null) return best
        for (m in minions) {
            if (m.team == hero.team || !m.isAlive) continue
            val d = dist(hero.x, hero.z, m.x, m.z)
            if (d <= range && d < bestScore) { bestScore = d; best = TargetRef(m.id, m.x, m.z, 2) }
        }
        for (mon in monsters) {
            if (!mon.isAlive) continue
            val d = dist(hero.x, hero.z, mon.x, mon.z)
            if (d <= range + 0.8f && d < bestScore) { bestScore = d; best = TargetRef(mon.id, mon.x, mon.z, 2) }
        }
        for (tw in towers) {
            if (tw.team == hero.team || !tw.isAlive) continue
            val d = dist(hero.x, hero.z, tw.x, tw.z)
            if (d <= range + 1.2f && d < bestScore) { bestScore = d; best = TargetRef(tw.id, tw.x, tw.z, 3) }
        }
        for (nx in nexuses) {
            if (nx.team == hero.team || !nx.isAlive) continue
            val d = dist(hero.x, hero.z, nx.x, nx.z)
            if (d <= range + 2.0f && d < bestScore) { bestScore = d; best = TargetRef(nx.id, nx.x, nx.z, 3) }
        }
        return best
    }

    private fun findBestMinionTarget(m: MinionEntity, range: Float): TargetRef? {
        var best: TargetRef? = null
        var bestD = range
        for (other in minions) {
            if (other.team == m.team || !other.isAlive) continue
            val d = dist(m.x, m.z, other.x, other.z)
            if (d < bestD) { bestD = d; best = TargetRef(other.id, other.x, other.z, 1) }
        }
        if (best != null) return best
        for (tw in towers) {
            if (tw.team == m.team || !tw.isAlive) continue
            val d = dist(m.x, m.z, tw.x, tw.z)
            if (d < bestD + 1.0f) { bestD = d; best = TargetRef(tw.id, tw.x, tw.z, 2) }
        }
        for (nx in nexuses) {
            if (nx.team == m.team || !nx.isAlive) continue
            val d = dist(m.x, m.z, nx.x, nx.z)
            if (d < bestD + 1.5f) { bestD = d; best = TargetRef(nx.id, nx.x, nx.z, 2) }
        }
        for (h in heroes) {
            if (h.team == m.team || !h.isAlive) continue
            val d = dist(m.x, m.z, h.x, h.z)
            if (d < bestD) { bestD = d; best = TargetRef(h.id, h.x, h.z, 3) }
        }
        return best
    }

    private fun findStructureTarget(sx: Float, sz: Float, team: Team, range: Float): TargetRef? {
        var best: TargetRef? = null
        var bestD = range
        for (m in minions) {
            if (m.team == team || !m.isAlive) continue
            val d = dist(sx, sz, m.x, m.z)
            if (d <= bestD) { bestD = d; best = TargetRef(m.id, m.x, m.z, 1) }
        }
        if (best != null) return best
        for (h in heroes) {
            if (h.team == team || !h.isAlive) continue
            val d = dist(sx, sz, h.x, h.z)
            if (d <= bestD) { bestD = d; best = TargetRef(h.id, h.x, h.z, 2) }
        }
        return best
    }

    private fun isInsideEnemyTower(x: Float, z: Float, team: Team): Boolean =
        towers.any { it.team != team && it.isAlive && dist(x, z, it.x, it.z) <= it.attackRange }

    private fun hasAlliedMinionUnderTower(x: Float, z: Float, team: Team): Boolean =
        minions.any { it.team == team && it.isAlive && dist(x, z, it.x, it.z) <= 8.5f }

    private fun findEntityPos(id: String): Vec2? {
        heroes.firstOrNull { it.id == id && it.isAlive }?.let { return Vec2(it.x, it.z) }
        minions.firstOrNull { it.id == id && it.isAlive }?.let { return Vec2(it.x, it.z) }
        monsters.firstOrNull { it.id == id && it.isAlive }?.let { return Vec2(it.x, it.z) }
        towers.firstOrNull { it.id == id && it.isAlive }?.let { return Vec2(it.x, it.z) }
        nexuses.firstOrNull { it.id == id && it.isAlive }?.let { return Vec2(it.x, it.z) }
        return null
    }

    private fun spawnBeam(x1: Float, z1: Float, x2: Float, z2: Float, color: Int, width: Float, life: Float) {
        beams.add(BeamVisual(x1, z1, x2, z2, color, width, life, life))
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, color: Int, count: Int, speed: Float) {
        if (particles.size > 220) return
        for (i in 0 until count) {
            val a = Random.nextFloat() * PI.toFloat() * 2f
            val s = (0.35f + Random.nextFloat() * 0.65f) * speed
            particles.add(
                ParticleEntity(
                    x = x, y = y, z = z,
                    vx = cos(a) * s,
                    vy = 1.6f + Random.nextFloat() * 3.8f,
                    vz = sin(a) * s,
                    size = 0.14f + Random.nextFloat() * 0.16f,
                    colorRgb = color,
                    maxLife = 0.45f + Random.nextFloat() * 0.35f,
                    life = 0.45f + Random.nextFloat() * 0.35f
                )
            )
        }
    }

    private fun addFloatingText(x: Float, y: Float, z: Float, text: String, colorArgb: Int, scale: Float) {
        if (floatingTexts.size > 28) floatingTexts.removeAt(0)
        floatingTexts.add(WorldFloatingText(nextTextId++, x, y, z, text, colorArgb, 0.95f, 0.95f, scale))
    }

    private fun projectToScreen(x: Float, y: Float, z: Float): Pair<Float, Float>? {
        if (!hasViewProj) return null
        val m = lastViewProj
        val cx = m[0] * x + m[4] * y + m[8] * z + m[12]
        val cy = m[1] * x + m[5] * y + m[9] * z + m[13]
        val cw = m[3] * x + m[7] * y + m[11] * z + m[15]
        if (cw <= 0.1f) return null
        val ndcX = cx / cw
        val ndcY = cy / cw
        if (ndcX < -1.15f || ndcX > 1.15f || ndcY < -1.15f || ndcY > 1.15f) return null
        val sx = (ndcX * 0.5f + 0.5f) * lastViewportW
        val sy = (0.5f - ndcY * 0.5f) * lastViewportH
        return sx to sy
    }

    // Minimap aligned to diagonal camera view on expanded 104x104 map
    private fun toMinimap(x: Float, z: Float): Vec2 {
        val u = (0.5f + (-x + z) / 184f).coerceIn(0.04f, 0.96f)
        val v = (0.5f - (x + z) / 184f).coerceIn(0.04f, 0.96f)
        return Vec2(u, v)
    }

    fun buildHudSnapshot(): HudSnapshot {
        synchronized(this) {
            val p = playerHero
            val bars = mutableListOf<ProjectedBar>()
            val texts = mutableListOf<FloatingTextItem>()
            val dots = mutableListOf<MinimapDot>()

            if (mode == AppScreen.PLAYING || mode == AppScreen.MATCH_END) {
                for (h in heroes) {
                    if (!h.isAlive) continue
                    val mm = toMinimap(h.x, h.z)
                    dots.add(MinimapDot(mm.x, mm.z, h.team, if (h.isPlayer) 4 else 1))
                    projectToScreen(h.x, 3.15f, h.z)?.let { (sx, sy) ->
                        bars.add(
                            ProjectedBar(
                                id = h.id, screenX = sx, screenY = sy,
                                hpFraction = (h.hp / h.maxHp).coerceIn(0f, 1f),
                                shieldFraction = (h.shield / h.maxHp).coerceIn(0f, 1f),
                                team = h.team, isHero = true, isPlayer = h.isPlayer,
                                isStructure = false, label = h.def.shortName, level = h.level,
                                isStunned = h.stunTimer > 0f
                            )
                        )
                    }
                }
                for (m in minions) {
                    val mm = toMinimap(m.x, m.z)
                    dots.add(MinimapDot(mm.x, mm.z, m.team, 0))
                    if (m.hp < m.maxHp) {
                        projectToScreen(m.x, 1.85f, m.z)?.let { (sx, sy) ->
                            bars.add(
                                ProjectedBar(
                                    id = m.id, screenX = sx, screenY = sy,
                                    hpFraction = (m.hp / m.maxHp).coerceIn(0f, 1f),
                                    shieldFraction = 0f, team = m.team,
                                    isHero = false, isPlayer = false, isStructure = false,
                                    label = "", level = 0
                                )
                            )
                        }
                    }
                }
                for (tw in towers) {
                    if (!tw.isAlive) continue
                    val mm = toMinimap(tw.x, tw.z)
                    dots.add(MinimapDot(mm.x, mm.z, tw.team, 2))
                    projectToScreen(tw.x, 5.4f, tw.z)?.let { (sx, sy) ->
                        bars.add(
                            ProjectedBar(
                                id = tw.id, screenX = sx, screenY = sy,
                                hpFraction = (tw.hp / tw.maxHp).coerceIn(0f, 1f),
                                shieldFraction = 0f, team = tw.team,
                                isHero = false, isPlayer = false, isStructure = true,
                                label = "Torre", level = 0
                            )
                        )
                    }
                }
                for (nx in nexuses) {
                    if (!nx.isAlive) continue
                    val mm = toMinimap(nx.x, nx.z)
                    dots.add(MinimapDot(mm.x, mm.z, nx.team, 3))
                    projectToScreen(nx.x, 6.2f, nx.z)?.let { (sx, sy) ->
                        bars.add(
                            ProjectedBar(
                                id = nx.id, screenX = sx, screenY = sy,
                                hpFraction = (nx.hp / nx.maxHp).coerceIn(0f, 1f),
                                shieldFraction = 0f, team = nx.team,
                                isHero = false, isPlayer = false, isStructure = true,
                                label = if (nx.team == Team.ORDER) "Nexus da Ordem" else "Nexus das Trevas", level = 0
                            )
                        )
                    }
                }
                for (mon in monsters) {
                    if (!mon.isAlive) continue
                    val mm = toMinimap(mon.x, mon.z)
                    dots.add(MinimapDot(mm.x, mm.z, Team.DARK, if (mon.kind == MonsterKind.RIVER_DRAGON) 5 else 6))
                    projectToScreen(mon.x, if (mon.kind == MonsterKind.RIVER_DRAGON) 4.4f else 2.8f, mon.z)?.let { (sx, sy) ->
                        bars.add(
                            ProjectedBar(
                                id = mon.id, screenX = sx, screenY = sy,
                                hpFraction = (mon.hp / mon.maxHp).coerceIn(0f, 1f),
                                shieldFraction = 0f, team = Team.DARK,
                                isHero = mon.kind == MonsterKind.RIVER_DRAGON, isPlayer = false,
                                isStructure = mon.kind == MonsterKind.RIVER_DRAGON,
                                label = if (mon.kind == MonsterKind.RIVER_DRAGON) "Dragão" else "Trasgo", level = 0
                            )
                        )
                    }
                }
                for (ft in floatingTexts) {
                    projectToScreen(ft.x, ft.y, ft.z)?.let { (sx, sy) ->
                        texts.add(
                            FloatingTextItem(
                                ft.id, sx, sy, ft.text, ft.colorArgb,
                                (ft.life / ft.maxLife).coerceIn(0f, 1f), ft.scale
                            )
                        )
                    }
                }
            }

            val pSkills = p?.def?.skills?.mapIndexed { idx, sk ->
                val cd = p.skillCooldowns[idx]
                SkillHudState(
                    slot = sk.slot,
                    name = sk.name,
                    cooldownLeft = cd,
                    cooldownTotal = sk.cooldown,
                    manaCost = sk.manaCost,
                    canCast = p.isAlive && cd <= 0f && p.mana >= sk.manaCost && p.stunTimer <= 0f,
                    colorArgb = sk.colorRgb
                )
            } ?: emptyList()

            val pUpgrades = if (p != null) {
                SHOP_UPGRADES.map { def ->
                    val lv = when (def.id) {
                        "wand" -> p.wandLevel
                        "cloak" -> p.cloakLevel
                        "boots" -> p.bootsLevel
                        else -> 0
                    }
                    val cost = def.baseCost + lv * 90
                    UpgradeHudState(def, lv, cost, lv < def.maxLevel && p.gold >= cost)
                }
            } else emptyList()

            val mvpHero = heroes.maxByOrNull { it.kills * 3f + it.towersDestroyed * 4f + it.damageDealt / 500f - it.deaths * 0.7f }
            val rows = heroes.sortedWith(compareBy({ it.team != Team.ORDER }, { -it.kills })).map { h ->
                HeroScoreRow(
                    id = h.id, name = h.def.shortName, team = h.team, isPlayer = h.isPlayer,
                    kills = h.kills, deaths = h.deaths, assists = h.assists,
                    damageDealt = h.damageDealt.toInt(), gold = h.gold, isMvp = h.id == mvpHero?.id,
                    level = h.level, cs = h.cs, isAlive = h.isAlive, respawnSec = h.respawnTimer
                )
            }

            val pMm = if (p != null) toMinimap(p.x, p.z) else Vec2(0.5f, 0.5f)
            val warning = p != null && p.isAlive && towers.any { it.team == Team.DARK && it.isAlive && it.targetId == p.id }
            val dragon = monsters.firstOrNull { it.kind == MonsterKind.RIVER_DRAGON }

            return HudSnapshot(
                matchTimeSec = matchTimeSec,
                orderKills = orderKills,
                darkKills = darkKills,
                playerHp = p?.hp ?: 0f,
                playerMaxHp = p?.maxHp ?: 100f,
                playerShield = p?.shield ?: 0f,
                playerMana = p?.mana ?: 0f,
                playerMaxMana = p?.maxMana ?: 100f,
                playerLevel = p?.level ?: 1,
                playerXpFraction = if (p != null) (p.xp / p.xpToNext).coerceIn(0f, 1f) else 0f,
                playerGold = p?.gold ?: 0,
                playerKills = p?.kills ?: 0,
                playerDeaths = p?.deaths ?: 0,
                playerCs = p?.cs ?: 0,
                playerAlive = p?.isAlive ?: true,
                playerRespawnSec = p?.respawnTimer ?: 0f,
                playerRecalling = (p?.recallTimer ?: 0f) > 0f,
                flashCooldownLeft = p?.flashCooldown ?: 0f,
                healCooldownLeft = p?.healCooldown ?: 0f,
                orderHasDragonBuff = orderHasDragonBuff,
                darkHasDragonBuff = darkHasDragonBuff,
                dragonRespawnSec = if (dragon != null && !dragon.isAlive) dragon.respawnTimer else 0f,
                aimCancelling = aimPreview.active && aimPreview.cancelling,
                activeAimSlot = if (aimPreview.active) aimPreview.slot else null,
                skills = pSkills,
                upgrades = pUpgrades,
                bars = bars,
                floatingTexts = texts,
                minimapDots = dots,
                playerMinimapX = pMm.x,
                playerMinimapZ = pMm.z,
                bannerText = bannerText,
                bannerIsEnemy = bannerIsEnemy,
                towerWarning = warning,
                isPaused = isPaused,
                winnerTeam = winnerTeam,
                scoreboard = rows,
                towersDestroyedByOrder = towers.count { it.team == Team.DARK && !it.isAlive },
                towersDestroyedByDark = towers.count { it.team == Team.ORDER && !it.isAlive },
                fps = currentFps,
                minimapPings = tacticalPings.map { ping ->
                    val pVec = toMinimap(ping.x, ping.z)
                    val kind = when (ping.type) {
                        PingType.ATTACK -> 7
                        PingType.CAUTION -> 8
                        PingType.DRAGON -> 9
                    }
                    MinimapDot(pVec.x, pVec.z, Team.ORDER, kind)
                },
                dragonAlive = dragon?.isAlive ?: false
            )
        }
    }

    private fun dist(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }
}
