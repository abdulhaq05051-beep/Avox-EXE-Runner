package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.WinBoxUiState
import com.example.data.LogSeverity
import com.example.ui.components.VirtualKeyEvent
import com.example.ui.theme.JetBrainsMonoFont

private val quickCommands = listOf(
  "dir",
  "tree",
  "ipconfig",
  "ping 1.1.1.1",
  "tasklist",
  "systeminfo",
  "color 0a",
  "color 07",
  "ver",
  "help",
  "cls"
)

private fun cmdHexColor(ch: Char, fallback: Color): Color = when (ch.lowercaseChar()) {
  '0' -> Color(0xFF0C0C0C) // Black
  '1' -> Color(0xFF0037DA) // Blue
  '2' -> Color(0xFF13A10E) // Green
  '3' -> Color(0xFF3A96DD) // Aqua
  '4' -> Color(0xFFC50F1F) // Red
  '5' -> Color(0xFF881798) // Purple
  '6' -> Color(0xFFC19C00) // Yellow
  '7' -> Color(0xFFCCCCCC) // White/Gray
  '8' -> Color(0xFF767676) // Dark Gray
  '9' -> Color(0xFF3B78FF) // Light Blue
  'a' -> Color(0xFF16C60C) // Light Green
  'b' -> Color(0xFF61D6D6) // Light Aqua
  'c' -> Color(0xFFE74856) // Light Red
  'd' -> Color(0xFFB4009E) // Light Purple
  'e' -> Color(0xFFF9F1A5) // Light Yellow
  'f' -> Color(0xFFF2F2F2) // Bright White
  else -> fallback
}

