package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import com.example.game.EnemyCar
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.PowerUpItem
import com.example.game.Projectile
import com.example.ui.theme.AsphaltDark
import com.example.ui.theme.AsphaltLight
import com.example.ui.theme.CrimsonFire
import com.example.ui.theme.CurbRed
import com.example.ui.theme.CurbWhite
import com.example.ui.theme.LaneMark
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ShoulderDark
import com.example.ui.theme.SolarAmber
import kotlin.math.sin
import kotlin.random.Random

private val floatingTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
}

private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    color = android.graphics.Color.WHITE
}

fun DrawScope.renderGameScene(engine: GameEngine, frameTick: Long) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val shakeMag = engine.screenShake
    val shakeX = if (shakeMag > 0.2f) (Random.nextFloat() - 0.5f) * shakeMag else 0f
    val shakeY = if (shakeMag > 0.2f) (Random.nextFloat() - 0.5f) * shakeMag else 0f

    translate(left = shakeX, top = shakeY) {
        drawHighway(engine, w, h)

        // Shockwaves below cars
        for (sw in engine.shockwaves) {
            val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
            drawCircle(
                color = sw.color.copy(alpha = alpha * 0.7f),
                radius = sw.radius,
                center = Offset(sw.x, sw.y),
                style = Stroke(width = 4f * engine.entityScale * alpha + 1f)
            )
        }

        // Power-ups
        for (item in engine.items) {
            drawPowerUpCrate(item, engine.entityScale)
        }

        // Enemies
        for (enemy in engine.enemies) {
            drawEnemyCar(enemy, engine.entityScale)
        }

        // Energy projectiles
        for (shot in engine.shots) {
            drawProjectile(shot, engine.entityScale)
        }

        // Player car (hide only on title behind hero art, keep faintly visible on idle road)
        if (engine.phase != GamePhase.TITLE) {
            drawPlayerCar(engine)
        }

        // Particles
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            drawRoundRect(
                color = p.color.copy(alpha = alpha),
                topLeft = Offset(p.x - p.size * 0.5f, p.y - p.size * 0.5f),
                size = Size(p.size, p.size),
                cornerRadius = CornerRadius(p.size * 0.25f)
            )
        }

        // Floating combat texts
        val textSize = 14f * density.coerceAtLeast(1f) * (engine.entityScale.coerceAtMost(1.25f))
        floatingTextPaint.textSize = textSize
        for (ft in engine.floatingTexts) {
            val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
            floatingTextPaint.color = android.graphics.Color.argb(
                (alpha * 255).toInt(),
                (ft.color.red * 255).toInt(),
                (ft.color.green * 255).toInt(),
                (ft.color.blue * 255).toInt()
            )
            floatingTextPaint.setShadowLayer(6f, 0f, 2f, android.graphics.Color.argb((alpha * 210).toInt(), 0, 0, 0))
            drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingTextPaint)
        }

        // Subtle red damage vignette flash
        if (engine.hitFlash > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, CrimsonFire.copy(alpha = engine.hitFlash * 0.45f)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = h * 0.72f
                ),
                size = Size(w, h)
            )
        }
    }

    // Consume frameTick to keep DrawScope subscribed to recomposition/redraw
    if (frameTick < 0L) {
        drawRect(Color.Transparent, size = Size(1f, 1f))
    }
}

