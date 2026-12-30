package com.example.engine

import com.example.data.CheckStatus
import com.example.data.CompatibilityNote
import com.example.data.HexLine
import com.example.data.PeReport
import com.example.data.PeSection
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ln

object PeParser {

  private const val MAX_SCAN_BYTES = 4 * 1024 * 1024 // Cap string/entropy scan at 4 MB for speed
  private const val MAX_STRINGS = 180

  private val knownDllRegex = Regex(
    """\b([a-zA-Z0-9_.\-]{2,32}\.dll)\b""",
    RegexOption.IGNORE_CASE
  )

  fun parse(file: File, displayName: String = file.name): PeReport {
    val fileSize = file.length()
    val sha256 = computeSha256(file)

    val readLen = fileSize.coerceAtMost(MAX_SCAN_BYTES.toLong()).toInt()
    val bytes = ByteArray(readLen)
    if (readLen > 0) {
      RandomAccessFile(file, "r").use { raf ->
        raf.readFully(bytes)
      }
    }

    val isValidDos = bytes.size >= 0x40 &&
      bytes[0] == 'M'.code.toByte() &&
      bytes[1] == 'Z'.code.toByte()

    val peOffset = if (isValidDos) readUInt32LE(bytes, 0x3C).toInt() else -1
    val isValidPe = isValidDos &&
      peOffset >= 0 &&
      peOffset + 24 <= bytes.size &&
      bytes[peOffset] == 'P'.code.toByte() &&
      bytes[peOffset + 1] == 'E'.code.toByte() &&
      bytes[peOffset + 2] == 0.toByte() &&
      bytes[peOffset + 3] == 0.toByte()

    val strings = extractAsciiStrings(bytes)
    val detectedDlls = extractDllImports(strings)
    val installerType = detectInstallerType(strings, displayName)

    if (!isValidPe) {
      val fallbackEntropy = calculateEntropy(bytes, 0, bytes.size)
      val notes = buildList {
        add(
          CompatibilityNote(
            title = if (isValidDos) "Header DOS terdeteksi (Non-PE)" else "Bukan biner PE valid",
            detail = if (isValidDos) {
              "File memiliki magic MZ namun tidak memiliki signature PE\\0\\0 Windows modern (kemungkinan program MS-DOS 16-bit)."
            } else {
              "File tidak diawali signature MZ/PE Windows. Periksa apakah file korup atau bukan executable Windows."
            },
            status = if (isValidDos) CheckStatus.WARN else CheckStatus.FAIL
          )
        )
      }
      return PeReport(
        fileName = displayName,
        filePath = file.absolutePath,
        fileSize = fileSize,
        sha256 = sha256,
        isValidDos = isValidDos,
        isValidPe = false,
        peFormat = if (isValidDos) "DOS 16-bit" else "Tidak Dikenal",
        machineCode = 0,
        architecture = "Tidak Diketahui",
        subsystem = "Tidak Diketahui",
        numberOfSections = 0,
        compileTimestampUtc = "-",
        entryPointRva = 0L,
        imageBase = 0L,
        minOsVersion = "-",
        dllCharacteristics = emptyList(),
        sections = emptyList(),
        detectedDlls = detectedDlls,
        installerType = installerType,
        extractedStrings = strings,
        averageEntropy = fallbackEntropy,
        compatibilityScore = if (isValidDos) 35 else 10,
        compatibilityNotes = notes
      )
    }

    val coff = peOffset + 4
    val machine = readUInt16LE(bytes, coff)
    val numSections = readUInt16LE(bytes, coff + 2)
    val timeDateStamp = readUInt32LE(bytes, coff + 4)
    val sizeOfOptionalHeader = readUInt16LE(bytes, coff + 16)

    val architecture = when (machine) {
      0x014C -> "x86 (i386)"
      0x8664 -> "x64 (AMD64)"
      0xAA64 -> "ARM64"
      0x01C0, 0x01C4 -> "ARM (Thumb-2)"
      0x0200 -> "IA-64 (Itanium)"
      else -> "0x${machine.toString(16).uppercase(Locale.ROOT)}"
    }

    val compileDate = if (timeDateStamp > 0) {
      val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US)
      sdf.timeZone = TimeZone.getTimeZone("UTC")
      sdf.format(Date(timeDateStamp * 1000L))
    } else {
      "Tidak ditentukan"
    }

    val opt = coff + 20
    var peFormat = "PE32"
    var entryPoint = 0L
    var imageBase = 0L
    var subsystemCode = 0
    var minOsVersion = "-"
    val dllFlags = mutableListOf<String>()

