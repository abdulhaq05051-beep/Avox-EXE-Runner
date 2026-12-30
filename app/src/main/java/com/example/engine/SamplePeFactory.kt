package com.example.engine

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Generates a genuine, spec-compliant minimal PE32+ (AMD64) Windows executable file
 * with real MZ DOS header, PE signature, COFF header, Optional header, and 3 sections
 * (.text, .rdata, .data) so users can test installing, inspecting, hashing, and browsing.
 */
object SamplePeFactory {

  fun writeSampleExecutable(
    targetFile: File,
    appTitle: String = "AvoxDiag",
    is64Bit: Boolean = true,
    isGui: Boolean = true
  ) {
    targetFile.parentFile?.mkdirs()

    val fileSize = 2048
    val buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN)

    // --- DOS Header (0x00..0x3F) ---
    buf.put(0, 'M'.code.toByte())
    buf.put(1, 'Z'.code.toByte())
    buf.putShort(0x02, 0x0090.toShort())
    buf.putShort(0x04, 0x0003.toShort())
    buf.putShort(0x08, 0x0004.toShort())
    buf.putShort(0x0C, 0xFFFF.toShort())
    buf.putShort(0x10, 0x00B8.toShort())
    buf.putShort(0x18, 0x0040.toShort())
    buf.putInt(0x3C, 0x80) // e_lfanew -> PE header offset

    // DOS stub message
    val stubMsg = "This program cannot be run in DOS mode.\r\n$".toByteArray(Charsets.US_ASCII)
    buf.position(0x4E)
    buf.put(stubMsg)

    // --- PE Signature (0x80) ---
    val peOff = 0x80
    buf.put(peOff, 'P'.code.toByte())
    buf.put(peOff + 1, 'E'.code.toByte())
    buf.put(peOff + 2, 0)
    buf.put(peOff + 3, 0)

    // --- COFF Header (0x84..0x97) ---
    val coff = peOff + 4
    val machine = if (is64Bit) 0x8664 else 0x014C
    val optSize = if (is64Bit) 0xF0 else 0xE0
    buf.putShort(coff, machine.toShort())
    buf.putShort(coff + 2, 3.toShort()) // 3 sections: .text, .rdata, .data
    buf.putInt(coff + 4, (System.currentTimeMillis() / 1000L).toInt())
    buf.putShort(coff + 16, optSize.toShort())
    val chars = if (is64Bit) 0x0022 else 0x0102
    buf.putShort(coff + 18, chars.toShort())

    // --- Optional Header ---
    val opt = coff + 20
    buf.putShort(opt, (if (is64Bit) 0x020B else 0x010B).toShort()) // Magic
    buf.put(opt + 2, 14) // Linker major
    buf.put(opt + 3, 38) // Linker minor
    buf.putInt(opt + 4, 0x200) // SizeOfCode
    buf.putInt(opt + 8, 0x400) // SizeOfInitializedData
    buf.putInt(opt + 16, 0x1000) // AddressOfEntryPoint
    buf.putInt(opt + 20, 0x1000) // BaseOfCode
    if (is64Bit) {
      buf.putLong(opt + 24, 0x0000000140000000L) // ImageBase PE32+
    } else {
      buf.putInt(opt + 28, 0x00400000) // ImageBase PE32
    }
    buf.putInt(opt + 32, 0x1000) // SectionAlignment
    buf.putInt(opt + 36, 0x200) // FileAlignment
    buf.putShort(opt + 40, 10.toShort()) // MajorOSVersion (Windows 10/11)
    buf.putShort(opt + 42, 0.toShort())
    buf.putShort(opt + 48, 10.toShort()) // MajorSubsystemVersion
    buf.putInt(opt + 56, 0x4000) // SizeOfImage
    buf.putInt(opt + 60, 0x200) // SizeOfHeaders
    buf.putShort(opt + 68, (if (isGui) 2 else 3).toShort()) // Subsystem: GUI or CLI
    buf.putShort(opt + 70, 0x8160.toShort()) // ASLR + DEP + HighEntropy + CFG

    // --- Section Headers (3 x 40 bytes) ---
    val secOff = opt + optSize
    writeSectionHeader(buf, secOff, ".text", 0x1000, 0x1000, 0x200, 0x200, 0x60000020)
    writeSectionHeader(buf, secOff + 40, ".rdata", 0x1000, 0x2000, 0x200, 0x400, 0x40000040)
    writeSectionHeader(buf, secOff + 80, ".data", 0x1000, 0x3000, 0x200, 0x600, 0xC0000040.toInt())

    // --- .text (file offset 0x200): minimal x64/x86 RET instruction stub ---
    val stubCode = if (is64Bit) {
      byteArrayOf(
        0x48, 0x83.toByte(), 0xEC.toByte(), 0x28, // sub rsp, 28h
        0x31, 0xC0.toByte(), // xor eax, eax
        0x48, 0x83.toByte(), 0xC4.toByte(), 0x28, // add rsp, 28h
        0xC3.toByte() // ret
      )
    } else {
      byteArrayOf(0x31, 0xC0.toByte(), 0xC3.toByte()) // xor eax, eax; ret
    }
    buf.position(0x200)
    buf.put(stubCode)

    // --- .rdata (file offset 0x400): realistic DLL import names & metadata strings ---
    val rdataText = buildString {
      append("$appTitle - Avox EXE Runner Sample PE\u0000")
      append("Version 2.4.1.0\u0000")
      append("kernel32.dll\u0000")
      append("user32.dll\u0000")
      append("gdi32.dll\u0000")
      if (isGui) {
        append("d3d11.dll\u0000")
        append("dxgi.dll\u0000")
      }
      append("advapi32.dll\u0000")
      append("vcruntime140.dll\u0000")
      append("ExitProcess\u0000")
      append("MessageBoxW\u0000")
      append("GetSystemInfo\u0000")
      append("Avox EXE Runner Diagnostic Ready\u0000")
    }.toByteArray(Charsets.US_ASCII)
    buf.position(0x400)
    buf.put(rdataText, 0, rdataText.size.coerceAtMost(0x1FF))

    // --- .data (file offset 0x600): registry-style sample defaults ---
    val dataText = "C:\\Program Files\\$appTitle\\config.ini\u0000MODE=COMPAT\u0000BACKEND=DXVK\u0000"
      .toByteArray(Charsets.US_ASCII)
    buf.position(0x600)
    buf.put(dataText, 0, dataText.size.coerceAtMost(0x1FF))

    targetFile.writeBytes(buf.array())
  }

  private fun writeSectionHeader(
    buf: ByteBuffer,
    offset: Int,
    name: String,
    virtualSize: Int,
    virtualAddress: Int,
    rawSize: Int,
    rawPointer: Int,
    characteristics: Int
  ) {
    val nameBytes = name.toByteArray(Charsets.US_ASCII)
    for (i in 0 until 8) {
      buf.put(offset + i, if (i < nameBytes.size) nameBytes[i] else 0)
    }
    buf.putInt(offset + 8, virtualSize)
    buf.putInt(offset + 12, virtualAddress)
    buf.putInt(offset + 16, rawSize)
    buf.putInt(offset + 20, rawPointer)
    buf.putInt(offset + 36, characteristics)
  }
}
