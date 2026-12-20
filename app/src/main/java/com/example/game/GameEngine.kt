package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CrimsonFire
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.SolarAmber
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decoupled 60-120fps game loop engine for Car Fire Battle.
 * Runs all simulation state in pixels relative to the current Canvas dimensions.
 */
class GameEngine(
    private val preferences: GamePreferences,
    private val onEvent: (GameEvent) -> Unit
) {
    val input = InputState()

    var width: Float = 0f
        private set
    var height: Float = 0f
        private set
    var entityScale: Float = 1f
        private set

    var phase: GamePhase = GamePhase.TITLE
        private set
    var selectedSkin: CarSkin = preferences.selectedSkin
        private set
    var soundEnabled: Boolean = preferences.soundEnabled
        private set

    // Road & scroll
    var roadOffset: Float = 0f
        private set
    var elapsedTime: Float = 0f
        private set

    // Player
    var playerX: Float = 0f
        private set
    var playerY: Float = 0f
        private set
    var playerTilt: Float = 0f
        private set
    var muzzleFlash: Float = 0f
        private set
    var hitFlash: Float = 0f
        private set
    var screenShake: Float = 0f
        private set
    var score: Int = 0
        private set
    var bestScore: Int = preferences.bestScore
        private set
    var isNewBest: Boolean = false
        private set
    var health: Int = 100
        private set
    val maxHealth: Int = 100
    var level: Int = 1
        private set
    var nitro: Float = 1f
        private set
    var isBoosting: Boolean = false
        private set
    var hasShield: Boolean = false
        private set
    var overdriveTimer: Float = 0f
        private set
    var combo: Int = 1
        private set
    private var comboTimer: Float = 0f
    var kills: Int = 0
        private set
    var missionsCleared: Int = 0
        private set

    var activeMission: Mission? = null
        private set
    private var missionIndex: Int = 0
    var bannerMessage: String? = null
        private set
    private var bannerTimer: Float = 0f

    // Entities
    val enemies = mutableListOf<EnemyCar>()
    val shots = mutableListOf<Projectile>()
    val items = mutableListOf<PowerUpItem>()
    val particles = mutableListOf<Particle>()
    val shockwaves = mutableListOf<Shockwave>()
    val floatingTexts = mutableListOf<FloatingText>()

    private var nextEnemyId = 1L
    private var fireCooldown = 0f
    private var spawnTimer = 0.9f
    private var itemSpawnTimer = 6.5f
    private var nextLevelScore = 500
    private var distanceScoreAccum = 0f

    fun roadBounds(): RoadBounds {
        val roadW = min(width * 0.80f, max(width * 0.56f, 680f)).coerceAtLeast(width * 0.72f).coerceAtMost(width * 0.90f)
        val effectiveW = if (width <= 0f) 320f else roadW
        val left = (width - effectiveW) * 0.5f
        return RoadBounds(left = left, width = effectiveW, right = left + effectiveW)
    }

    fun onViewportResized(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val wasUninitialized = width <= 0f || height <= 0f
        val prevWidth = if (width > 0f) width else w
        width = w
        height = h
        val road = roadBounds()
        entityScale = (road.width / 340f).coerceIn(0.88f, 1.38f)
        playerY = h - 76f * entityScale
        if (wasUninitialized) {
            playerX = w * 0.5f
        } else {
            val ratio = playerX / prevWidth
            playerX = clampPlayerX(ratio * w, road)
        }
    }

    fun selectSkin(skin: CarSkin) {
        selectedSkin = skin
        preferences.selectedSkin = skin
    }

    fun toggleSound() {
        soundEnabled = !soundEnabled
        preferences.soundEnabled = soundEnabled
    }

    fun startGame() {
        score = 0
        isNewBest = false
        health = maxHealth
        level = 1
        nextLevelScore = 500
        nitro = 1f
        isBoosting = false
        hasShield = false
        overdriveTimer = 0f
        combo = 1
        comboTimer = 0f
        kills = 0
        missionsCleared = 0
        missionIndex = 0
        activeMission = buildMission(0)
        bannerMessage = null
        bannerTimer = 0f
        fireCooldown = 0f
        spawnTimer = 0.65f
        itemSpawnTimer = 5.5f
        distanceScoreAccum = 0f
        muzzleFlash = 0f
        hitFlash = 0f
        screenShake = 0f
        playerTilt = 0f

        enemies.clear()
        shots.clear()
        items.clear()
        particles.clear()
        shockwaves.clear()
        floatingTexts.clear()
        input.reset()

        val road = roadBounds()
        playerX = width * 0.5f
        playerX = clampPlayerX(playerX, road)
        playerY = height - 76f * entityScale
        phase = GamePhase.PLAYING
    }

    fun pauseGame() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
            input.reset()
        }
    }

    fun resumeGame() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun returnToTitle() {
        phase = GamePhase.TITLE
        input.reset()
        isBoosting = false
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        elapsedTime += dt
        if (width <= 0f || height <= 0f) return

        // Ambient animated highway on title & game over
        if (phase != GamePhase.PLAYING) {
            if (phase == GamePhase.TITLE) {
                roadOffset = (roadOffset + 230f * entityScale * dt) % (72f * entityScale)
                playerTilt = sin(elapsedTime * 1.4f) * 0.06f
            }
            if (phase == GamePhase.GAME_OVER) {
                roadOffset = (roadOffset + 55f * entityScale * dt) % (72f * entityScale)
                updateParticles(dt)
                updateShockwaves(dt)
                updateFloatingTexts(dt)
                screenShake = max(0f, screenShake - 30f * dt)
            }
            return
        }

        val road = roadBounds()
        val wantsBoost = input.boost && nitro > 0.04f
        isBoosting = wantsBoost
        if (isBoosting) {
            nitro = max(0f, nitro - 0.34f * dt)
        } else {
            nitro = min(1f, nitro + 0.14f * dt)
        }

        val boostMult = if (isBoosting) 1.72f else 1f
        val scrollSpeed = (340f + level * 18f) * entityScale * boostMult
        roadOffset = (roadOffset + scrollSpeed * dt) % (72f * entityScale)

        // Subtle distance score ticks during boost
        if (isBoosting) {
            distanceScoreAccum += dt * 35f
            if (distanceScoreAccum >= 1f) {
                val pts = distanceScoreAccum.toInt()
                distanceScoreAccum -= pts
                addScore(pts, notifyMission = false)
            }
        }

        // Player steering (buttons or direct touch drag)
        val prevX = playerX
        val baseMoveSpeed = 320f * entityScale * (if (isBoosting) 1.32f else 1f)
        val dragTarget = input.dragTargetX
        if (dragTarget != null && !input.left && !input.right) {
            val clampedTarget = clampPlayerX(dragTarget, road)
            val diff = clampedTarget - playerX
            val maxStep = baseMoveSpeed * 1.9f * dt
            playerX += diff.coerceIn(-maxStep, maxStep)
        } else {
            var dir = 0f
            if (input.left) dir -= 1f
            if (input.right) dir += 1f
            playerX = clampPlayerX(playerX + dir * baseMoveSpeed * dt, road)
        }

        val vxNorm = ((playerX - prevX) / (baseMoveSpeed * dt.coerceAtLeast(0.001f))).coerceIn(-1f, 1f)
        playerTilt += (vxNorm * 0.16f - playerTilt) * min(1f, dt * 14f)

        // Timers
        if (fireCooldown > 0f) fireCooldown -= dt
        if (muzzleFlash > 0f) muzzleFlash = max(0f, muzzleFlash - dt * 9f)
        if (hitFlash > 0f) hitFlash = max(0f, hitFlash - dt * 4.5f)
        if (screenShake > 0f) screenShake = max(0f, screenShake - 34f * dt)
        if (overdriveTimer > 0f) overdriveTimer = max(0f, overdriveTimer - dt)
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerMessage = null
        }
        if (combo > 1) {
            comboTimer -= dt
            if (comboTimer <= 0f) {
                combo = 1
                comboTimer = 0f
            }
        }

        // Auto-fire while button held
        if (input.fire && fireCooldown <= 0f) {
            fireShot()
        }

        // Spawning
        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnEnemy(road)
            val minInterval = (0.42f - level * 0.025f).coerceAtLeast(0.28f)
            val maxInterval = (1.18f - level * 0.065f).coerceAtLeast(0.46f)
            spawnTimer = Random.nextFloat() * (maxInterval - minInterval) + minInterval
        }

        itemSpawnTimer -= dt
        if (itemSpawnTimer <= 0f) {
            spawnPowerUp(road)
            itemSpawnTimer = Random.nextFloat() * 4.5f + 7.2f
        }

        // Move projectiles
        for (i in shots.indices.reversed()) {
            val s = shots[i]
            s.y -= s.speed * dt
            if (s.y < -40f) {
                shots.removeAt(i)
            }
        }

        // Move enemies
        for (e in enemies) {
            e.y += e.speed * boostMult * dt
            if (e.swayAmp > 0f) {
                e.swayPhase += dt * 2.2f
                e.x = clampPlayerX(e.x + cos(e.swayPhase) * e.swayAmp * dt, road)
            }
            if (e.hitFlash > 0f) e.hitFlash = max(0f, e.hitFlash - dt * 8f)
        }

        // Move power-ups
        for (item in items) {
            item.y += item.speed * boostMult * dt
            item.pulse += dt * 5f
        }

        // Exhaust particles while boosting
        if (isBoosting && Random.nextFloat() < 0.7f) {
            particles.add(
                Particle(
                    x = playerX + (Random.nextFloat() - 0.5f) * 16f * entityScale,
                    y = playerY + 42f * entityScale,
                    vx = (Random.nextFloat() - 0.5f) * 35f,
                    vy = 180f + Random.nextFloat() * 140f,
                    life = 0.22f,
                    maxLife = 0.22f,
                    size = (4f + Random.nextFloat() * 4f) * entityScale,
                    color = if (Random.nextBoolean()) NeonCyan else SolarAmber
                )
            )
        }

        resolveCollisions()
        updateParticles(dt)
        updateShockwaves(dt)
        updateFloatingTexts(dt)
    }

    private fun fireShot() {
        val shotSpeed = 760f * entityScale
        val isTwin = overdriveTimer > 0f
        if (isTwin) {
            val spread = 13f * entityScale
            shots.add(Projectile(playerX - spread, playerY - 46f * entityScale, shotSpeed, SolarAmber, isOverdrive = true))
            shots.add(Projectile(playerX + spread, playerY - 46f * entityScale, shotSpeed, SolarAmber, isOverdrive = true))
            fireCooldown = 0.145f
        } else {
            shots.add(Projectile(playerX, playerY - 48f * entityScale, shotSpeed, selectedSkin.turretGlow))
            fireCooldown = 0.175f
        }
        muzzleFlash = 1f
        onEvent(GameEvent.FIRE)
    }

    private fun spawnEnemy(road: RoadBounds) {
        val margin = 30f * entityScale
        val span = (road.width - margin * 2f).coerceAtLeast(40f)
        val roll = Random.nextFloat()
        val type = when {
            level >= 3 && roll > 0.78f -> EnemyType.HEAVY
            level >= 2 && roll > 0.45f -> EnemyType.CRUISER
            else -> EnemyType.INTERCEPTOR
        }

        var x = road.left + margin + Random.nextFloat() * span
        // Keep new enemies from stacking directly on top of another spawning car
        for (attempt in 0..3) {
            val crowded = enemies.any { it.y < 80f * entityScale && abs(it.x - x) < 56f * entityScale }
            if (!crowded) break
            x = road.left + margin + Random.nextFloat() * span
        }

        val bonusHp = if (type == EnemyType.HEAVY) level / 3 else level / 5
        val hp = type.baseHp + bonusHp
        val speed = (type.baseSpeed + Random.nextFloat() * 65f + level * 16f) * entityScale
        val swayAmp = if (type == EnemyType.INTERCEPTOR && level >= 2 && Random.nextFloat() < 0.35f) {
            42f * entityScale
        } else 0f

        enemies.add(
            EnemyCar(
                id = nextEnemyId++,
                x = x,
                y = -70f * entityScale,
                speed = speed,
                type = type,
                hp = hp,
                maxHp = hp,
                swayPhase = Random.nextFloat() * 6.28f,
                swayAmp = swayAmp
            )
        )
    }

    private fun spawnPowerUp(road: RoadBounds) {
        val margin = 38f * entityScale
        val span = (road.width - margin * 2f).coerceAtLeast(40f)
        val x = road.left + margin + Random.nextFloat() * span
        val type = when {
            health < 55 && Random.nextFloat() < 0.45f -> PowerUpType.REPAIR
            !hasShield && Random.nextFloat() < 0.35f -> PowerUpType.SHIELD
            Random.nextFloat() < 0.55f -> PowerUpType.OVERDRIVE
            else -> PowerUpType.NITRO
        }
        items.add(
            PowerUpItem(
                x = x,
                y = -40f * entityScale,
                speed = 190f * entityScale,
                type = type
            )
        )
    }

    private fun resolveCollisions() {
        val hitW = 29f * entityScale
        val hitH = 38f * entityScale

        // Projectile vs Enemy
        for (i in shots.indices.reversed()) {
            val s = shots[i]
            var consumed = false
            for (j in enemies.indices.reversed()) {
                val e = enemies[j]
                if (abs(s.x - e.x) < hitW && abs(s.y - e.y) < hitH) {
                    e.hp -= 1
                    e.hitFlash = 1f
                    consumed = true
                    spawnImpactSparks(s.x, s.y, s.color)
                    if (e.hp <= 0) {
                        handleEnemyDestroyed(e, j)
                    }
                    break
                }
            }
            if (consumed) {
                shots.removeAt(i)
            }
        }

        // Enemy vs Player / off-screen
        val playerHitX = 36f * entityScale
        val playerHitY = 62f * entityScale
        for (i in enemies.indices.reversed()) {
            val e = enemies[i]
            if (abs(e.x - playerX) < playerHitX && abs(e.y - playerY) < playerHitY) {
                enemies.removeAt(i)
                if (hasShield) {
                    hasShield = false
                    spawnExplosion(e.x, e.y, NeonCyan, 20)
                    addFloatingText(playerX, playerY - 48f * entityScale, "SHIELD SAVED!", NeonCyan)
                    screenShake = 8f * entityScale
                    onEvent(GameEvent.SHIELD_BREAK)
                } else {
                    health = max(0, health - 20)
                    combo = 1
                    comboTimer = 0f
                    hitFlash = 1f
                    screenShake = 14f * entityScale
                    spawnExplosion(e.x, e.y, CrimsonFire, 22)
                    addFloatingText(playerX, playerY - 48f * entityScale, "-20 HP", CrimsonFire)
                    onEvent(GameEvent.HIT)
                    if (health <= 0) {
                        triggerGameOver()
                        return
                    }
                }
            } else if (e.y > height + 80f * entityScale) {
                enemies.removeAt(i)
                addScore(10)
                advanceMission(MissionKind.DODGE_ENEMIES, 1)
                addFloatingText(e.x.coerceIn(48f, width - 48f), height - 30f, "+10", Color(0xFFB5CCE3))
            }
        }

        // Power-up vs Player
        val itemHit = 40f * entityScale
        for (i in items.indices.reversed()) {
            val item = items[i]
            if (abs(item.x - playerX) < itemHit && abs(item.y - playerY) < itemHit + 18f * entityScale) {
                items.removeAt(i)
                applyPowerUp(item)
            } else if (item.y > height + 60f) {
                items.removeAt(i)
            }
        }
    }

    private fun handleEnemyDestroyed(e: EnemyCar, index: Int) {
        enemies.removeAt(index)
        kills += 1
        combo = (combo + 1).coerceAtMost(5)
        comboTimer = 3.2f
        val pts = e.type.scoreValue * combo
        addScore(pts)
        advanceMission(MissionKind.DESTROY_ENEMIES, 1)
        spawnExplosion(e.x, e.y, e.type.bodyColor, 18)
        screenShake = max(screenShake, 5.5f * entityScale)
        val label = if (combo > 1) "+$pts ×$combo" else "+$pts"
        addFloatingText(e.x, e.y - 12f, label, if (combo >= 3) SolarAmber else Color.White)
        onEvent(GameEvent.EXPLOSION)
    }

    private fun applyPowerUp(item: PowerUpItem) {
        onEvent(GameEvent.PICKUP)
        advanceMission(MissionKind.COLLECT_POWERUPS, 1)
        spawnShockwave(item.x, item.y, item.type.color, 58f * entityScale)
        when (item.type) {
            PowerUpType.REPAIR -> {
                health = min(maxHealth, health + 25)
                addFloatingText(item.x, item.y, "+25 HP", EmeraldShield)
            }
            PowerUpType.SHIELD -> {
                hasShield = true
                addFloatingText(item.x, item.y, "SHIELD ON", NeonCyan)
            }
            PowerUpType.OVERDRIVE -> {
                overdriveTimer = 7.5f
                addFloatingText(item.x, item.y, "TWIN CANNON!", SolarAmber)
            }
            PowerUpType.NITRO -> {
                nitro = 1f
                addFloatingText(item.x, item.y, "NITRO FULL", PlasmaViolet)
            }
        }
    }

    private fun addScore(points: Int, notifyMission: Boolean = true) {
        score += points
        if (score > bestScore) {
            bestScore = score
            isNewBest = true
            preferences.bestScore = bestScore
        }
        if (notifyMission) {
            advanceMission(MissionKind.REACH_SCORE_GAIN, points)
        }
        if (score >= nextLevelScore) {
            level += 1
            nextLevelScore += 500 + level * 150
            nitro = min(1f, nitro + 0.35f)
            showBanner("LEVEL $level")
            onEvent(GameEvent.LEVEL_UP)
        }
    }

    private fun buildMission(idx: Int): Mission {
        return when (idx % 4) {
            0 -> {
                val target = 5 + idx
                Mission(MissionKind.DESTROY_ENEMIES, "Wreck $target rivals", target, reward = 250 + idx * 50)
            }
            1 -> {
                val target = 6 + idx
                Mission(MissionKind.DODGE_ENEMIES, "Pass $target cars", target, reward = 220 + idx * 40)
            }
            2 -> {
                Mission(MissionKind.COLLECT_POWERUPS, "Grab 2 crates", 2, reward = 300 + idx * 50)
            }
            else -> {
                val target = 800 + idx * 150
                Mission(MissionKind.REACH_SCORE_GAIN, "Score +$target", target, reward = 350 + idx * 50)
            }
        }
    }

    private fun advanceMission(kind: MissionKind, amount: Int) {
        val current = activeMission ?: return
        if (current.kind != kind) return
        val updated = current.copy(progress = (current.progress + amount).coerceAtMost(current.target))
        activeMission = updated
        if (updated.isComplete) {
            missionsCleared += 1
            val bonus = updated.reward
            missionIndex += 1
            activeMission = buildMission(missionIndex)
            showBanner("MISSION +$bonus!")
            addFloatingText(playerX, playerY - 72f * entityScale, "+$bonus BONUS", SolarAmber)
            score += bonus
            if (score > bestScore) {
                bestScore = score
                isNewBest = true
                preferences.bestScore = bestScore
            }
            onEvent(GameEvent.MISSION_COMPLETE)
        }
    }

    private fun showBanner(message: String) {
        bannerMessage = message
        bannerTimer = 1.9f
    }

    private fun triggerGameOver() {
        phase = GamePhase.GAME_OVER
        input.reset()
        isBoosting = false
        if (score > bestScore) {
            bestScore = score
            isNewBest = true
            preferences.bestScore = bestScore
        }
        onEvent(GameEvent.GAME_OVER)
    }

    private fun clampPlayerX(x: Float, road: RoadBounds): Float {
        val pad = 32f * entityScale
        return x.coerceIn(road.left + pad, road.right - pad)
    }

    private fun spawnImpactSparks(x: Float, y: Float, color: Color) {
        repeat(6) {
            val angle = Random.nextFloat() * 6.283f
            val spd = (60f + Random.nextFloat() * 140f) * entityScale
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * spd,
                    vy = sin(angle) * spd,
                    life = 0.22f,
                    maxLife = 0.22f,
                    size = 3.2f * entityScale,
                    color = color
                )
            )
        }
    }

    private fun spawnExplosion(x: Float, y: Float, baseColor: Color, count: Int) {
        spawnShockwave(x, y, baseColor, 68f * entityScale)
        repeat(count) { i ->
            val angle = Random.nextFloat() * 6.283f
            val spd = (70f + Random.nextFloat() * 240f) * entityScale
            val c = when {
                i % 3 == 0 -> Color(0xFFFFF2B2)
                i % 2 == 0 -> SolarAmber
                else -> baseColor
            }
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * spd,
                    vy = sin(angle) * spd,
                    life = 0.32f + Random.nextFloat() * 0.24f,
                    maxLife = 0.56f,
                    size = (4f + Random.nextFloat() * 5.5f) * entityScale,
                    color = c
                )
            )
        }
    }

    private fun spawnShockwave(x: Float, y: Float, color: Color, maxRadius: Float) {
        shockwaves.add(
            Shockwave(
                x = x,
                y = y,
                radius = 8f * entityScale,
                maxRadius = maxRadius,
                life = 0.34f,
                maxLife = 0.34f,
                color = color
            )
        )
    }

    private fun addFloatingText(x: Float, y: Float, text: String, color: Color) {
        floatingTexts.add(
            FloatingText(
                x = x,
                y = y,
                text = text,
                color = color,
                life = 0.85f,
                maxLife = 0.85f
            )
        )
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 0.96f
            p.vy *= 0.96f
            p.life -= dt
            if (p.life <= 0f) particles.removeAt(i)
        }
    }

    private fun updateShockwaves(dt: Float) {
        for (i in shockwaves.indices.reversed()) {
            val sw = shockwaves[i]
            sw.life -= dt
            val progress = 1f - (sw.life / sw.maxLife).coerceIn(0f, 1f)
            sw.radius = sw.maxRadius * progress
            if (sw.life <= 0f) shockwaves.removeAt(i)
        }
    }

    private fun updateFloatingTexts(dt: Float) {
        for (i in floatingTexts.indices.reversed()) {
            val ft = floatingTexts[i]
            ft.y -= 54f * entityScale * dt
            ft.life -= dt
            if (ft.life <= 0f) floatingTexts.removeAt(i)
        }
    }

    fun snapshot(): GameHudState = GameHudState(
        phase = phase,
        score = score,
        bestScore = bestScore,
        isNewBest = isNewBest,
        health = health,
        maxHealth = maxHealth,
        level = level,
        nitro = nitro,
        isBoosting = isBoosting,
        isFiring = input.fire,
        hasShield = hasShield,
        overdriveSeconds = overdriveTimer,
        combo = combo,
        kills = kills,
        missionsCleared = missionsCleared,
        activeMission = activeMission,
        bannerMessage = bannerMessage,
        soundEnabled = soundEnabled,
        selectedSkin = selectedSkin
    )
}
