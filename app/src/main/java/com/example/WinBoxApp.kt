package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WinBoxTab
import com.example.ui.components.FloatingInputToggleChip
import com.example.ui.components.RuntimeInfoDialog
import com.example.ui.components.VirtualInputDeck
import com.example.ui.components.VirtualKeyEvent
import com.example.ui.components.VirtualMouseCursorLayer
import com.example.ui.screens.DriveCScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.JetBrainsMonoFont

private data class NavDestination(
  val tab: WinBoxTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val navDestinations = listOf(
  NavDestination(WinBoxTab.LIBRARY, R.string.nav_library, Icons.Rounded.Apps, Icons.Outlined.Apps),
  NavDestination(WinBoxTab.CONTAINERS, R.string.nav_containers, Icons.Rounded.Folder, Icons.Outlined.Folder),
  NavDestination(WinBoxTab.INSPECTOR, R.string.nav_inspector, Icons.Rounded.Memory, Icons.Outlined.Memory),
  NavDestination(WinBoxTab.TERMINAL, R.string.nav_terminal, Icons.Rounded.Terminal, Icons.Outlined.Terminal)
)

@Composable
fun WinBoxApp(viewModel: WinBoxViewModel) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  var showInputDeck by remember { mutableStateOf(false) }
  var cursorPosition by remember { mutableStateOf(Offset(420f, 520f)) }
  var mouseSensitivity by remember { mutableStateOf(1.5f) }
  var isDragLocked by remember { mutableStateOf(false) }
  var pendingKeyEvent by remember { mutableStateOf<VirtualKeyEvent?>(null) }

  // Zero-permission SAF launchers
  val exePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { viewModel.stageExeForInstall(it) }
  }

  val anyFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { viewModel.importFileToCurrentDriveDir(it) }
  }

  val zipPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { viewModel.extractZipToCurrentDriveDir(it) }
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { _ ->
    // Start keep-alive service regardless; notification displays if granted
    viewModel.setKeepAliveEnabled(true)
  }

  LaunchedEffect(uiState.statusMessage) {
    uiState.statusMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  // Handle back button to return to Library or parent Drive C: folder
  BackHandler(enabled = uiState.currentTab != WinBoxTab.LIBRARY) {
    if (uiState.currentTab == WinBoxTab.CONTAINERS && uiState.currentVirtualDir != "C:\\") {
      viewModel.navigateDriveUp()
    } else {
      viewModel.selectTab(WinBoxTab.LIBRARY)
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      containerColor = MaterialTheme.colorScheme.background,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!isExpanded) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
          ) {
            navDestinations.forEach { dest ->
              val selected = uiState.currentTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes)
                  )
                },
                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = CyanPrimary,
                  selectedTextColor = CyanPrimary,
                  indicatorColor = CyanContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_${dest.tab.route}")
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (isExpanded) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight()
          ) {
            Spacer(Modifier.height(16.dp))
            navDestinations.forEach { dest ->
              val selected = uiState.currentTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes)
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = CyanPrimary,
                  selectedTextColor = CyanPrimary,
                  indicatorColor = CyanContainer,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("rail_${dest.tab.route}")
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          if (uiState.isBusy) {
            LinearProgressIndicator(
              color = CyanPrimary,
              modifier = Modifier.fillMaxWidth()
            )
          }

          Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
          ) {
            AnimatedContent(
              targetState = uiState.currentTab,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "winbox_tab_transition",
              modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
            ) { tab ->
              when (tab) {
                WinBoxTab.LIBRARY -> LibraryScreen(
                  uiState = uiState,
                  onPickExe = { exePickerLauncher.launch(arrayOf("*/*")) },
                  onCreateSample = { viewModel.createSampleExe(is64Bit = true, isGui = true) },
                  onOpenDriveC = { viewModel.selectTab(WinBoxTab.CONTAINERS) },
                  onToggleKeepAlive = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                      val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                      ) == PackageManager.PERMISSION_GRANTED
                      if (granted) {
                        viewModel.setKeepAliveEnabled(true)
                      } else {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                      }
                    } else {
                      viewModel.setKeepAliveEnabled(enabled)
                    }
                  },
                  onOperateExe = { viewModel.operateExecutable(it) },
                  onInspectExe = { viewModel.inspectFile(it) },
                  onOpenExternal = { viewModel.openWithExternalRuntime(context, it) },
                  onUninstallExe = { viewModel.uninstallExe(it, deleteFolder = true) },
                  onShowRuntimeInfo = { viewModel.setShowRuntimeInfoDialog(true) }
                )

                WinBoxTab.CONTAINERS -> DriveCScreen(
                  uiState = uiState,
                  onSelectContainer = { viewModel.selectContainer(it) },
                  onCreateContainer = { name, winVer, gfx, trans, res, audio, netOn, netMode, dns, proxy ->
                    viewModel.createContainer(name, winVer, gfx, trans, res, audio, netOn, netMode, dns, proxy)
                  },
                  onUpdateContainer = { viewModel.updateContainer(it) },
                  onDeleteContainer = { viewModel.deleteContainer(it) },
                  onNavigate = { viewModel.navigateDriveC(it) },
                  onNavigateUp = { viewModel.navigateDriveUp() },
                  onRefresh = { viewModel.refreshDriveC() },
                  onImportFile = { anyFilePickerLauncher.launch(arrayOf("*/*")) },
                  onExtractZip = { zipPickerLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                  onDownloadUrl = { viewModel.downloadFileFromUrlToDriveC(it) },
                  onCreateFolder = { viewModel.createFolderInDriveC(it) },
                  onCreateTextFile = { name, body -> viewModel.createTextFileInDriveC(name, body) },
                  onCopyEntry = { viewModel.setDriveClipboard(it, isCut = false) },
                  onCutEntry = { viewModel.setDriveClipboard(it, isCut = true) },
                  onPasteClipboard = { viewModel.pasteDriveClipboard() },
                  onCancelClipboard = { viewModel.clearDriveClipboard() },
                  onRenameEntry = { entry, newName -> viewModel.renameDriveEntry(entry, newName) },
                  onDeleteEntry = { viewModel.deleteDriveEntry(it) },
                  onPreviewText = { viewModel.openTextPreview(it) },
                  onClosePreview = { viewModel.closeTextPreview() },
                  onRegisterAndInspectExe = { viewModel.registerAndOpenFromDrive(it) },
                  onInspectPeFile = { viewModel.inspectFile(it) },
                  onOpenExternal = { viewModel.openWithExternalRuntime(context, it) }
                )

                WinBoxTab.INSPECTOR -> InspectorScreen(
                  uiState = uiState,
                  onPickExe = { exePickerLauncher.launch(arrayOf("*/*")) },
                  onSelectInstalledExe = { viewModel.inspectFile(it, switchToInspector = false) },
                  onCopyText = { label, text -> viewModel.copyToClipboard(label, text) },
                  onUpdateStringFilter = { viewModel.updateStringFilter(it) },
                  onPageHex = { viewModel.pageHex(it) },
                  onOpenExternal = { viewModel.openWithExternalRuntime(context, it) }
                )

                WinBoxTab.TERMINAL -> TerminalScreen(
                  uiState = uiState,
                  onSubmitCommand = { viewModel.submitConsoleCommand(it) },
                  onClearLogs = { viewModel.clearConsoleLogs() },
                  onOpenExternal = { viewModel.openWithExternalRuntime(context, it) },
                  pendingKeyEvent = pendingKeyEvent,
                  onKeyEventConsumed = { pendingKeyEvent = null }
                )
              }
            }

            // Floating toggle chip for zero-peripheral Mouse & PC Keyboard
            if (!showInputDeck) {
              FloatingInputToggleChip(
                active = showInputDeck,
                onClick = { showInputDeck = true },
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(end = 14.dp, bottom = if (uiState.currentTab == WinBoxTab.TERMINAL) 76.dp else 14.dp)
              )
            }

            // Touch-only Mouse & PC Keyboard Deck
            VirtualInputDeck(
              visible = showInputDeck,
              cursorPosition = cursorPosition,
              sensitivity = mouseSensitivity,
              isDragLocked = isDragLocked,
              onMoveCursor = { dx, dy ->
                cursorPosition = Offset(
                  (cursorPosition.x + dx).coerceAtLeast(16f),
                  (cursorPosition.y + dy).coerceAtLeast(16f)
                )
              },
              onSensitivityChange = { mouseSensitivity = it },
              onToggleDragLock = { isDragLocked = !isDragLocked },
              onKeyEvent = { ev ->
                if (ev is VirtualKeyEvent.MouseAction && ev.action != "SCROLL_UP" && ev.action != "SCROLL_DOWN") {
                  // Tactile confirmation feedback on non-terminal clicks
                  if (uiState.currentTab != WinBoxTab.TERMINAL) {
                    viewModel.copyToClipboard(
                      "Koordinat Kursor",
                      "${ev.action} @ (${ev.x.toInt()}, ${ev.y.toInt()})"
                    )
                  }
                }
                pendingKeyEvent = ev
              },
              onClose = { showInputDeck = false },
              modifier = Modifier.align(Alignment.BottomCenter)
            )
          }
        }
      }
    }

    // Glowing Virtual Cursor rendered smoothly across screen when Mouse/KB deck is active
    VirtualMouseCursorLayer(
      visible = showInputDeck,
      cursorPosition = cursorPosition,
      isDragging = isDragLocked
    )
  }

  // Install Target Folder Picker Dialog (lets user pick exact C:\ destination)
  if (uiState.pendingInstallUri != null && uiState.pendingInstallFileName != null) {
    InstallLocationDialog(
      fileName = uiState.pendingInstallFileName!!,
      currentDriveDir = uiState.currentVirtualDir,
      onDismiss = { viewModel.cancelPendingInstall() },
      onConfirm = { targetDir, createSubfolder ->
        viewModel.confirmInstallExe(targetDir, createSubfolder)
      }
    )
  }

  if (uiState.showRuntimeInfoDialog) {
    RuntimeInfoDialog(onDismiss = { viewModel.setShowRuntimeInfoDialog(false) })
  }
}

