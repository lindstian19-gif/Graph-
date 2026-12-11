package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.ExploreOff
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.RealityObservation
import com.example.model.SketchArUiState
import com.example.model.SketchTool
import com.example.model.SpatialMath
import com.example.ui.camera.CameraPreview
import com.example.ui.canvas.SpatialSketchCanvas
import com.example.ui.theme.ArHudSurface
import com.example.ui.theme.ArHudSurfaceBorder
import com.example.ui.theme.CoralOrigin
import com.example.ui.theme.InkDeep
import com.example.ui.theme.InkMuted
import com.example.ui.theme.MintPhantom
import com.example.ui.theme.PaperHudBorder
import com.example.ui.theme.PaperHudSurface

@Composable
fun SketchArScreen(
  uiState: SketchArUiState,
  onToggleArCamera: () -> Unit,
  onFlipCamera: () -> Unit,
  onSelectPaperMode: () -> Unit,
  onToggleGyro: () -> Unit,
  onToggleLabels: () -> Unit,
  onToggleAxes: () -> Unit,
  onResetScene: () -> Unit,
  onSelectTool: (SketchTool) -> Unit,
  onSelectInkColor: (Color) -> Unit,
  onDepthZChange: (Float) -> Unit,
  onWaveEnergyChange: (Float) -> Unit,
  onUndo: () -> Unit,
  onOrbit: (Float, Float) -> Unit,
  onZoom: (Float) -> Unit,
  onPokeOrigin: (Long) -> Unit,
  onPokeStick: (Long) -> Unit,
  onPokePhantom: (Int, Long) -> Unit,
  onSpawnPhantom: (Offset, Float, Float, Long) -> Unit,
  onStartStroke: (Offset, Float, Float) -> Unit,
  onAppendStroke: (Offset, Float, Float) -> Unit,
  onFinishStroke: () -> Unit,
  onRealityObservation: (RealityObservation, Long) -> Unit,
  onRequestCameraPermission: () -> Unit,
  onDismissRationale: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isAr = uiState.isArCameraMode && uiState.hasCameraPermission
  val hudSurface = if (isAr) ArHudSurface else PaperHudSurface
  val hudBorder = if (isAr) ArHudSurfaceBorder else PaperHudBorder
  val hudContentColor = if (isAr) Color.White else InkDeep
  val hudMutedColor = if (isAr) Color.White.copy(alpha = 0.72f) else InkMuted

  Box(modifier = modifier.fillMaxSize()) {
    if (isAr) {
      CameraPreview(
        useFrontCamera = uiState.useFrontCamera,
        onRealityObservation = onRealityObservation,
        modifier = Modifier.fillMaxSize(),
      )
    }

    SpatialSketchCanvas(
      uiState = uiState,
      onOrbit = onOrbit,
      onZoom = onZoom,
      onPokeOrigin = onPokeOrigin,
      onPokeStick = onPokeStick,
      onPokePhantom = onPokePhantom,
      onSpawnPhantom = onSpawnPhantom,
      onStartStroke = onStartStroke,
      onAppendStroke = onAppendStroke,
      onFinishStroke = onFinishStroke,
      modifier = Modifier.fillMaxSize().testTag("spatial_sketch_canvas"),
    )

    // Top Floating Header & Controls
    Column(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          color = hudSurface,
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, hudBorder),
          tonalElevation = 2.dp,
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
              text = stringResource(R.string.handwritten_title),
              style = MaterialTheme.typography.headlineSmall,
              color = hudContentColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subtitle =
              if (isAr && uiState.realityReactionBadge != null) {
                uiState.realityReactionBadge
              } else {
                val totalYaw = (uiState.yawDegrees + uiState.gyroYawOffset).toInt()
                val totalPitch = (uiState.pitchDegrees + uiState.gyroPitchOffset).toInt()
                "YAW ${totalYaw}°  PITCH ${totalPitch}°"
              }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = if (isAr) MintPhantom else hudMutedColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Surface(
          color = hudSurface,
          shape = RoundedCornerShape(24.dp),
          border = BorderStroke(1.dp, hudBorder),
          tonalElevation = 2.dp,
        ) {
          Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            ModePillButton(
              selected = !isAr,
              icon = Icons.Outlined.Article,
              label = stringResource(R.string.mode_paper),
              contentColor = hudContentColor,
              onClick = onSelectPaperMode,
              modifier = Modifier.testTag("mode_paper_button"),
            )
            ModePillButton(
              selected = isAr,
              icon = Icons.Filled.Videocam,
              label = stringResource(R.string.mode_ar),
              contentColor = hudContentColor,
              onClick = onToggleArCamera,
              modifier = Modifier.testTag("mode_ar_button"),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isAr) {
            CompactHudChip(
              active = uiState.useFrontCamera,
              icon = Icons.Filled.Cameraswitch,
              label = stringResource(R.string.flip_camera),
              surfaceColor = hudSurface,
              borderColor = hudBorder,
              contentColor = hudContentColor,
              onClick = onFlipCamera,
              modifier = Modifier.testTag("flip_camera_button"),
            )
          }
          CompactHudChip(
            active = uiState.isGyroEnabled,
            icon = if (uiState.isGyroEnabled) Icons.Filled.Explore else Icons.Outlined.ExploreOff,
            label = stringResource(if (uiState.isGyroEnabled) R.string.gyro_on else R.string.gyro_off),
            surfaceColor = hudSurface,
            borderColor = hudBorder,
            contentColor = hudContentColor,
            onClick = onToggleGyro,
            modifier = Modifier.testTag("gyro_toggle_button"),
          )
          CompactHudChip(
            active = uiState.showLabels,
            icon = if (uiState.showLabels) Icons.Filled.Visibility else Icons.Outlined.VisibilityOff,
            label = stringResource(R.string.labels_toggle),
            surfaceColor = hudSurface,
            borderColor = hudBorder,
            contentColor = hudContentColor,
            onClick = onToggleLabels,
            modifier = Modifier.testTag("labels_toggle_button"),
          )
          CompactHudChip(
            active = uiState.showAxes,
            icon = if (uiState.showAxes) Icons.Filled.GridOn else Icons.Outlined.GridOff,
            label = stringResource(R.string.axes_toggle),
            surfaceColor = hudSurface,
            borderColor = hudBorder,
            contentColor = hudContentColor,
            onClick = onToggleAxes,
            modifier = Modifier.testTag("axes_toggle_button"),
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
          color = hudSurface,
          shape = CircleShape,
          border = BorderStroke(1.dp, hudBorder),
        ) {
          IconButton(
            onClick = onResetScene,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reset_scene_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = stringResource(R.string.reset_scene),
              tint = hudContentColor,
            )
          }
        }
      }

      AnimatedVisibility(
        visible = uiState.statusMessage != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
      ) {
        Surface(
          modifier = Modifier.padding(top = 8.dp),
          color = CoralOrigin,
          shape = RoundedCornerShape(16.dp),
        ) {
          Text(
            text = uiState.statusMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
          )
        }
      }
    }

    // Camera Permission Prompt Overlay
    AnimatedVisibility(
      visible = uiState.showPermissionRationale,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center).padding(24.dp),
    ) {
      Surface(
        color = PaperHudSurface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, PaperHudBorder),
        tonalElevation = 8.dp,
        modifier = Modifier.widthIn(max = 400.dp),
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.titleMedium,
            color = InkDeep,
          )
          Text(
            text = stringResource(R.string.camera_permission_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = InkMuted,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
          ) {
            OutlinedButton(
              onClick = onDismissRationale,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("stay_paper_button"),
            ) {
              Text(stringResource(R.string.camera_permission_stay_paper))
            }
            Button(
              onClick = onRequestCameraPermission,
              colors = ButtonDefaults.buttonColors(containerColor = CoralOrigin),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("grant_camera_button"),
            ) {
              Text(stringResource(R.string.camera_permission_grant))
            }
          }
        }
      }
    }

    // Bottom Floating Control Dock
    Surface(
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .widthIn(max = 600.dp)
          .fillMaxWidth(),
      color = hudSurface,
      shape = RoundedCornerShape(26.dp),
      border = BorderStroke(1.dp, hudBorder),
      tonalElevation = 4.dp,
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when (uiState.activeTool) {
          SketchTool.INTERACT -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = stringResource(R.string.wave_label),
                style = MaterialTheme.typography.labelMedium,
                color = hudMutedColor,
              )
              Slider(
                value = uiState.waveEnergy,
                onValueChange = onWaveEnergyChange,
                valueRange = 0.3f..2.5f,
                modifier = Modifier.weight(1f).testTag("wave_energy_slider"),
                colors =
                  SliderDefaults.colors(
                    thumbColor = MintPhantom,
                    activeTrackColor = MintPhantom,
                  ),
              )
              Text(
                text = "${"%.1f".format(uiState.waveEnergy)}x",
                style = MaterialTheme.typography.labelSmall,
                color = hudContentColor,
              )
            }
          }
          SketchTool.DRAW_INK,
          SketchTool.SPAWN_PHANTOM -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(R.string.depth_label),
                style = MaterialTheme.typography.labelMedium,
                color = hudMutedColor,
              )
              Slider(
                value = uiState.drawDepthZ,
                onValueChange = onDepthZChange,
                valueRange = -1.0f..2.2f,
                modifier = Modifier.weight(1f).testTag("depth_z_slider"),
                colors =
                  SliderDefaults.colors(
                    thumbColor = CoralOrigin,
                    activeTrackColor = CoralOrigin,
                  ),
              )
              Text(
                text = "Z=${"%.1f".format(uiState.drawDepthZ)}",
                style = MaterialTheme.typography.labelSmall,
                color = hudContentColor,
              )
            }
            if (uiState.activeTool == SketchTool.DRAW_INK) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.hint_draw_ink, uiState.drawDepthZ),
                  style = MaterialTheme.typography.labelSmall,
                  color = hudMutedColor,
                  modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  SpatialMath.inkPalette.forEachIndexed { idx, color ->
                    val isSelected = uiState.selectedInkColor == color
                    Box(
                      modifier =
                        Modifier
                          .size(48.dp)
                          .padding(10.dp)
                          .clip(CircleShape)
                          .background(color)
                          .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) hudContentColor else Color.Transparent,
                            shape = CircleShape,
                          )
                          .clickable { onSelectInkColor(color) }
                          .testTag("ink_color_$idx")
                    )
                  }
                }
              }
            } else {
              Text(
                text = stringResource(R.string.hint_spawn_phantom),
                style = MaterialTheme.typography.labelSmall,
                color = hudMutedColor,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ToolButton(
            selected = uiState.activeTool == SketchTool.INTERACT,
            icon = Icons.Filled.TouchApp,
            label = stringResource(R.string.tool_interact),
            contentColor = hudContentColor,
            onClick = { onSelectTool(SketchTool.INTERACT) },
            modifier = Modifier.weight(1f).testTag("tool_interact_button"),
          )
          ToolButton(
            selected = uiState.activeTool == SketchTool.DRAW_INK,
            icon = Icons.Filled.Brush,
            label = stringResource(R.string.tool_draw),
            contentColor = hudContentColor,
            onClick = { onSelectTool(SketchTool.DRAW_INK) },
            modifier = Modifier.weight(1f).testTag("tool_draw_button"),
          )
          ToolButton(
            selected = uiState.activeTool == SketchTool.SPAWN_PHANTOM,
            icon = Icons.Filled.AddCircleOutline,
            label = stringResource(R.string.tool_spawn),
            contentColor = hudContentColor,
            onClick = { onSelectTool(SketchTool.SPAWN_PHANTOM) },
            modifier = Modifier.weight(1f).testTag("tool_spawn_button"),
          )
          val canUndo = uiState.strokes.isNotEmpty() || uiState.phantoms.size > 2
          IconButton(
            onClick = onUndo,
            enabled = canUndo,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("undo_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Undo,
              contentDescription = stringResource(R.string.undo_stroke),
              tint = if (canUndo) hudContentColor else hudMutedColor.copy(alpha = 0.4f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ModePillButton(
  selected: Boolean,
  icon: ImageVector,
  label: String,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) CoralOrigin else Color.Transparent,
    shape = RoundedCornerShape(20.dp),
    modifier = modifier.minimumInteractiveComponentSize(),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) Color.White else contentColor,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color.White else contentColor,
      )
    }
  }
}

@Composable
private fun CompactHudChip(
  active: Boolean,
  icon: ImageVector,
  label: String,
  surfaceColor: Color,
  borderColor: Color,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (active) surfaceColor else surfaceColor.copy(alpha = 0.72f),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, if (active) MintPhantom else borderColor),
    modifier = modifier.minimumInteractiveComponentSize(),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) MintPhantom else contentColor.copy(alpha = 0.7f),
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
      )
    }
  }
}

@Composable
private fun ToolButton(
  selected: Boolean,
  icon: ImageVector,
  label: String,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = if (selected) CoralOrigin else contentColor.copy(alpha = 0.08f),
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.minimumInteractiveComponentSize(),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (selected) Color.White else contentColor,
        modifier = Modifier.size(17.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color.White else contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
