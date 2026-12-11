package com.example.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CoralOrigin
import com.example.ui.theme.IndigoPhantom
import com.example.ui.theme.MarigoldExplorer
import com.example.ui.theme.MintPhantom
import kotlin.math.cos
import kotlin.math.sin

data class Vec3(val x: Float, val y: Float, val z: Float) {
  operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

  operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

  operator fun times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)
}

data class ProjectedPoint(
  val screen: Offset,
  val depth: Float,
  val scale: Float,
)

enum class OriginMood(val badge: String) {
  CHEEKY("Cheeky (0,0,0)"),
  WINKING("Wink Mode"),
  STARRY("Starry-Eyed"),
  SURPRISED("Whoa!"),
}

enum class SketchTool {
  INTERACT,
  DRAW_INK,
  SPAWN_PHANTOM,
}

enum class PhantomStyle {
  SLEEPY,
  CURIOUS,
  HAPPY,
}

data class WavyPhantomEntity(
  val id: Int,
  val name: String,
  val basePos: Vec3,
  val height: Float,
  val width: Float,
  val phaseOffset: Float,
  val color: Color,
  val style: PhantomStyle,
  val excitedUntilMs: Long = 0L,
  val leanX: Float = 0f,
)

data class SketchStroke3D(
  val id: Int,
  val points: List<Vec3>,
  val color: Color,
)

data class RealityObservation(
  val motionIntensity: Float = 0f,
  val motionPos: Offset? = null,
  val brightPos: Offset = Offset(0.5f, 0.35f),
  val ambientLight: Float = 0.55f,
  val ambientColor: Color = Color(0xFF94A3B8),
  val timestampMs: Long = 0L,
)

data class SketchArUiState(
  val isArCameraMode: Boolean = true,
  val useFrontCamera: Boolean = false,
  val hasCameraPermission: Boolean = false,
  val showPermissionRationale: Boolean = false,
  val isGyroEnabled: Boolean = true,
  val showLabels: Boolean = true,
  val showAxes: Boolean = false,
  val activeTool: SketchTool = SketchTool.INTERACT,
  val yawDegrees: Float = -14f,
  val pitchDegrees: Float = 10f,
  val gyroYawOffset: Float = 0f,
  val gyroPitchOffset: Float = 0f,
  val cameraDistance: Float = 6.0f,
  val drawDepthZ: Float = 0.8f,
  val waveEnergy: Float = 1.0f,
  val originMood: OriginMood = OriginMood.CHEEKY,
  val originPulseStartMs: Long = 0L,
  val stickProgressOnZ: Float = 0.48f,
  val stickWanderX: Float = 0.25f,
  val stickJumpStartMs: Long = 0L,
  val phantoms: List<WavyPhantomEntity> = defaultPhantoms(),
  val strokes: List<SketchStroke3D> = emptyList(),
  val activeStrokePoints: List<Vec3> = emptyList(),
  val selectedInkColor: Color = IndigoPhantom,
  val realityObservation: RealityObservation = RealityObservation(),
  val gazeTargetNormalized: Offset = Offset(0.5f, 0.4f),
  val realityReactionBadge: String? = null,
  val statusMessage: String? = null,
)

fun defaultPhantoms(): List<WavyPhantomEntity> =
  listOf(
    WavyPhantomEntity(
      id = 1,
      name = "Sleepy Noodle",
      basePos = Vec3(0.95f, -0.55f, 0.35f),
      height = 1.75f,
      width = 0.38f,
      phaseOffset = 0.0f,
      color = MintPhantom,
      style = PhantomStyle.SLEEPY,
    ),
    WavyPhantomEntity(
      id = 2,
      name = "Curious Serpent",
      basePos = Vec3(1.55f, -0.75f, 0.85f),
      height = 1.65f,
      width = 0.36f,
      phaseOffset = 2.1f,
      color = IndigoPhantom,
      style = PhantomStyle.CURIOUS,
    ),
  )

object SpatialMath {
  /**
   * Projects a 3D world coordinate into 2D Compose Canvas pixels using Y-up right-handed math.
   */
  fun project(
    point: Vec3,
    yawDeg: Float,
    pitchDeg: Float,
    cameraDistance: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    focalScale: Float,
  ): ProjectedPoint? {
    val yaw = Math.toRadians(yawDeg.toDouble()).toFloat()
    val pitch = Math.toRadians(pitchDeg.toDouble()).toFloat()

    val cosY = cos(yaw)
    val sinY = sin(yaw)
    val cosP = cos(pitch)
    val sinP = sin(pitch)

    val x1 = point.x * cosY + point.z * sinY
    val z1 = -point.x * sinY + point.z * cosY
    val y1 = point.y

    val y2 = y1 * cosP - z1 * sinP
    val z2 = y1 * sinP + z1 * cosP

    val depth = cameraDistance - z2
    if (depth < 0.35f) return null

    val perspective = focalScale / depth
    val cx = viewportWidth * 0.42f
    val cy = viewportHeight * 0.56f

    return ProjectedPoint(
      screen = Offset(cx + x1 * perspective, cy - y2 * perspective),
      depth = depth,
      scale = perspective / (focalScale / cameraDistance),
    )
  }

  /**
   * Unprojects a 2D screen tap/drag point onto a plane at world Z = targetZ.
   */
  fun unprojectToPlane(
    screen: Offset,
    targetZ: Float,
    yawDeg: Float,
    pitchDeg: Float,
    cameraDistance: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    focalScale: Float,
  ): Vec3 {
    val cx = viewportWidth * 0.42f
    val cy = viewportHeight * 0.56f
    val approxDepth = (cameraDistance - targetZ).coerceAtLeast(1.2f)
    val invScale = approxDepth / focalScale

    val vx = (screen.x - cx) * invScale
    val vy = -(screen.y - cy) * invScale
    val vz = targetZ

    val yaw = -Math.toRadians(yawDeg.toDouble()).toFloat()
    val pitch = -Math.toRadians(pitchDeg.toDouble()).toFloat()

    val cosP = cos(pitch)
    val sinP = sin(pitch)
    val y1 = vy * cosP - vz * sinP
    val z1 = vy * sinP + vz * cosP

    val cosY = cos(yaw)
    val sinY = sin(yaw)
    val wx = vx * cosY + z1 * sinY
    val wz = -vx * sinY + z1 * cosY

    return Vec3(wx, y1, wz)
  }

  val inkPalette: List<Color> = listOf(IndigoPhantom, CoralOrigin, MintPhantom, MarigoldExplorer)
}
