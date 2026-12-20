package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.game.GameEngine
import com.example.game.GameEvent
import com.example.game.GamePhase
import com.example.game.GamePreferences
import com.example.game.SoundEffects

@Composable
fun GameScreen() {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val preferences = remember { GamePreferences(context) }
    val sfx = remember { SoundEffects().apply { enabled = preferences.soundEnabled } }

    val engine = remember {
        GameEngine(preferences) { event ->
            sfx.play(event)
            when (event) {
                GameEvent.HIT, GameEvent.GAME_OVER -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                GameEvent.EXPLOSION, GameEvent.PICKUP, GameEvent.LEVEL_UP, GameEvent.MISSION_COMPLETE -> {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                else -> Unit
            }
        }
    }

    var hudState by remember { mutableStateOf(engine.snapshot()) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // Auto-pause when the app leaves the foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && engine.phase == GamePhase.PLAYING) {
                engine.pauseGame()
                hudState = engine.snapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Smooth display-refresh game loop
    LaunchedEffect(engine) {
        var lastNanos = 0L
        var hudAccum = 0f
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos == 0L) lastNanos = nanos
                val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos

                engine.step(dt)
                frameTick = nanos

                // Update Compose HUD state at ~20Hz (and immediately on phase transitions)
                hudAccum += dt
                if (hudAccum >= 0.05f || hudState.phase != engine.phase) {
                    hudAccum = 0f
                    hudState = engine.snapshot()
                }
            }
        }
    }

    // Handle hardware back button cleanly across game phases
    BackHandler(enabled = hudState.phase != GamePhase.TITLE) {
        when (engine.phase) {
            GamePhase.PLAYING -> {
                engine.pauseGame()
                hudState = engine.snapshot()
            }
            GamePhase.PAUSED -> {
                engine.resumeGame()
                hudState = engine.snapshot()
            }
            GamePhase.GAME_OVER -> {
                engine.returnToTitle()
                hudState = engine.snapshot()
            }
            GamePhase.TITLE -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (hudState.phase != GamePhase.TITLE) {
                TopTelemetryHud(
                    state = hudState,
                    onPause = {
                        engine.pauseGame()
                        hudState = engine.snapshot()
                    },
                    onToggleSound = {
                        engine.toggleSound()
                        sfx.enabled = engine.soundEnabled
                        hudState = engine.snapshot()
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size ->
                            engine.onViewportResized(size.width.toFloat(), size.height.toFloat())
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (engine.phase == GamePhase.PLAYING) {
                                    engine.input.dragTargetX = down.position.x
                                }
                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change != null && change.pressed && engine.phase == GamePhase.PLAYING) {
                                        engine.input.dragTargetX = change.position.x
                                    } else {
                                        break
                                    }
                                } while (true)
                                engine.input.dragTargetX = null
                            }
                        }
                ) {
                    renderGameScene(engine, frameTick)
                }

                FloatingGameBanner(
                    message = hudState.bannerMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                )
            }

            if (hudState.phase != GamePhase.TITLE) {
                BottomArcadeDeck(
                    nitroFraction = hudState.nitro,
                    isBoosting = hudState.isBoosting,
                    onLeftChanged = { engine.input.left = it },
                    onRightChanged = { engine.input.right = it },
                    onFireChanged = { engine.input.fire = it },
                    onBoostChanged = { engine.input.boost = it }
                )
            }
        }

        when (hudState.phase) {
            GamePhase.TITLE -> TitleOverlay(
                state = hudState,
                onSelectSkin = { skin ->
                    engine.selectSkin(skin)
                    hudState = engine.snapshot()
                },
                onStart = {
                    engine.startGame()
                    hudState = engine.snapshot()
                }
            )
            GamePhase.PAUSED -> PauseOverlay(
                state = hudState,
                onResume = {
                    engine.resumeGame()
                    hudState = engine.snapshot()
                },
                onRestart = {
                    engine.startGame()
                    hudState = engine.snapshot()
                },
                onQuit = {
                    engine.returnToTitle()
                    hudState = engine.snapshot()
                }
            )
            GamePhase.GAME_OVER -> GameOverOverlay(
                state = hudState,
                onPlayAgain = {
                    engine.startGame()
                    hudState = engine.snapshot()
                },
                onMainMenu = {
                    engine.returnToTitle()
                    hudState = engine.snapshot()
                }
            )
            GamePhase.PLAYING -> Unit
        }
    }
}
