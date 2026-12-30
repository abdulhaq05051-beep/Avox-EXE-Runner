package com.example.engine

import android.content.Context
import com.example.data.ContainerFileEntry
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

data class ExtractResult(
  val extractedCount: Int,
  val extractedBytes: Long,
  val foundExecutables: List<File>
)

class ContainerFsManager(private val context: Context) {

  private val containersRoot: File
    get() = File(context.filesDir, "containers").apply { mkdirs() }

  fun getContainerDir(containerId: String): File =
    File(containersRoot, sanitizeSegment(containerId))

  fun getDriveCDir(containerId: String): File =
    File(getContainerDir(containerId), "drive_c")

  fun ensurePrefixStructure(
    containerId: String,
    windowsVersion: String = "Windows 11",
    graphicsBackend: String = "Turnip + DXVK 2.4"
  ): File {
    val driveC = getDriveCDir(containerId)
    val subDirs = listOf(
      "Program Files",
      "Program Files (x86)",
      "Windows/System32",
      "Windows/SysWOW64",
      "Windows/Temp",
      "Users/Android/Desktop",
      "Users/Android/Documents",
      "Users/Android/Downloads",
      "Installers",
      "Temp"
    )
    subDirs.forEach { File(driveC, it).mkdirs() }

    val regFile = File(driveC, "Windows/system_reg.json")
    if (!regFile.exists()) {
      regFile.writeText(
        """
        {
          "HKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion": {
            "ProductName": "$windowsVersion",
            "CurrentBuild": "22631",
            "SystemRoot": "C:\\Windows"
          },
          "HKEY_CURRENT_USER\\Software\\AvoxEXERunner\\Prefix": {
            "GraphicsBackend": "$graphicsBackend",
            "VirtualDrive": "C:\\",
            "Architecture": "AMD64/WoW64"
          }
        }
        """.trimIndent()
      )
    }

    val sysDllManifest = File(driveC, "Windows/System32/winbox_dll_manifest.txt")
    if (!sysDllManifest.exists()) {
      sysDllManifest.writeText(
        """
        # Daftar metadata override DLL virtual pada kontainer ini
        kernel32.dll=builtin
        user32.dll=builtin
        gdi32.dll=builtin
        advapi32.dll=builtin
        ole32.dll=builtin
        shell32.dll=builtin
        d3d11.dll=native,builtin (DXVK)
        dxgi.dll=native,builtin (DXVK)
        vcruntime140.dll=perlu redistributable
        """.trimIndent()
      )
    }

    val readmeFile = File(driveC, "Users/Android/Desktop/Baca_Saya.txt")
    if (!readmeFile.exists()) {
      readmeFile.writeText(
        """
        Selamat datang di Drive C:\ virtual Avox EXE Runner!
        Lokasi instalasi default: C:\Program Files\
        Simpan installer atau arsip ZIP di: C:\Installers\ atau C:\Users\Android\Downloads\
        Gunakan tombol Ekstrak ZIP untuk membuka paket aplikasi langsung ke folder aktif.
        """.trimIndent()
      )
    }

    val winIni = File(driveC, "Windows/win.ini")
    if (!winIni.exists()) {
      winIni.writeText(
        """
        [windows]
        load=
        run=
        [AvoxEXERunner]
        Version=$windowsVersion
        Graphics=$graphicsBackend
        """.trimIndent()
      )
    }

    return driveC
  }

  fun deleteContainer(containerId: String): Boolean {
    val dir = getContainerDir(containerId)
    return if (dir.exists()) dir.deleteRecursively() else true
  }

  fun copyStreamToInstallDir(
    containerId: String,
    targetVirtualDir: String,
    appFolderName: String?,
    fileName: String,
    inputStream: InputStream
  ): File {
    val driveC = ensurePrefixStructure(containerId)
    val baseDir = resolveVirtualPath(driveC, targetVirtualDir) ?: File(driveC, "Program Files")
    val safeFileName = sanitizeFileName(fileName).ifBlank { "program.exe" }
    val finalDir = if (!appFolderName.isNullOrBlank()) {
      File(baseDir, sanitizeSegment(appFolderName)).apply { mkdirs() }
    } else {
      baseDir.apply { mkdirs() }
    }
    var targetFile = File(finalDir, safeFileName)
    if (targetFile.exists()) {
      val base = safeFileName.substringBeforeLast('.')
      val ext = safeFileName.substringAfterLast('.', "")
      targetFile = File(finalDir, if (ext.isNotEmpty()) "${base}_${System.currentTimeMillis() % 10000}.$ext" else "${base}_${System.currentTimeMillis() % 10000}")
    }
    targetFile.outputStream().buffered().use { out ->
      inputStream.copyTo(out)
    }
    return targetFile
  }

