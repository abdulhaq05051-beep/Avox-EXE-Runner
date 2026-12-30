package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.JetBrainsMonoFont

sealed class VirtualKeyEvent {
  data class TextInput(val text: String, val ctrl: Boolean = false, val alt: Boolean = false, val shift: Boolean = false) : VirtualKeyEvent()
  data class SpecialKey(val name: String, val ctrl: Boolean = false, val alt: Boolean = false, val shift: Boolean = false) : VirtualKeyEvent()
  data class MouseAction(val action: String, val x: Float, val y: Float) : VirtualKeyEvent()
}

@Composable
fun VirtualMouseCursorLayer(
  visible: Boolean,
  cursorPosition: Offset,
  isDragging: Boolean,
  modifier: Modifier = Modifier
) {
  if (!visible) return
  Canvas(modifier = modifier.fillMaxSize()) {
    val px = cursorPosition.x.coerceIn(12f, size.width - 12f)
    val py = cursorPosition.y.coerceIn(12f, size.height - 12f)

    // Subtle precision halo when dragging
    drawCircle(
      color = (if (isDragging) EmeraldAccent else CyanPrimary).copy(alpha = if (isDragging) 0.28f else 0.14f),
      radius = if (isDragging) 26f else 18f,
      center = Offset(px, py)
    )

    val pointer = Path().apply {
      moveTo(px, py)
      lineTo(px, py + 34f)
      lineTo(px + 9f, py + 26f)
      lineTo(px + 18f, py + 40f)
      lineTo(px + 23f, py + 37f)
      lineTo(px + 14f, py + 23f)
      lineTo(px + 25f, py + 22f)
      close()
    }
    drawPath(pointer, color = Color(0xFF0A0E14), style = Stroke(width = 4f))
    drawPath(pointer, color = if (isDragging) EmeraldAccent else CyanPrimary, style = Fill)
  }
}