private fun DrawScope.drawHighway(engine: GameEngine, w: Float, h: Float) {
    val scale = engine.entityScale
    val road = engine.roadBounds()

    // Night shoulder background
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF060B14), ShoulderDark, Color(0xFF060B14)),
            startX = 0f,
            endX = w
        ),
        size = Size(w, h)
    )

    // Road asphalt with subtle lane sheen
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(AsphaltDark, AsphaltLight, AsphaltDark),
            startX = road.left,
            endX = road.right
        ),
        topLeft = Offset(road.left, 0f),
        size = Size(road.width, h)
    )

    // Subtle dark tire tracks along each lane
    val trackW = 10f * scale
    val trackColor = Color(0xFF1A2029).copy(alpha = 0.55f)
    val laneCenters = floatArrayOf(0.25f, 0.75f)
    for (frac in laneCenters) {
        val cx = road.left + road.width * frac
        drawRect(trackColor, Offset(cx - 18f * scale, 0f), Size(trackW, h))
        drawRect(trackColor, Offset(cx + 8f * scale, 0f), Size(trackW, h))
    }

    // Alternating red/white racing curbs on road edges
    val curbW = 6f * scale
    val segH = 36f * scale
    val offset = engine.roadOffset
    var y = -segH * 2 + (offset % (segH * 2))
    var toggle = false
    while (y < h + segH) {
        val c = if (toggle) CurbRed else CurbWhite
        drawRect(c, Offset(road.left - curbW * 0.5f, y), Size(curbW, segH))
        drawRect(c, Offset(road.right - curbW * 0.5f, y), Size(curbW, segH))
        y += segH
        toggle = !toggle
    }

    // Center dashed line
    val dashLen = 36f * scale
    drawLine(
        color = LaneMark.copy(alpha = 0.85f),
        start = Offset(w * 0.5f, 0f),
        end = Offset(w * 0.5f, h),
        strokeWidth = 3.5f * scale,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLen, dashLen), -offset)
    )

    // Neon cyan side guide beacons
    val beaconSpacing = 72f * scale
    var by = -beaconSpacing + (offset % beaconSpacing)
    val pulse = 0.75f + 0.25f * sin(engine.elapsedTime * 5f)
    while (by < h + beaconSpacing) {
        val beaconColor = if (engine.isBoosting) SolarAmber else NeonCyan
        // Outer glow
        drawRoundRect(
            color = beaconColor.copy(alpha = 0.28f * pulse),
            topLeft = Offset(road.left - 18f * scale, by - 3f * scale),
            size = Size(10f * scale, 26f * scale),
            cornerRadius = CornerRadius(4f * scale)
        )
        drawRoundRect(
            color = beaconColor.copy(alpha = 0.28f * pulse),
            topLeft = Offset(road.right + 8f * scale, by - 3f * scale),
            size = Size(10f * scale, 26f * scale),
            cornerRadius = CornerRadius(4f * scale)
        )
        // Bright core
        drawRoundRect(
            color = beaconColor.copy(alpha = 0.95f),
            topLeft = Offset(road.left - 15f * scale, by),
            size = Size(4f * scale, 20f * scale),
            cornerRadius = CornerRadius(2f * scale)
        )
        drawRoundRect(
            color = beaconColor.copy(alpha = 0.95f),
            topLeft = Offset(road.right + 11f * scale, by),
            size = Size(4f * scale, 20f * scale),
            cornerRadius = CornerRadius(2f * scale)
        )
        by += beaconSpacing
    }

    // Speed streaks during Nitro Boost
    if (engine.isBoosting) {
        val streakColor = NeonCyan.copy(alpha = 0.26f)
        for (i in 0 until 8) {
            val sx = road.left + ((i * 97f + 23f) % road.width)
            val sy = ((engine.elapsedTime * 1150f + i * 190f) % (h + 120f)) - 60f
            drawLine(
                color = streakColor,
                start = Offset(sx, sy),
                end = Offset(sx, sy + 52f * scale),
                strokeWidth = 2f * scale
            )
        }
    }
}

