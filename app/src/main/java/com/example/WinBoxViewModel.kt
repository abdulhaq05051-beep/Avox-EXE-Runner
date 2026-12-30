package com.example

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.ConsoleEntry
import com.example.data.ContainerFileEntry
import com.example.data.DeviceInfo
import com.example.data.HexLine
import com.example.data.InstalledExeEntity
import com.example.data.LogSeverity
import com.example.data.PeReport
import com.example.data.WinBoxRepository
import com.example.data.WinBoxTab
import com.example.data.WinContainerEntity
import com.example.engine.ConsoleEngine
import com.example.engine.ContainerFsManager
import com.example.engine.DeviceInspector
import com.example.engine.NetworkBridge
import com.example.engine.NetworkStatus
import com.example.service.WinBoxKeepAliveService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicLong

data class ClipboardEntry(
  val sourcePath: String,
  val displayName: String,
  val isCut: Boolean
)

data class WinBoxUiState(
  val currentTab: WinBoxTab = WinBoxTab.LIBRARY,
  val containers: List<WinContainerEntity> = emptyList(),
  val activeContainerId: String = "prefix_default",
  val installedExes: List<InstalledExeEntity> = emptyList(),
  val deviceInfo: DeviceInfo? = null,
  val isBusy: Boolean = false,
  val statusMessage: String? = null,
  val showRuntimeInfoDialog: Boolean = false,
  // Drive C: Virtual File Manager state
  val currentVirtualDir: String = "C:\\",
  val driveEntries: List<ContainerFileEntry> = emptyList(),
  val driveUsedBytes: Long = 0L,
  val driveClipboard: ClipboardEntry? = null,
  val previewFileTitle: String? = null,
  val previewFileContent: String? = null,
  // Install Target picker modal
  val pendingInstallUri: Uri? = null,
  val pendingInstallFileName: String? = null,
  // PE Inspector state
  val inspectedReport: PeReport? = null,
  val inspectedFilePath: String? = null,
  val hexLines: List<HexLine> = emptyList(),
  val hexOffset: Long = 0L,
  val stringFilter: String = "",
  // Interactive Console state
  val consoleVirtualDir: String = "C:\\",
  val consoleLogs: List<ConsoleEntry> = emptyList(),
  val consoleTitle: String = "Administrator: C:\\Windows\\System32\\cmd.exe",
  val consoleColorCode: String = "07",
  val lastRunSummary: InstalledExeEntity? = null,
  // Network Bridge state
  val networkStatus: NetworkStatus? = null,
  // Background Keep-Alive state
  val keepAliveEnabled: Boolean = false
) {
  val activeContainer: WinContainerEntity?
    get() = containers.find { it.id == activeContainerId } ?: containers.firstOrNull()
}

class WinBoxViewModel(application: Application) : AndroidViewModel(application) {

  private val fsManager = ContainerFsManager(application)
  private val database = AppDatabase.getInstance(application)
  private val repository = WinBoxRepository(application, database, fsManager)
  private val consoleEngine = ConsoleEngine(fsManager)
  private val logCounter = AtomicLong(1L)

  private val _uiState = MutableStateFlow(WinBoxUiState())
  val uiState: StateFlow<WinBoxUiState> = _uiState.asStateFlow()

  private val prefs = application.getSharedPreferences("winbox_session_prefs", Context.MODE_PRIVATE)