@Composable
fun VirtualInputDeck(
  visible: Boolean,
  cursorPosition: Offset,
  sensitivity: Float,
  isDragLocked: Boolean,
  onMoveCursor: (dx: Float, dy: Float) -> Unit,
  onSensitivityChange: (Float) -> Unit,
  onToggleDragLock: () -> Unit,
  onKeyEvent: (VirtualKeyEvent) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptics = LocalHapticFeedback.current
  var activePanel by remember { mutableIntStateOf(0) } // 0 = Trackpad, 1 = PC Keyboard
  var ctrlOn by remember { mutableStateOf(false) }
  var altOn by remember { mutableStateOf(false) }
  var shiftOn by remember { mutableStateOf(false) }
  var winOn by remember { mutableStateOf(false) }

  fun dispatchKey(name: String, isSpecial: Boolean = true) {
    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    if (isSpecial) {
      onKeyEvent(VirtualKeyEvent.SpecialKey(name, ctrlOn, altOn, shiftOn))
    } else {
      val text = if (shiftOn) name.uppercase() else name.lowercase()
      onKeyEvent(VirtualKeyEvent.TextInput(text, ctrlOn, altOn, shiftOn))
    }
    ctrlOn = false
    altOn = false
    winOn = false
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    modifier = modifier
  ) {
    Surface(
      color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
      shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
      border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.35f)),
      tonalElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("virtual_input_deck")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Header bar with panel tabs
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeckModeChip(
              icon = Icons.Rounded.Mouse,
              label = "Mouse Sentuh",
              selected = activePanel == 0,
              onClick = { activePanel = 0 },
              testTag = "deck_tab_mouse"
            )
            DeckModeChip(
              icon = Icons.Rounded.Keyboard,
              label = "Keyboard PC",
              selected = activePanel == 1,
              onClick = { activePanel = 1 },
              testTag = "deck_tab_keyboard"
            )
          }
          IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("deck_close_button")
          ) {
            Icon(Icons.Rounded.Close, contentDescription = "Tutup kontrol sentuh", tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }

        if (activePanel == 0) {
          // Virtual Touchpad Surface + Mouse Buttons
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            // Trackpad area
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .height(142.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(sensitivity) {
                  detectDragGestures { change, dragAmount ->
                    change.consume()
                    onMoveCursor(dragAmount.x * sensitivity, dragAmount.y * sensitivity)
                  }
                }
                .pointerInput(Unit) {
                  detectTapGestures(
                    onTap = {
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onKeyEvent(VirtualKeyEvent.MouseAction("LEFT_CLICK", cursorPosition.x, cursorPosition.y))
                    },
                    onDoubleTap = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      onKeyEvent(VirtualKeyEvent.MouseAction("DOUBLE_CLICK", cursorPosition.x, cursorPosition.y))
                    },
                    onLongPress = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      onKeyEvent(VirtualKeyEvent.MouseAction("RIGHT_CLICK", cursorPosition.x, cursorPosition.y))
                    }
                  )
                }
                .testTag("virtual_trackpad_area")
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                  Icons.Rounded.OpenWith,
                  contentDescription = null,
                  tint = CyanPrimary.copy(alpha = 0.45f),
                  modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                  text = "Geser untuk gerakkan kursor",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = "Ketuk: Kiri · 2×: Ganda · Tahan: Kanan",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                  color = CyanPrimary.copy(alpha = 0.7f)
                )
              }
            }

            // Right-side scroll buttons
            Column(
              verticalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.width(56.dp)
            ) {
              SmallKeyButton(
                label = "▲",
                onClick = { onKeyEvent(VirtualKeyEvent.MouseAction("SCROLL_UP", cursorPosition.x, cursorPosition.y)) },
                modifier = Modifier.fillMaxWidth().height(68.dp),
                testTag = "mouse_scroll_up"
              )
              SmallKeyButton(
                label = "▼",
                onClick = { onKeyEvent(VirtualKeyEvent.MouseAction("SCROLL_DOWN", cursorPosition.x, cursorPosition.y)) },
                modifier = Modifier.fillMaxWidth().height(68.dp),
                testTag = "mouse_scroll_down"
              )
            }
          }

          // Physical-free mouse button strip
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MouseActionButton(
              label = "Klik Kiri",
              active = false,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onKeyEvent(VirtualKeyEvent.MouseAction("LEFT_CLICK", cursorPosition.x, cursorPosition.y))
              },
              modifier = Modifier.weight(1f),
              testTag = "mouse_left_click"
            )
            MouseActionButton(
              label = if (isDragLocked) "Seret: ON" else "Seret",
              active = isDragLocked,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleDragLock()
              },
              modifier = Modifier.weight(0.9f),
              testTag = "mouse_drag_lock"
            )
            MouseActionButton(
              label = "Klik Kanan",
              active = false,
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onKeyEvent(VirtualKeyEvent.MouseAction("RIGHT_CLICK", cursorPosition.x, cursorPosition.y))
              },
              modifier = Modifier.weight(1f),
              testTag = "mouse_right_click"
            )
          }

          // Sensitivity control
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = "Sensitivitas",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
              value = sensitivity,
              onValueChange = onSensitivityChange,
              valueRange = 0.8f..2.6f,
              colors = SliderDefaults.colors(
                thumbColor = CyanPrimary,
                activeTrackColor = CyanPrimary
              ),
              modifier = Modifier.weight(1f)
            )
            Text(
              text = "${String.format(java.util.Locale.US, "%.1f", sensitivity)}×",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
              color = CyanPrimary
            )
          }
        } else {
          // Virtual PC Keyboard Panel
          // Row 1: Modifiers + Function Keys
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            SmallKeyButton("ESC", onClick = { dispatchKey("ESC") }, testTag = "key_esc")
            SmallKeyButton("TAB", onClick = { dispatchKey("TAB") }, testTag = "key_tab")
            ModifierKeyButton("CTRL", active = ctrlOn, onClick = { ctrlOn = !ctrlOn }, testTag = "key_ctrl")
            ModifierKeyButton("ALT", active = altOn, onClick = { altOn = !altOn }, testTag = "key_alt")
            ModifierKeyButton("SHIFT", active = shiftOn, onClick = { shiftOn = !shiftOn }, testTag = "key_shift")
            ModifierKeyButton("WIN", active = winOn, onClick = { winOn = !winOn; dispatchKey("WIN") }, testTag = "key_win")
            for (f in 1..12) {
              SmallKeyButton("F$f", onClick = { dispatchKey("F$f") })
            }
          }

          // Row 2: Common symbols & shortcuts
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf("C:\\", "/", "\\", ".", "-", "_", ":", " ", "c", "l", "s").forEach { key ->
              val label = if (key == " ") "SPACE" else key
              SmallKeyButton(label, onClick = { dispatchKey(key, isSpecial = false) })
            }
          }

          // Row 3: Arrows + Editing keys
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            SmallKeyIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Kiri") { dispatchKey("LEFT") }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              SmallKeyIconButton(Icons.Rounded.KeyboardArrowUp, "Atas") { dispatchKey("UP") }
              SmallKeyIconButton(Icons.Rounded.KeyboardArrowDown, "Bawah") { dispatchKey("DOWN") }
            }
            SmallKeyIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Kanan") { dispatchKey("RIGHT") }

            Spacer(Modifier.weight(1f))

            SmallKeyButton("DEL", onClick = { dispatchKey("DEL") })
            SmallKeyIconButton(Icons.AutoMirrored.Rounded.Backspace, "Backspace") { dispatchKey("BKSP") }
            Surface(
              color = CyanContainer,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.5f)),
              modifier = Modifier
                .height(48.dp)
                .clickable { dispatchKey("ENTER") }
                .testTag("key_enter")
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 14.dp)
              ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardReturn, contentDescription = "Enter", tint = CyanPrimary, modifier = Modifier.size(18.dp))
                Text("ENTER", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold), color = CyanPrimary)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeckModeChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  Surface(
    color = if (selected) CyanContainer else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, if (selected) CyanPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier
      .height(48.dp)
      .clickable(onClick = onClick)
      .testTag(testTag)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 12.dp)
    ) {
      Icon(icon, contentDescription = null, tint = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun MouseActionButton(
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String
) {
  Surface(
    color = if (active) EmeraldContainer else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, if (active) EmeraldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = modifier
      .height(48.dp)
      .clickable(onClick = onClick)
      .testTag(testTag)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) EmeraldAccent else MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
private fun SmallKeyButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = ""
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = modifier
      .height(48.dp)
      .clickable(onClick = onClick)
      .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont, fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
private fun ModifierKeyButton(
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  testTag: String
) {
  Surface(
    color = if (active) IndigoContainer else MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, if (active) IndigoSecondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = Modifier
      .height(48.dp)
      .clickable(onClick = onClick)
      .testTag(testTag)
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp),
        color = if (active) IndigoSecondary else MaterialTheme.colorScheme.onSurface
      )
    }
  }
}

@Composable
private fun SmallKeyIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  description: String,
  onClick: () -> Unit
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(8.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = Modifier
      .size(48.dp)
      .clickable(onClick = onClick)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(icon, contentDescription = description, tint = CyanPrimary, modifier = Modifier.size(20.dp))
    }
  }
}

@Composable
fun FloatingInputToggleChip(
  active: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    color = if (active) CyanPrimary else MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = CircleShape,
    border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.65f)),
    tonalElevation = 6.dp,
    modifier = modifier
      .height(48.dp)
      .clickable(onClick = onClick)
      .testTag("toggle_virtual_input_button")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 14.dp)
    ) {
      Icon(
        imageVector = Icons.Rounded.Mouse,
        contentDescription = "Buka mouse dan keyboard virtual",
        tint = if (active) MaterialTheme.colorScheme.onPrimary else CyanPrimary,
        modifier = Modifier.size(18.dp)
      )
      Text(
        text = "Mouse/KB",
        style = MaterialTheme.typography.labelLarge,
        color = if (active) MaterialTheme.colorScheme.onPrimary else CyanPrimary
      )
    }
  }
}
