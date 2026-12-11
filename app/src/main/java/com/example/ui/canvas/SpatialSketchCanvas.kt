package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OriginMood
import com.example.model.PhantomStyle
import com.example.model.SketchArUiState
import com.example.model.SketchStroke3D
import com.example.model.SketchTool
import com.example.model.SpatialMath
import com.example.model.Vec3
import com.example.model.WavyPhantomEntity
import com.example.ui.theme.CoralOrigin
import com.example.ui.theme.InkDeep
import com.example.ui.theme.InkMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MarigoldExplorer
import com.example.ui.theme.PaperCream
import com.example.ui.theme.PaperGridLine
import com.example.ui.theme.SkyAxis
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class HitTargets(
  val originScreen: Offset? = null,
  val stickScreen: Offset? = null,
  val phantomCenters: List<Pair<Int, Offset>> = emptyList(),
)

@Composable
fun SpatialSketchCanvas(
  uiState: SketchArUiState,
  onOrbit: (Float, Float) -> Unit,
  onZoom: (Float) -> Unit,
  onPokeOrigin: (Long) -> Unit,
  onPokeStick: (Long) -> Unit,
  onPokePhantom: (Int, Long) -> Unit,
  onSpawnPhantom: (Offset, Float, Float, Long) -> Unit,
  onStartStroke: (Offset, Float, Float) -> Unit,
  onAppendStroke: (Offset, Float, Float) -> Unit,
  onFinishStroke: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var frameTimeMs by remember { mutableLongStateOf(0L) }
  LaunchedEffect(Unit) {
    while (true) {
      withFrameMillis { ms -> frameTimeMs = ms }
    }
  }

  var canvasSize by remember { mutableStateOf(IntSize.Zero) }
  var hitTargets by remember { mutableStateOf(HitTargets()) }
  val textMeasurer = rememberTextMeasurer()

  val latestState by rememberUpdatedState(uiState)
  val latestFrameMs by rememberUpdatedState(frameTimeMs)
  val latestSize by rememberUpdatedState(canvasSize)
  val latestHits by rememberUpdatedState(hitTargets)

  val yaw = uiState.yawDegrees + uiState.gyroYawOffset
  val pitch = uiState.pitchDegrees + uiState.gyroPitchOffset

  Canvas(
    modifier =
      modifier
        .fillMaxSize()
        .onSizeChanged { canvasSize = it }
        .pointerInput(Unit) {
          detectTapGestures { tapOffset ->
            val state = latestState
            val size = latestSize
            val now = latestFrameMs
            when (state.activeTool) {
              SketchTool.SPAWN_PHANTOM -> {
                if (size.width > 0 && size.height > 0) {
                  onSpawnPhantom(tapOffset, size.width.toFloat(), size.height.toFloat(), now)
                }
              }
              SketchTool.INTERACT,
              SketchTool.DRAW_INK -> {
                val touchRadiusPx = 44.dp.toPx()
                val hits = latestHits
                val originDist =
                  hits.originScreen?.let { hypot(tapOffset.x - it.x, tapOffset.y - it.y) }
                    ?: Float.MAX_VALUE
                val stickDist =
                  hits.stickScreen?.let { hypot(tapOffset.x - it.x, tapOffset.y - it.y) }
                    ?: Float.MAX_VALUE
                val bestPhantom =
                  hits.phantomCenters
                    .map { (id, pt) -> id to hypot(tapOffset.x - pt.x, tapOffset.y - pt.y) }
                    .minByOrNull { it.second }

                when {
                  originDist <= touchRadiusPx -> onPokeOrigin(now)
                  stickDist <= touchRadiusPx -> onPokeStick(now)
                  bestPhantom != null && bestPhantom.second <= touchRadiusPx * 1.25f ->
                    onPokePhantom(bestPhantom.first, now)
                }
              }
            }
          }
        }
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { startOffset ->
              if (latestState.activeTool == SketchTool.DRAW_INK) {
                val s = latestSize
                if (s.width > 0 && s.height > 0) {
                  onStartStroke(startOffset, s.width.toFloat(), s.height.toFloat())
                }
              }
            },
            onDragEnd = {
              if (latestState.activeTool == SketchTool.DRAW_INK) {
                onFinishStroke()
              }
            },
            onDragCancel = {
              if (latestState.activeTool == SketchTool.DRAW_INK) {
                onFinishStroke()
              }
            },
            onDrag = { change, dragAmount ->
              change.consume()
              when (latestState.activeTool) {
                SketchTool.DRAW_INK -> {
                  val s = latestSize
                  if (s.width > 0 && s.height > 0) {
                    onAppendStroke(change.position, s.width.toFloat(), s.height.toFloat())
                  }
                }
                SketchTool.INTERACT,
                SketchTool.SPAWN_PHANTOM -> {
                  onOrbit(dragAmount.x, dragAmount.y)
                }
              }
            },
          )
        }
        .pointerInput(Unit) {
          detectTransformGestures { _, _, zoom, _ ->
            if (latestState.activeTool != SketchTool.DRAW_INK && zoom != 1f) {
              onZoom(zoom)
            }
          }
        }
  ) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@Canvas
    val focalScale = minOf(w, h) * 1.15f
    val tSec = frameTimeMs / 1000f
    val isAr = uiState.isArCameraMode && uiState.hasCameraPermission
    val gazePixelTarget =
      Offset(uiState.gazeTargetNormalized.x * w, uiState.gazeTargetNormalized.y * h)

    // 1. Background (Paper grid vs live camera corner reticle + real-world motion target)
    if (!isAr) {
      drawPaperBackdrop(w = w, h = h)
    } else if (uiState.showLabels) {
      drawRealityVisionReticle(
        w = w,
        h = h,
        gazePixel = gazePixelTarget,
        motionIntensity = uiState.realityObservation.motionIntensity,
        ambientColor = uiState.realityObservation.ambientColor,
      )
    }

    fun projectPt(p: Vec3) =
      SpatialMath.project(
        point = p,
        yawDeg = yaw,
        pitchDeg = pitch,
        cameraDistance = uiState.cameraDistance,
        viewportWidth = w,
        viewportHeight = h,
        focalScale = focalScale,
      )

    // 2. Optional 3D Coordinate Axes (hidden by default in Reality Camera so characters inhabit real space)
    val originWorld = Vec3(-0.35f, -0.68f, 0f)
    val xAxisEnd = Vec3(2.25f, -0.68f, 0f)
    val yAxisEnd = Vec3(-0.35f, 1.55f, 0f)
    val zAxisEnd = Vec3(1.65f, 1.15f, 2.0f)

    val originProj = projectPt(originWorld)
    val xProj = projectPt(xAxisEnd)
    val yProj = projectPt(yAxisEnd)
    val zProj = projectPt(zAxisEnd)

    if (uiState.showAxes || !isAr) {
      drawFloorGrid(isAr = isAr, project = ::projectPt)

      val axisColor = if (isAr) Color(0xFFF8FAFC) else InkDeep
      if (originProj != null && xProj != null) {
        drawArrowLine(originProj.screen, xProj.screen, axisColor, 3.dp.toPx())
        if (uiState.showLabels) {
          drawAxisLabel(textMeasurer, "X", xProj.screen + Offset(10f, -8f), axisColor)
        }
      }
      if (originProj != null && yProj != null) {
        drawArrowLine(originProj.screen, yProj.screen, axisColor, 3.dp.toPx())
        if (uiState.showLabels) {
          drawAxisLabel(textMeasurer, "Y", yProj.screen + Offset(-8f, -26f), axisColor)
        }
      }
      if (originProj != null && zProj != null) {
        drawArrowLine(originProj.screen, zProj.screen, CoralOrigin, 3.4.dp.toPx())
        if (uiState.showLabels) {
          drawAxisLabel(textMeasurer, "Z", zProj.screen + Offset(10f, -14f), CoralOrigin)
        }
      }
    }

    // Pulse ripple when Origin reacts to real-world motion or tap
    val pulseElapsed = (frameTimeMs - uiState.originPulseStartMs).coerceAtLeast(0L)
    if (uiState.originPulseStartMs > 0L && pulseElapsed < 900L && originProj != null) {
      val progress = pulseElapsed / 900f
      drawCircle(
        color = CoralOrigin.copy(alpha = (1f - progress) * 0.65f),
        radius = (26.dp.toPx() + progress * 90.dp.toPx()),
        center = originProj.screen,
        style = Stroke(width = 3.dp.toPx()),
      )
    }

    // 3. User-drawn 3D Ink Strokes
    val allStrokes =
      if (uiState.activeStrokePoints.size >= 2) {
        uiState.strokes +
          SketchStroke3D(
            id = -1,
            points = uiState.activeStrokePoints,
            color = uiState.selectedInkColor,
          )
      } else {
        uiState.strokes
      }

    for (stroke in allStrokes) {
      val path = Path()
      var started = false
      for (pt in stroke.points) {
        val proj = projectPt(pt) ?: continue
        if (!started) {
          path.moveTo(proj.screen.x, proj.screen.y)
          started = true
        } else {
          path.lineTo(proj.screen.x, proj.screen.y)
        }
      }
      if (started) {
        drawPath(
          path = path,
          color = stroke.color,
          style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
      }
    }

    // 4. Wavy Phantoms watching reality & dodging nearby motion
    val sortedPhantoms =
      uiState.phantoms
        .mapNotNull { entity ->
          val centerProj =
            projectPt(entity.basePos + Vec3(entity.leanX, entity.height * 0.55f, 0f))
          centerProj?.let { Triple(entity, it.depth, it.screen) }
        }
        .sortedByDescending { it.second }

    val phantomHits = mutableListOf<Pair<Int, Offset>>()
    for ((phantom, _, centerScreen) in sortedPhantoms) {
      phantomHits.add(phantom.id to centerScreen)
      drawWavyPhantom(
        entity = phantom,
        tSec = tSec,
        nowMs = frameTimeMs,
        waveEnergy = uiState.waveEnergy,
        ambientLight = uiState.realityObservation.ambientLight,
        gazePixel = gazePixelTarget,
        isAr = isAr,
        showLabels = uiState.showLabels,
        textMeasurer = textMeasurer,
        project = ::projectPt,
      )
    }

    // 5. Stick Explorer roaming & watching reality
    val jumpElapsed = (frameTimeMs - uiState.stickJumpStartMs).coerceAtLeast(0L)
    val jumpOffset =
      if (uiState.stickJumpStartMs > 0L && jumpElapsed < 650L) {
        val p = jumpElapsed / 650f
        sin(p * PI.toFloat()) * 0.48f
      } else {
        0f
      }

    val stickBase =
      if (isAr && !uiState.showAxes) {
        // Roam freely near the lower-center foreground of the real camera frame
        val roamX = uiState.stickWanderX + sin(tSec * 0.85f) * 0.28f
        val roamZ = 0.55f + cos(tSec * 0.65f) * 0.25f
        Vec3(roamX, -0.72f + jumpOffset + sin(tSec * 2.8f) * 0.03f, roamZ)
      } else {
        originWorld +
          (zAxisEnd - originWorld) * uiState.stickProgressOnZ +
          Vec3(0f, jumpOffset + sin(tSec * 2.4f) * 0.04f, 0f)
      }

    val stickScreen =
      drawStickExplorer(
        baseWorld = stickBase,
        tSec = tSec,
        isJumping = jumpOffset > 0.02f,
        gazePixel = gazePixelTarget,
        isAr = isAr,
        showLabel = uiState.showLabels,
        textMeasurer = textMeasurer,
        project = ::projectPt,
      )

    // 6. Cheeky Origin Orb watching the real world
    if (originProj != null) {
      drawOriginOrb(
        center = originProj.screen,
        scale = originProj.scale,
        mood = uiState.originMood,
        gazePixel = gazePixelTarget,
        ambientLight = uiState.realityObservation.ambientLight,
        tSec = tSec,
        isAr = isAr,
        showLabel = uiState.showLabels && (uiState.showAxes || !isAr),
        textMeasurer = textMeasurer,
      )
    }

    hitTargets =
      HitTargets(
        originScreen = originProj?.screen,
        stickScreen = stickScreen,
        phantomCenters = phantomHits,
      )
  }
}