  init {
    val devInfo = DeviceInspector.inspect(application)
    val netStatus = NetworkBridge.getNetworkStatus(application)
    val savedContainerId = prefs.getString("last_container_id", "prefix_default") ?: "prefix_default"
    val savedVirtualDir = prefs.getString("last_virtual_dir", "C:\\") ?: "C:\\"
    val savedKeepAlive = prefs.getBoolean("keep_alive_enabled", false)
    _uiState.update {
      it.copy(
        deviceInfo = devInfo,
        networkStatus = netStatus,
        activeContainerId = savedContainerId,
        currentVirtualDir = savedVirtualDir,
        consoleVirtualDir = savedVirtualDir,
        keepAliveEnabled = savedKeepAlive,
        consoleLogs = listOf(
          ConsoleEntry(logCounter.getAndIncrement(), "Microsoft Windows [Version 10.0.22631.4317]", LogSeverity.INFO),
          ConsoleEntry(logCounter.getAndIncrement(), "(c) Avox EXE Runner Virtual Environment. Tanpa ROM/ISO.", LogSeverity.INFO),
          ConsoleEntry(logCounter.getAndIncrement(), "", LogSeverity.INFO)
        )
      )
    }

    viewModelScope.launch {
      val defaultContainer = repository.ensureDefaultContainer()
      val effectiveId = if (_uiState.value.activeContainerId.isNotBlank()) _uiState.value.activeContainerId else defaultContainer.id
      _uiState.update { it.copy(activeContainerId = effectiveId) }
      refreshDriveC()
      if (savedKeepAlive) {
        syncKeepAliveService()
      }
    }

    viewModelScope.launch {
      repository.containers.collect { list ->
        _uiState.update { state ->
          val active = if (list.any { it.id == state.activeContainerId }) state.activeContainerId
          else list.firstOrNull()?.id ?: state.activeContainerId
          state.copy(containers = list, activeContainerId = active)
        }
        refreshDriveC()
      }
    }

    viewModelScope.launch {
      repository.installedExes.collect { list ->
        _uiState.update { it.copy(installedExes = list) }
      }
    }
  }

  fun selectTab(tab: WinBoxTab) {
    _uiState.update { it.copy(currentTab = tab) }
    if (tab == WinBoxTab.CONTAINERS) {
      refreshDriveC()
    }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun setShowRuntimeInfoDialog(show: Boolean) {
    _uiState.update { it.copy(showRuntimeInfoDialog = show) }
  }

  fun selectContainer(containerId: String) {
    prefs.edit().putString("last_container_id", containerId).putString("last_virtual_dir", "C:\\").apply()
    _uiState.update {
      it.copy(
        activeContainerId = containerId,
        currentVirtualDir = "C:\\",
        consoleVirtualDir = "C:\\",
        driveClipboard = null
      )
    }
    appendConsoleLog("Beralih ke kontainer aktif: $containerId", LogSeverity.INFO)
    refreshDriveC()
    syncKeepAliveService()
  }

  fun setKeepAliveEnabled(enabled: Boolean) {
    prefs.edit().putBoolean("keep_alive_enabled", enabled).apply()
    _uiState.update {
      it.copy(
        keepAliveEnabled = enabled,
        statusMessage = if (enabled) {
          "Mode Tetap Aktif menyala — sesi terjaga saat berpindah aplikasi."
        } else {
          "Mode Tetap Aktif dimatikan."
        }
      )
    }
    val app = getApplication<Application>()
    if (enabled) {
      syncKeepAliveService()
    } else {
      try {
        WinBoxKeepAliveService.stop(app)
      } catch (_: Exception) {
      }
    }
  }

  private fun syncKeepAliveService() {
    if (!_uiState.value.keepAliveEnabled) return
    val app = getApplication<Application>()
    val state = _uiState.value
    val containerName = state.activeContainer?.name ?: "Prefix Utama"
    val netLabel = state.networkStatus?.transportLabel ?: "Aktif"
    try {
      WinBoxKeepAliveService.start(app, containerName, state.currentVirtualDir, netLabel)
    } catch (_: Exception) {
      // Fallback safely if OS blocks background start
    }
  }

  fun refreshNetworkStatus() {
    val status = NetworkBridge.getNetworkStatus(getApplication())
    _uiState.update { it.copy(networkStatus = status) }
  }

  fun createContainer(
    name: String,
    windowsVersion: String,
    graphicsBackend: String,
    translator: String,
    resolution: String,
    audioDriver: String,
    networkEnabled: Boolean = true,
    networkMode: String = "NAT Virtual",
    dnsServers: String = "8.8.8.8, 1.1.1.1",
    proxyUrl: String = ""
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val created = repository.createContainer(
        name, windowsVersion, graphicsBackend, translator, resolution, audioDriver,
        networkEnabled, networkMode, dnsServers, proxyUrl
      )
      _uiState.update {
        it.copy(
          isBusy = false,
          activeContainerId = created.id,
          currentVirtualDir = "C:\\",
          consoleVirtualDir = "C:\\",
          statusMessage = "Kontainer '${created.name}' dibuat."
        )
      }
      refreshDriveC()
    }
  }

