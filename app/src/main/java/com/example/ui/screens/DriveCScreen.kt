package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.WinBoxUiState
import com.example.data.ContainerFileEntry
import com.example.data.WinContainerEntity
import com.example.engine.ContainerFsManager
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TechBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.JetBrainsMonoFont
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val quickJumpPaths = listOf(
  "C:\\" to "Root C:",
  "C:\\Program Files" to "Program Files",
  "C:\\Program Files (x86)" to "x86",
  "C:\\Installers" to "Installers",
  "C:\\Users\\Android\\Downloads" to "Downloads",
  "C:\\Users\\Android\\Desktop" to "Desktop",
  "C:\\Windows\\System32" to "System32",
  "C:\\Temp" to "Temp"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveCScreen(
  uiState: WinBoxUiState,
  onSelectContainer: (String) -> Unit,
  onCreateContainer: (String, String, String, String, String, String, Boolean, String, String, String) -> Unit,
  onUpdateContainer: (WinContainerEntity) -> Unit,
  onDeleteContainer: (String) -> Unit,
  onNavigate: (String) -> Unit,
  onNavigateUp: () -> Unit,
  onRefresh: () -> Unit,
  onImportFile: () -> Unit,
  onExtractZip: () -> Unit,
  onDownloadUrl: (String) -> Unit,
  onCreateFolder: (String) -> Unit,
  onCreateTextFile: (String, String) -> Unit,
  onCopyEntry: (ContainerFileEntry) -> Unit,
  onCutEntry: (ContainerFileEntry) -> Unit,
  onPasteClipboard: () -> Unit,
  onCancelClipboard: () -> Unit,
  onRenameEntry: (ContainerFileEntry, String) -> Unit,
  onDeleteEntry: (ContainerFileEntry) -> Unit,
  onPreviewText: (ContainerFileEntry) -> Unit,
  onClosePreview: () -> Unit,
  onRegisterAndInspectExe: (ContainerFileEntry) -> Unit,
  onInspectPeFile: (File) -> Unit,
  onOpenExternal: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var showNewFolderDialog by remember { mutableStateOf(false) }
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showDownloadDialog by remember { mutableStateOf(false) }
  var showNewContainerDialog by remember { mutableStateOf(false) }
  var editingContainer by remember { mutableStateOf<WinContainerEntity?>(null) }
  var renamingEntry by remember { mutableStateOf<ContainerFileEntry?>(null) }
  var deletingEntry by remember { mutableStateOf<ContainerFileEntry?>(null) }

  val activeContainer = uiState.activeContainer
  val freeStorageMb = uiState.deviceInfo?.freeStorageMb ?: 1024L
  val usedMb = (uiState.driveUsedBytes / (1024L * 1024L)).coerceAtLeast(0L)
  val totalRefMb = (freeStorageMb + usedMb).coerceAtLeast(1L)
  val usedFraction = (usedMb.toFloat() / totalRefMb.toFloat()).coerceIn(0.02f, 1f)

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header + Container Switcher
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Drive C:\\ Virtual",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Text(
              text = "Manajemen instalasi, ekstrak ZIP & operasi .exe lokal",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = { showNewContainerDialog = true },
            modifier = Modifier.testTag("new_container_button")
          ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_create_container), tint = CyanPrimary)
          }
          IconButton(
            onClick = { editingContainer = activeContainer },
            modifier = Modifier.testTag("edit_container_button")
          ) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.action_settings), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }

      // Container Prefix Selector Chips
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          uiState.containers.forEach { container ->
            val selected = container.id == uiState.activeContainerId
            FilterChip(
              selected = selected,
              onClick = { onSelectContainer(container.id) },
              label = { Text(container.name, maxLines = 1) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Rounded.Storage,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = CyanContainer,
                selectedLabelColor = CyanPrimary,
                selectedLeadingIconColor = CyanPrimary
              ),
              modifier = Modifier.testTag("container_chip_${container.id}")
            )
          }
        }
      }

      // Virtual Disk Usage Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CyanContainer)
                ) {
                  Text(
                    text = "C:",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
                    color = CyanPrimary
                  )
                }
                Column {
                  Text(
                    text = "Local Disk (C:\\) · ${activeContainer?.windowsVersion ?: "Windows 11"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "${ContainerFsManager.formatBytes(uiState.driveUsedBytes)} dipakai · ${freeStorageMb} MB tersedia di Android",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
              TechBadge(
                text = activeContainer?.translator?.substringBefore(' ') ?: "Box64",
                containerColor = IndigoContainer,
                contentColor = IndigoSecondary
              )
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
              progress = { usedFraction },
              color = CyanPrimary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
              modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
            )
          }
        }
      }

      // Action Toolbar (Import, Extract ZIP, New Folder, New File)
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          DriveActionPill(
            icon = Icons.Rounded.UploadFile,
            label = "Impor File",
            containerColor = CyanContainer,
            contentColor = CyanPrimary,
            onClick = onImportFile,
            testTag = "drive_import_file_button"
          )
          DriveActionPill(
            icon = Icons.Rounded.CloudDownload,
            label = "Unduh URL",
            containerColor = EmeraldContainer,
            contentColor = EmeraldAccent,
            onClick = { showDownloadDialog = true },
            testTag = "drive_download_url_button"
          )
          DriveActionPill(
            icon = Icons.Rounded.Unarchive,
            label = "Ekstrak ZIP",
            containerColor = IndigoContainer,
            contentColor = IndigoSecondary,
            onClick = onExtractZip,
            testTag = "drive_extract_zip_button"
          )
          DriveActionPill(
            icon = Icons.Rounded.CreateNewFolder,
            label = "Folder Baru",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = { showNewFolderDialog = true },
            testTag = "drive_new_folder_button"
          )
          DriveActionPill(
            icon = Icons.Rounded.NoteAdd,
            label = "File Teks/INI",
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = { showNewFileDialog = true },
            testTag = "drive_new_file_button"
          )
        }
      }

      // Breadcrumb Path Bar + Back + Refresh
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(
              onClick = onNavigateUp,
              enabled = uiState.currentVirtualDir != "C:\\",
              modifier = Modifier.testTag("drive_up_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = if (uiState.currentVirtualDir != "C:\\") CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
              )
            }
            Text(
              text = uiState.currentVirtualDir,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            IconButton(
              onClick = onRefresh,
              modifier = Modifier.testTag("drive_refresh_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_refresh),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // Quick Jump Windows Directories
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          quickJumpPaths.forEach { (path, label) ->
            val isCurrent = uiState.currentVirtualDir.equals(path, ignoreCase = true)
            Surface(
              color = if (isCurrent) CyanContainer else MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(8.dp),
              border = BorderStroke(1.dp, if (isCurrent) CyanPrimary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
              modifier = Modifier
                .clickable { onNavigate(path) }
                .testTag("quick_path_${label.replace(' ', '_')}")
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                color = if (isCurrent) CyanPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
              )
            }
          }
        }
      }

      // Clipboard Banner (Copy / Move & Paste)
      item {
        val clip = uiState.driveClipboard
        AnimatedVisibility(visible = clip != null) {
          if (clip != null) {
            Surface(
              color = EmeraldContainer.copy(alpha = 0.6f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                Text(
                  text = "${if (clip.isCut) "Pindah" else "Salin"}: ${clip.displayName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                Button(
                  onClick = onPasteClipboard,
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                  modifier = Modifier.testTag("drive_paste_button")
                ) {
                  Text("Tempel")
                }
                IconButton(onClick = onCancelClipboard) {
                  Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_cancel), modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }

      // Directory Listing
      if (uiState.driveEntries.isEmpty()) {
        item {
          EmptyStatePanel(
            icon = Icons.Rounded.Folder,
            title = "Folder kosong",
            description = "Impor file .exe/.dll, ekstrak arsip .zip, atau buat folder baru di ${uiState.currentVirtualDir}."
          )
        }
      } else {
        items(uiState.driveEntries, key = { it.absolutePath }) { entry ->
          DriveFileRow(
            entry = entry,
            onClick = {
              when {
                entry.isDirectory -> onNavigate(entry.relativeWindowsPath)
                entry.name.endsWith(".exe", true) -> onRegisterAndInspectExe(entry)
                entry.name.endsWith(".dll", true) -> onInspectPeFile(File(entry.absolutePath))
                isTextLike(entry.name) -> onPreviewText(entry)
                else -> onOpenExternal(entry.absolutePath)
              }
            },
            onInspect = { onInspectPeFile(File(entry.absolutePath)) },
            onRegisterExe = { onRegisterAndInspectExe(entry) },
            onPreview = { onPreviewText(entry) },
            onOpenExternal = { onOpenExternal(entry.absolutePath) },
            onCopy = { onCopyEntry(entry) },
            onCut = { onCutEntry(entry) },
            onRename = { renamingEntry = entry },
            onDelete = { deletingEntry = entry }
          )
        }
      }
    }
  }

  // --- Dialogs ---
  if (showNewFolderDialog) {
    TextInputDialog(
      title = "Folder Baru di Drive C:\\",
      label = "Nama folder",
      initialValue = "",
      placeholder = "Contoh: AplikasiPortable",
      confirmText = "Buat",
      onDismiss = { showNewFolderDialog = false },
      onConfirm = { name ->
        if (name.isNotBlank()) onCreateFolder(name)
        showNewFolderDialog = false
      }
    )
  }

  if (showNewFileDialog) {
    NewTextFileDialog(
      onDismiss = { showNewFileDialog = false },
      onCreate = { name, body ->
        onCreateTextFile(name, body)
        showNewFileDialog = false
      }
    )
  }

  if (showDownloadDialog) {
    TextInputDialog(
      title = "Unduh dari Internet ke C:\\",
      label = "URL langsung (.exe / .zip / .ini)",
      initialValue = "https://",
      placeholder = "https://example.com/setup.exe",
      confirmText = "Unduh",
      onDismiss = { showDownloadDialog = false },
      onConfirm = { url ->
        if (url.isNotBlank()) onDownloadUrl(url)
        showDownloadDialog = false
      }
    )
  }

  if (showNewContainerDialog) {
    ContainerConfigDialog(
      existing = null,
      onDismiss = { showNewContainerDialog = false },
      onSave = { name, winVer, gfx, trans, res, audio, netOn, netMode, dns, proxy ->
        onCreateContainer(name, winVer, gfx, trans, res, audio, netOn, netMode, dns, proxy)
        showNewContainerDialog = false
      },
      onDelete = null
    )
  }

  editingContainer?.let { container ->
    ContainerConfigDialog(
      existing = container,
      onDismiss = { editingContainer = null },
      onSave = { name, winVer, gfx, trans, res, audio, netOn, netMode, dns, proxy ->
        onUpdateContainer(
          container.copy(
            name = name,
            windowsVersion = winVer,
            graphicsBackend = gfx,
            translator = trans,
            resolution = res,
            audioDriver = audio,
            networkEnabled = netOn,
            networkMode = netMode,
            dnsServers = dns,
            proxyUrl = proxy
          )
        )
        editingContainer = null
      },
      onDelete = if (uiState.containers.size > 1) {
        {
          onDeleteContainer(container.id)
          editingContainer = null
        }
      } else null
    )
  }

  renamingEntry?.let { entry ->
    TextInputDialog(
      title = "Ganti Nama",
      label = "Nama baru",
      initialValue = entry.name,
      placeholder = entry.name,
      confirmText = stringResource(R.string.action_save),
      onDismiss = { renamingEntry = null },
      onConfirm = { newName ->
        if (newName.isNotBlank() && newName != entry.name) {
          onRenameEntry(entry, newName)
        }
        renamingEntry = null
      }
    )
  }

  deletingEntry?.let { entry ->
    AlertDialog(
      onDismissRequest = { deletingEntry = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text("Hapus ${if (entry.isDirectory) "Folder" else "File"}?") },
      text = {
        Text(
          "Item '${entry.relativeWindowsPath}' akan dihapus permanen dari penyimpanan lokal Drive C:\\.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteEntry(entry)
            deletingEntry = null
          }
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingEntry = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      }
    )
  }

  if (uiState.previewFileTitle != null && uiState.previewFileContent != null) {
    AlertDialog(
      onDismissRequest = onClosePreview,
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = {
        Text(
          text = uiState.previewFileTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      },
      text = {
        Surface(
          color = MaterialTheme.colorScheme.background,
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
        ) {
          Text(
            text = uiState.previewFileContent,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
              .padding(10.dp)
              .verticalScroll(rememberScrollState())
          )
        }
      },
      confirmButton = {
        Button(onClick = onClosePreview) {
          Text(stringResource(R.string.action_close))
        }
      }
    )
  }
}

@Composable
private fun DriveActionPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  containerColor: androidx.compose.ui.graphics.Color,
  contentColor: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
  testTag: String
) {
  Surface(
    color = containerColor,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
    modifier = Modifier
      .clickable(onClick = onClick)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = contentColor,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun DriveFileRow(
  entry: ContainerFileEntry,
  onClick: () -> Unit,
  onInspect: () -> Unit,
  onRegisterExe: () -> Unit,
  onPreview: () -> Unit,
  onOpenExternal: () -> Unit,
  onCopy: () -> Unit,
  onCut: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val isExe = !entry.isDirectory && entry.name.endsWith(".exe", true)
  val isDll = !entry.isDirectory && entry.name.endsWith(".dll", true)
  val isZip = !entry.isDirectory && entry.name.endsWith(".zip", true)
  val isText = !entry.isDirectory && isTextLike(entry.name)

  val (icon, iconTint, iconBg) = when {
    entry.isDirectory -> Triple(Icons.Rounded.Folder, AmberWarning, AmberContainer.copy(alpha = 0.65f))
    isExe -> Triple(Icons.Rounded.Apps, CyanPrimary, CyanContainer)
    isDll -> Triple(Icons.Rounded.Memory, IndigoSecondary, IndigoContainer)
    isZip -> Triple(Icons.Rounded.FolderZip, EmeraldAccent, EmeraldContainer)
    isText -> Triple(Icons.Rounded.Description, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
    else -> Triple(Icons.AutoMirrored.Rounded.InsertDriveFile, MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
  }

  val df = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }
  val subtitle = if (entry.isDirectory) {
    "${entry.sizeBytes} item · ${df.format(Date(entry.lastModifiedMs))}"
  } else {
    "${ContainerFsManager.formatBytes(entry.sizeBytes)} · ${df.format(Date(entry.lastModifiedMs))}"
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("drive_entry_${entry.name}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(42.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(iconBg)
      ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.name,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      if (entry.isDirectory) {
        Icon(
          Icons.Rounded.ChevronRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp)
        )
      }

      Box {
        IconButton(onClick = { menuExpanded = true }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi file", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false }
        ) {
          if (isExe) {
            DropdownMenuItem(
              text = { Text("Daftar & Inspeksi PE") },
              leadingIcon = { Icon(Icons.Rounded.Apps, null) },
              onClick = { menuExpanded = false; onRegisterExe() }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_open_external)) },
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) },
              onClick = { menuExpanded = false; onOpenExternal() }
            )
          }
          if (isDll) {
            DropdownMenuItem(
              text = { Text("Inspeksi DLL") },
              leadingIcon = { Icon(Icons.Rounded.Memory, null) },
              onClick = { menuExpanded = false; onInspect() }
            )
          }
          if (isText) {
            DropdownMenuItem(
              text = { Text("Pratinjau Teks") },
              leadingIcon = { Icon(Icons.Rounded.Description, null) },
              onClick = { menuExpanded = false; onPreview() }
            )
          }
          DropdownMenuItem(
            text = { Text("Salin") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
            onClick = { menuExpanded = false; onCopy() }
          )
          DropdownMenuItem(
            text = { Text("Pindahkan (Potong)") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) },
            onClick = { menuExpanded = false; onCut() }
          )
          DropdownMenuItem(
            text = { Text("Ganti Nama") },
            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
            onClick = { menuExpanded = false; onRename() }
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) },
            onClick = { menuExpanded = false; onDelete() }
          )
        }
      }
    }
  }
}