private fun DrawScope.drawPaperBackdrop(w: Float, h: Float) {
  drawRect(
    brush =
      Brush.verticalGradient(
        colors = listOf(Color(0xFFFDF9F0), PaperCream, Color(0xFFF4ECDA))
      )
  )
  val step = 28.dp.toPx()
  var x = 0f
  while (x <= w) {
    drawLine(
      color = PaperGridLine.copy(alpha = 0.7f),
      start = Offset(x, 0f),
      end = Offset(x, h),
      strokeWidth = 1.dp.toPx(),
    )
    x += step
  }
  var y = 0f
  while (y <= h) {
    drawLine(
      color = PaperGridLine.copy(alpha = 0.7f),
      start = Offset(0f, y),
      end = Offset(w, y),
      strokeWidth = 1.dp.toPx(),
    )
    y += step
  }
}

private fun DrawScope.drawRealityVisionReticle(
  w: Float,
  h: Float,
  gazePixel: Offset,
  motionIntensity: Float,
  ambientColor: Color,
) {
  // Lightweight corner brackets + subtle focus ring where characters spot motion/light
  val pad = 22.dp.toPx()
  val len = 18.dp.toPx()
  val color = SkyAxis.copy(alpha = 0.55f)
  val stroke = 2.dp.toPx()

  drawLine(color, Offset(pad, pad), Offset(pad + len, pad), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(pad, pad), Offset(pad, pad + len), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(w - pad, pad), Offset(w - pad - len, pad), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(w - pad, pad), Offset(w - pad, pad + len), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(pad, h - pad), Offset(pad + len, h - pad), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(pad, h - pad), Offset(pad, h - pad - len), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), stroke, cap = StrokeCap.Round)
  drawLine(color, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), stroke, cap = StrokeCap.Round)

  // Live vision attention ring around what the characters are watching
  val ringRadius = (16.dp.toPx() + motionIntensity * 22.dp.toPx())
  val ringColor = if (motionIntensity > 0.16f) CoralOrigin else ambientColor.copy(alpha = 0.85f)
  drawCircle(
    color = ringColor.copy(alpha = 0.5f),
    radius = ringRadius,
    center = gazePixel,
    style = Stroke(width = 1.8.dp.toPx()),
  )
  drawCircle(
    color = ringColor.copy(alpha = 0.8f),
    radius = 3.5.dp.toPx(),
    center = gazePixel,
  )
}