  fun updateContainer(container: WinContainerEntity) {
    viewModelScope.launch {
      repository.updateContainer(container)
      _uiState.update { it.copy(statusMessage = "Konfigurasi '${container.name}' disimpan.") }
    }
  }

  fun deleteContainer(containerId: String) {
    if (_uiState.value.containers.size <= 1) {
      _uiState.update { it.copy(statusMessage = "Minimal harus ada 1 kontainer aktif.") }
      return
    }
    viewModelScope.launch {
      repository.deleteContainer(containerId)
      _uiState.update { it.copy(statusMessage = "Kontainer berhasil dihapus.") }
    }
  }

  // --- Install Flow ---
  fun stageExeForInstall(uri: Uri) {
    val fileName = repository.resolveDisplayName(uri) ?: "aplikasi.exe"
    _uiState.update {
      it.copy(
        pendingInstallUri = uri,
        pendingInstallFileName = fileName
      )
    }
  }

  fun cancelPendingInstall() {
    _uiState.update { it.copy(pendingInstallUri = null, pendingInstallFileName = null) }
  }

  fun confirmInstallExe(targetVirtualDir: String, createSubfolder: Boolean) {
    val uri = _uiState.value.pendingInstallUri ?: return
    val containerId = _uiState.value.activeContainerId
    _uiState.update { it.copy(pendingInstallUri = null, pendingInstallFileName = null, isBusy = true) }
    viewModelScope.launch {
      val result = repository.installExeFromUri(uri, containerId, targetVirtualDir, createSubfolder)
      if (result != null) {
        val (entity, report) = result
        val hex = repository.readHex(File(entity.absolutePath), 0L, 256)
        _uiState.update {
          it.copy(
            isBusy = false,
            inspectedReport = report,
            inspectedFilePath = entity.absolutePath,
            hexLines = hex,
            hexOffset = 0L,
            statusMessage = "Terinstal ke ${entity.virtualWindowsPath}"
          )
        }
        appendConsoleLog("INSTAL: ${entity.fileName} -> ${entity.virtualWindowsPath} (${report.architecture})", LogSeverity.SUCCESS)
        refreshDriveC()
      } else {
        _uiState.update { it.copy(isBusy = false, statusMessage = "Gagal membaca file .exe yang dipilih.") }
      }
    }
  }

