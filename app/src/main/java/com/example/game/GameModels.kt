package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CrimsonFire
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PlasmaViolet
import com.example.ui.theme.SolarAmber

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class CarSkin(
    val id: String,
    val label: String,
    val bodyColor: Color,
    val accentColor: Color,
    val turretGlow: Color
) {
    CRIMSON("crimson", "Viper Red", Color(0xFFE21E35), Color(0xFFFF6B7F), NeonCyan),
    CYBER("cyber", "Volt Cyan", Color(0xFF0099C8), Color(0xFF7CF4FF), SolarAmber),
    SOLAR("solar", "Apex Gold", Color(0xFFD98A12), Color(0xFFFFD666), NeonCyan),
    PHANTOM("phantom", "Neon Violet", Color(0xFF7B2FE0), Color(0xFFD2A4FF), Color(0xFF00FFA6));

    companion object {
        fun fromId(id: String?): CarSkin = entries.firstOrNull { it.id == id } ?: CRIMSON
    }
}

enum class EnemyType(
    val bodyColor: Color,
    val accentColor: Color,
    val baseSpeed: Float,
    val baseHp: Int,
    val scale: Float,
    val scoreValue: Int
) {
    INTERCEPTOR(CrimsonFire, Color(0xFFFF7A8D), 240f, 1, 0.88f, 100),
    CRUISER(SolarAmber, Color(0xFFFFDF85), 185f, 2, 0.96f, 150),
    HEAVY(PlasmaViolet, Color(0xFFD7AAFF), 150f, 3, 1.04f, 220)
}

enum class PowerUpType(val color: Color, val badge: String) {
    REPAIR(Color(0xFF00E676), "+HP"),
    SHIELD(Color(0xFF00EAFF), "SHD"),
    OVERDRIVE(Color(0xFFFFB52E), "2X"),
    NITRO(Color(0xFFA34BFF), "BST")
}

enum class MissionKind {
    DESTROY_ENEMIES,
    DODGE_ENEMIES,
    COLLECT_POWERUPS,
    REACH_SCORE_GAIN
}

data class Mission(
    val kind: MissionKind,
    val title: String,
    val target: Int,
    val progress: Int = 0,
    val reward: Int = 300
) {
    val isComplete: Boolean get() = progress >= target
    val fraction: Float get() = (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class EnemyCar(
    val id: Long,
    var x: Float,
    var y: Float,
    var speed: Float,
    val type: EnemyType,
    var hp: Int,
    val maxHp: Int,
    var hitFlash: Float = 0f,
    var swayPhase: Float = 0f,
    val swayAmp: Float = 0f
)

data class Projectile(
    var x: Float,
    var y: Float,
    val speed: Float,
    val color: Color,
    val isOverdrive: Boolean = false
)

data class PowerUpItem(
    var x: Float,
    var y: Float,
    val speed: Float,
    val type: PowerUpType,
    var pulse: Float = 0f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val color: Color
)

data class Shockwave(
    val x: Float,
    val y: Float,
    var radius: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val color: Color
)

data class FloatingText(
    val x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class RoadBounds(
    val left: Float,
    val width: Float,
    val right: Float
)

data class GameHudState(
    val phase: GamePhase = GamePhase.TITLE,
    val score: Int = 0,
    val bestScore: Int = 0,
    val isNewBest: Boolean = false,
    val health: Int = 100,
    val maxHealth: Int = 100,
    val level: Int = 1,
    val nitro: Float = 1f,
    val isBoosting: Boolean = false,
    val isFiring: Boolean = false,
    val hasShield: Boolean = false,
    val overdriveSeconds: Float = 0f,
    val combo: Int = 1,
    val kills: Int = 0,
    val missionsCleared: Int = 0,
    val activeMission: Mission? = null,
    val bannerMessage: String? = null,
    val soundEnabled: Boolean = true,
    val selectedSkin: CarSkin = CarSkin.CRIMSON
)

enum class GameEvent {
    FIRE,
    EXPLOSION,
    HIT,
    PICKUP,
    SHIELD_BREAK,
    LEVEL_UP,
    MISSION_COMPLETE,
    GAME_OVER
}

class InputState {
    @Volatile var left: Boolean = false
    @Volatile var right: Boolean = false
    @Volatile var fire: Boolean = false
    @Volatile var boost: Boolean = false
    @Volatile var dragTargetX: Float? = null

    fun reset() {
        left = false
        right = false
        fire = false
        boost = false
        dragTargetX = null
    }
}