private fun DrawScope.drawFloorGrid(
  isAr: Boolean,
  project: (Vec3) -> com.example.model.ProjectedPoint?,
) {
  val floorColor = if (isAr) SkyAxis.copy(alpha = 0.25f) else InkMuted.copy(alpha = 0.16f)
  val floorY = -0.82f
  for (i in 0..4) {
    val offset = i * 0.55f
    val a = project(Vec3(-0.35f, floorY, offset))
    val b = project(Vec3(1.85f, floorY, offset))
    if (a != null && b != null) {
      drawLine(floorColor, a.screen, b.screen, strokeWidth = 1.2.dp.toPx())
    }
    val c = project(Vec3(-0.35f + offset, floorY, 0f))
    val d = project(Vec3(-0.35f + offset, floorY, 2.2f))
    if (c != null && d != null) {
      drawLine(floorColor, c.screen, d.screen, strokeWidth = 1.2.dp.toPx())
    }
  }
}

private fun DrawScope.drawArrowLine(
  start: Offset,
  end: Offset,
  color: Color,
  strokeWidth: Float,
) {
  drawLine(
    color = color,
    start = start,
    end = end,
    strokeWidth = strokeWidth,
    cap = StrokeCap.Round,
  )
  val angle = atan2(end.y - start.y, end.x - start.x)
  val headLen = 13.dp.toPx()
  val spread = 0.45f
  val p1 = Offset(end.x - headLen * cos(angle - spread), end.y - headLen * sin(angle - spread))
  val p2 = Offset(end.x - headLen * cos(angle + spread), end.y - headLen * sin(angle + spread))
  drawLine(color, end, p1, strokeWidth, cap = StrokeCap.Round)
  drawLine(color, end, p2, strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawAxisLabel(
  textMeasurer: TextMeasurer,
  label: String,
  pos: Offset,
  color: Color,
) {
  val layout =
    textMeasurer.measure(
      text = label,
      style =
        TextStyle(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          color = color,
        ),
    )
  drawText(layout, topLeft = pos)
}

private fun computeGazeOffset(from: Offset, target: Offset, maxShift: Float): Offset {
  val dx = target.x - from.x
  val dy = target.y - from.y
  val dist = hypot(dx, dy)
  if (dist < 1f) return Offset.Zero
  val factor = (dist / 260f).coerceAtMost(1f) * maxShift
  return Offset((dx / dist) * factor, (dy / dist) * factor)
}

private fun DrawScope.drawOriginOrb(
  center: Offset,
  scale: Float,
  mood: OriginMood,
  gazePixel: Offset,
  ambientLight: Float,
  tSec: Float,
  isAr: Boolean,
  showLabel: Boolean,
  textMeasurer: TextMeasurer,
) {
  val r = (24.dp.toPx() * scale).coerceIn(16.dp.toPx(), 42.dp.toPx())
  val bob = sin(tSec * 2.2f) * 2.dp.toPx()
  val c = center + Offset(0f, bob)
  val gazeShift = computeGazeOffset(c, gazePixel, r * 0.14f)

  val glowAlpha = if (isAr && ambientLight < 0.28f) 0.55f else if (isAr) 0.35f else 0.2f
  drawCircle(color = CoralOrigin.copy(alpha = glowAlpha), radius = r * 1.35f, center = c)
  drawCircle(color = CoralOrigin, radius = r, center = c)
  drawCircle(
    color = if (isAr) Color.White else InkDeep,
    radius = r,
    center = c,
    style = Stroke(width = 2.6.dp.toPx()),
  )

  val ink = InkDeep
  val eyeY = c.y - r * 0.18f
  val eyeOffsetX = r * 0.34f
  when (mood) {
    OriginMood.CHEEKY -> {
      drawCircle(Color.White, radius = r * 0.16f, center = Offset(c.x - eyeOffsetX, eyeY))
      drawCircle(Color.White, radius = r * 0.16f, center = Offset(c.x + eyeOffsetX, eyeY))
      drawCircle(ink, radius = r * 0.09f, center = Offset(c.x - eyeOffsetX, eyeY) + gazeShift)
      drawCircle(ink, radius = r * 0.09f, center = Offset(c.x + eyeOffsetX, eyeY) + gazeShift)
      val smile =
        Path().apply {
          moveTo(c.x - r * 0.38f, c.y + r * 0.14f)
          quadraticTo(c.x, c.y + r * 0.56f, c.x + r * 0.38f, c.y + r * 0.14f)
        }
      drawPath(smile, color = ink, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
    }
    OriginMood.WINKING -> {
      drawCircle(Color.White, radius = r * 0.16f, center = Offset(c.x - eyeOffsetX, eyeY))
      drawCircle(ink, radius = r * 0.09f, center = Offset(c.x - eyeOffsetX, eyeY) + gazeShift)
      drawLine(
        color = ink,
        start = Offset(c.x + eyeOffsetX - r * 0.14f, eyeY),
        end = Offset(c.x + eyeOffsetX + r * 0.14f, eyeY),
        strokeWidth = 2.4.dp.toPx(),
        cap = StrokeCap.Round,
      )
      val grin =
        Path().apply {
          moveTo(c.x - r * 0.36f, c.y + r * 0.16f)
          quadraticTo(c.x + r * 0.08f, c.y + r * 0.54f, c.x + r * 0.4f, c.y + r * 0.08f)
        }
      drawPath(grin, color = ink, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
    }
    OriginMood.STARRY -> {
      val s = r * 0.16f
      listOf(c.x - eyeOffsetX, c.x + eyeOffsetX).forEach { ex ->
        val ec = Offset(ex, eyeY) + gazeShift
        drawLine(ink, Offset(ec.x - s, ec.y), Offset(ec.x + s, ec.y), 2.dp.toPx(), StrokeCap.Round)
        drawLine(ink, Offset(ec.x, ec.y - s), Offset(ec.x, ec.y + s), 2.dp.toPx(), StrokeCap.Round)
      }
      drawCircle(ink, radius = r * 0.18f, center = Offset(c.x, c.y + r * 0.28f))
    }
    OriginMood.SURPRISED -> {
      drawCircle(Color.White, radius = r * 0.18f, center = Offset(c.x - eyeOffsetX, eyeY))
      drawCircle(Color.White, radius = r * 0.18f, center = Offset(c.x + eyeOffsetX, eyeY))
      drawCircle(ink, radius = r * 0.1f, center = Offset(c.x - eyeOffsetX, eyeY) + gazeShift)
      drawCircle(ink, radius = r * 0.1f, center = Offset(c.x + eyeOffsetX, eyeY) + gazeShift)
      drawCircle(
        color = ink,
        radius = r * 0.19f,
        center = Offset(c.x, c.y + r * 0.3f),
        style = Stroke(2.4.dp.toPx()),
      )
    }
  }

  if (showLabel) {
    val label =
      textMeasurer.measure(
        text = "(0,0,0)",
        style =
          TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = if (isAr) Color.White else InkDeep,
          ),
      )
    drawText(label, topLeft = Offset(c.x - label.size.width / 2f, c.y + r + 4.dp.toPx()))
  }
}

private fun DrawScope.drawStickExplorer(
  baseWorld: Vec3,
  tSec: Float,
  isJumping: Boolean,
  gazePixel: Offset,
  isAr: Boolean,
  showLabel: Boolean,
  textMeasurer: TextMeasurer,
  project: (Vec3) -> com.example.model.ProjectedPoint?,
): Offset? {
  val waveArm = if (isJumping) sin(tSec * 16f) * 0.25f else sin(tSec * 3.6f) * 0.14f
  val legStride = if (isJumping) 0.18f else sin(tSec * 3.6f) * 0.09f

  val hip = baseWorld + Vec3(0f, 0.28f, 0f)
  val shoulder = baseWorld + Vec3(0f, 0.56f, 0f)
  val head = baseWorld + Vec3(0f, 0.74f, 0f)
  val leftHand = baseWorld + Vec3(-0.22f, 0.62f + waveArm, 0f)
  val rightHand = baseWorld + Vec3(0.22f, 0.66f - waveArm, 0f)
  val leftFoot = baseWorld + Vec3(-0.15f - legStride * 0.4f, 0.02f, 0f)
  val rightFoot = baseWorld + Vec3(0.15f + legStride * 0.4f, 0.02f, 0f)

  val pHip = project(hip) ?: return null
  val pShoulder = project(shoulder) ?: return null
  val pHead = project(head) ?: return null
  val pLHand = project(leftHand) ?: return null
  val pRHand = project(rightHand) ?: return null
  val pLFoot = project(leftFoot) ?: return null
  val pRFoot = project(rightFoot) ?: return null

  val strokeW = (3.4.dp.toPx() * pHead.scale).coerceIn(2.2.dp.toPx(), 6.dp.toPx())
  val outlineColor = if (isAr) Color.White else InkDeep

  val pShadow = project(baseWorld.copy(y = baseWorld.y - 0.04f))
  if (pShadow != null) {
    drawOval(
      color = (if (isAr) Color.Black else InkDeep).copy(alpha = 0.2f),
      topLeft = pShadow.screen - Offset(14.dp.toPx(), 4.dp.toPx()),
      size = Size(28.dp.toPx(), 8.dp.toPx()),
    )
  }

  drawLine(outlineColor, pHip.screen, pShoulder.screen, strokeW, cap = StrokeCap.Round)
  drawLine(outlineColor, pShoulder.screen, pLHand.screen, strokeW, cap = StrokeCap.Round)
  drawLine(outlineColor, pShoulder.screen, pRHand.screen, strokeW, cap = StrokeCap.Round)
  drawLine(outlineColor, pHip.screen, pLFoot.screen, strokeW, cap = StrokeCap.Round)
  drawLine(outlineColor, pHip.screen, pRFoot.screen, strokeW, cap = StrokeCap.Round)

  val headR = (17.dp.toPx() * pHead.scale).coerceIn(11.dp.toPx(), 28.dp.toPx())
  val gazeShift = computeGazeOffset(pHead.screen, gazePixel, headR * 0.14f)

  drawCircle(color = MarigoldExplorer, radius = headR, center = pHead.screen)
  drawCircle(
    color = outlineColor,
    radius = headR,
    center = pHead.screen,
    style = Stroke(width = strokeW * 0.85f),
  )

  val faceInk = InkDeep
  drawCircle(
    Color.White,
    radius = headR * 0.16f,
    center = pHead.screen + Offset(-headR * 0.32f, -headR * 0.15f),
  )
  drawCircle(
    Color.White,
    radius = headR * 0.16f,
    center = pHead.screen + Offset(headR * 0.32f, -headR * 0.15f),
  )
  drawCircle(
    faceInk,
    radius = headR * 0.09f,
    center = pHead.screen + Offset(-headR * 0.32f, -headR * 0.15f) + gazeShift,
  )
  drawCircle(
    faceInk,
    radius = headR * 0.09f,
    center = pHead.screen + Offset(headR * 0.32f, -headR * 0.15f) + gazeShift,
  )
  val smile =
    Path().apply {
      moveTo(pHead.screen.x - headR * 0.34f, pHead.screen.y + headR * 0.14f)
      quadraticTo(
        pHead.screen.x,
        pHead.screen.y + headR * 0.5f,
        pHead.screen.x + headR * 0.34f,
        pHead.screen.y + headR * 0.14f,
      )
    }
  drawPath(smile, color = faceInk, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))

  if (showLabel) {
    val tag =
      textMeasurer.measure(
        text = "Explorer",
        style =
          TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isAr) MarigoldExplorer else InkDeep,
          ),
      )
    drawText(
      tag,
      topLeft = Offset(pHead.screen.x - tag.size.width / 2f, pHead.screen.y - headR - 18.dp.toPx()),
    )
  }

  return pHip.screen
}

