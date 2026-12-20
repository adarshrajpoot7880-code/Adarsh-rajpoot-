package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameHudState
import com.example.ui.theme.ConsoleSlate
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonFire
import com.example.ui.theme.CrimsonHighlight
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanContainer
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TopTelemetryHud(
    state: GameHudState,
    onPause: () -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ConsoleSlate, ConsoleSlate.copy(alpha = 0.92f))
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Score block
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = stringResource(R.string.label_score),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.score.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyan
                    )
                    if (state.combo > 1) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(SolarAmber.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                                .border(1.dp, SolarAmber, RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "×${state.combo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SolarAmber
                            )
                        }
                    }
                }
            }

            // Health gauge
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = if (state.health <= 30) CrimsonFire else CrimsonHighlight,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${state.health}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    if (state.hasShield) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                val hpFraction = (state.health.toFloat() / state.maxHealth).coerceIn(0f, 1f)
                val barColor by animateColorAsState(
                    targetValue = when {
                        hpFraction > 0.5f -> EmeraldShield
                        hpFraction > 0.25f -> SolarAmber
                        else -> CrimsonFire
                    },
                    label = "hpColor"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A1220))
                        .border(1.dp, SurfaceBorder, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(hpFraction)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }

            // Level badge
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.label_level),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = state.level.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = SolarAmber
                )
            }

            Spacer(Modifier.width(4.dp))

            IconButton(
                onClick = onToggleSound,
                modifier = Modifier.testTag("sound_button")
            ) {
                Icon(
                    imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = stringResource(if (state.soundEnabled) R.string.desc_sound_on else R.string.desc_sound_off),
                    tint = if (state.soundEnabled) NeonCyan else TextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onPause,
                modifier = Modifier.testTag("pause_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.desc_pause),
                    tint = TextPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Active mission & overdrive compact bar
        val mission = state.activeMission
        if (mission != null) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = SurfaceElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = mission.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "${mission.progress}/${mission.target}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                    }
                }
                if (state.overdriveSeconds > 0f) {
                    Surface(
                        color = SolarAmber.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "2X ${state.overdriveSeconds.toInt() + 1}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = SolarAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingGameBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier
    ) {
        if (message != null) {
            Surface(
                color = ConsoleSlate.copy(alpha = 0.92f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.border(1.5.dp, SolarAmber, RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 24.sp),
                    color = SolarAmber,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun BottomArcadeDeck(
    nitroFraction: Float,
    isBoosting: Boolean,
    onLeftChanged: (Boolean) -> Unit,
    onRightChanged: (Boolean) -> Unit,
    onFireChanged: (Boolean) -> Unit,
    onBoostChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ConsoleSlate)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // Slim nitro energy strip along top edge of deck
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "NITRO",
                style = MaterialTheme.typography.labelSmall,
                color = if (isBoosting) SolarAmber else NeonCyan
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A1220))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(nitroFraction.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(
                            if (isBoosting) SolarAmber else NeonCyan
                        )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldArcadeButton(
                onPressChanged = onLeftChanged,
                baseColor = SurfaceElevated,
                pressedColor = NeonCyanContainer,
                borderColor = NeonCyan.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(0.9f)
                    .height(62.dp)
                    .testTag("steer_left_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.desc_left),
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            HoldArcadeButton(
                onPressChanged = onFireChanged,
                baseColor = CrimsonDeep,
                pressedColor = CrimsonFire,
                borderColor = CrimsonHighlight,
                modifier = Modifier
                    .weight(1.25f)
                    .height(62.dp)
                    .testTag("fire_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = stringResource(R.string.desc_fire),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_fire),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            HoldArcadeButton(
                onPressChanged = onBoostChanged,
                baseColor = NeonCyanContainer,
                pressedColor = Color(0xFF0B7AA0),
                borderColor = if (isBoosting) SolarAmber else NeonCyan,
                modifier = Modifier
                    .weight(1.25f)
                    .height(62.dp)
                    .testTag("boost_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = stringResource(R.string.desc_boost),
                        tint = if (isBoosting) SolarAmber else NeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_boost),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }

            HoldArcadeButton(
                onPressChanged = onRightChanged,
                baseColor = SurfaceElevated,
                pressedColor = NeonCyanContainer,
                borderColor = NeonCyan.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(0.9f)
                    .height(62.dp)
                    .testTag("steer_right_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.desc_right),
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}

@Composable
private fun HoldArcadeButton(
    onPressChanged: (Boolean) -> Unit,
    baseColor: Color,
    pressedColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (pressed) pressedColor else baseColor, label = "arcadeBtnBg")

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(width = if (pressed) 2.dp else 1.25.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        content()
    }
}
