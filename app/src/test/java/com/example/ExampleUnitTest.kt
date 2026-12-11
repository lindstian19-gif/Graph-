package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.model.OriginMood
import com.example.model.RealityObservation
import com.example.model.SketchTool
import com.example.model.SpatialMath
import com.example.model.Vec3
import com.example.viewmodel.SketchArViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun viewModel_characterPokesAndStrokesWork() {
    val vm = SketchArViewModel()
    assertEquals(OriginMood.CHEEKY, vm.uiState.value.originMood)
    assertEquals(2, vm.uiState.value.phantoms.size)

    vm.pokeOrigin(1000L)
    assertEquals(OriginMood.WINKING, vm.uiState.value.originMood)

    vm.pokeStickExplorer(1200L)
    assertTrue(vm.uiState.value.stickProgressOnZ != 0.48f)

    vm.selectTool(SketchTool.DRAW_INK)
    vm.startStroke(Offset(200f, 300f), 1080f, 1920f)
    vm.appendStroke(Offset(320f, 340f), 1080f, 1920f)
    vm.finishStroke()
    assertEquals(1, vm.uiState.value.strokes.size)

    vm.undoLast()
    assertTrue(vm.uiState.value.strokes.isEmpty())
  }

  @Test
  fun viewModel_realityObservationUpdatesGazeAndReaction() {
    val vm = SketchArViewModel()
    val obs =
      RealityObservation(
        motionIntensity = 0.65f,
        motionPos = Offset(0.85f, 0.25f),
        brightPos = Offset(0.2f, 0.2f),
        ambientLight = 0.6f,
        ambientColor = Color.Cyan,
        timestampMs = 2000L,
      )
    vm.onRealityObservation(obs, 2000L)
    val state = vm.uiState.value
    assertEquals(OriginMood.SURPRISED, state.originMood)
    assertTrue(state.gazeTargetNormalized.x > 0.5f)
    assertEquals("Whoa! Tracking fast motion", state.realityReactionBadge)
  }

  @Test
  fun spatialProjection_returnsValidScreenCoordinates() {
    val projected =
      SpatialMath.project(
        point = Vec3(0f, 0f, 0f),
        yawDeg = -14f,
        pitchDeg = 10f,
        cameraDistance = 6.0f,
        viewportWidth = 1080f,
        viewportHeight = 1920f,
        focalScale = 1242f,
      )
    assertNotNull(projected)
  }
}