@Composable
private fun InstallLocationDialog(
  fileName: String,
  currentDriveDir: String,
  onDismiss: () -> Unit,
  onConfirm: (String, Boolean) -> Unit
) {
  val options = remember(currentDriveDir) {
    linkedSetOf(
      "C:\\Program Files",
      "C:\\Program Files (x86)",
      "C:\\Installers",
      "C:\\Users\\Android\\Downloads",
      currentDriveDir
    ).toList()
  }
  var selectedPath by remember { mutableStateOf("C:\\Program Files") }
  var createSubfolder by remember { mutableStateOf(true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text("Pilih Lokasi Instalasi", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "File: $fileName",
          style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
          color = CyanPrimary
        )
        Text(
          text = "Pilih direktori virtual di Drive C:\\ (tanpa ROM/ISO Windows):",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        options.forEach { path ->
          FilterChip(
            selected = selectedPath == path,
            onClick = { selectedPath = path },
            label = {
              Text(
                text = path,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                maxLines = 1
              )
            },
            modifier = Modifier.fillMaxWidth()
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Checkbox(
            checked = createSubfolder,
            onCheckedChange = { createSubfolder = it }
          )
          Text(
            text = "Buat subfolder aplikasi otomatis",
            style = MaterialTheme.typography.bodySmall
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(selectedPath, createSubfolder) },
        modifier = Modifier.testTag("confirm_install_button")
      ) {
        Text("Instal ke C:\\")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    }
  )
}
