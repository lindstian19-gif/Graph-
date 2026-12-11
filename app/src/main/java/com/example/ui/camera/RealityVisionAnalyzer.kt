package com.example.ui.camera

import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.model.RealityObservation
import kotlin.math.abs

/**
 * Analyzes real CameraX frames (Y-plane luminance + coarse U/V chroma) on a background executor
 * to detect real-world motion centroids, brightest hotspots, ambient brightness, and scene tint.
 */
class RealityVisionAnalyzer(
  private val isFrontCamera: Boolean,
  private val onObservation: (RealityObservation) -> Unit,
) : ImageAnalysis.Analyzer {

  private val gridCols = 12
  private val gridRows = 16
  private var prevGrid: FloatArray? = null
  private var lastEmitMs = 0L

  override fun analyze(image: ImageProxy) {
    try {
      val now = SystemClock.elapsedRealtime()
      if (now - lastEmitMs < 66L) return // ~15 Hz analysis is plenty for smooth eye tracking

      val yPlane = image.planes[0]
      val yBuffer = yPlane.buffer
      val yRowStride = yPlane.rowStride
      val yPixelStride = yPlane.pixelStride

      val uPlane = image.planes.getOrNull(1)
      val vPlane = image.planes.getOrNull(2)

      val imgW = image.width
      val imgH = image.height
      if (imgW <= 0 || imgH <= 0) return

      val rotation = image.imageInfo.rotationDegrees
      val currentGrid = FloatArray(gridCols * gridRows)

      var totalLuma = 0f
      var brightMax = -1f
      var brightXSum = 0f
      var brightYSum = 0f
      var brightCount = 0

      var uSum = 0f
      var vSum = 0f
      var chromaCount = 0

      for (gy in 0 until gridRows) {
        for (gx in 0 until gridCols) {
          // Normalized screen coordinates (0..1)
          val sx = (gx + 0.5f) / gridCols
          val sy = (gy + 0.5f) / gridRows

          // Map screen (sx, sy) back into raw sensor buffer coordinates
          val (rx, ry) = mapScreenToSensor(sx, sy, rotation, isFrontCamera)
          val px = (rx * (imgW - 1)).toInt().coerceIn(0, imgW - 1)
          val py = (ry * (imgH - 1)).toInt().coerceIn(0, imgH - 1)

          val yIdx = py * yRowStride + px * yPixelStride
          val luma =
            if (yIdx in 0 until yBuffer.limit()) {
              (yBuffer.get(yIdx).toInt() and 0xFF) / 255f
            } else {
              0.5f
            }

          currentGrid[gy * gridCols + gx] = luma
          totalLuma += luma

          if (luma > brightMax) {
            brightMax = luma
          }

          if (uPlane != null && vPlane != null && gx % 2 == 0 && gy % 2 == 0) {
            val uvx = (px / 2).coerceIn(0, (imgW / 2 - 1).coerceAtLeast(0))
            val uvy = (py / 2).coerceIn(0, (imgH / 2 - 1).coerceAtLeast(0))
            val uIdx = uvy * uPlane.rowStride + uvx * uPlane.pixelStride
            val vIdx = uvy * vPlane.rowStride + uvx * vPlane.pixelStride
            if (uIdx in 0 until uPlane.buffer.limit() && vIdx in 0 until vPlane.buffer.limit()) {
              uSum += (uPlane.buffer.get(uIdx).toInt() and 0xFF) - 128f
              vSum += (vPlane.buffer.get(vIdx).toInt() and 0xFF) - 128f
              chromaCount++
            }
          }
        }
      }

      val avgLuma = totalLuma / (gridCols * gridRows)
      val brightThreshold = (brightMax - 0.08f).coerceAtLeast(0.55f)
      for (gy in 0 until gridRows) {
        for (gx in 0 until gridCols) {
          val luma = currentGrid[gy * gridCols + gx]
          if (luma >= brightThreshold) {
            brightXSum += (gx + 0.5f) / gridCols
            brightYSum += (gy + 0.5f) / gridRows
            brightCount++
          }
        }
      }

      val brightPos =
        if (brightCount > 0) {
          Offset(brightXSum / brightCount, brightYSum / brightCount)
        } else {
          Offset(0.5f, 0.35f)
        }

      var motionWeightedX = 0f
      var motionWeightedY = 0f
      var motionWeightSum = 0f
      var activeCells = 0

      val previous = prevGrid
      if (previous != null) {
        for (gy in 0 until gridRows) {
          for (gx in 0 until gridCols) {
            val idx = gy * gridCols + gx
            val diff = abs(currentGrid[idx] - previous[idx])
            if (diff > 0.065f) {
              val w = diff * diff
              motionWeightedX += ((gx + 0.5f) / gridCols) * w
              motionWeightedY += ((gy + 0.5f) / gridRows) * w
              motionWeightSum += w
              activeCells++
            }
          }
        }
      }
      prevGrid = currentGrid

      val motionIntensity =
        ((activeCells / (gridCols * gridRows * 0.25f)) + (motionWeightSum * 3.5f)).coerceIn(0f, 1f)
      val motionPos =
        if (motionWeightSum > 0.0005f) {
          Offset(
            (motionWeightedX / motionWeightSum).coerceIn(0.05f, 0.95f),
            (motionWeightedY / motionWeightSum).coerceIn(0.05f, 0.95f),
          )
        } else {
          null
        }

      val avgU = if (chromaCount > 0) uSum / chromaCount else 0f
      val avgV = if (chromaCount > 0) vSum / chromaCount else 0f
      val ambientColor = yuvToColor(avgLuma.coerceIn(0.25f, 0.95f), avgU, avgV)

      lastEmitMs = now
      onObservation(
        RealityObservation(
          motionIntensity = motionIntensity,
          motionPos = motionPos,
          brightPos = brightPos,
          ambientLight = avgLuma,
          ambientColor = ambientColor,
          timestampMs = now,
        )
      )
    } finally {
      image.close()
    }
  }

  private fun mapScreenToSensor(
    sx: Float,
    sy: Float,
    rotationDegrees: Int,
    mirrored: Boolean,
  ): Pair<Float, Float> {
    val x = if (mirrored) 1f - sx else sx
    return when (rotationDegrees) {
      90 -> sy to (1f - x)
      180 -> (1f - x) to (1f - sy)
      270 -> (1f - sy) to x
      else -> x to sy
    }
  }

  private fun yuvToColor(y: Float, u: Float, v: Float): Color {
    val y255 = y * 255f
    val r = ((y255 + 1.402f * v) / 255f).coerceIn(0f, 1f)
    val g = ((y255 - 0.344136f * u - 0.714136f * v) / 255f).coerceIn(0f, 1f)
    val b = ((y255 + 1.772f * u) / 255f).coerceIn(0f, 1f)
    return Color(r, g, b, 1f)
  }
}
