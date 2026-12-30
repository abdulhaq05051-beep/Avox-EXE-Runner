package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.data.DeviceInfo
import com.example.data.ExternalRuntime

object DeviceInspector {

  private val knownRuntimePackages = listOf(
    "com.winlator" to "Winlator",
    "com.winlator.cmod" to "Winlator Cmod",
    "org.winehq.wine" to "Wine HQ",
    "com.termux.x11" to "Termux:X11"
  )

  fun inspect(context: Context): DeviceInfo {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)

    val statFs = StatFs(context.filesDir.absolutePath.ifBlank { Environment.getDataDirectory().absolutePath })
    val freeStorageMb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024L * 1024L)
    val totalStorageMb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024L * 1024L)

    val abis = Build.SUPPORTED_ABIS.toList()
    val primaryAbi = abis.firstOrNull() ?: "unknown"
    val pm = context.packageManager

    val runtimes = knownRuntimePackages.map { (pkg, label) ->
      val installed = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
          @Suppress("DEPRECATION")
          pm.getPackageInfo(pkg, 0)
        }
        true
      } catch (_: PackageManager.NameNotFoundException) {
        false
      }
      ExternalRuntime(pkg, label, installed)
    }

    return DeviceInfo(
      model = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
      androidVersion = Build.VERSION.RELEASE ?: "Unknown",
      apiLevel = Build.VERSION.SDK_INT,
      primaryAbi = primaryAbi,
      allAbis = abis,
      isArm64 = abis.any { it.contains("arm64", ignoreCase = true) },
      totalRamMb = memInfo.totalMem / (1024L * 1024L),
      availableRamMb = memInfo.availMem / (1024L * 1024L),
      freeStorageMb = freeStorageMb,
      totalStorageMb = totalStorageMb,
      externalRuntimes = runtimes
    )
  }
}