    if (opt + 2 <= bytes.size && sizeOfOptionalHeader >= 2) {
      val optMagic = readUInt16LE(bytes, opt)
      val isPe64 = optMagic == 0x20B
      peFormat = if (isPe64) "PE32+ (64-bit)" else if (optMagic == 0x10B) "PE32 (32-bit)" else "PE (0x${optMagic.toString(16)})"

      if (opt + 20 <= bytes.size) {
        entryPoint = readUInt32LE(bytes, opt + 16)
      }
      if (isPe64 && opt + 32 <= bytes.size) {
        imageBase = readUInt64LE(bytes, opt + 24)
      } else if (!isPe64 && opt + 32 <= bytes.size) {
        imageBase = readUInt32LE(bytes, opt + 28)
      }
      if (opt + 44 <= bytes.size) {
        val majorOs = readUInt16LE(bytes, opt + 40)
        val minorOs = readUInt16LE(bytes, opt + 42)
        minOsVersion = "Windows NT $majorOs.$minorOs"
      }
      if (opt + 70 <= bytes.size) {
        subsystemCode = readUInt16LE(bytes, opt + 68)
      }
      if (opt + 72 <= bytes.size) {
        val chars = readUInt16LE(bytes, opt + 70)
        if ((chars and 0x0040) != 0) dllFlags += "ASLR"
        if ((chars and 0x0100) != 0) dllFlags += "DEP/NX"
        if ((chars and 0x0020) != 0) dllFlags += "High Entropy VA"
        if ((chars and 0x4000) != 0) dllFlags += "Control Flow Guard"
        if ((chars and 0x0400) != 0) dllFlags += "No SEH"
        if ((chars and 0x0080) != 0) dllFlags += "Force Integrity"
      }
    }

    val subsystem = when (subsystemCode) {
      1 -> "Native Driver"
      2 -> "Windows GUI"
      3 -> "Windows Console (CLI)"
      5 -> "OS/2 CUI"
      7 -> "POSIX CUI"
      9 -> "Windows CE GUI"
      10 -> "EFI Application"
      else -> "Lainnya ($subsystemCode)"
    }

    val sections = mutableListOf<PeSection>()
    val sectionTableStart = opt + sizeOfOptionalHeader
    val safeSectionCount = numSections.coerceAtMost(32)
    for (i in 0 until safeSectionCount) {
      val off = sectionTableStart + i * 40
      if (off + 40 > bytes.size) break
      val nameBytes = bytes.copyOfRange(off, off + 8)
      val name = String(nameBytes, Charsets.US_ASCII).trimEnd('\u0000').ifBlank { "sec_$i" }
      val virtualSize = readUInt32LE(bytes, off + 8)
      val virtualAddress = readUInt32LE(bytes, off + 12)
      val rawSize = readUInt32LE(bytes, off + 16)
      val rawPointer = readUInt32LE(bytes, off + 20)
      val characteristics = readUInt32LE(bytes, off + 36)

      val entropyStart = rawPointer.toInt().coerceIn(0, bytes.size)
      val entropyLen = rawSize.toInt().coerceAtMost(bytes.size - entropyStart).coerceAtLeast(0)
      val entropy = if (entropyLen > 0) calculateEntropy(bytes, entropyStart, entropyLen) else 0.0

      sections.add(
        PeSection(
          name = name,
          virtualSize = virtualSize,
          virtualAddress = virtualAddress,
          rawSize = rawSize,
          rawPointer = rawPointer,
          characteristics = characteristics,
          entropy = entropy
        )
      )
    }

    val avgEntropy = if (sections.isNotEmpty()) {
      sections.map { it.entropy }.average()
    } else {
      calculateEntropy(bytes, 0, bytes.size)
    }

    val (score, notes) = evaluateCompatibility(
      machine = machine,
      subsystemCode = subsystemCode,
      detectedDlls = detectedDlls,
      installerType = installerType,
      avgEntropy = avgEntropy,
      sections = sections
    )

