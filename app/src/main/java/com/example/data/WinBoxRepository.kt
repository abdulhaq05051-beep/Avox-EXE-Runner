package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.engine.ContainerFsManager
import com.example.engine.ExtractResult
import com.example.engine.NetworkBridge
import com.example.engine.PeParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class WinBoxRepository(
  private val context: Context,
  private val database: AppDatabase,
  val fsManager: ContainerFsManager
) {
  val containers: Flow<List<WinContainerEntity>> = database.containerDao().observeAll()
  val installedExes: Flow<List<InstalledExeEntity>> = database.installedExeDao().observeAll()

  suspend fun ensureDefaultContainer(): WinContainerEntity = withContext(Dispatchers.IO) {
    val netStatus = NetworkBridge.getNetworkStatus(context)
    val existing = database.containerDao().getAllOnce()
    if (existing.isNotEmpty()) {
      existing.forEach {
        val driveC = fsManager.ensurePrefixStructure(it.id, it.windowsVersion, it.graphicsBackend)
        NetworkBridge.writeContainerNetworkConfig(driveC, it.networkEnabled, it.networkMode, it.dnsServers, it.proxyUrl, netStatus)
      }
      return@withContext existing.first()
    }
    val defaultContainer = WinContainerEntity(
      id = "prefix_default",
      name = "Prefix Utama (Win11)",
      windowsVersion = "Windows 11",
      graphicsBackend = "Turnip + DXVK 2.4",
      translator = "Box64 Dynarec",
      resolution = "1280×720",
      audioDriver = "PulseAudio",
      networkEnabled = true,
      networkMode = "NAT Virtual",
      dnsServers = "8.8.8.8, 1.1.1.1"
    )
    val driveC = fsManager.ensurePrefixStructure(
      defaultContainer.id,
      defaultContainer.windowsVersion,
      defaultContainer.graphicsBackend
    )
    NetworkBridge.writeContainerNetworkConfig(
      driveC,
      defaultContainer.networkEnabled,
      defaultContainer.networkMode,
      defaultContainer.dnsServers,
      defaultContainer.proxyUrl,
      netStatus
    )
    database.containerDao().upsert(defaultContainer)
    defaultContainer
  }

  suspend fun createContainer(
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
  ): WinContainerEntity = withContext(Dispatchers.IO) {
    val id = "prefix_${UUID.randomUUID().toString().take(8)}"
    val entity = WinContainerEntity(
      id = id,
      name = name.trim().ifBlank { "Prefix Baru" },
      windowsVersion = windowsVersion,
      graphicsBackend = graphicsBackend,
      translator = translator,
      resolution = resolution,
      audioDriver = audioDriver,
      networkEnabled = networkEnabled,
      networkMode = networkMode,
      dnsServers = dnsServers,
      proxyUrl = proxyUrl
    )
    val driveC = fsManager.ensurePrefixStructure(id, windowsVersion, graphicsBackend)
    NetworkBridge.writeContainerNetworkConfig(
      driveC, networkEnabled, networkMode, dnsServers, proxyUrl, NetworkBridge.getNetworkStatus(context)
    )
    database.containerDao().upsert(entity)
    entity
  }

  suspend fun updateContainer(container: WinContainerEntity) = withContext(Dispatchers.IO) {
    val driveC = fsManager.ensurePrefixStructure(container.id, container.windowsVersion, container.graphicsBackend)
    NetworkBridge.writeContainerNetworkConfig(
      driveC, container.networkEnabled, container.networkMode, container.dnsServers, container.proxyUrl, NetworkBridge.getNetworkStatus(context)
    )
    database.containerDao().upsert(container)
  }

  suspend fun downloadFileToVirtualDir(
    url: String,
    containerId: String,
    targetVirtualDir: String
  ): Result<File> = withContext(Dispatchers.IO) {
    val driveC = fsManager.ensurePrefixStructure(containerId)
    val destDir = fsManager.resolveVirtualPath(driveC, targetVirtualDir) ?: File(driveC, "Users/Android/Downloads")
    NetworkBridge.downloadFile(url, destDir)
  }

  suspend fun deleteContainer(containerId: String) = withContext(Dispatchers.IO) {
    database.installedExeDao().deleteByContainer(containerId)
    database.containerDao().deleteById(containerId)
    fsManager.deleteContainer(containerId)
  }

  suspend fun installExeFromUri(
    uri: Uri,
    containerId: String,
    targetVirtualDir: String = "C:\\Program Files",
    createAppSubfolder: Boolean = true
  ): Pair<InstalledExeEntity, PeReport>? = withContext(Dispatchers.IO) {
    val fileName = resolveDisplayName(uri) ?: "aplikasi.exe"
    val appTitle = fileName.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "Aplikasi Windows" }
    val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
    val copiedFile = stream.use {
      fsManager.copyStreamToInstallDir(
        containerId = containerId,
        targetVirtualDir = targetVirtualDir,
        appFolderName = if (createAppSubfolder) appTitle else null,
        fileName = fileName,
        inputStream = it
      )
    }
    registerExistingExe(copiedFile, containerId, appTitle)
  }

  suspend fun importAnyFileToVirtualDir(
    uri: Uri,
    containerId: String,
    targetVirtualDir: String
  ): File? = withContext(Dispatchers.IO) {
    val fileName = resolveDisplayName(uri) ?: "file_impor"
    val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
    stream.use {
      fsManager.copyStreamToInstallDir(
        containerId = containerId,
        targetVirtualDir = targetVirtualDir,
        appFolderName = null,
        fileName = fileName,
        inputStream = it
      )
    }
  }

  suspend fun extractZipToVirtualDir(
    uri: Uri,
    containerId: String,
    targetVirtualDir: String
  ): ExtractResult? = withContext(Dispatchers.IO) {
    val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
    val result = stream.use {
      fsManager.extractZipToDirectory(containerId, targetVirtualDir, it)
    }
    // Auto-register any extracted .exe files into the library
    result.foundExecutables.forEach { exe ->
      val title = exe.nameWithoutExtension.replace('_', ' ').trim().ifBlank { exe.name }
      registerExistingExe(exe, containerId, title)
    }
    result
  }

  suspend fun createSampleExe(
    containerId: String,
    targetVirtualDir: String = "C:\\Program Files",
    appTitle: String = "WinBoxDiag",
    is64Bit: Boolean = true,
    isGui: Boolean = true
  ): Pair<InstalledExeEntity, PeReport> = withContext(Dispatchers.IO) {
    val fileName = "${ContainerFsManager.sanitizeSegment(appTitle).replace(' ', '_')}.exe"
    val exeFile = fsManager.createSampleFile(
      containerId = containerId,
      targetVirtualDir = targetVirtualDir,
      appTitle = appTitle,
      fileName = fileName,
      is64Bit = is64Bit,
      isGui = isGui
    )
    registerExistingExe(exeFile, containerId, appTitle)
  }

  suspend fun registerExistingExe(
    exeFile: File,
    containerId: String,
    displayName: String = exeFile.nameWithoutExtension
  ): Pair<InstalledExeEntity, PeReport> = withContext(Dispatchers.IO) {
    val driveC = fsManager.ensurePrefixStructure(containerId)
    val report = PeParser.parse(exeFile, exeFile.name)
    fsManager.writeInstalledManifest(exeFile, containerId, displayName, report.architecture, report.sha256)

    val existing = database.installedExeDao().findByPath(exeFile.absolutePath)
    val entity = InstalledExeEntity(
      id = existing?.id ?: UUID.randomUUID().toString(),
      containerId = containerId,
      displayName = displayName,
      fileName = exeFile.name,
      absolutePath = exeFile.absolutePath,
      virtualWindowsPath = fsManager.toWindowsPath(driveC, exeFile),
      architecture = report.architecture,
      peFormat = report.peFormat,
      subsystem = report.subsystem,
      fileSizeBytes = report.fileSize,
      sha256 = report.sha256,
      compatibilityScore = report.compatibilityScore,
      installerType = report.installerType,
      installedAtMs = existing?.installedAtMs ?: System.currentTimeMillis()
    )
    database.installedExeDao().upsert(entity)
    entity to report
  }

  suspend fun markExeOpened(id: String) = withContext(Dispatchers.IO) {
    database.installedExeDao().updateLastOpened(id, System.currentTimeMillis())
  }

  suspend fun uninstallExe(exe: InstalledExeEntity, deleteFolder: Boolean = false) = withContext(Dispatchers.IO) {
    val file = File(exe.absolutePath)
    if (file.exists()) {
      if (deleteFolder) {
        val parent = file.parentFile
        val driveC = fsManager.getDriveCDir(exe.containerId)
        val safeParentNames = setOf("Program Files", "Program Files (x86)", "Installers", "Downloads", "Desktop", "Temp", "drive_c")
        if (parent != null && parent.canonicalPath.startsWith(driveC.canonicalPath + File.separator) && parent.name !in safeParentNames) {
          parent.deleteRecursively()
        } else {
          file.delete()
        }
      } else {
        file.delete()
      }
    }
    database.installedExeDao().deleteById(exe.id)
  }

  suspend fun parseFile(file: File): PeReport = withContext(Dispatchers.IO) {
    PeParser.parse(file, file.name)
  }

  suspend fun readHex(file: File, offset: Long, length: Int = 256): List<HexLine> = withContext(Dispatchers.IO) {
    PeParser.readHexChunk(file, offset, length)
  }

  fun resolveDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) cursor.getString(idx) else null
        } else null
      }
    } catch (_: Exception) {
      null
    } ?: uri.lastPathSegment?.substringAfterLast('/')
  }
}
