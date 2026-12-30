package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.WinBoxUiState
import com.example.data.InstalledExeEntity
import com.example.engine.ContainerFsManager
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ScoreBadge
import com.example.ui.components.StatusDot
import com.example.ui.components.TechBadge
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.JetBrainsMonoFont
import java.io.File

@Composable
fun LibraryScreen(
  uiState: WinBoxUiState,
  onPickExe: () -> Unit,
  onCreateSample: () -> Unit,
  onOpenDriveC: () -> Unit,
  onToggleKeepAlive: (Boolean) -> Unit,
  onOperateExe: (InstalledExeEntity) -> Unit,
  onInspectExe: (File) -> Unit,
  onOpenExternal: (String) -> Unit,
  onUninstallExe: (InstalledExeEntity) -> Unit,
  onShowRuntimeInfo: () -> Unit,
  modifier: Modifier = Modifier
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Hero Banner with Coil AsyncImage
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(196.dp)
          .clip(RoundedCornerShape(22.dp))
          .background(MaterialTheme.colorScheme.surfaceContainer)
      ) {
        val previewPainter = if (LocalInspectionMode.current) {
          painterResource(R.drawable.img_hero_banner)
        } else null

        AsyncImage(
          model = R.drawable.img_hero_banner,
          contentDescription = stringResource(R.string.cd_hero_banner),
          placeholder = previewPainter,
          error = previewPainter,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )

        // Contrast scrim so text is crisp over generated artwork
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  Color(0xE80A0E14),
                  Color(0xC00A0E14),
                  Color(0x380A0E14)
                )
              )
            )
        )

        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            TechBadge(
              text = uiState.activeContainer?.windowsVersion ?: "Windows 11",
              containerColor = CyanContainer.copy(alpha = 0.85f),
              contentColor = CyanPrimary
            )
            IconButton(
              onClick = onShowRuntimeInfo,
              modifier = Modifier.testTag("runtime_info_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.cd_info),
                tint = MaterialTheme.colorScheme.onSurface
              )
            }
          }

          Column {
            Text(
              text = stringResource(R.string.hero_subtitle),
              style = MaterialTheme.typography.labelMedium,
              color = CyanPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.hero_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = onPickExe,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("import_exe_button")
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_import_exe))
              }
              FilledTonalButton(
                onClick = onCreateSample,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("create_sample_button")
              ) {
                Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_create_sample))
              }
            }
          }
        }
      }
    }

    // Device & Drive C: Status Strip
    item {
      val info = uiState.deviceInfo
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        TelemetryMiniCard(
          icon = Icons.Rounded.Memory,
          label = "CPU / ABI",
          value = info?.primaryAbi ?: "arm64-v8a",
          sub = "${info?.availableRamMb ?: 0} MB RAM bebas",
          modifier = Modifier.weight(1f)
        )
        TelemetryMiniCard(
          icon = Icons.Rounded.Storage,
          label = "Drive C:\\",
          value = ContainerFsManager.formatBytes(uiState.driveUsedBytes),
          sub = "${uiState.installedExes.size} aplikasi terinstal",
          onClick = onOpenDriveC,
          modifier = Modifier
            .weight(1f)
            .testTag("open_drive_c_card")
        )
      }
    }

    // Active Container Quick Access Bar
    item {
      val container = uiState.activeContainer
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onOpenDriveC)
          .testTag("active_container_bar")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(IndigoContainer)
          ) {
            Icon(
              imageVector = Icons.Rounded.FolderOpen,
              contentDescription = stringResource(R.string.cd_container_icon),
              tint = IndigoSecondary,
              modifier = Modifier.size(20.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = container?.name ?: "Prefix Utama (Win11)",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "${container?.translator ?: "Box64"} · ${container?.graphicsBackend ?: "DXVK"} · ${if (container?.networkEnabled != false) "Net: ${uiState.networkStatus?.transportLabel ?: "Aktif"}" else "Offline"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          StatusDot(
            color = if (container?.networkEnabled != false && uiState.networkStatus?.isOnline == true) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
            label = if (container?.networkEnabled != false && uiState.networkStatus?.isOnline == true) "Online" else "C:\\"
          )
        }
      }
    }

    // Background Keep-Alive Toggle Card
    item {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
          1.dp,
          if (uiState.keepAliveEnabled) EmeraldAccent.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("keep_alive_card")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                if (uiState.keepAliveEnabled) EmeraldAccent.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
              )
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = if (uiState.keepAliveEnabled) EmeraldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Tetap Aktif di Latar Belakang",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = if (uiState.keepAliveEnabled) {
                "Sesi kontainer & jaringan terjaga saat buka app lain"
              } else {
                "Jaga sesi Drive C:\\ aktif saat berpindah aplikasi"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Switch(
            checked = uiState.keepAliveEnabled,
            onCheckedChange = onToggleKeepAlive,
            modifier = Modifier.testTag("keep_alive_switch")
          )
        }
      }
    }

    // Section Header
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Program Terinstal (${uiState.installedExes.size})",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground
        )
        if (uiState.installedExes.isNotEmpty()) {
          Text(
            text = "Kelola Drive C:\\",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .clickable(onClick = onOpenDriveC)
              .padding(horizontal = 4.dp, vertical = 4.dp)
          )
        }
      }
    }

    if (uiState.installedExes.isEmpty()) {
      item {
        EmptyStatePanel(
          icon = Icons.Rounded.Apps,
          title = stringResource(R.string.empty_library_title),
          description = stringResource(R.string.empty_library_desc),
          actionContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = onOpenDriveC,
                modifier = Modifier.testTag("empty_open_drive_c")
              ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_browse_drive))
              }
              Button(
                onClick = onCreateSample,
                modifier = Modifier.testTag("empty_create_sample")
              ) {
                Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_create_sample))
              }
            }
          }
        )
      }
    } else {
      items(uiState.installedExes, key = { it.id }) { exe ->
        InstalledExeCard(
          exe = exe,
          onOperate = { onOperateExe(exe) },
          onInspect = { onInspectExe(File(exe.absolutePath)) },
          onOpenExternal = { onOpenExternal(exe.absolutePath) },
          onUninstall = { onUninstallExe(exe) }
        )
      }
    }
  }
}

