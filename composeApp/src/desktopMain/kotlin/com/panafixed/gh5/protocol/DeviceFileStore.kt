package com.panafixed.gh5.protocol

import java.io.File

actual fun fileExistsOnDevice(path: String): Boolean =
    path.isNotBlank() && File(path).exists()

actual fun simulatorOutputFilePath(fileName: String): String {
    val dir = File(System.getProperty("java.io.tmpdir"), "panafixed-sim")
    dir.mkdirs()
    return File(dir, fileName).absolutePath
}

actual fun writePlaceholderFile(path: String, text: String) {
    runCatching {
        val f = File(path)
        f.parentFile?.mkdirs()
        f.writeText(text)
    }
}

actual fun systemLanguageCode(): String = java.util.Locale.getDefault().language.lowercase()

actual fun readConfigText(fileName: String): String? = runCatching {
    val f = File(File(System.getProperty("user.home"), ".panafixed"), fileName)
    if (f.exists()) f.readText() else null
}.getOrNull()

actual fun writeConfigText(fileName: String, content: String) {
    runCatching {
        val dir = File(System.getProperty("user.home"), ".panafixed")
        dir.mkdirs()
        File(dir, fileName).writeText(content)
    }
}

internal actual fun mediaDirectory(): String = File(System.getProperty("user.home"), "Pictures/PanaFixed").path
internal actual fun thumbnailDirectory(): String = File(System.getProperty("user.home"), ".panafixed/thumbnails").path
internal actual fun acquireCameraWifiLock(): () -> Unit = {}
internal actual fun publishMediaToGallery(
    filePath: String,
    isVideo: Boolean,
    isCompressed: Boolean
): String? {
    if (!isCompressed) return filePath
    return runCatching {
        val src = File(filePath)
        if (!src.exists() || !src.isFile || src.length() <= 0L) return@runCatching null
        val destDir = File(System.getProperty("user.home"), "Pictures/PanaFixed Compressed")
        if (!destDir.exists() && !destDir.mkdirs()) return@runCatching null
        var dest = File(destDir, src.name)
        var index = 1
        while (dest.exists()) dest = File(destDir, "${src.nameWithoutExtension}_${index++}.${src.extension}")
        if (src.canonicalFile != dest.canonicalFile) {
            src.copyTo(dest)
        }
        dest.path
    }.getOrNull()
}
internal actual fun currentCameraWifiRssiDbm(): Int? = null

internal actual fun currentLumixClockParam(): Pair<String, Boolean> {
    val cal = java.util.Calendar.getInstance()
    val tz = java.util.TimeZone.getDefault()
    val rawOffsetMs = tz.rawOffset
    val isDst = rawOffsetMs != tz.getOffset(System.currentTimeMillis())
    val sign = if (rawOffsetMs < 0) '-' else '+'
    val totalMinutes = kotlin.math.abs(rawOffsetMs) / 60_000
    val value = String.format(
        java.util.Locale.US,
        "%04d%02d%02d%02d%02d%02d%c%02d%02d",
        cal.get(java.util.Calendar.YEAR),
        cal.get(java.util.Calendar.MONTH) + 1,
        cal.get(java.util.Calendar.DAY_OF_MONTH),
        cal.get(java.util.Calendar.HOUR_OF_DAY),
        cal.get(java.util.Calendar.MINUTE),
        cal.get(java.util.Calendar.SECOND),
        sign,
        totalMinutes / 60,
        totalMinutes % 60
    )
    return value to isDst
}

internal actual fun exportFolders() = listOf(mediaDirectory(), mediaDirectory() + " Compressed")

internal actual fun openExportFolder(path: String) = runCatching {
    java.awt.Desktop.getDesktop().open(File(path))
}.isSuccess

internal actual fun openExportCopy(copy: ExportCopy) = runCatching {
    java.awt.Desktop.getDesktop().open(File(copy.path))
}.isSuccess

internal actual fun shareExportCopy(copy: ExportCopy) = false

internal actual fun exportThumbnail(path: String): ByteArray? = null

internal actual fun exportDiagnosticReport(reportText: String): String? = runCatching {
    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
    val dir = File(System.getProperty("user.home"), "Downloads/PanaFixed").apply { mkdirs() }
    val out = File(dir, "panafixed-report-$stamp.txt")
    out.writeText("OS: ${System.getProperty("os.name")} ${System.getProperty("os.version")}\nGenerated: $stamp\n\n$reportText")
    out.absolutePath
}.getOrNull()

internal actual fun deleteAllExportedFiles(knownPaths: Collection<String>, compressedOnly: Boolean): Int {
    var deleted = 0
    knownPaths.distinct().forEach { path ->
        runCatching {
            val f = File(path)
            if (f.exists() && f.isFile && f.delete()) deleted++
        }
    }
    val dirs = if (compressedOnly) listOf(mediaDirectory() + " Compressed")
    else listOf(mediaDirectory(), mediaDirectory() + " Compressed")
    dirs.forEach { dir ->
        runCatching {
            File(dir).listFiles()?.forEach { f ->
                if (f.isFile && f.delete()) deleted++
            }
        }
    }
    return deleted
}

internal actual fun availableExportVolumes(): List<ExportStorageVolume> = emptyList()
internal actual fun selectedExportVolumeId(): String = ""
internal actual fun setSelectedExportVolumeId(volumeId: String) {}
internal actual fun availableExportStorageBytes(): Long? = runCatching {
    File(mediaDirectory()).apply { mkdirs() }.usableSpace.takeIf { it > 0L }
}.getOrNull()

actual fun currentEpochMillis(): Long = System.currentTimeMillis()
