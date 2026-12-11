package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sensor.OrientationTracker
import com.example.ui.SketchArScreen
import com.example.ui.theme.SketchArTheme
import com.example.viewmodel.SketchArViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      SketchArTheme {
        val context = LocalContext.current
        val vm: SketchArViewModel = viewModel()
        val uiState by vm.uiState.collectAsStateWithLifecycle()

        val orientationTracker = remember(context) { OrientationTracker(context) }

        LaunchedEffect(uiState.isGyroEnabled) {
          if (uiState.isGyroEnabled) {
            orientationTracker.observeTilt().collect { sample ->
              vm.updateGyroTilt(sample.yawDeg, sample.pitchDeg)
            }
          }
        }

        val cameraPermissionLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            vm.onCameraPermissionResult(granted = granted, requestArActivation = true)
          }

        // Camera-first startup: launch directly into Reality Cam if granted, or request camera permission
        LaunchedEffect(Unit) {
          val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
              PackageManager.PERMISSION_GRANTED
          if (granted) {
            vm.onCameraPermissionResult(granted = true, requestArActivation = true)
          } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          }
        }

        SketchArScreen(
          uiState = uiState,
          onToggleArCamera = {
            val granted =
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
              vm.onCameraPermissionResult(granted = true, requestArActivation = true)
            } else {
              cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
          },
          onFlipCamera = vm::flipCamera,
          onSelectPaperMode = vm::setPaperMode,
          onToggleGyro = vm::toggleGyro,
          onToggleLabels = vm::toggleLabels,
          onToggleAxes = vm::toggleAxes,
          onResetScene = vm::resetScene,
          onSelectTool = vm::selectTool,
          onSelectInkColor = vm::selectInkColor,
          onDepthZChange = vm::updateDepthZ,
          onWaveEnergyChange = vm::updateWaveEnergy,
          onUndo = vm::undoLast,
          onOrbit = vm::orbitBy,
          onZoom = vm::zoomBy,
          onPokeOrigin = vm::pokeOrigin,
          onPokeStick = vm::pokeStickExplorer,
          onPokePhantom = vm::pokePhantom,
          onSpawnPhantom = vm::spawnPhantomAt,
          onStartStroke = vm::startStroke,
          onAppendStroke = vm::appendStroke,
          onFinishStroke = vm::finishStroke,
          onRealityObservation = vm::onRealityObservation,
          onRequestCameraPermission = {
            vm.dismissRationale()
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
          },
          onDismissRationale = vm::dismissRationale,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}
