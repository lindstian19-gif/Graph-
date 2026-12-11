package com.example.ui.camera

import android.os.SystemClock
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.RealityObservation
import java.util.concurrent.Executors

@Composable
fun CameraPreview(
  useFrontCamera: Boolean,
  onRealityObservation: (RealityObservation, Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var cameraError by remember { mutableStateOf<String?>(null) }
  val latestOnObservation by rememberUpdatedState(onRealityObservation)
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

  val previewView = remember {
    PreviewView(context).apply {
      scaleType = PreviewView.ScaleType.FILL_CENTER
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    }
  }

  DisposableEffect(Unit) {
    onDispose { analysisExecutor.shutdown() }
  }

  DisposableEffect(lifecycleOwner, useFrontCamera) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    var boundProvider: ProcessCameraProvider? = null
    val mainExecutor = ContextCompat.getMainExecutor(context)

    cameraProviderFuture.addListener(
      {
        try {
          val provider = cameraProviderFuture.get()
          boundProvider = provider
          val preview =
            Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }

          val preferred =
            if (useFrontCamera) {
              CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
              CameraSelector.DEFAULT_BACK_CAMERA
            }
          val fallback =
            if (useFrontCamera) {
              CameraSelector.DEFAULT_BACK_CAMERA
            } else {
              CameraSelector.DEFAULT_FRONT_CAMERA
            }

          val selector =
            when {
              provider.hasCamera(preferred) -> preferred
              provider.hasCamera(fallback) -> fallback
              else -> null
            }

          if (selector == null) {
            cameraError = "No hardware camera detected on this device."
          } else {
            val isFrontSelected = selector == CameraSelector.DEFAULT_FRONT_CAMERA
            val analysis =
              ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .apply {
                  setAnalyzer(
                    analysisExecutor,
                    RealityVisionAnalyzer(isFrontCamera = isFrontSelected) { obs ->
                      mainExecutor.execute {
                        latestOnObservation(obs, SystemClock.elapsedRealtime())
                      }
                    },
                  )
                }

            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
            cameraError = null
          }
        } catch (t: Throwable) {
          Log.w("CameraPreview", "CameraX bind failed", t)
          cameraError = "Camera preview unavailable on this device."
        }
      },
      mainExecutor,
    )

    onDispose {
      try {
        boundProvider?.unbindAll()
      } catch (_: Throwable) {}
    }
  }

  Box(modifier = modifier.fillMaxSize().background(Color(0xFF0E1420))) {
    if (cameraError == null) {
      AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
    } else {
      Column(
        modifier = Modifier.align(Alignment.Center).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Outlined.VideocamOff,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.7f),
          modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = cameraError ?: "",
          style = MaterialTheme.typography.bodyMedium,
          color = Color.White.copy(alpha = 0.8f),
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}