private fun DrawScope.drawPlayerCar(engine: GameEngine) {
    val scale = engine.entityScale
    val skin = engine.selectedSkin
    val x = engine.playerX
    val y = engine.playerY

    // Shield bubble around car
    if (engine.hasShield) {
        val pulse = 1f + sin(engine.elapsedTime * 8f) * 0.05f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, NeonCyan.copy(alpha = 0.12f), NeonCyan.copy(alpha = 0.45f)),
                center = Offset(x, y),
                radius = 52f * scale * pulse
            ),
            radius = 52f * scale * pulse,
            center = Offset(x, y)
        )
        drawCircle(
            color = NeonCyan.copy(alpha = 0.85f),
            radius = 50f * scale * pulse,
            center = Offset(x, y),
            style = Stroke(width = 2.5f * scale)
        )
    }

    translate(left = x, top = y) {
        rotate(degrees = engine.playerTilt * 57.3f, pivot = Offset.Zero) {
            // Headlight cones pointing upward
            drawPath(
                path = Path().apply {
                    moveTo(-16f * scale, -34f * scale)
                    lineTo(-30f * scale, -110f * scale)
                    lineTo(-4f * scale, -110f * scale)
                    close()
                    moveTo(16f * scale, -34f * scale)
                    lineTo(4f * scale, -110f * scale)
                    lineTo(30f * scale, -110f * scale)
                    close()
                },
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x55E9FBFF)),
                    startY = -110f * scale,
                    endY = -30f * scale
                )
            )

            // Twin Nitro Exhaust flames
            val flameH = if (engine.isBoosting) (24f + sin(engine.elapsedTime * 45f) * 8f) * scale else 9f * scale
            val outerFlame = if (engine.isBoosting) NeonCyan else SolarAmber.copy(alpha = 0.85f)
            for (ex in floatArrayOf(-11f, 11f)) {
                drawOval(
                    color = outerFlame.copy(alpha = 0.85f),
                    topLeft = Offset((ex - 4.5f) * scale, 36f * scale),
                    size = Size(9f * scale, flameH)
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset((ex - 2.2f) * scale, 36f * scale),
                    size = Size(4.4f * scale, flameH * 0.58f)
                )
            }

            drawSportsCarBody(
                scale = scale,
                bodyColor = if (engine.hitFlash > 0.35f) Color.White else skin.bodyColor,
                accentColor = skin.accentColor,
                turretGlow = if (engine.overdriveTimer > 0f) SolarAmber else skin.turretGlow,
                muzzleFlash = engine.muzzleFlash,
                twinCannon = engine.overdriveTimer > 0f,
                facingUp = true
            )
        }
    }
}

private fun DrawScope.drawEnemyCar(enemy: EnemyCar, baseScale: Float) {
    val scale = baseScale * enemy.type.scale
    translate(left = enemy.x, top = enemy.y) {
        // Enemy headlight beams shining downward
        drawPath(
            path = Path().apply {
                moveTo(-14f * scale, 32f * scale)
                lineTo(-24f * scale, 72f * scale)
                lineTo(-4f * scale, 72f * scale)
                close()
                moveTo(14f * scale, 32f * scale)
                lineTo(4f * scale, 72f * scale)
                lineTo(24f * scale, 72f * scale)
                close()
            },
            brush = Brush.verticalGradient(
                colors = listOf(enemy.type.accentColor.copy(alpha = 0.25f), Color.Transparent),
                startY = 32f * scale,
                endY = 72f * scale
            )
        )

        drawSportsCarBody(
            scale = scale,
            bodyColor = if (enemy.hitFlash > 0.25f) Color.White else enemy.type.bodyColor,
            accentColor = enemy.type.accentColor,
            turretGlow = enemy.type.accentColor,
            muzzleFlash = 0f,
            twinCannon = enemy.maxHp >= 3,
            facingUp = false
        )

        // Mini HP bar above armored enemies
        if (enemy.maxHp > 1 && enemy.hp < enemy.maxHp || enemy.maxHp >= 3) {
            val barW = 36f * scale
            val barH = 4.5f * scale
            val pct = (enemy.hp.toFloat() / enemy.maxHp).coerceIn(0f, 1f)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.65f),
                topLeft = Offset(-barW * 0.5f, -52f * scale),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(2f * scale)
            )
            drawRoundRect(
                color = if (pct > 0.4f) SolarAmber else CrimsonFire,
                topLeft = Offset(-barW * 0.5f, -52f * scale),
                size = Size(barW * pct, barH),
                cornerRadius = CornerRadius(2f * scale)
            )
        }
    }
}

