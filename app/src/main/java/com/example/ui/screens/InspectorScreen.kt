package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.WinBoxUiState
import com.example.data.PeSection
import com.example.engine.ContainerFsManager
import com.example.ui.components.CheckStatusRow
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.EntropyBar
import com.example.ui.components.KeyValueRow
import com.example.ui.components.ScoreBadge
import com.example.ui.components.TechBadge
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoSecondary
import com.example.ui.theme.JetBrainsMonoFont
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InspectorScreen(
  uiState: WinBoxUiState,
  onPickExe: () -> Unit,
  onSelectInstalledExe: (File) -> Unit,
  onCopyText: (String, String) -> Unit,
  onUpdateStringFilter: (String) -> Unit,
  onPageHex: (Long) -> Unit,
  onOpenExternal: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  var activeSubTab by remember { mutableIntStateOf(0) }
  val subTabs = listOf("Ringkasan", "Seksi", "DLL & String", "Hex Dump")
  val report = uiState.inspectedReport

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Inspektor PE / COFF",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
          )
          Text(
            text = "Analisis biner Windows .exe/.dll langsung tanpa ROM",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(
          onClick = onPickExe,
          modifier = Modifier.testTag("inspector_pick_exe_button")
        ) {
          Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_import_exe), tint = CyanPrimary)
        }
      }
    }

    // Quick switch between installed executables
    if (uiState.installedExes.isNotEmpty()) {
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          uiState.installedExes.forEach { exe ->
            val isSelected = uiState.inspectedFilePath == exe.absolutePath
            FilterChip(
              selected = isSelected,
              onClick = { onSelectInstalledExe(File(exe.absolutePath)) },
              label = { Text(exe.fileName, maxLines = 1) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = CyanContainer,
                selectedLabelColor = CyanPrimary
              )
            )
          }
        }
      }
    }

    if (report == null) {
      item {
        EmptyStatePanel(
          icon = Icons.Rounded.Memory,
          title = stringResource(R.string.inspector_empty_title),
          description = stringResource(R.string.inspector_empty_desc),
          actionContent = {
            Button(
              onClick = onPickExe,
              modifier = Modifier.testTag("inspector_empty_pick_button")
            ) {
              Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_import_exe))
            }
          }
        )
      }
    } else {
      // Binary Header Summary Card
      item {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(18.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.Top
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = report.fileName,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  TechBadge(
                    text = if (report.isValidPe) report.peFormat else report.peFormat,
                    containerColor = if (report.isValidPe) CyanContainer else CoralContainer,
                    contentColor = if (report.isValidPe) CyanPrimary else CoralError
                  )
                  TechBadge(
                    text = report.architecture,
                    containerColor = IndigoContainer,
                    contentColor = IndigoSecondary
                  )
                }
              }
              ScoreBadge(report.compatibilityScore)
            }
            Spacer(Modifier.height(12.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              FilledTonalButton(
                onClick = { onCopyText("SHA-256", report.sha256) },
                modifier = Modifier
                  .weight(1f)
                  .testTag("copy_sha256_button")
              ) {
                Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_copy_hash), maxLines = 1)
              }
              OutlinedButton(
                onClick = { onOpenExternal(report.filePath) },
                modifier = Modifier.testTag("inspector_external_button")
              ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Wine", maxLines = 1)
              }
            }
          }
        }
      }

      // Sub-tab selector
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          subTabs.forEachIndexed { idx, label ->
            FilterChip(
              selected = activeSubTab == idx,
              onClick = { activeSubTab = idx },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
              ),
              modifier = Modifier.testTag("inspector_tab_$idx")
            )
          }
        }
      }

      when (activeSubTab) {
        0 -> {
          // Overview: Metadata + Compatibility Notes
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text("Header PE & Identitas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                KeyValueRow("Ukuran File", ContainerFsManager.formatBytes(report.fileSize), monoValue = true)
                KeyValueRow("Subsistem", report.subsystem)
                KeyValueRow("Minimum OS", report.minOsVersion)
                KeyValueRow("Jumlah Seksi", report.numberOfSections.toString(), monoValue = true)
                KeyValueRow("Entry Point", "0x${report.entryPointRva.toString(16).uppercase(Locale.ROOT)}", monoValue = true)
                KeyValueRow("ImageBase", "0x${report.imageBase.toString(16).uppercase(Locale.ROOT)}", monoValue = true)
                KeyValueRow("Waktu Kompilasi", report.compileTimestampUtc, monoValue = true)
                KeyValueRow("Entropi Rata-rata", String.format(Locale.US, "%.2f / 8.00", report.averageEntropy), monoValue = true)
                if (report.installerType != null) {
                  KeyValueRow("Tipe Installer", report.installerType)
                }
                HorizontalDivider(
                  modifier = Modifier.padding(vertical = 8.dp),
                  color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
                Text("SHA-256", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(2.dp))
                Text(
                  text = report.sha256,
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                  color = CyanPrimary
                )
              }
            }
          }

          if (report.dllCharacteristics.isNotEmpty()) {
            item {
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(14.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Shield, null, tint = EmeraldAccent, modifier = Modifier.size(18.dp))
                    Text("Mitigasi Keamanan Biner", style = MaterialTheme.typography.titleMedium)
                  }
                  Spacer(Modifier.height(8.dp))
                  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.dllCharacteristics.forEach { flag ->
                      TechBadge(text = flag, containerColor = EmeraldContainer, contentColor = EmeraldAccent)
                    }
                  }
                }
              }
            }
          }

          item {
            Text(
              text = "Checklist Kompatibilitas Android",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(top = 4.dp)
            )
          }
          items(report.compatibilityNotes) { note ->
            CheckStatusRow(title = note.title, detail = note.detail, status = note.status)
          }
        }

        1 -> {
          // Sections & Entropy
          if (report.sections.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Rounded.Memory,
                title = "Tidak ada tabel seksi PE",
                description = "File ini tidak memiliki seksi PE/COFF yang dapat dibaca."
              )
            }
          } else {
            items(report.sections) { section ->
              SectionCard(section)
            }
          }
        }

        2 -> {
          // DLLs & Searchable Strings
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Text(
                  text = "Dependensi DLL Terdeteksi (${report.detectedDlls.size})",
                  style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                if (report.detectedDlls.isEmpty()) {
                  Text(
                    text = "Tidak ada referensi .dll yang terdeteksi pada 4 MB pertama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                } else {
                  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.detectedDlls.forEach { dll ->
                      TechBadge(text = dll, containerColor = IndigoContainer, contentColor = IndigoSecondary)
                    }
                  }
                }
              }
            }
          }

          item {
            OutlinedTextField(
              value = uiState.stringFilter,
              onValueChange = onUpdateStringFilter,
              placeholder = { Text("Cari string ASCII dalam biner...") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("strings_search_input")
            )
          }

          val filtered = if (uiState.stringFilter.isBlank()) {
            report.extractedStrings
          } else {
            report.extractedStrings.filter { it.contains(uiState.stringFilter, ignoreCase = true) }
          }

          item {
            Surface(
              color = MaterialTheme.colorScheme.background,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = "${filtered.size} string ditemukan",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 4.dp))
                if (filtered.isEmpty()) {
                  Text("Tidak ada string cocok.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                  filtered.take(120).forEach { s ->
                    Text(
                      text = s,
                      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                  }
                }
              }
            }
          }
        }

        3 -> {
          // Hex Dump viewer
          item {
            Surface(
              color = MaterialTheme.colorScheme.surfaceContainer,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                IconButton(
                  onClick = { onPageHex(-256L) },
                  enabled = uiState.hexOffset > 0L,
                  modifier = Modifier.testTag("hex_prev_button")
                ) {
                  Icon(Icons.Rounded.ChevronLeft, contentDescription = "Sebelumnya")
                }
                Text(
                  text = "Offset 0x${uiState.hexOffset.toString(16).uppercase(Locale.ROOT).padStart(6, '0')}",
                  style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
                  color = CyanPrimary
                )
                IconButton(
                  onClick = { onPageHex(256L) },
                  enabled = uiState.hexOffset + 256L < report.fileSize,
                  modifier = Modifier.testTag("hex_next_button")
                ) {
                  Icon(Icons.Rounded.ChevronRight, contentDescription = "Berikutnya")
                }
              }
            }
          }

          item {
            Surface(
              color = MaterialTheme.colorScheme.background,
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier
                  .padding(12.dp)
                  .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                uiState.hexLines.forEach { line ->
                  val offsetHex = line.offset.toString(16).uppercase(Locale.ROOT).padStart(6, '0')
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                      text = offsetHex,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 11.sp),
                      color = CyanPrimary
                    )
                    Text(
                      text = line.hexBytes.padEnd(23),
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 11.sp),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = line.asciiText,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont, fontSize = 11.sp),
                      color = EmeraldAccent
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SectionCard(section: PeSection) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = section.name,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
          color = CyanPrimary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (section.isReadable) TechBadge("R", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
          if (section.isWritable) TechBadge("W", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
          if (section.isExecutable) TechBadge("X", CoralContainer, CoralError)
        }
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = "VA: 0x${section.virtualAddress.toString(16).uppercase(Locale.ROOT)}  ·  VSize: ${ContainerFsManager.formatBytes(section.virtualSize)}  ·  Raw: ${ContainerFsManager.formatBytes(section.rawSize)}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
      Spacer(Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Entropi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
          text = String.format(Locale.US, "%.2f%s", section.entropy, if (section.isLikelyPacked) " (Packed?)" else ""),
          style = MaterialTheme.typography.labelMedium,
          color = if (section.isLikelyPacked) CoralError else EmeraldAccent
        )
      }
      Spacer(Modifier.height(4.dp))
      EntropyBar(section.entropy)
    }
  }
}