  fun extractZipToDirectory(
    containerId: String,
    targetVirtualDir: String,
    zipInputStream: InputStream
  ): ExtractResult {
    val driveC = ensurePrefixStructure(containerId)
    val destDir = resolveVirtualPath(driveC, targetVirtualDir) ?: File(driveC, "Program Files")
    destDir.mkdirs()
    val canonicalDest = destDir.canonicalFile

    var count = 0
    var totalBytes = 0L
    val foundExes = mutableListOf<File>()

    ZipInputStream(zipInputStream.buffered()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        val cleanedEntryName = entry.name.replace('\\', '/').trimStart('/')
        if (cleanedEntryName.isNotEmpty()) {
          val outFile = File(canonicalDest, cleanedEntryName).canonicalFile
          // Zip-Slip protection: ensure extracted file remains strictly inside destDir
          if (!outFile.path.startsWith(canonicalDest.path + File.separator) && outFile.path != canonicalDest.path) {
            zis.closeEntry()
            entry = zis.nextEntry
            continue
          }
          if (entry.isDirectory) {
            outFile.mkdirs()
          } else {
            outFile.parentFile?.mkdirs()
            val buf = ByteArray(8192)
            outFile.outputStream().buffered().use { out ->
              var read = zis.read(buf)
              while (read != -1) {
                out.write(buf, 0, read)
                totalBytes += read
                read = zis.read(buf)
              }
            }
            count++
            if (outFile.name.endsWith(".exe", ignoreCase = true)) {
              foundExes.add(outFile)
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }

    return ExtractResult(count, totalBytes, foundExes)
  }

  fun createSampleFile(
    containerId: String,
    targetVirtualDir: String,
    appTitle: String,
    fileName: String,
    is64Bit: Boolean = true,
    isGui: Boolean = true
  ): File {
    val driveC = ensurePrefixStructure(containerId)
    val baseDir = resolveVirtualPath(driveC, targetVirtualDir) ?: File(driveC, "Program Files")
    val appDir = File(baseDir, sanitizeSegment(appTitle)).apply { mkdirs() }
    val exeFile = File(appDir, sanitizeFileName(fileName))
    SamplePeFactory.writeSampleExecutable(exeFile, appTitle, is64Bit, isGui)

    val iniFile = File(appDir, "config.ini")
    if (!iniFile.exists()) {
      iniFile.writeText(
        """
        [Application]
        Name=$appTitle
        Executable=$fileName
        Architecture=${if (is64Bit) "x64" else "x86"}
        Subsystem=${if (isGui) "GUI" else "Console"}
        """.trimIndent()
      )
    }
    return exeFile
  }

  fun writeInstalledManifest(
    exeFile: File,
    containerId: String,
    appName: String,
    arch: String,
    sha256: String
  ) {
    val manifest = File(exeFile.parentFile ?: return, "winbox_pkg.json")
    manifest.writeText(
      """
      {
        "name": "$appName",
        "executable": "${exeFile.name}",
        "containerId": "$containerId",
        "architecture": "$arch",
        "sha256": "$sha256",
        "installedAt": ${System.currentTimeMillis()}
      }
      """.trimIndent()
    )
  }

  fun listDirectory(containerId: String, virtualPath: String): List<ContainerFileEntry> {
    val driveC = ensurePrefixStructure(containerId)
    val dir = resolveVirtualPath(driveC, virtualPath) ?: return emptyList()
    if (!dir.exists() || !dir.isDirectory) return emptyList()
    return (dir.listFiles() ?: emptyArray())
      .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
      .map { file ->
        ContainerFileEntry(
          name = file.name,
          absolutePath = file.absolutePath,
          relativeWindowsPath = toWindowsPath(driveC, file),
          isDirectory = file.isDirectory,
          sizeBytes = if (file.isDirectory) countDirectChildren(file).toLong() else file.length(),
          lastModifiedMs = file.lastModified()
        )
      }
  }

  private fun countDirectChildren(dir: File): Int = dir.listFiles()?.size ?: 0

  fun createFolder(containerId: String, parentVirtualPath: String, folderName: String): Boolean {
    val driveC = ensurePrefixStructure(containerId)
    val parent = resolveVirtualPath(driveC, parentVirtualPath) ?: return false
    val safeName = sanitizeSegment(folderName)
    if (safeName.isBlank()) return false
    return File(parent, safeName).mkdirs()
  }

  fun createTextFile(
    containerId: String,
    parentVirtualPath: String,
    fileName: String,
    content: String
  ): File? {
    val driveC = ensurePrefixStructure(containerId)
    val parent = resolveVirtualPath(driveC, parentVirtualPath) ?: return null
    val safeName = sanitizeFileName(fileName)
    if (safeName.isBlank()) return null
    val target = File(parent, safeName)
    target.writeText(content)
    return target
  }

  fun renameEntry(containerId: String, absolutePath: String, newName: String): File? {
    val driveC = ensurePrefixStructure(containerId)
    val src = File(absolutePath).canonicalFile
    val root = driveC.canonicalFile
    if (!src.exists() || !src.path.startsWith(root.path + File.separator)) return null
    val safeName = sanitizeFileName(newName)
    if (safeName.isBlank()) return null
    val dst = File(src.parentFile, safeName).canonicalFile
    if (dst.exists()) return null
    return if (src.renameTo(dst)) dst else null
  }

  fun copyOrMoveEntry(
    containerId: String,
    sourceAbsolutePath: String,
    targetVirtualDir: String,
    move: Boolean
  ): File? {
    val driveC = ensurePrefixStructure(containerId)
    val root = driveC.canonicalFile
    val src = File(sourceAbsolutePath).canonicalFile
    val destDir = resolveVirtualPath(driveC, targetVirtualDir)?.canonicalFile ?: return null
    if (!src.exists() || !src.path.startsWith(root.path + File.separator)) return null
    if (src.isDirectory && (destDir.path == src.path || destDir.path.startsWith(src.path + File.separator))) {
      return null // Prevent copying folder into itself
    }
    var dst = File(destDir, src.name)
    if (dst.canonicalFile == src) {
      if (move) return dst
      val base = src.nameWithoutExtension
      val ext = src.extension
      dst = File(destDir, if (ext.isNotEmpty() && !src.isDirectory) "${base}_copy.$ext" else "${src.name}_copy")
    }
    return try {
      if (src.isDirectory) {
        src.copyRecursively(dst, overwrite = true)
        if (move) src.deleteRecursively()
      } else {
        src.copyTo(dst, overwrite = true)
        if (move) src.delete()
      }
      dst
    } catch (_: Exception) {
      null
    }
  }

  fun deleteEntry(containerId: String, absolutePath: String): Boolean {
    val driveC = ensurePrefixStructure(containerId)
    val target = File(absolutePath).canonicalFile
    val root = driveC.canonicalFile
    if (!target.exists() || !target.path.startsWith(root.path + File.separator)) return false
    return if (target.isDirectory) target.deleteRecursively() else target.delete()
  }

  fun readTextPreview(containerId: String, absolutePath: String, maxChars: Int = 6000): String? {
    val driveC = ensurePrefixStructure(containerId)
    val target = File(absolutePath).canonicalFile
    val root = driveC.canonicalFile
    if (!target.exists() || target.isDirectory || !target.path.startsWith(root.path + File.separator)) {
      return null
    }
    return target.inputStream().bufferedReader(Charsets.UTF_8).use { reader ->
      val buf = CharArray(maxChars)
      val read = reader.read(buf)
      if (read <= 0) "(File kosong)" else String(buf, 0, read)
    }
  }

  fun calculateDirectorySize(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
  }

  fun resolveVirtualPath(driveC: File, virtualPath: String): File? {
    val cleaned = virtualPath
      .replace("C:\\", "", ignoreCase = true)
      .replace("C:/", "", ignoreCase = true)
      .replace('\\', '/')
      .trim('/')
    val candidate = if (cleaned.isEmpty()) driveC else File(driveC, cleaned)
    val canonicalRoot = driveC.canonicalFile
    val canonicalTarget = candidate.canonicalFile
    return if (canonicalTarget.path == canonicalRoot.path ||
      canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)
    ) {
      canonicalTarget
    } else {
      null
    }
  }

  fun toWindowsPath(driveC: File, target: File): String {
    val root = driveC.canonicalPath
    val abs = target.canonicalPath
    if (abs == root) return "C:\\"
    val rel = abs.removePrefix(root).trimStart(File.separatorChar).replace('/', '\\')
    return "C:\\$rel"
  }

  companion object {
    fun parentWindowsPath(virtualPath: String): String {
      val normalized = virtualPath.replace('/', '\\').trimEnd('\\')
      if (normalized.equals("C:", ignoreCase = true) || normalized.equals("C:\\", ignoreCase = true)) {
        return "C:\\"
      }
      val idx = normalized.lastIndexOf('\\')
      return if (idx <= 2) "C:\\" else normalized.substring(0, idx)
    }

    fun sanitizeSegment(raw: String): String =
      raw.trim().replace(Regex("""[\\/:*?"<>|]+"""), "_").take(60)

    fun sanitizeFileName(raw: String): String =
      raw.trim().replace(Regex("""[\\/:*?"<>|]+"""), "_").take(100)

    fun formatBytes(bytes: Long): String {
      return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
      }
    }
  }
}
