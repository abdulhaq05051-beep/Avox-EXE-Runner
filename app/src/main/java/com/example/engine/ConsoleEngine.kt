package com.example.engine

import com.example.data.DeviceInfo
import com.example.data.LogSeverity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ConsoleCommandResult(
  val outputLines: List<Pair<String, LogSeverity>>,
  val newVirtualDir: String,
  val shouldClear: Boolean = false,
  val inspectTargetFile: File? = null,
  val newTitle: String? = null,
  val colorCode: String? = null
)

class ConsoleEngine(private val fsManager: ContainerFsManager) {

  fun execute(
    rawInput: String,
    containerId: String,
    containerName: String,
    windowsVersion: String,
    graphicsBackend: String,
    translator: String,
    currentVirtualDir: String,
    deviceInfo: DeviceInfo,
    networkStatus: NetworkStatus? = null,
    networkEnabled: Boolean = true,
    networkMode: String = "NAT Virtual",
    dnsServers: String = "8.8.8.8, 1.1.1.1",
    proxyUrl: String = ""
  ): ConsoleCommandResult {
    val input = rawInput.trim()
    if (input.isEmpty()) {
      return ConsoleCommandResult(emptyList(), currentVirtualDir)
    }

    val driveC = fsManager.ensurePrefixStructure(containerId, windowsVersion, graphicsBackend)
    val activeDir = fsManager.resolveVirtualPath(driveC, currentVirtualDir) ?: driveC

    // Support classic Windows CMD syntax with no space: cd\ or cd..
    val normalizedInput = when {
      input.equals("cd\\", ignoreCase = true) || input.equals("cd/", ignoreCase = true) -> "cd \\"
      input.equals("cd..", ignoreCase = true) -> "cd .."
      else -> input
    }
    val parts = normalizedInput.split(Regex("\\s+"), limit = 2)
    val cmd = parts[0].lowercase(Locale.ROOT)
    val arg = parts.getOrNull(1)?.trim() ?: ""

    return when (cmd) {
      "clear", "cls" -> ConsoleCommandResult(emptyList(), currentVirtualDir, shouldClear = true)

      "title" -> ConsoleCommandResult(
        outputLines = emptyList(),
        newVirtualDir = currentVirtualDir,
        newTitle = arg.ifBlank { "Administrator: C:\\Windows\\System32\\cmd.exe" }
      )

      "color" -> {
        val code = arg.lowercase(Locale.ROOT).take(2)
        if (code.length == 2 && code.all { it in "0123456789abcdef" }) {
          ConsoleCommandResult(emptyList(), currentVirtualDir, colorCode = code)
        } else if (code.isEmpty()) {
          ConsoleCommandResult(emptyList(), currentVirtualDir, colorCode = "07")
        } else {
          ConsoleCommandResult(
            outputLines = listOf(
              "Sets the default console foreground and background colors." to LogSeverity.INFO,
              "COLOR [attr]  Contoh: color 0a (Hijau), color 0b (Cyan), color 0e (Kuning), color 1f (Biru), color 07 (Default)" to LogSeverity.WARNING
            ),
            newVirtualDir = currentVirtualDir
          )
        }
      }

      "vol" -> ConsoleCommandResult(
        outputLines = listOf(
          " Volume in drive C is $containerName" to LogSeverity.INFO,
          " Volume Serial Number is AV0X-2026" to LogSeverity.INFO
        ),
        newVirtualDir = currentVirtualDir
      )

      "date" -> {
        val df = SimpleDateFormat("EEE dd/MM/yyyy", Locale.US)
        ConsoleCommandResult(
          outputLines = listOf("The current date is: ${df.format(Date())}" to LogSeverity.INFO),
          newVirtualDir = currentVirtualDir
        )
      }

      "time" -> {
        val tf = SimpleDateFormat("HH:mm:ss.SS", Locale.US)
        ConsoleCommandResult(
          outputLines = listOf("The current time is: ${tf.format(Date())}" to LogSeverity.INFO),
          newVirtualDir = currentVirtualDir
        )
      }

      "hostname" -> ConsoleCommandResult(
        outputLines = listOf(deviceInfo.model.replace(' ', '-').uppercase(Locale.ROOT).take(20) to LogSeverity.INFO),
        newVirtualDir = currentVirtualDir
      )

      "tasklist" -> ConsoleCommandResult(
        outputLines = listOf(
          "Image Name                     PID Session Name        Mem Usage" to LogSeverity.INFO,
          "========================= ======== ================ ============" to LogSeverity.INFO,
          "System Idle Process              0 Console                 24 K" to LogSeverity.INFO,
          "cmd.exe                       1044 Console              4.280 K" to LogSeverity.INFO,
          "avox_bridge.exe               1280 Console             18.420 K" to LogSeverity.INFO,
          "explorer.exe                  1520 Console             26.110 K" to LogSeverity.INFO
        ),
        newVirtualDir = currentVirtualDir
      )

      "tree" -> {
        val lines = mutableListOf<Pair<String, LogSeverity>>()
        lines += "Folder PATH listing for volume $containerName" to LogSeverity.INFO
        lines += fsManager.toWindowsPath(driveC, activeDir) to LogSeverity.INFO
        buildTree(activeDir, "", 0, 2, lines)
        ConsoleCommandResult(lines, currentVirtualDir)
      }

      "ren", "rename" -> {
        val args = arg.split(Regex("\\s+"), limit = 2)
        if (args.size < 2) {
          ConsoleCommandResult(listOf("The syntax of the command is incorrect. Gunakan: REN [nama_lama] [nama_baru]" to LogSeverity.WARNING), currentVirtualDir)
        } else {
          val src = resolveRelativeOrVirtual(driveC, activeDir, args[0])
          if (src == null || !src.exists()) {
            ConsoleCommandResult(listOf("The system cannot find the file specified." to LogSeverity.ERROR), currentVirtualDir)
          } else {
            val res = fsManager.renameEntry(containerId, src.absolutePath, args[1])
            ConsoleCommandResult(
              listOf((if (res != null) "Renamed to ${res.name}" else "A duplicate file name exists, or the file cannot be found.") to if (res != null) LogSeverity.SUCCESS else LogSeverity.ERROR),
              currentVirtualDir
            )
          }
        }
      }

      "copy" -> {
        val args = arg.split(Regex("\\s+"), limit = 2)
        if (args.size < 2) {
          ConsoleCommandResult(listOf("The syntax of the command is incorrect. Gunakan: COPY [sumber] [tujuan]" to LogSeverity.WARNING), currentVirtualDir)
        } else {
          val src = resolveRelativeOrVirtual(driveC, activeDir, args[0])
          if (src == null || !src.exists()) {
            ConsoleCommandResult(listOf("The system cannot find the file specified." to LogSeverity.ERROR), currentVirtualDir)
          } else {
            val dest = fsManager.copyOrMoveEntry(containerId, src.absolutePath, args[1], move = false)
            ConsoleCommandResult(
              listOf((if (dest != null) "        1 file(s) copied." else "Cannot copy file to target directory.") to if (dest != null) LogSeverity.SUCCESS else LogSeverity.ERROR),
              currentVirtualDir
            )
          }
        }
      }

      "help", "?" -> ConsoleCommandResult(
        outputLines = listOf(
          "For more information on a specific command, use Drive C:\\:" to LogSeverity.INFO,
          "CD             Displays or changes the current directory (cd\\, cd..)." to LogSeverity.INFO,
          "CLS            Clears the screen." to LogSeverity.INFO,
          "COLOR          Sets console colors (color 0a, 0b, 0e, 1f, 07)." to LogSeverity.INFO,
          "COPY           Copies a file to another Drive C:\\ location." to LogSeverity.INFO,
          "DATE / TIME    Displays the current date or time." to LogSeverity.INFO,
          "DEL / RM       Deletes one or more files/folders." to LogSeverity.INFO,
          "DIR            Displays a list of files and subdirectories." to LogSeverity.INFO,
          "ECHO           Displays messages." to LogSeverity.INFO,
          "IPCONFIG       Displays virtual adapter & Android IP configuration." to LogSeverity.INFO,
          "MD / MKDIR     Creates a directory." to LogSeverity.INFO,
          "NETSTAT        Displays container network bridge configuration." to LogSeverity.INFO,
          "PEINFO         Analyzes Windows PE/COFF header & DLL imports." to LogSeverity.INFO,
          "PING           Tests real TCP/DNS reachability & latency." to LogSeverity.INFO,
          "CURL           Real HTTP GET probe to an internet URL." to LogSeverity.INFO,
          "REG QUERY      Reads container virtual registry." to LogSeverity.INFO,
          "REN            Renames a file or folder." to LogSeverity.INFO,
          "SHA256         Computes SHA-256 hash of a file." to LogSeverity.INFO,
          "SYSTEMINFO     Displays Android host & prefix configuration." to LogSeverity.INFO,
          "TASKLIST       Displays active virtual environment processes." to LogSeverity.INFO,
          "TITLE          Sets the window title for the CMD prompt." to LogSeverity.INFO,
          "TREE           Graphically displays directory structure." to LogSeverity.INFO,
          "TYPE           Displays the contents of a text file." to LogSeverity.INFO,
          "VER / VOL      Displays Windows prefix version and volume label." to LogSeverity.INFO
        ),
        newVirtualDir = currentVirtualDir
      )

      "ver" -> ConsoleCommandResult(
        outputLines = listOf(
          "" to LogSeverity.INFO,
          "Microsoft Windows [Version 10.0.22631.4317]" to LogSeverity.INFO,
          "Avox EXE Runner Prefix ($windowsVersion · $translator · $graphicsBackend)" to LogSeverity.SUCCESS
        ),
        newVirtualDir = currentVirtualDir
      )

      "pwd" -> ConsoleCommandResult(
        outputLines = listOf(fsManager.toWindowsPath(driveC, activeDir) to LogSeverity.INFO),
        newVirtualDir = currentVirtualDir
      )

      "whoami" -> ConsoleCommandResult(
        outputLines = listOf("avox-pc\\android" to LogSeverity.INFO),
        newVirtualDir = currentVirtualDir
      )

      "echo" -> ConsoleCommandResult(
        outputLines = listOf(arg to LogSeverity.INFO),
        newVirtualDir = currentVirtualDir
      )

      "env", "set" -> ConsoleCommandResult(
        outputLines = listOf(
          "COMPUTERNAME=${deviceInfo.model.replace(' ', '-').uppercase(Locale.ROOT).take(16)}" to LogSeverity.INFO,
          "COMSPEC=C:\\Windows\\System32\\cmd.exe" to LogSeverity.INFO,
          "HOMEDRIVE=C:" to LogSeverity.INFO,
          "HOMEPATH=\\Users\\Android" to LogSeverity.INFO,
          "OS=Windows_NT" to LogSeverity.INFO,
          "PATH=C:\\Windows\\System32;C:\\Windows;C:\\Program Files" to LogSeverity.INFO,
          "PROGRAMFILES=C:\\Program Files" to LogSeverity.INFO,
          "SYSTEMROOT=C:\\Windows" to LogSeverity.INFO,
          "TEMP=C:\\Temp" to LogSeverity.INFO,
          "USERNAME=Android" to LogSeverity.INFO,
          "WINBOX_TRANSLATOR=$translator" to LogSeverity.INFO,
          "WINBOX_GRAPHICS=$graphicsBackend" to LogSeverity.INFO
        ),
        newVirtualDir = currentVirtualDir
      )

      "systeminfo" -> ConsoleCommandResult(
        outputLines = listOf(
          "Host Name:                 ${deviceInfo.model}" to LogSeverity.INFO,
          "OS Name:                   Microsoft $windowsVersion (Virtual Prefix)" to LogSeverity.INFO,
          "OS Version:                10.0.22631 N/A Build 22631" to LogSeverity.INFO,
          "Host Platform:             Android ${deviceInfo.androidVersion} (API ${deviceInfo.apiLevel})" to LogSeverity.INFO,
          "System Type:               ${deviceInfo.allAbis.joinToString(", ")}" to LogSeverity.INFO,
          "Total Physical Memory:     ${deviceInfo.totalRamMb} MB" to LogSeverity.INFO,
          "Available Physical Memory: ${deviceInfo.availableRamMb} MB" to LogSeverity.INFO,
          "Free Disk Space (C:):      ${deviceInfo.freeStorageMb} MB / ${deviceInfo.totalStorageMb} MB" to LogSeverity.INFO,
          "Prefix Container:          $containerName (Tanpa ROM/ISO)" to LogSeverity.SUCCESS,
          "External Runtime:          ${deviceInfo.externalRuntimes.filter { it.isInstalled }.joinToString { it.displayName }.ifBlank { "None detected" }}" to LogSeverity.WARNING
        ),
        newVirtualDir = currentVirtualDir
      )

      "dir", "ls" -> {
        val entries = (activeDir.listFiles() ?: emptyArray())
          .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
        val df = SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.US)
        val lines = mutableListOf<Pair<String, LogSeverity>>()
        lines += " Volume in drive C is $containerName" to LogSeverity.INFO
        lines += " Volume Serial Number is AV0X-2026" to LogSeverity.INFO
        lines += "" to LogSeverity.INFO
        lines += " Directory of ${fsManager.toWindowsPath(driveC, activeDir)}" to LogSeverity.INFO
        lines += "" to LogSeverity.INFO
        if (entries.isEmpty()) {
          lines += "File Not Found" to LogSeverity.WARNING
        } else {
          var totalFileBytes = 0L
          entries.forEach { f ->
            val date = df.format(Date(f.lastModified()))
            val kind = if (f.isDirectory) "<DIR>          " else {
              totalFileBytes += f.length()
              String.format(Locale.US, "%,14d ", f.length())
            }
            lines += "$date    $kind ${f.name}" to (if (f.name.endsWith(".exe", true)) LogSeverity.SUCCESS else LogSeverity.INFO)
          }
          val fileCount = entries.count { !it.isDirectory }
          val dirCount = entries.count { it.isDirectory }
          lines += String.format(Locale.US, "%16d File(s) %,14d bytes", fileCount, totalFileBytes) to LogSeverity.INFO
          lines += String.format(Locale.US, "%16d Dir(s)  %,14d MB free", dirCount, deviceInfo.freeStorageMb) to LogSeverity.INFO
        }
        ConsoleCommandResult(lines, currentVirtualDir)
      }

      "cd" -> {
        if (arg.isEmpty()) {
          return ConsoleCommandResult(
            listOf(fsManager.toWindowsPath(driveC, activeDir) to LogSeverity.INFO),
            currentVirtualDir
          )
        }
        val target = when {
          arg == "\\" || arg.equals("C:\\", true) || arg.equals("C:", true) -> driveC
          arg == ".." -> {
            val parent = activeDir.parentFile ?: driveC
            if (parent.canonicalPath.startsWith(driveC.canonicalPath)) parent else driveC
          }
          arg.startsWith("C:\\", true) || arg.startsWith("C:/", true) -> fsManager.resolveVirtualPath(driveC, arg)
          else -> {
            val cleaned = arg.replace('\\', '/').trim('/')
            val candidate = File(activeDir, cleaned).canonicalFile
            if (candidate.path == driveC.canonicalPath ||
              candidate.path.startsWith(driveC.canonicalPath + File.separator)
            ) candidate else null
          }
        }
        if (target == null || !target.exists() || !target.isDirectory) {
          ConsoleCommandResult(
            listOf("The system cannot find the path specified." to LogSeverity.ERROR),
            currentVirtualDir
          )
        } else {
          ConsoleCommandResult(emptyList(), fsManager.toWindowsPath(driveC, target))
        }
      }

      "mkdir", "md" -> {
        if (arg.isEmpty()) {
          ConsoleCommandResult(listOf("The syntax of the command is incorrect." to LogSeverity.WARNING), currentVirtualDir)
        } else {
          val ok = fsManager.createFolder(containerId, currentVirtualDir, arg)
          if (ok) {
            ConsoleCommandResult(emptyList(), currentVirtualDir)
          } else {
            ConsoleCommandResult(listOf("A subdirectory or file $arg already exists." to LogSeverity.ERROR), currentVirtualDir)
          }
        }
      }

      "type", "cat" -> {
        if (arg.isEmpty()) {
          return ConsoleCommandResult(listOf("The syntax of the command is incorrect." to LogSeverity.WARNING), currentVirtualDir)
        }
        val target = resolveRelativeOrVirtual(driveC, activeDir, arg)
        if (target == null || !target.exists() || target.isDirectory) {
          ConsoleCommandResult(listOf("The system cannot find the file specified." to LogSeverity.ERROR), currentVirtualDir)
        } else {
          val text = fsManager.readTextPreview(containerId, target.absolutePath, 2400) ?: ""
          ConsoleCommandResult(
            text.lines().take(60).map { it to LogSeverity.INFO },
            currentVirtualDir
          )
        }
      }

      "del", "rm", "rd", "rmdir" -> {
        if (arg.isEmpty()) {
          return ConsoleCommandResult(listOf("The syntax of the command is incorrect." to LogSeverity.WARNING), currentVirtualDir)
        }
        val target = resolveRelativeOrVirtual(driveC, activeDir, arg)
        if (target == null || !target.exists()) {
          ConsoleCommandResult(listOf("Could Not Find $arg" to LogSeverity.ERROR), currentVirtualDir)
        } else if (target.canonicalPath == driveC.canonicalPath) {
          ConsoleCommandResult(listOf("Access is denied." to LogSeverity.ERROR), currentVirtualDir)
        } else {
          val ok = fsManager.deleteEntry(containerId, target.absolutePath)
          ConsoleCommandResult(
            if (ok) emptyList() else listOf("Access is denied." to LogSeverity.ERROR),
            currentVirtualDir
          )
        }
      }

      "reg" -> {
        val regFile = File(driveC, "Windows/system_reg.json")
        val content = if (regFile.exists()) regFile.readText() else "{}"
        ConsoleCommandResult(
          buildList {
            add("Membaca C:\\Windows\\system_reg.json..." to LogSeverity.SUCCESS)
            content.lines().forEach { add(it to LogSeverity.INFO) }
          },
          currentVirtualDir
        )
      }

      "sha256" -> {
        if (arg.isEmpty()) {
          return ConsoleCommandResult(listOf("Gunakan: sha256 <nama_file>" to LogSeverity.WARNING), currentVirtualDir)
        }
        val target = resolveRelativeOrVirtual(driveC, activeDir, arg)
        if (target == null || !target.exists() || target.isDirectory) {
          ConsoleCommandResult(listOf("File tidak ditemukan: $arg" to LogSeverity.ERROR), currentVirtualDir)
        } else {
          val hash = PeParser.computeSha256(target)
          ConsoleCommandResult(
            listOf(
              "File   : ${target.name}" to LogSeverity.INFO,
              "SHA256 : $hash" to LogSeverity.SUCCESS
            ),
            currentVirtualDir
          )
        }
      }

      "peinfo", "run" -> {
        if (arg.isEmpty()) {
          return ConsoleCommandResult(listOf("Gunakan: $cmd <nama_file.exe>" to LogSeverity.WARNING), currentVirtualDir)
        }
        val target = resolveRelativeOrVirtual(driveC, activeDir, arg)
        if (target == null || !target.exists() || target.isDirectory) {
          ConsoleCommandResult(listOf("Executable tidak ditemukan: $arg" to LogSeverity.ERROR), currentVirtualDir)
        } else {
          val report = PeParser.parse(target, target.name)
          ConsoleCommandResult(
            outputLines = buildList {
              add("=== Analisis PE: ${report.fileName} ===" to LogSeverity.SUCCESS)
              add("Format      : ${report.peFormat} | Arch: ${report.architecture}" to LogSeverity.INFO)
              add("Subsistem   : ${report.subsystem}" to LogSeverity.INFO)
              add("Seksi       : ${report.numberOfSections} | Entropi rata-rata: ${String.format(Locale.US, "%.2f", report.averageEntropy)}" to LogSeverity.INFO)
              add("DLL terdeteksi: ${report.detectedDlls.take(8).joinToString(", ").ifBlank { "-" }}" to LogSeverity.INFO)
              add("Skor Kompat.: ${report.compatibilityScore}/100" to LogSeverity.SUCCESS)
              if (cmd == "run") {
                add("Mode Aman   : Biner x86/x64 tidak dijalankan native di ARM64." to LogSeverity.WARNING)
                add("Gunakan tombol 'Buka di Wine/Eksternal' atau Inspektor untuk detail." to LogSeverity.INFO)
              }
            },
            newVirtualDir = currentVirtualDir,
            inspectTargetFile = target
          )
        }
      }

      "ipconfig" -> {
        val online = networkStatus?.isOnline == true
        val modeActive = networkEnabled && !networkMode.contains("Offline", true)
        ConsoleCommandResult(
          outputLines = listOf(
            "Konfigurasi IP Virtual Avox EXE Runner:" to LogSeverity.SUCCESS,
            "  Adapter       : Avox Virtual Ethernet (Bridge)" to LogSeverity.INFO,
            "  Status Bridge : ${if (modeActive) "AKTIF ($networkMode)" else "NONAKTIF (Offline Terisolasi)"}" to if (modeActive) LogSeverity.SUCCESS else LogSeverity.WARNING,
            "  Koneksi Host  : ${if (online) "${networkStatus?.transportLabel} (Online)" else "Offline"}" to if (online) LogSeverity.SUCCESS else LogSeverity.ERROR,
            "  IPv4 Address  : ${networkStatus?.localIp ?: "127.0.0.1"}" to LogSeverity.INFO,
            "  DNS Server    : ${dnsServers.ifBlank { networkStatus?.dnsServers ?: "8.8.8.8" }}" to LogSeverity.INFO,
            "  HTTP Proxy    : ${proxyUrl.ifBlank { "(Langsung / Direct)" }}" to LogSeverity.INFO
          ),
          newVirtualDir = currentVirtualDir
        )
      }

      "netstat" -> ConsoleCommandResult(
        outputLines = listOf(
          "Bridge Jaringan Kontainer ($containerName):" to LogSeverity.SUCCESS,
          "  MODE          : $networkMode (${if (networkEnabled) "Enabled" else "Disabled"})" to LogSeverity.INFO,
          "  CONFIG FILE   : C:\\Windows\\winbox_network.json" to LogSeverity.INFO,
          "  HOSTS FILE    : C:\\Windows\\System32\\drivers\\etc\\hosts" to LogSeverity.INFO,
          "  DNS           : $dnsServers" to LogSeverity.INFO,
          "  PROXY         : ${proxyUrl.ifBlank { "Tidak diatur" }}" to LogSeverity.INFO
        ),
        newVirtualDir = currentVirtualDir
      )

      "ping" -> {
        if (!networkEnabled || networkMode.contains("Offline", true)) {
          return ConsoleCommandResult(
            listOf("Akses jaringan kontainer dinonaktifkan (mode Isolasi Offline)." to LogSeverity.WARNING),
            currentVirtualDir
          )
        }
        val targetHost = arg.ifBlank { "1.1.1.1" }
        val result = NetworkBridge.pingHost(targetHost)
        ConsoleCommandResult(
          outputLines = listOf(
            "Menguji koneksi ke ${result.host}${if (result.resolvedIp != null) " [${result.resolvedIp}]" else ""}..." to LogSeverity.INFO,
            result.detail to if (result.reachable) LogSeverity.SUCCESS else LogSeverity.ERROR
          ),
          newVirtualDir = currentVirtualDir
        )
      }

      "curl" -> {
        if (!networkEnabled || networkMode.contains("Offline", true)) {
          return ConsoleCommandResult(
            listOf("Akses jaringan kontainer dinonaktifkan (mode Isolasi Offline)." to LogSeverity.WARNING),
            currentVirtualDir
          )
        }
        if (arg.isEmpty()) {
          return ConsoleCommandResult(
            listOf("Gunakan: curl <https://url>" to LogSeverity.WARNING),
            currentVirtualDir
          )
        }
        val res = NetworkBridge.httpGetProbe(arg)
        if (res.error != null) {
          ConsoleCommandResult(
            listOf("Gagal menghubungi ${res.url}: ${res.error}" to LogSeverity.ERROR),
            currentVirtualDir
          )
        } else {
          ConsoleCommandResult(
            outputLines = buildList {
              add("HTTP ${res.statusCode} · ${res.latencyMs} ms · ${res.contentType}" to if (res.statusCode in 200..299) LogSeverity.SUCCESS else LogSeverity.WARNING)
              if (res.bodyPreview.isNotBlank()) {
                add(res.bodyPreview to LogSeverity.INFO)
              }
            },
            newVirtualDir = currentVirtualDir
          )
        }
      }

      "winecfg" -> ConsoleCommandResult(
        listOf(
          "Konfigurasi Prefix aktif:" to LogSeverity.SUCCESS,
          "  OS Target  : $windowsVersion" to LogSeverity.INFO,
          "  Grafis     : $graphicsBackend" to LogSeverity.INFO,
          "  Translator : $translator" to LogSeverity.INFO,
          "  Jaringan   : $networkMode (${if (networkEnabled) "Aktif" else "Offline"})" to LogSeverity.INFO,
          "  Untuk mengubah, buka menu Konfigurasi Kontainer di tab Drive C:\\." to LogSeverity.INFO
        ),
        currentVirtualDir
      )

      else -> ConsoleCommandResult(
        listOf(
          "'$cmd' is not recognized as an internal or external command," to LogSeverity.ERROR,
          "operable program or batch file. Ketik 'help' untuk daftar perintah." to LogSeverity.INFO
        ),
        currentVirtualDir
      )
    }
  }

  private fun buildTree(
    dir: File,
    prefix: String,
    depth: Int,
    maxDepth: Int,
    out: MutableList<Pair<String, LogSeverity>>
  ) {
    if (depth > maxDepth || out.size > 80) return
    val subDirs = (dir.listFiles() ?: emptyArray())
      .filter { it.isDirectory }
      .sortedBy { it.name.lowercase(Locale.ROOT) }
    subDirs.forEachIndexed { idx, sub ->
      val isLast = idx == subDirs.lastIndex
      val branch = if (isLast) "└───" else "├───"
      out += "$prefix$branch${sub.name}" to LogSeverity.INFO
      val nextPrefix = prefix + if (isLast) "    " else "│   "
      buildTree(sub, nextPrefix, depth + 1, maxDepth, out)
    }
  }

  private fun resolveRelativeOrVirtual(driveC: File, activeDir: File, arg: String): File? {
    val unquoted = arg.trim('"')
    return if (unquoted.startsWith("C:\\", true) || unquoted.startsWith("C:/", true)) {
      fsManager.resolveVirtualPath(driveC, unquoted)
    } else {
      val candidate = File(activeDir, unquoted.replace('\\', '/')).canonicalFile
      if (candidate.path.startsWith(driveC.canonicalPath + File.separator)) candidate else null
    }
  }
}
