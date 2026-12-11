package com.example.viewmodel

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import com.example.model.OriginMood
import com.example.model.PhantomStyle
import com.example.model.RealityObservation
import com.example.model.SketchArUiState
import com.example.model.SketchStroke3D
import com.example.model.SketchTool
import com.example.model.SpatialMath
import com.example.model.Vec3
import com.example.model.WavyPhantomEntity
import com.example.model.defaultPhantoms
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SketchArViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(SketchArUiState())
  val uiState: StateFlow<SketchArUiState> = _uiState.asStateFlow()

  private var nextPhantomId = 3
  private var nextStrokeId = 1
  private var lastMotionReactionMs = 0L

  fun onCameraPermissionResult(granted: Boolean, requestArActivation: Boolean) {
    _uiState.update { state ->
      if (granted) {
        state.copy(
          hasCameraPermission = true,
          showPermissionRationale = false,
          isArCameraMode = if (requestArActivation) true else state.isArCameraMode,
          statusMessage = if (requestArActivation) "Watching reality via live camera" else null,
        )
      } else {
        state.copy(
          hasCameraPermission = false,
          showPermissionRationale = requestArActivation,
          isArCameraMode = false,
        )
      }
    }
  }

  fun setPaperMode() {
    _uiState.update {
      it.copy(
        isArCameraMode = false,
        showPermissionRationale = false,
        showAxes = true,
        statusMessage = "Paper Studio mode",
      )
    }
  }

  fun flipCamera() {
    _uiState.update { state ->
      val nextFront = !state.useFrontCamera
      state.copy(
        useFrontCamera = nextFront,
        statusMessage = if (nextFront) "Front cam: watching you!" else "Rear cam: watching the room",
      )
    }
  }

  fun dismissRationale() {
    _uiState.update { it.copy(showPermissionRationale = false, isArCameraMode = false) }
  }

  fun toggleGyro() {
    _uiState.update {
      val next = !it.isGyroEnabled
      it.copy(
        isGyroEnabled = next,
        gyroYawOffset = if (next) it.gyroYawOffset else 0f,
        gyroPitchOffset = if (next) it.gyroPitchOffset else 0f,
        statusMessage = if (next) "Gyro parallax enabled" else "Gyro parallax paused",
      )
    }
  }

  fun updateGyroTilt(yawOffset: Float, pitchOffset: Float) {
    _uiState.update { state ->
      if (!state.isGyroEnabled) return@update state
      state.copy(gyroYawOffset = yawOffset, gyroPitchOffset = pitchOffset)
    }
  }

  fun toggleLabels() {
    _uiState.update { it.copy(showLabels = !it.showLabels) }
  }

  fun toggleAxes() {
    _uiState.update { it.copy(showAxes = !it.showAxes) }
  }

  fun selectTool(tool: SketchTool) {
    _uiState.update { it.copy(activeTool = tool, statusMessage = null) }
  }

  fun selectInkColor(color: Color) {
    _uiState.update { it.copy(selectedInkColor = color) }
  }

  fun updateDepthZ(z: Float) {
    _uiState.update { it.copy(drawDepthZ = z.coerceIn(-1.2f, 2.4f)) }
  }

  fun updateWaveEnergy(energy: Float) {
    _uiState.update { it.copy(waveEnergy = energy.coerceIn(0.3f, 2.6f)) }
  }

  fun orbitBy(deltaX: Float, deltaY: Float) {
    _uiState.update { state ->
      state.copy(
        yawDegrees = (state.yawDegrees + deltaX * 0.25f).coerceIn(-75f, 75f),
        pitchDegrees = (state.pitchDegrees + deltaY * 0.22f).coerceIn(-45f, 55f),
      )
    }
  }

  fun zoomBy(scaleChange: Float) {
    _uiState.update { state ->
      state.copy(cameraDistance = (state.cameraDistance / scaleChange).coerceIn(3.4f, 10.5f))
    }
  }

  /**
   * Feeds real CameraX image analysis observations into character gaze, motion dodge, and mood.
   */
  fun onRealityObservation(obs: RealityObservation, nowMs: Long) {
    _uiState.update { state ->
      val rawTarget =
        if (obs.motionIntensity > 0.14f && obs.motionPos != null) {
          obs.motionPos
        } else {
          obs.brightPos
        }

      // Smooth exponential filter for organic eye movement
      val alpha = if (obs.motionIntensity > 0.14f) 0.36f else 0.12f
      val smoothGaze =
        Offset(
          x = state.gazeTargetNormalized.x + (rawTarget.x - state.gazeTargetNormalized.x) * alpha,
          y = state.gazeTargetNormalized.y + (rawTarget.y - state.gazeTargetNormalized.y) * alpha,
        )

      val strongMotion = obs.motionIntensity > 0.32f && obs.motionPos != null
      var nextStickJump = state.stickJumpStartMs
      var nextStickWander = state.stickWanderX
      var nextMood = state.originMood
      var nextPulse = state.originPulseStartMs

      if (strongMotion && nowMs - lastMotionReactionMs > 950L) {
        lastMotionReactionMs = nowMs
        nextStickJump = nowMs
        val motionX = obs.motionPos?.x ?: 0.5f
        // Stick explorer scurries toward or playfully dodges away from detected movement
        nextStickWander =
          if (motionX < 0.5f) {
            (state.stickWanderX + 0.45f).coerceAtMost(1.35f)
          } else {
            (state.stickWanderX - 0.45f).coerceAtLeast(-0.65f)
          }
        nextMood = if (obs.motionIntensity > 0.55f) OriginMood.SURPRISED else OriginMood.STARRY
        nextPulse = nowMs
      } else if (obs.ambientLight < 0.22f) {
        nextMood = OriginMood.CHEEKY
      } else if (obs.ambientLight > 0.78f && obs.motionIntensity < 0.15f) {
        nextMood = OriginMood.WINKING
      }

      // Phantoms lean away from real-world motion on their side of the frame
      val updatedPhantoms =
        state.phantoms.mapIndexed { idx, p ->
          val motionPos = obs.motionPos
          val targetLean =
            if (motionPos != null && obs.motionIntensity > 0.16f) {
              val phantomSide = if (idx % 2 == 0) 0.58f else 0.78f
              val dx = phantomSide - motionPos.x
              if (abs(dx) < 0.4f) {
                (if (dx >= 0f) 0.26f else -0.26f) * obs.motionIntensity
              } else {
                0f
              }
            } else {
              0f
            }
          val smoothLean = p.leanX + (targetLean - p.leanX) * 0.25f
          val excite =
            if (strongMotion && nowMs - p.excitedUntilMs > 1200L) nowMs + 1400L else p.excitedUntilMs
          p.copy(leanX = smoothLean, excitedUntilMs = excite)
        }

      val reaction =
        when {
          obs.motionIntensity > 0.45f -> "Whoa! Tracking fast motion"
          obs.motionIntensity > 0.18f -> "Watching movement in frame"
          obs.ambientLight < 0.20f -> "Cozy dark room glow"
          obs.ambientLight > 0.78f -> "Following bright light"
          else -> "Peeking at the room..."
        }

      state.copy(
        realityObservation = obs,
        gazeTargetNormalized = smoothGaze,
        originMood = nextMood,
        originPulseStartMs = nextPulse,
        stickJumpStartMs = nextStickJump,
        stickWanderX = nextStickWander,
        phantoms = updatedPhantoms,
        realityReactionBadge = reaction,
      )
    }
  }

  fun pokeOrigin(nowMs: Long) {
    _uiState.update { state ->
      val moods = OriginMood.entries
      val nextMood = moods[(moods.indexOf(state.originMood) + 1) % moods.size]
      state.copy(
        originMood = nextMood,
        originPulseStartMs = nowMs,
        statusMessage = "Origin (0,0,0): ${nextMood.badge}",
      )
    }
  }

  fun pokeStickExplorer(nowMs: Long) {
    _uiState.update { state ->
      val nextProgress =
        when {
          state.stickProgressOnZ < 0.35f -> 0.50f
          state.stickProgressOnZ < 0.65f -> 0.78f
          else -> 0.24f
        }
      state.copy(
        stickJumpStartMs = nowMs,
        stickProgressOnZ = nextProgress,
        statusMessage = "Stick Explorer hopped!",
      )
    }
  }

  fun pokePhantom(phantomId: Int, nowMs: Long) {
    _uiState.update { state ->
      val updated =
        state.phantoms.map { p ->
          if (p.id == phantomId) p.copy(excitedUntilMs = nowMs + 1800L) else p
        }
      val target = updated.firstOrNull { it.id == phantomId }
      state.copy(
        phantoms = updated,
        statusMessage = target?.let { "${it.name} is wiggling!" },
      )
    }
  }

  fun spawnPhantomAt(
    screenPos: Offset,
    viewportWidth: Float,
    viewportHeight: Float,
    nowMs: Long,
  ) {
    val state = _uiState.value
    val focalScale = minOf(viewportWidth, viewportHeight) * 1.15f
    val worldPos =
      SpatialMath.unprojectToPlane(
        screen = screenPos,
        targetZ = state.drawDepthZ,
        yawDeg = state.yawDegrees + state.gyroYawOffset,
        pitchDeg = state.pitchDegrees + state.gyroPitchOffset,
        cameraDistance = state.cameraDistance,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        focalScale = focalScale,
      )
    val id = nextPhantomId++
    val styles = PhantomStyle.entries
    val colors = SpatialMath.inkPalette
    val newPhantom =
      WavyPhantomEntity(
        id = id,
        name = "Phantom #$id",
        basePos =
          Vec3(
            worldPos.x.coerceIn(-2.2f, 2.4f),
            (worldPos.y - 0.6f).coerceIn(-1.5f, 0.8f),
            state.drawDepthZ,
          ),
        height = 1.45f + (id % 3) * 0.22f,
        width = 0.36f,
        phaseOffset = id * 1.1f,
        color = colors[id % colors.size],
        style = styles[id % styles.size],
        excitedUntilMs = nowMs + 1400L,
      )
    _uiState.update {
      it.copy(
        phantoms = it.phantoms + newPhantom,
        statusMessage = "Dropped ${newPhantom.name} into the scene",
      )
    }
  }

  fun startStroke(screenPos: Offset, viewportWidth: Float, viewportHeight: Float) {
    val pt = screenToWorld(screenPos, viewportWidth, viewportHeight)
    _uiState.update { it.copy(activeStrokePoints = listOf(pt)) }
  }

  fun appendStroke(screenPos: Offset, viewportWidth: Float, viewportHeight: Float) {
    val pt = screenToWorld(screenPos, viewportWidth, viewportHeight)
    _uiState.update { state ->
      val last = state.activeStrokePoints.lastOrNull()
      if (last != null) {
        val dx = pt.x - last.x
        val dy = pt.y - last.y
        if (dx * dx + dy * dy < 0.0012f) return@update state
      }
      state.copy(activeStrokePoints = state.activeStrokePoints + pt)
    }
  }

  fun finishStroke() {
    _uiState.update { state ->
      if (state.activeStrokePoints.size < 2) {
        state.copy(activeStrokePoints = emptyList())
      } else {
        val stroke =
          SketchStroke3D(
            id = nextStrokeId++,
            points = state.activeStrokePoints,
            color = state.selectedInkColor,
          )
        state.copy(
          strokes = state.strokes + stroke,
          activeStrokePoints = emptyList(),
        )
      }
    }
  }

  fun undoLast() {
    _uiState.update { state ->
      when {
        state.strokes.isNotEmpty() -> state.copy(strokes = state.strokes.dropLast(1))
        state.phantoms.size > 2 -> state.copy(phantoms = state.phantoms.dropLast(1))
        else -> state
      }
    }
  }

  fun resetScene() {
    nextPhantomId = 3
    nextStrokeId = 1
    _uiState.update { state ->
      state.copy(
        yawDegrees = -14f,
        pitchDegrees = 10f,
        cameraDistance = 6.0f,
        drawDepthZ = 0.8f,
        waveEnergy = 1.0f,
        originMood = OriginMood.CHEEKY,
        stickProgressOnZ = 0.48f,
        stickWanderX = 0.25f,
        phantoms = defaultPhantoms(),
        strokes = emptyList(),
        activeStrokePoints = emptyList(),
        statusMessage = "Reset characters!",
      )
    }
  }

  private fun screenToWorld(
    screenPos: Offset,
    viewportWidth: Float,
    viewportHeight: Float,
  ): Vec3 {
    val state = _uiState.value
    val focalScale = minOf(viewportWidth, viewportHeight) * 1.15f
    return SpatialMath.unprojectToPlane(
      screen = screenPos,
      targetZ = state.drawDepthZ,
      yawDeg = state.yawDegrees + state.gyroYawOffset,
      pitchDeg = state.pitchDegrees + state.gyroPitchOffset,
      cameraDistance = state.cameraDistance,
      viewportWidth = viewportWidth,
      viewportHeight = viewportHeight,
      focalScale = focalScale,
    )
  }
}