private fun isTextLike(name: String): Boolean {
  val lower = name.lowercase(Locale.ROOT)
  return listOf(".txt", ".ini", ".cfg", ".json", ".bat", ".cmd", ".reg", ".log", ".md", ".xml", ".conf").any {
    lower.endsWith(it)
  }
}

@Composable
private fun TextInputDialog(
  title: String,
  label: String,
  initialValue: String,
  placeholder: String,
  confirmText: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit
) {
  var text by remember { mutableStateOf(initialValue) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(text.trim()) }, enabled = text.isNotBlank()) {
        Text(confirmText)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    }
  )
}

@Composable
private fun NewTextFileDialog(
  onDismiss: () -> Unit,
  onCreate: (String, String) -> Unit
) {
  var fileName by remember { mutableStateOf("config.ini") }
  var content by remember { mutableStateOf("[Settings]\nFullscreen=0\nWidth=1280\nHeight=720\n") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text("Buat File di Drive C:\\", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = fileName,
          onValueChange = { fileName = it },
          label = { Text("Nama file (.ini / .bat / .txt)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("Isi file") },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth()
        )
      }
    },
    confirmButton = {
      Button(onClick = { onCreate(fileName.trim(), content) }, enabled = fileName.isNotBlank()) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    }
  )
}

@Composable
private fun ContainerConfigDialog(
  existing: WinContainerEntity?,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String, String, String, Boolean, String, String, String) -> Unit,
  onDelete: (() -> Unit)?
) {
  var name by remember { mutableStateOf(existing?.name ?: "Prefix Game / App") }
  var winVer by remember { mutableStateOf(existing?.windowsVersion ?: "Windows 11") }
  var gfx by remember { mutableStateOf(existing?.graphicsBackend ?: "Turnip + DXVK 2.4") }
  var translator by remember { mutableStateOf(existing?.translator ?: "Box64 Dynarec") }
  var res by remember { mutableStateOf(existing?.resolution ?: "1280×720") }
  var audio by remember { mutableStateOf(existing?.audioDriver ?: "PulseAudio") }
  var networkEnabled by remember { mutableStateOf(existing?.networkEnabled ?: true) }
  var networkMode by remember { mutableStateOf(existing?.networkMode ?: "NAT Virtual") }
  var dnsServers by remember { mutableStateOf(existing?.dnsServers ?: "8.8.8.8, 1.1.1.1") }
  var proxyUrl by remember { mutableStateOf(existing?.proxyUrl ?: "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    title = { Text(if (existing == null) "Kontainer Baru" else "Konfigurasi Kontainer") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Nama Kontainer") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        ChipOptionRow(
          label = "Target Windows",
          options = listOf("Windows 11", "Windows 10", "Windows 7", "Windows XP"),
          selected = winVer,
          onSelect = { winVer = it }
        )
        ChipOptionRow(
          label = "Translator CPU",
          options = listOf("Box64 Dynarec", "FEX-Emu", "WoW64 / Box86"),
          selected = translator,
          onSelect = { translator = it }
        )
        ChipOptionRow(
          label = "Backend Grafis",
          options = listOf("Turnip + DXVK 2.4", "WineD3D", "VirGL"),
          selected = gfx,
          onSelect = { gfx = it }
        )
        ChipOptionRow(
          label = "Resolusi Layar",
          options = listOf("1280×720", "1600×900", "1024×768", "800×600"),
          selected = res,
          onSelect = { res = it }
        )
        ChipOptionRow(
          label = "Driver Audio",
          options = listOf("PulseAudio", "ALSA", "Nonaktif"),
          selected = audio,
          onSelect = { audio = it }
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Akses Internet (.exe Bridge)", style = MaterialTheme.typography.titleSmall)
            Text(
              "Izinkan aplikasi & kontainer terhubung ke internet",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
            checked = networkEnabled,
            onCheckedChange = { networkEnabled = it }
          )
        }
        if (networkEnabled) {
          ChipOptionRow(
            label = "Mode Jaringan",
            options = listOf("NAT Virtual", "Direct Host", "Offline Terisolasi"),
            selected = networkMode,
            onSelect = { networkMode = it }
          )
          OutlinedTextField(
            value = dnsServers,
            onValueChange = { dnsServers = it },
            label = { Text("DNS Server") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = proxyUrl,
            onValueChange = { proxyUrl = it },
            label = { Text("HTTP/HTTPS Proxy (opsional)") },
            placeholder = { Text("http://127.0.0.1:8080") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
        if (onDelete != null) {
          OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Hapus Kontainer", color = MaterialTheme.colorScheme.error)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            name.ifBlank { "Prefix Baru" }, winVer, gfx, translator, res, audio,
            networkEnabled, networkMode, dnsServers.trim(), proxyUrl.trim()
          )
        }
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    }
  )
}

@Composable
private fun ChipOptionRow(
  label: String,
  options: List<String>,
  selected: String,
  onSelect: (String) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      options.forEach { option ->
        FilterChip(
          selected = selected == option,
          onClick = { onSelect(option) },
          label = { Text(option, maxLines = 1) }
        )
      }
    }
  }
}