@Composable
fun TerminalScreen(
  uiState: WinBoxUiState,
  onSubmitCommand: (String) -> Unit,
  onClearLogs: () -> Unit,
  onOpenExternal: (String) -> Unit,
  pendingKeyEvent: VirtualKeyEvent? = null,
  onKeyEventConsumed: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  var commandText by remember { mutableStateOf("") }
  var commandHistory by remember { mutableStateOf(listOf<String>()) }
  var historyIndex by remember { mutableIntStateOf(-1) }
  var isMaximized by remember { mutableStateOf(true) }
  val listState = rememberLazyListState()

  val code = uiState.consoleColorCode.padStart(2, '0').takeLast(2)
  val cmdBg = cmdHexColor(code[0], Color(0xFF0C0C0C))
  val cmdFg = cmdHexColor(code[1], Color(0xFFCCCCCC))
  val titleBarBg = Color(0xFF1F1F1F)

  val cursorTransition = rememberInfiniteTransition(label = "cmd_cursor")
  val cursorAlpha by cursorTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 520),
      repeatMode = RepeatMode.Reverse
    ),
    label = "cmd_cursor_blink"
  )

  fun runCommand(raw: String) {
    val trimmed = raw.trim()
    if (trimmed.isNotEmpty()) {
      commandHistory = (commandHistory + trimmed).takeLast(40)
      historyIndex = -1
      onSubmitCommand(trimmed)
    }
  }

  LaunchedEffect(pendingKeyEvent) {
    val ev = pendingKeyEvent ?: return@LaunchedEffect
    when (ev) {
      is VirtualKeyEvent.TextInput -> {
        if (ev.ctrl && ev.text.equals("l", true)) {
          onClearLogs()
        } else if (ev.ctrl && ev.text.equals("c", true)) {
          commandText = ""
        } else {
          commandText += ev.text
        }
      }
      is VirtualKeyEvent.SpecialKey -> {
        when (ev.name) {
          "ENTER" -> {
            runCommand(commandText)
            commandText = ""
          }
          "BKSP" -> {
            if (commandText.isNotEmpty()) commandText = commandText.dropLast(1)
          }
          "ESC" -> commandText = ""
          "TAB" -> {
            val match = quickCommands.firstOrNull { it.startsWith(commandText.trim(), ignoreCase = true) }
            if (match != null) commandText = match
          }
          "UP" -> {
            if (commandHistory.isNotEmpty()) {
              val nextIdx = if (historyIndex == -1) commandHistory.lastIndex else (historyIndex - 1).coerceAtLeast(0)
              historyIndex = nextIdx
              commandText = commandHistory[nextIdx]
            }
          }
          "DOWN" -> {
            if (historyIndex != -1) {
              val nextIdx = historyIndex + 1
              if (nextIdx >= commandHistory.size) {
                historyIndex = -1
                commandText = ""
              } else {
                historyIndex = nextIdx
                commandText = commandHistory[nextIdx]
              }
            }
          }
        }
      }
      is VirtualKeyEvent.MouseAction -> {
        if (ev.action == "SCROLL_UP" && listState.firstVisibleItemIndex > 0) {
          listState.animateScrollToItem((listState.firstVisibleItemIndex - 4).coerceAtLeast(0))
        } else if (ev.action == "SCROLL_DOWN" && uiState.consoleLogs.isNotEmpty()) {
          listState.animateScrollToItem((listState.firstVisibleItemIndex + 4).coerceAtMost(uiState.consoleLogs.lastIndex))
        }
      }
    }
    onKeyEventConsumed()
  }

  LaunchedEffect(uiState.consoleLogs.size) {
    if (uiState.consoleLogs.isNotEmpty()) {
      listState.animateScrollToItem(uiState.consoleLogs.lastIndex + 1)
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = if (isMaximized) 8.dp else 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Classic Windows Command Prompt Window Container
    Surface(
      color = cmdBg,
      shape = RoundedCornerShape(8.dp),
      border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Authentic Windows CMD Title Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(titleBarBg)
            .padding(start = 10.dp, end = 2.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Tiny C:\_ prompt icon
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(20.dp)
              .background(Color(0xFF0C0C0C), RoundedCornerShape(2.dp))
          ) {
            Text(
              text = "C:",
              style = TextStyle(
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = Color(0xFFCCCCCC)
              )
            )
          }
          Spacer(Modifier.width(8.dp))
          Text(
            text = uiState.consoleTitle,
            style = TextStyle(
              fontFamily = JetBrainsMonoFont,
              fontSize = 11.sp,
              color = Color(0xFFE5E5E5)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          if (uiState.lastRunSummary != null) {
            IconButton(
              onClick = { onOpenExternal(uiState.lastRunSummary.absolutePath) },
              modifier = Modifier.testTag("terminal_external_button")
            ) {
              Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.action_open_external),
                tint = Color(0xFF61D6D6),
                modifier = Modifier.size(16.dp)
              )
            }
          }
          IconButton(onClick = { isMaximized = !isMaximized }) {
            Icon(
              imageVector = if (isMaximized) Icons.Rounded.Remove else Icons.Rounded.CropSquare,
              contentDescription = "Ubah ukuran jendela CMD",
              tint = Color(0xFFCCCCCC),
              modifier = Modifier.size(16.dp)
            )
          }
          IconButton(
            onClick = onClearLogs,
            modifier = Modifier.testTag("terminal_clear_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.action_clear_logs),
              tint = Color(0xFFE74856),
              modifier = Modifier.size(16.dp)
            )
          }
        }

        // Scrollable CMD Buffer + Live Inline Prompt
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .background(cmdBg)
        ) {
          items(uiState.consoleLogs, key = { it.id }) { entry ->
            val lineColor = when {
              code != "07" -> when (entry.severity) {
                LogSeverity.ERROR -> Color(0xFFFF6B6B)
                else -> cmdFg
              }
              entry.severity == LogSeverity.ERROR -> Color(0xFFE74856)
              entry.severity == LogSeverity.WARNING -> Color(0xFFF9F1A5)
              entry.severity == LogSeverity.SUCCESS -> Color(0xFF16C60C)
              entry.severity == LogSeverity.COMMAND -> Color(0xFFF2F2F2)
              else -> cmdFg
            }
            Text(
              text = entry.text.ifEmpty { " " },
              style = TextStyle(
                fontFamily = JetBrainsMonoFont,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = lineColor
              )
            )
          }

          // Live Inline Windows CMD Prompt Row: C:\>command_
          item(key = "live_cmd_prompt") {
            Spacer(Modifier.height(4.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${uiState.consoleVirtualDir}>",
                style = TextStyle(
                  fontFamily = JetBrainsMonoFont,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = cmdFg
                )
              )
              Box(modifier = Modifier.weight(1f)) {
                BasicTextField(
                  value = commandText,
                  onValueChange = { commandText = it },
                  singleLine = true,
                  textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 12.sp,
                    color = cmdFg
                  ),
                  cursorBrush = SolidColor(Color.Transparent),
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                  keyboardActions = KeyboardActions(
                    onSend = {
                      if (commandText.isNotBlank()) {
                        runCommand(commandText)
                        commandText = ""
                      }
                    }
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("terminal_command_input")
                )
                // Classic Windows blinking underscore cursor right after typed text
                Row {
                  Text(
                    text = commandText,
                    style = TextStyle(
                      fontFamily = JetBrainsMonoFont,
                      fontSize = 12.sp,
                      color = Color.Transparent
                    )
                  )
                  Text(
                    text = "_",
                    style = TextStyle(
                      fontFamily = JetBrainsMonoFont,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      color = cmdFg
                    ),
                    modifier = Modifier.alpha(cursorAlpha)
                  )
                }
              }
              IconButton(
                onClick = {
                  if (commandText.isNotBlank()) {
                    runCommand(commandText)
                    commandText = ""
                  }
                },
                modifier = Modifier.testTag("terminal_send_button")
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.Send,
                  contentDescription = stringResource(R.string.cd_send_command),
                  tint = cmdFg,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }
      }
    }

    // Classic CMD Quick Commands Strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      quickCommands.forEach { cmd ->
        Surface(
          color = Color(0xFF1A1A1A),
          shape = RoundedCornerShape(6.dp),
          border = BorderStroke(1.dp, Color(0xFF3A3A3A)),
          modifier = Modifier
            .clickable { runCommand(cmd) }
            .testTag("quick_cmd_${cmd.replace(' ', '_')}")
        ) {
          Text(
            text = cmd.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFont,
              fontWeight = FontWeight.SemiBold
            ),
            color = Color(0xFFCCCCCC),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
          )
        }
      }
    }
  }
}