@Composable
private fun TelemetryMiniCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  value: String,
  sub: String,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = sub,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun InstalledExeCard(
  exe: InstalledExeEntity,
  onOperate: () -> Unit,
  onInspect: () -> Unit,
  onOpenExternal: () -> Unit,
  onUninstall: () -> Unit
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("exe_card_${exe.fileName}")
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              Brush.linearGradient(
                listOf(CyanContainer, IndigoContainer)
              )
            )
        ) {
          Icon(
            imageVector = if (exe.subsystem.contains("Console", true)) Icons.Rounded.Terminal else Icons.Rounded.Apps,
            contentDescription = stringResource(R.string.cd_app_icon),
            tint = CyanPrimary,
            modifier = Modifier.size(24.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = exe.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = exe.virtualWindowsPath,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Spacer(Modifier.height(6.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TechBadge(
              text = exe.architecture,
              containerColor = CyanContainer,
              contentColor = CyanPrimary
            )
            TechBadge(
              text = ContainerFsManager.formatBytes(exe.fileSizeBytes),
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ScoreBadge(exe.compatibilityScore)
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Button(
          onClick = onOperate,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("run_exe_button")
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.action_run), maxLines = 1)
        }
        FilledTonalButton(
          onClick = onInspect,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("inspect_exe_button")
        ) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.action_inspect), maxLines = 1)
        }
        IconButton(
          onClick = onOpenExternal,
          modifier = Modifier.testTag("external_open_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = stringResource(R.string.cd_share),
            tint = MaterialTheme.colorScheme.primary
          )
        }
        IconButton(
          onClick = onUninstall,
          modifier = Modifier.testTag("uninstall_exe_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.cd_delete),
            tint = MaterialTheme.colorScheme.error
          )
        }
      }
    }
  }
}
