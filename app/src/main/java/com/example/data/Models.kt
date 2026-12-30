package com.example.data

enum class WinBoxTab(val route: String) {
  LIBRARY("library"),
  CONTAINERS("containers"),
  INSPECTOR("inspector"),
  TERMINAL("terminal")
}

data class PeSection(
  val name: String,
  val virtualSize: Long,
  val virtualAddress: Long,
  val rawSize: Long,
  val rawPointer: Long,
  val characteristics: Long,
  val entropy: Double
) {
  val isExecutable: Boolean get() = (characteristics and 0x20000000L) != 0L
  val isReadable: Boolean get() = (characteristics and 0x40000000L) != 0L
  val isWritable: Boolean get() = (characteristics and 0x80000000L) != 0L
  val isLikelyPacked: Boolean get() = entropy >= 7.2
}

data class HexLine(
  val offset: Int,
  val hexBytes: String,
  val asciiText: String
)

data class PeReport(
  val fileName: String,
  val filePath: String,
  val fileSize: Long,
  val sha256: String,
  val isValidDos: Boolean,
  val isValidPe: Boolean,
  val peFormat: String, // "PE32", "PE32+", "DOS/Non-PE"
  val machineCode: Int,
  val architecture: String, // "x64 (AMD64)", "x86 (i386)", "ARM64", etc.
  val subsystem: String, // "GUI", "Console", "Native", etc.
  val numberOfSections: Int,
  val compileTimestampUtc: String,
  val entryPointRva: Long,
  val imageBase: Long,
  val minOsVersion: String,
  val dllCharacteristics: List<String>,
  val sections: List<PeSection>,
  val detectedDlls: List<String>,
  val installerType: String?,
  val extractedStrings: List<String>,
  val averageEntropy: Double,
  val compatibilityScore: Int,
  val compatibilityNotes: List<CompatibilityNote>
)

data class CompatibilityNote(
  val title: String,
  val detail: String,
  val status: CheckStatus
)

enum class CheckStatus {
  PASS,
  WARN,
  FAIL
}

data class DeviceInfo(
  val model: String,
  val androidVersion: String,
  val apiLevel: Int,
  val primaryAbi: String,
  val allAbis: List<String>,
  val isArm64: Boolean,
  val totalRamMb: Long,
  val availableRamMb: Long,
  val freeStorageMb: Long,
  val totalStorageMb: Long,
  val externalRuntimes: List<ExternalRuntime>
)

data class ExternalRuntime(
  val packageName: String,
  val displayName: String,
  val isInstalled: Boolean
)

data class ContainerFileEntry(
  val name: String,
  val absolutePath: String,
  val relativeWindowsPath: String,
  val isDirectory: Boolean,
  val sizeBytes: Long,
  val lastModifiedMs: Long
)

enum class LogSeverity {
  INFO,
  COMMAND,
  SUCCESS,
  WARNING,
  ERROR
}

data class ConsoleEntry(
  val id: Long,
  val text: String,
  val severity: LogSeverity,
  val timestampMs: Long = System.currentTimeMillis()
)