    return PeReport(
      fileName = displayName,
      filePath = file.absolutePath,
      fileSize = fileSize,
      sha256 = sha256,
      isValidDos = true,
      isValidPe = true,
      peFormat = peFormat,
      machineCode = machine,
      architecture = architecture,
      subsystem = subsystem,
      numberOfSections = numSections,
      compileTimestampUtc = compileDate,
      entryPointRva = entryPoint,
      imageBase = imageBase,
      minOsVersion = minOsVersion,
      dllCharacteristics = dllFlags,
      sections = sections,
      detectedDlls = detectedDlls,
      installerType = installerType,
      extractedStrings = strings,
      averageEntropy = avgEntropy,
      compatibilityScore = score,
      compatibilityNotes = notes
    )
  }

  fun readHexChunk(file: File, offset: Long, length: Int = 256): List<HexLine> {
    if (!file.exists() || offset >= file.length()) return emptyList()
    val safeLength = length.coerceAtMost((file.length() - offset).toInt()).coerceAtLeast(0)
    val buffer = ByteArray(safeLength)
    RandomAccessFile(file, "r").use { raf ->
      raf.seek(offset)
      raf.readFully(buffer)
    }
    val lines = mutableListOf<HexLine>()
    var i = 0
    while (i < buffer.size) {
      val lineEnd = (i + 8).coerceAtMost(buffer.size)
      val hexBuilder = StringBuilder()
      val asciiBuilder = StringBuilder()
      for (j in i until lineEnd) {
        val b = buffer[j].toInt() and 0xFF
        hexBuilder.append(String.format(Locale.US, "%02X ", b))
        asciiBuilder.append(if (b in 32..126) b.toChar() else '.')
      }
      lines.add(
        HexLine(
          offset = (offset + i).toInt(),
          hexBytes = hexBuilder.toString().trimEnd(),
          asciiText = asciiBuilder.toString()
        )
      )
      i += 8
    }
    return lines
  }

  fun computeSha256(file: File): String {
    if (!file.exists()) return "-"
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
      val buf = ByteArray(16 * 1024)
      var read = input.read(buf)
      while (read != -1) {
        digest.update(buf, 0, read)
        read = input.read(buf)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun evaluateCompatibility(
    machine: Int,
    subsystemCode: Int,
    detectedDlls: List<String>,
    installerType: String?,
    avgEntropy: Double,
    sections: List<PeSection>
  ): Pair<Int, List<CompatibilityNote>> {
    var score = 100
    val notes = mutableListOf<CompatibilityNote>()

    when (machine) {
      0x8664 -> notes += CompatibilityNote(
        "Arsitektur x64 (AMD64)",
        "Direkomendasikan translator Box64 Dynarec / FEX-Emu pada runtime Wine eksternal.",
        CheckStatus.PASS
      )
      0x014C -> notes += CompatibilityNote(
        "Arsitektur x86 (32-bit)",
        "Direkomendasikan mode WoW64 / Box86 pada kontainer Wine.",
        CheckStatus.PASS
      )
      0xAA64 -> notes += CompatibilityNote(
        "Arsitektur Windows ARM64",
        "Instruksi CPU mendekati Android ARM64; hanya memerlukan lapisan API Wine.",
        CheckStatus.PASS
      )
      else -> {
        score -= 30
        notes += CompatibilityNote(
          "Arsitektur non-standar",
          "Target CPU tidak umum pada perangkat Android ARM64.",
          CheckStatus.WARN
        )
      }
    }

    when (subsystemCode) {
      2 -> notes += CompatibilityNote(
        "Subsistem Windows GUI",
        "Gunakan backend grafis DXVK/Turnip atau WineD3D dengan resolusi kontainer 1280×720.",
        CheckStatus.PASS
      )
      3 -> notes += CompatibilityNote(
        "Subsistem Console (CLI)",
        "Ringan untuk emulasi terminal tanpa overhead grafis 3D.",
        CheckStatus.PASS
      )
      1 -> {
        score -= 45
        notes += CompatibilityNote(
          "Driver Kernel-Mode (Native)",
          "Driver kernel Windows tidak dapat dijalankan di ruang pengguna Wine/Android.",
          CheckStatus.FAIL
        )
      }
    }

    val lowerDlls = detectedDlls.map { it.lowercase(Locale.ROOT) }
    val needsDx = lowerDlls.any { it.startsWith("d3d") || it.startsWith("dxgi") || it.startsWith("vulkan") }
    if (needsDx) {
      notes += CompatibilityNote(
        "Dependensi DirectX terdeteksi",
        "Aktifkan wrapper DXVK / VKD3D pada pengaturan kontainer untuk akselerasi Vulkan.",
        CheckStatus.WARN
      )
      score -= 8
    }

    val needsVc = lowerDlls.any { it.startsWith("vcruntime") || it.startsWith("msvcp") || it.startsWith("ucrtbase") }
    if (needsVc) {
      notes += CompatibilityNote(
        "Visual C++ Runtime terdeteksi",
        "Pastikan pustaka MSVC Redistributable tersedia di C:\\windows\\system32.",
        CheckStatus.WARN
      )
      score -= 5
    }

    val needsDotNet = lowerDlls.any { it.contains("mscoree") || it.contains("clr") }
    if (needsDotNet) {
      notes += CompatibilityNote(
        ".NET Framework terdeteksi",
        "Diperlukan Wine Mono untuk menjalankan bytecode .NET di kontainer eksternal.",
        CheckStatus.WARN
      )
      score -= 12
    }

    if (installerType != null) {
      notes += CompatibilityNote(
        "Paket Installer: $installerType",
        "Disarankan menyimpan salinan di C:\\Installers sebelum mengekstrak ke Program Files.",
        CheckStatus.PASS
      )
    }

    val packedSections = sections.count { it.isLikelyPacked }
    if (packedSections > 0 || avgEntropy >= 7.2) {
      score -= 15
      notes += CompatibilityNote(
        "Entropi tinggi (${String.format(Locale.US, "%.2f", avgEntropy)})",
        "Kemungkinan terkompresi/packed (UPX/VMProtect) atau berisi arsip installer terenkripsi.",
        CheckStatus.WARN
      )
    } else {
      notes += CompatibilityNote(
        "Struktur seksi bersih (${String.format(Locale.US, "%.2f", avgEntropy)})",
        "Tidak terindikasi proteksi packing agresif pada biner.",
        CheckStatus.PASS
      )
    }

    return score.coerceIn(5, 100) to notes
  }

  private fun extractAsciiStrings(bytes: ByteArray): List<String> {
    val results = LinkedHashSet<String>()
    val sb = StringBuilder()
    for (b in bytes) {
      val ch = b.toInt() and 0xFF
      if (ch in 32..126) {
        sb.append(ch.toChar())
      } else {
        if (sb.length >= 5) {
          val candidate = sb.toString().trim()
          if (candidate.length >= 5 && candidate.any { it.isLetterOrDigit() }) {
            results.add(candidate.take(96))
            if (results.size >= MAX_STRINGS) break
          }
        }
        sb.setLength(0)
      }
    }
    if (sb.length >= 5 && results.size < MAX_STRINGS) {
      results.add(sb.toString().trim().take(96))
    }
    return results.toList()
  }

  private fun extractDllImports(strings: List<String>): List<String> {
    val dlls = LinkedHashSet<String>()
    for (s in strings) {
      knownDllRegex.findAll(s).forEach { match ->
        dlls.add(match.groupValues[1].lowercase(Locale.ROOT))
      }
    }
    return dlls.sorted()
  }

  private fun detectInstallerType(strings: List<String>, fileName: String): String? {
    val blob = (strings.joinToString(" ") + " " + fileName).lowercase(Locale.ROOT)
    return when {
      blob.contains("inno setup") || blob.contains("jr.inno") -> "Inno Setup"
      blob.contains("nullsoft") || blob.contains("nsis") -> "NSIS Installer"
      blob.contains("installshield") -> "InstallShield"
      blob.contains("wix toolset") || blob.contains("windows installer") -> "WiX / MSI Bootstrapper"
      blob.contains("upx!") || blob.contains("upx0") -> "UPX Packed Binary"
      blob.contains("squirrel") -> "Squirrel Setup"
      blob.contains("setup") || blob.contains("install") -> "Kemungkinan Installer"
      else -> null
    }
  }

  private fun calculateEntropy(bytes: ByteArray, offset: Int, length: Int): Double {
    if (length <= 0 || offset >= bytes.size) return 0.0
    val end = (offset + length).coerceAtMost(bytes.size)
    val count = IntArray(256)
    for (i in offset until end) {
      count[bytes[i].toInt() and 0xFF]++
    }
    val total = (end - offset).toDouble()
    var entropy = 0.0
    for (c in count) {
      if (c > 0) {
        val p = c / total
        entropy -= p * (ln(p) / ln(2.0))
      }
    }
    return entropy
  }

  private fun readUInt16LE(b: ByteArray, off: Int): Int {
    if (off + 2 > b.size) return 0
    return (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8)
  }

  private fun readUInt32LE(b: ByteArray, off: Int): Long {
    if (off + 4 > b.size) return 0L
    return (b[off].toLong() and 0xFF) or
      ((b[off + 1].toLong() and 0xFF) shl 8) or
      ((b[off + 2].toLong() and 0xFF) shl 16) or
      ((b[off + 3].toLong() and 0xFF) shl 24)
  }

  private fun readUInt64LE(b: ByteArray, off: Int): Long {
    if (off + 8 > b.size) return 0L
    return readUInt32LE(b, off) or (readUInt32LE(b, off + 4) shl 32)
  }
}