  fun createSampleExe(is64Bit: Boolean = true, isGui: Boolean = true) {
    val containerId = _uiState.value.activeContainerId
    val label = if (isGui) "AvoxDiag64" else "AvoxCLI"
    val targetDir = if (_uiState.value.currentTab == WinBoxTab.CONTAINERS) _uiState.value.currentVirtualDir else "C:\\Program Files"
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val (entity, report) = repository.createSampleExe(
        containerId = containerId,
        targetVirtualDir = targetDir,
        appTitle = label,
        is64Bit = is64Bit,
        isGui = isGui
      )
      val hex = repository.readHex(File(entity.absolutePath), 0L, 256)
      _uiState.update {
        it.copy(
          isBusy = false,
          inspectedReport = report,
          inspectedFilePath = entity.absolutePath,
          hexLines = hex,
          hexOffset = 0L,
          statusMessage = "Contoh PE dibuat di ${entity.virtualWindowsPath}"
        )
      }
      appendConsoleLog("SAMPLE: ${entity.fileName} dibuat (${report.peFormat}, ${report.architecture})", LogSeverity.SUCCESS)
      refreshDriveC()
    }
  }

  fun uninstallExe(exe: InstalledExeEntity, deleteFolder: Boolean = true) {
    viewModelScope.launch {
      repository.uninstallExe(exe, deleteFolder)
      appendConsoleLog("HAPUS: ${exe.displayName} dihapus dari Drive C:\\", LogSeverity.WARNING)
      _uiState.update { state ->
        state.copy(
          statusMessage = "${exe.displayName} dihapus.",
          inspectedReport = if (state.inspectedFilePath == exe.absolutePath) null else state.inspectedReport,
          inspectedFilePath = if (state.inspectedFilePath == exe.absolutePath) null else state.inspectedFilePath
        )
      }
      refreshDriveC()
    }
  }

  // --- Drive C: File Manager ---
  fun refreshDriveC() {
    val containerId = _uiState.value.activeContainerId
    val vDir = _uiState.value.currentVirtualDir
    viewModelScope.launch(Dispatchers.IO) {
      val entries = fsManager.listDirectory(containerId, vDir)
      val usedBytes = fsManager.calculateDirectorySize(fsManager.getDriveCDir(containerId))
      _uiState.update {
        it.copy(
          driveEntries = entries,
          driveUsedBytes = usedBytes
        )
      }
    }
  }

  fun navigateDriveC(virtualPath: String) {
    prefs.edit().putString("last_virtual_dir", virtualPath).apply()
    _uiState.update { it.copy(currentVirtualDir = virtualPath) }
    refreshDriveC()
    syncKeepAliveService()
  }

  fun navigateDriveUp() {
    val parent = ContainerFsManager.parentWindowsPath(_uiState.value.currentVirtualDir)
    navigateDriveC(parent)
  }

  fun createFolderInDriveC(folderName: String) {
    val containerId = _uiState.value.activeContainerId
    val dir = _uiState.value.currentVirtualDir
    viewModelScope.launch(Dispatchers.IO) {
      val ok = fsManager.createFolder(containerId, dir, folderName)
      _uiState.update {
        it.copy(statusMessage = if (ok) "Folder '$folderName' dibuat di $dir" else "Gagal membuat folder.")
      }
      if (ok) refreshDriveC()
    }
  }

  fun createTextFileInDriveC(fileName: String, content: String) {
    val containerId = _uiState.value.activeContainerId
    val dir = _uiState.value.currentVirtualDir
    viewModelScope.launch(Dispatchers.IO) {
      val created = fsManager.createTextFile(containerId, dir, fileName, content)
      _uiState.update {
        it.copy(statusMessage = if (created != null) "File '${created.name}' dibuat di $dir" else "Gagal membuat file.")
      }
      if (created != null) refreshDriveC()
    }
  }

  fun importFileToCurrentDriveDir(uri: Uri) {
    val containerId = _uiState.value.activeContainerId
    val dir = _uiState.value.currentVirtualDir
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val copied = repository.importAnyFileToVirtualDir(uri, containerId, dir)
      if (copied != null) {
        if (copied.name.endsWith(".exe", ignoreCase = true)) {
          repository.registerExistingExe(copied, containerId, copied.nameWithoutExtension)
        }
        _uiState.update {
          it.copy(
            isBusy = false,
            statusMessage = "Disimpan ke $dir\\${copied.name}"
          )
        }
        refreshDriveC()
      } else {
        _uiState.update { it.copy(isBusy = false, statusMessage = "Gagal mengimpor file.") }
      }
    }
  }

  fun downloadFileFromUrlToDriveC(url: String, targetVirtualDir: String? = null) {
    val containerId = _uiState.value.activeContainerId
    val dest = targetVirtualDir ?: _uiState.value.currentVirtualDir
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val result = repository.downloadFileToVirtualDir(url, containerId, dest)
      result.onSuccess { file ->
        if (file.name.endsWith(".exe", ignoreCase = true)) {
          repository.registerExistingExe(file, containerId, file.nameWithoutExtension)
        }
        appendConsoleLog("UNDUH: ${file.name} (${ContainerFsManager.formatBytes(file.length())}) -> $dest", LogSeverity.SUCCESS)
        _uiState.update {
          it.copy(
            isBusy = false,
            statusMessage = "Berhasil diunduh ke $dest\\${file.name}"
          )
        }
        refreshDriveC()
      }.onFailure { err ->
        appendConsoleLog("UNDUH GAGAL: ${err.message}", LogSeverity.ERROR)
        _uiState.update {
          it.copy(
            isBusy = false,
            statusMessage = "Unduhan gagal: ${err.message ?: "periksa koneksi/URL"}"
          )
        }
      }
    }
  }

  fun extractZipToCurrentDriveDir(uri: Uri) {
    val containerId = _uiState.value.activeContainerId
    val dir = _uiState.value.currentVirtualDir
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val result = repository.extractZipToVirtualDir(uri, containerId, dir)
      if (result != null) {
        val exeMsg = if (result.foundExecutables.isNotEmpty()) {
          " | ${result.foundExecutables.size} .exe otomatis terdaftar"
        } else ""
        _uiState.update {
          it.copy(
            isBusy = false,
            statusMessage = "Ekstrak selesai: ${result.extractedCount} file (${ContainerFsManager.formatBytes(result.extractedBytes)})$exeMsg"
          )
        }
        appendConsoleLog(
          "UNZIP: ${result.extractedCount} file diekstrak ke $dir$exeMsg",
          LogSeverity.SUCCESS
        )
        refreshDriveC()
      } else {
        _uiState.update { it.copy(isBusy = false, statusMessage = "Gagal mengekstrak arsip ZIP.") }
      }
    }
  }

  fun setDriveClipboard(entry: ContainerFileEntry, isCut: Boolean) {
    _uiState.update {
      it.copy(
        driveClipboard = ClipboardEntry(entry.absolutePath, entry.name, isCut),
        statusMessage = if (isCut) "Siap dipindah: ${entry.name}" else "Disalin: ${entry.name}"
      )
    }
  }

  fun clearDriveClipboard() {
    _uiState.update { it.copy(driveClipboard = null) }
  }

  fun pasteDriveClipboard() {
    val clip = _uiState.value.driveClipboard ?: return
    val containerId = _uiState.value.activeContainerId
    val targetDir = _uiState.value.currentVirtualDir
    viewModelScope.launch(Dispatchers.IO) {
      val result = fsManager.copyOrMoveEntry(containerId, clip.sourcePath, targetDir, clip.isCut)
      _uiState.update {
        it.copy(
          driveClipboard = if (clip.isCut) null else it.driveClipboard,
          statusMessage = if (result != null) {
            if (clip.isCut) "Dipindah ke $targetDir" else "Ditempel ke $targetDir"
          } else {
            "Gagal menyalin/memindahkan file."
          }
        )
      }
      refreshDriveC()
    }
  }

  fun renameDriveEntry(entry: ContainerFileEntry, newName: String) {
    val containerId = _uiState.value.activeContainerId
    viewModelScope.launch(Dispatchers.IO) {
      val renamed = fsManager.renameEntry(containerId, entry.absolutePath, newName)
      _uiState.update {
        it.copy(statusMessage = if (renamed != null) "Nama diubah ke ${renamed.name}" else "Gagal mengubah nama (mungkin sudah ada).")
      }
      refreshDriveC()
    }
  }

  fun deleteDriveEntry(entry: ContainerFileEntry) {
    val containerId = _uiState.value.activeContainerId
    viewModelScope.launch(Dispatchers.IO) {
      val ok = fsManager.deleteEntry(containerId, entry.absolutePath)
      _uiState.update {
        it.copy(statusMessage = if (ok) "'${entry.name}' dihapus." else "Gagal menghapus '${entry.name}'.")
      }
      refreshDriveC()
    }
  }

  fun openTextPreview(entry: ContainerFileEntry) {
    val containerId = _uiState.value.activeContainerId
    viewModelScope.launch(Dispatchers.IO) {
      val text = fsManager.readTextPreview(containerId, entry.absolutePath) ?: "Gagal membaca file."
      _uiState.update {
        it.copy(
          previewFileTitle = entry.relativeWindowsPath,
          previewFileContent = text
        )
      }
    }
  }

  fun closeTextPreview() {
    _uiState.update { it.copy(previewFileTitle = null, previewFileContent = null) }
  }

  fun registerAndOpenFromDrive(entry: ContainerFileEntry) {
    val file = File(entry.absolutePath)
    if (!file.exists() || file.isDirectory) return
    val containerId = _uiState.value.activeContainerId
    viewModelScope.launch {
      val (entity, report) = repository.registerExistingExe(file, containerId, file.nameWithoutExtension)
      val hex = repository.readHex(file, 0L, 256)
      _uiState.update {
        it.copy(
          inspectedReport = report,
          inspectedFilePath = file.absolutePath,
          hexLines = hex,
          hexOffset = 0L,
          currentTab = WinBoxTab.INSPECTOR,
          statusMessage = "${entity.fileName} didaftarkan & dianalisis."
        )
      }
    }
  }

  // --- PE Inspector ---
  fun inspectFile(file: File, switchToInspector: Boolean = true) {
    if (!file.exists() || file.isDirectory) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBusy = true) }
      val report = repository.parseFile(file)
      val hex = repository.readHex(file, 0L, 256)
      _uiState.update {
        it.copy(
          isBusy = false,
          inspectedReport = report,
          inspectedFilePath = file.absolutePath,
          hexLines = hex,
          hexOffset = 0L,
          stringFilter = "",
          currentTab = if (switchToInspector) WinBoxTab.INSPECTOR else it.currentTab
        )
      }
    }
  }

  fun updateStringFilter(query: String) {
    _uiState.update { it.copy(stringFilter = query) }
  }

  fun pageHex(deltaBytes: Long) {
    val path = _uiState.value.inspectedFilePath ?: return
    val file = File(path)
    if (!file.exists()) return
    val newOffset = (_uiState.value.hexOffset + deltaBytes)
      .coerceAtLeast(0L)
      .coerceAtMost((file.length() - 1).coerceAtLeast(0L))
    viewModelScope.launch {
      val hex = repository.readHex(file, newOffset, 256)
      _uiState.update { it.copy(hexOffset = newOffset, hexLines = hex) }
    }
  }

  fun copyToClipboard(label: String, text: String) {
    val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    _uiState.update { it.copy(statusMessage = "$label disalin ke clipboard.") }
  }

  // --- Run / Operate ---
  fun operateExecutable(exe: InstalledExeEntity) {
    viewModelScope.launch {
      repository.markExeOpened(exe.id)
      val file = File(exe.absolutePath)
      val container = _uiState.value.activeContainer
      val report = if (file.exists()) repository.parseFile(file) else null

      _uiState.update {
        it.copy(
          consoleVirtualDir = ContainerFsManager.parentWindowsPath(exe.virtualWindowsPath),
          currentTab = WinBoxTab.TERMINAL,
          lastRunSummary = exe
        )
      }

      appendConsoleLog("> run \"${exe.virtualWindowsPath}\"", LogSeverity.COMMAND)
      appendConsoleLog("Kontainer   : ${container?.name ?: exe.containerId} (${container?.windowsVersion ?: "Win11"})", LogSeverity.INFO)
      if (report != null) {
        appendConsoleLog("PE Header   : ${report.peFormat} | ${report.architecture} | ${report.subsystem}", LogSeverity.SUCCESS)
        appendConsoleLog("SHA-256 OK  : ${report.sha256.take(24)}...", LogSeverity.SUCCESS)
        if (report.detectedDlls.isNotEmpty()) {
          appendConsoleLog("DLL Dibutuhkan: ${report.detectedDlls.take(6).joinToString(", ")}", LogSeverity.INFO)
        }
        appendConsoleLog("Skor Kompat.: ${report.compatibilityScore}/100 | Translator: ${container?.translator ?: "Box64"}", LogSeverity.INFO)
      } else {
        appendConsoleLog("ERROR: File fisik tidak ditemukan di penyimpanan kontainer.", LogSeverity.ERROR)
      }
      appendConsoleLog("Info Runtime: Untuk eksekusi grafis penuh x86/x64, ketuk 'Buka di Wine/Eksternal' atau lanjutkan operasi file di konsol C:\\>.", LogSeverity.WARNING)
    }
  }

  fun openWithExternalRuntime(context: Context, absolutePath: String) {
    val file = File(absolutePath)
    if (!file.exists()) {
      _uiState.update { it.copy(statusMessage = "File tidak ditemukan di penyimpanan kontainer.") }
      return
    }
    try {
      val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
      )
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/x-msdownload")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      val chooser = Intent.createChooser(intent, "Buka ${file.name} dengan runtime eksternal")
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
    } catch (_: Exception) {
      _uiState.update {
        it.copy(statusMessage = "Tidak ada aplikasi Wine/Winlator eksternal yang mendukung file .exe.")
      }
    }
  }

  // --- Interactive Console ---
  fun submitConsoleCommand(rawInput: String) {
    val cmd = rawInput.trim()
    if (cmd.isEmpty()) return
    val state = _uiState.value
    val container = state.activeContainer
    val prompt = "${state.consoleVirtualDir}> $cmd"
    appendConsoleLog(prompt, LogSeverity.COMMAND)

    viewModelScope.launch {
      val currentNet = NetworkBridge.getNetworkStatus(getApplication())
      _uiState.update { it.copy(networkStatus = currentNet) }
      val result = withContext(Dispatchers.IO) {
        consoleEngine.execute(
          rawInput = cmd,
          containerId = state.activeContainerId,
          containerName = container?.name ?: "Prefix Utama",
          windowsVersion = container?.windowsVersion ?: "Windows 11",
          graphicsBackend = container?.graphicsBackend ?: "DXVK",
          translator = container?.translator ?: "Box64 Dynarec",
          currentVirtualDir = state.consoleVirtualDir,
          deviceInfo = state.deviceInfo ?: DeviceInspector.inspect(getApplication()),
          networkStatus = currentNet,
          networkEnabled = container?.networkEnabled ?: true,
          networkMode = container?.networkMode ?: "NAT Virtual",
          dnsServers = container?.dnsServers ?: "8.8.8.8, 1.1.1.1",
          proxyUrl = container?.proxyUrl ?: ""
        )
      }
      if (result.shouldClear) {
        _uiState.update {
          it.copy(
            consoleLogs = emptyList(),
            consoleVirtualDir = result.newVirtualDir,
            consoleTitle = result.newTitle ?: it.consoleTitle,
            consoleColorCode = result.colorCode ?: it.consoleColorCode
          )
        }
      } else {
        _uiState.update { st ->
          val appended = result.outputLines.map { (line, sev) ->
            ConsoleEntry(logCounter.getAndIncrement(), line, sev)
          }
          st.copy(
            consoleVirtualDir = result.newVirtualDir,
            consoleTitle = result.newTitle ?: st.consoleTitle,
            consoleColorCode = result.colorCode ?: st.consoleColorCode,
            consoleLogs = (st.consoleLogs + appended).takeLast(250)
          )
        }
      }
      result.inspectTargetFile?.let { file ->
        inspectFile(file, switchToInspector = false)
      }
      refreshDriveC()
    }
  }

  fun clearConsoleLogs() {
    _uiState.update { it.copy(consoleLogs = emptyList()) }
  }

  private fun appendConsoleLog(text: String, severity: LogSeverity) {
    _uiState.update { state ->
      state.copy(
        consoleLogs = (state.consoleLogs + ConsoleEntry(logCounter.getAndIncrement(), text, severity)).takeLast(250)
      )
    }
  }
}