private fun DrawScope.drawWavyPhantom(
  entity: WavyPhantomEntity,
  tSec: Float,
  nowMs: Long,
  waveEnergy: Float,
  ambientLight: Float,
  gazePixel: Offset,
  isAr: Boolean,
  showLabels: Boolean,
  textMeasurer: TextMeasurer,
  project: (Vec3) -> com.example.model.ProjectedPoint?,
) {
  val isExcited = nowMs < entity.excitedUntilMs
  val speed = if (isExcited) 7.2f else 2.6f
  val amp = (if (isExcited) 0.22f else 0.12f) * waveEnergy
  val segments = 16

  val leftSide = mutableListOf<Offset>()
  val rightSide = mutableListOf<Offset>()
  var headCenter: Offset? = null
  var headScale = 1f

  for (i in 0..segments) {
    val u = i / segments.toFloat()
    val swayX =
      sin(tSec * speed + entity.phaseOffset + u * 4.2f) * amp * (0.25f + u * 0.85f) +
        entity.leanX * u * 1.4f
    val swayZ = cos(tSec * speed * 0.7f + entity.phaseOffset + u * 3.1f) * amp * 0.35f
    val halfWidth =
      when {
        u < 0.72f -> entity.width * (0.65f + 0.25f * sin(u * PI.toFloat()))
        else -> {
          val headU = (u - 0.72f) / 0.28f
          entity.width * 1.05f * cos(headU * PI.toFloat() * 0.45f).coerceAtLeast(0.18f)
        }
      }
    val y = entity.basePos.y + u * entity.height
    val cx = entity.basePos.x + swayX
    val cz = entity.basePos.z + swayZ

    val pL = project(Vec3(cx - halfWidth, y, cz)) ?: continue
    val pR = project(Vec3(cx + halfWidth, y, cz)) ?: continue
    leftSide.add(pL.screen)
    rightSide.add(pR.screen)

    if (i == (segments * 0.84f).toInt()) {
      headCenter = Offset((pL.screen.x + pR.screen.x) * 0.5f, (pL.screen.y + pR.screen.y) * 0.5f)
      headScale = (pL.scale + pR.scale) * 0.5f
    }
  }

  if (leftSide.size < 4 || rightSide.size < 4) return

  val bodyPath =
    Path().apply {
      moveTo(leftSide.first().x, leftSide.first().y)
      for (i in 1 until leftSide.size) {
        lineTo(leftSide[i].x, leftSide[i].y)
      }
      val topMid =
        Offset(
          (leftSide.last().x + rightSide.last().x) * 0.5f,
          minOf(leftSide.last().y, rightSide.last().y) - 10.dp.toPx() * headScale,
        )
      quadraticTo(topMid.x, topMid.y, rightSide.last().x, rightSide.last().y)
      for (i in rightSide.size - 1 downTo 0) {
        lineTo(rightSide[i].x, rightSide[i].y)
      }
      close()
    }

  // Glow brighter in dim rooms when watching real camera
  val fillAlpha =
    if (isAr && ambientLight < 0.28f) 0.94f else if (isAr) 0.82f else 0.88f
  drawPath(path = bodyPath, color = entity.color.copy(alpha = fillAlpha))
  drawPath(
    path = bodyPath,
    color = if (isAr) Color.White else InkDeep,
    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
  )

  if (headCenter != null) {
    val eyeSpread = 9.dp.toPx() * headScale
    val eyeColor = InkDeep
    val gazeShift = computeGazeOffset(headCenter, gazePixel, 2.8.dp.toPx() * headScale)

    when (entity.style) {
      PhantomStyle.SLEEPY -> {
        if (isExcited) {
          // Pops eyes open wide when startled by real-world motion!
          drawCircle(
            Color.White,
            radius = 4.6.dp.toPx() * headScale,
            center = headCenter + Offset(-eyeSpread, 0f),
          )
          drawCircle(
            Color.White,
            radius = 4.6.dp.toPx() * headScale,
            center = headCenter + Offset(eyeSpread, 0f),
          )
          drawCircle(
            eyeColor,
            radius = 2.2.dp.toPx() * headScale,
            center = headCenter + Offset(-eyeSpread, 0f) + gazeShift,
          )
          drawCircle(
            eyeColor,
            radius = 2.2.dp.toPx() * headScale,
            center = headCenter + Offset(eyeSpread, 0f) + gazeShift,
          )
        } else {
          drawLine(
            color = eyeColor,
            start = headCenter + Offset(-eyeSpread - 4.dp.toPx(), -1.dp.toPx()) + gazeShift * 0.4f,
            end = headCenter + Offset(-eyeSpread + 4.dp.toPx(), 1.dp.toPx()) + gazeShift * 0.4f,
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
          )
          drawLine(
            color = eyeColor,
            start = headCenter + Offset(eyeSpread - 4.dp.toPx(), 1.dp.toPx()) + gazeShift * 0.4f,
            end = headCenter + Offset(eyeSpread + 4.dp.toPx(), -1.dp.toPx()) + gazeShift * 0.4f,
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }
      PhantomStyle.CURIOUS -> {
        drawCircle(
          color = Color.White,
          radius = 4.8.dp.toPx() * headScale,
          center = headCenter + Offset(-eyeSpread, 0f),
        )
        drawCircle(
          color = Color.White,
          radius = 4.8.dp.toPx() * headScale,
          center = headCenter + Offset(eyeSpread, 0f),
        )
        drawCircle(
          color = eyeColor,
          radius = 2.4.dp.toPx() * headScale,
          center = headCenter + Offset(-eyeSpread, 0f) + gazeShift,
        )
        drawCircle(
          color = eyeColor,
          radius = 2.4.dp.toPx() * headScale,
          center = headCenter + Offset(eyeSpread, 0f) + gazeShift,
        )
      }
      PhantomStyle.HAPPY -> {
        drawCircle(
          color = Color.White,
          radius = 4.2.dp.toPx() * headScale,
          center = headCenter + Offset(-eyeSpread, -2.dp.toPx()),
        )
        drawCircle(
          color = Color.White,
          radius = 4.2.dp.toPx() * headScale,
          center = headCenter + Offset(eyeSpread, -2.dp.toPx()),
        )
        drawCircle(
          color = eyeColor,
          radius = 2.2.dp.toPx() * headScale,
          center = headCenter + Offset(-eyeSpread, -2.dp.toPx()) + gazeShift,
        )
        drawCircle(
          color = eyeColor,
          radius = 2.2.dp.toPx() * headScale,
          center = headCenter + Offset(eyeSpread, -2.dp.toPx()) + gazeShift,
        )
        val smile =
          Path().apply {
            moveTo(headCenter.x - eyeSpread * 0.8f, headCenter.y + 5.dp.toPx())
            quadraticTo(
              headCenter.x,
              headCenter.y + 11.dp.toPx(),
              headCenter.x + eyeSpread * 0.8f,
              headCenter.y + 5.dp.toPx(),
            )
          }
        drawPath(smile, color = eyeColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
      }
    }

    if (showLabels) {
      val label =
        textMeasurer.measure(
          text = entity.name,
          style =
            TextStyle(
              fontFamily = SpaceGroteskFontFamily,
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              color = if (isAr) Color.White else InkDeep,
            ),
        )
      drawText(
        label,
        topLeft = Offset(headCenter.x - label.size.width / 2f, headCenter.y - 28.dp.toPx() * headScale),
      )
    }
  }
}