private fun DrawScope.drawSportsCarBody(
    scale: Float,
    bodyColor: Color,
    accentColor: Color,
    turretGlow: Color,
    muzzleFlash: Float,
    twinCannon: Boolean,
    facingUp: Boolean
) {
    val flip = if (facingUp) 1f else -1f

    // Ground drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(-24f * scale + 3f * scale, -37f * scale + 5f * scale),
        size = Size(48f * scale, 78f * scale),
        cornerRadius = CornerRadius(12f * scale)
    )

    // Wheels
    val wheelColor = Color(0xFF0A0D12)
    for (wx in floatArrayOf(-26f, 17f)) {
        drawRoundRect(wheelColor, Offset(wx * scale, -27f * scale), Size(9f * scale, 22f * scale), CornerRadius(3f * scale))
        drawRoundRect(wheelColor, Offset(wx * scale, 11f * scale), Size(9f * scale, 22f * scale), CornerRadius(3f * scale))
    }

    // Sculpted sports car silhouette
    val bodyPath = Path().apply {
        moveTo(-16f * scale, -40f * scale * flip)
        lineTo(16f * scale, -40f * scale * flip)
        lineTo(23f * scale, -22f * scale * flip)
        lineTo(24f * scale, 28f * scale * flip)
        lineTo(15f * scale, 39f * scale * flip)
        lineTo(-15f * scale, 39f * scale * flip)
        lineTo(-24f * scale, 28f * scale * flip)
        lineTo(-23f * scale, -22f * scale * flip)
        close()
    }
    drawPath(bodyPath, color = bodyColor)

    // Center metallic racing stripe
    drawRect(
        color = accentColor.copy(alpha = 0.36f),
        topLeft = Offset(-5f * scale, -39f * scale),
        size = Size(10f * scale, 76f * scale)
    )

    // Tinted windshield
    val windshieldPath = Path().apply {
        moveTo(-15f * scale, -18f * scale * flip)
        lineTo(15f * scale, -18f * scale * flip)
        lineTo(17f * scale, 2f * scale * flip)
        lineTo(-17f * scale, 2f * scale * flip)
        close()
    }
    drawPath(windshieldPath, color = Color(0xFF101D2B))
    // Specular windshield glint
    drawLine(
        color = Color.White.copy(alpha = 0.28f),
        start = Offset(-12f * scale, -14f * scale * flip),
        end = Offset(-4f * scale, -2f * scale * flip),
        strokeWidth = 2.5f * scale
    )

    // Rear window
    drawRoundRect(
        color = Color(0xFF101D2B),
        topLeft = Offset(-13f * scale, (if (facingUp) 13f else -25f) * scale),
        size = Size(26f * scale, 11f * scale),
        cornerRadius = CornerRadius(2f * scale)
    )

    // Spoiler wing
    drawRoundRect(
        color = Color(0xFF121822),
        topLeft = Offset(-20f * scale, (if (facingUp) 31f else -36f) * scale),
        size = Size(40f * scale, 5.5f * scale),
        cornerRadius = CornerRadius(2f * scale)
    )

    // Front headlights & rear brake lights
    val headY = (if (facingUp) -38f else 33f) * scale
    val tailY = (if (facingUp) 36f else -39f) * scale
    drawRoundRect(Color(0xFFE6FCFF), Offset(-17f * scale, headY), Size(9f * scale, 4f * scale), CornerRadius(1.5f * scale))
    drawRoundRect(Color(0xFFE6FCFF), Offset(8f * scale, headY), Size(9f * scale, 4f * scale), CornerRadius(1.5f * scale))
    drawRoundRect(Color(0xFFFF4D5A), Offset(-16f * scale, tailY), Size(10f * scale, 3f * scale), CornerRadius(1.5f * scale))
    drawRoundRect(Color(0xFFFF4D5A), Offset(6f * scale, tailY), Size(10f * scale, 3f * scale), CornerRadius(1.5f * scale))

    // Futuristic roof turret
    drawCircle(color = Color(0xFF141D29), radius = 10.5f * scale, center = Offset(0f, -2f * scale * flip))
    drawCircle(
        color = turretGlow.copy(alpha = 0.85f),
        radius = 8f * scale,
        center = Offset(0f, -2f * scale * flip),
        style = Stroke(width = 1.8f * scale)
    )
    if (twinCannon) {
        for (bx in floatArrayOf(-5f, 5f)) {
            drawRoundRect(
                color = turretGlow,
                topLeft = Offset((bx - 2.2f) * scale, if (facingUp) -42f * scale else 18f * scale),
                size = Size(4.4f * scale, 24f * scale),
                cornerRadius = CornerRadius(2f * scale)
            )
        }
    } else {
        drawRoundRect(
            color = turretGlow,
            topLeft = Offset(-2.8f * scale, if (facingUp) -44f * scale else 20f * scale),
            size = Size(5.6f * scale, 25f * scale),
            cornerRadius = CornerRadius(2.5f * scale)
        )
    }

    // Muzzle flash
    if (facingUp && muzzleFlash > 0.05f) {
        drawCircle(
            color = turretGlow.copy(alpha = muzzleFlash * 0.7f),
            radius = (11f + muzzleFlash * 8f) * scale,
            center = Offset(0f, -45f * scale)
        )
        drawCircle(
            color = Color.White.copy(alpha = muzzleFlash),
            radius = 6f * scale,
            center = Offset(0f, -45f * scale)
        )
    }
}

private fun DrawScope.drawProjectile(shot: Projectile, scale: Float) {
    val w = if (shot.isOverdrive) 7.5f * scale else 6.5f * scale
    val h = if (shot.isOverdrive) 24f * scale else 22f * scale
    // Soft glow halo
    drawRoundRect(
        color = shot.color.copy(alpha = 0.35f),
        topLeft = Offset(shot.x - w * 1.15f, shot.y - h * 0.15f),
        size = Size(w * 2.3f, h * 1.3f),
        cornerRadius = CornerRadius(w)
    )
    // Bright energy core
    drawRoundRect(
        color = shot.color,
        topLeft = Offset(shot.x - w * 0.5f, shot.y),
        size = Size(w, h),
        cornerRadius = CornerRadius(w * 0.5f)
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(shot.x - w * 0.22f, shot.y + 2f * scale),
        size = Size(w * 0.44f, h * 0.65f),
        cornerRadius = CornerRadius(w * 0.25f)
    )
}

private fun DrawScope.drawPowerUpCrate(item: PowerUpItem, scale: Float) {
    val pulse = 1f + sin(item.pulse) * 0.08f
    val r = 20f * scale * pulse
    // Glowing outer aura
    drawCircle(
        color = item.type.color.copy(alpha = 0.24f),
        radius = r * 1.45f,
        center = Offset(item.x, item.y)
    )
    // Octagonal/rounded crate
    drawRoundRect(
        color = Color(0xFF0E1A2C),
        topLeft = Offset(item.x - r, item.y - r),
        size = Size(r * 2f, r * 2f),
        cornerRadius = CornerRadius(8f * scale)
    )
    drawRoundRect(
        color = item.type.color,
        topLeft = Offset(item.x - r, item.y - r),
        size = Size(r * 2f, r * 2f),
        cornerRadius = CornerRadius(8f * scale),
        style = Stroke(width = 2.5f * scale)
    )
    badgeTextPaint.textSize = 11.5f * density.coerceAtLeast(1f) * (scale.coerceAtMost(1.2f))
    drawContext.canvas.nativeCanvas.drawText(
        item.type.badge,
        item.x,
        item.y + badgeTextPaint.textSize * 0.36f,
        badgeTextPaint
    )
}
