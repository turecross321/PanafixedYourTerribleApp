package com.panafixed.gh5.protocol

import java.io.File
import kotlinx.coroutines.launch

internal var androidFilesDir: File? = null

actual fun fileExistsOnDevice(path: String): Boolean =
    if (path.startsWith("content://")) runCatching {
        cameraContext?.contentResolver?.query(android.net.Uri.parse(path), arrayOf("_id"), null, null, null)
            ?.use { it.moveToFirst() } == true
    }.getOrDefault(false) else path.isNotBlank() && File(path).exists()

actual fun simulatorOutputFilePath(fileName: String): String {
    val dir = File(androidFilesDir ?: File(System.getProperty("java.io.tmpdir")), "panafixed-sim")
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
    val base = androidFilesDir ?: File(System.getProperty("java.io.tmpdir"), "panafixed-cfg")
    val f = File(base, fileName)
    if (f.exists()) f.readText() else null
}.getOrNull()

actual fun writeConfigText(fileName: String, content: String) {
    runCatching {
        val base = androidFilesDir ?: File(System.getProperty("java.io.tmpdir"), "panafixed-cfg")
        base.mkdirs()
        File(base, fileName).writeText(content)
    }
}

internal var cameraContext: android.content.Context? = null

internal actual fun mediaDirectory(): String =
    (cameraContext?.getExternalFilesDir("PanaFixed") ?: File(checkNotNull(androidFilesDir), "PanaFixed")).absolutePath

internal actual fun thumbnailDirectory(): String =
    File(cameraContext?.cacheDir ?: checkNotNull(androidFilesDir), "thumbnails").absolutePath

internal actual fun acquireCameraWifiLock(): () -> Unit {
    val manager = cameraContext?.getSystemService(android.net.wifi.WifiManager::class.java) ?: return {}
    val lock = manager.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "panafixed:camera")
    try {
        lock.acquire()
    } catch (_: SecurityException) {
        return {}
    }
    return { if (lock.isHeld) lock.release() }
}

internal actual fun currentCameraWifiRssiDbm(): Int? = runCatching {
    val context = cameraContext?.applicationContext ?: return@runCatching null
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    if (cm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        val networks = listOfNotNull(cm.boundNetworkForProcess, cm.activeNetwork)
        for (net in networks) {
            val rssi = (cm.getNetworkCapabilities(net)?.transportInfo as? android.net.wifi.WifiInfo)?.rssi
            if (rssi != null && rssi in -120..-10) {
                return@runCatching rssi
            }
        }
    }
    @Suppress("DEPRECATION")
    val wifiRssi = context.getSystemService(android.net.wifi.WifiManager::class.java)?.connectionInfo?.rssi
    wifiRssi?.takeIf { it in -120..-10 }
}.getOrNull()

internal actual suspend fun discoverPlatformCamera(): String? = cameraContext?.let {
    com.panafixed.gh5.platform.AndroidCameraNetworkManager(it).discoverCameraIpSsdp()
}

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

private const val EXPORT_VOLUME_CONFIG_FILE = "export_volume.txt"

private fun resolveTargetExportVolume(context: android.content.Context): String {
    val mounted = runCatching {
        android.provider.MediaStore.getExternalVolumeNames(context)
    }.getOrDefault(setOf(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY))
    val preferred = selectedExportVolumeId()
    return if (preferred.isNotBlank() && preferred in mounted) {
        preferred
    } else {
        android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY
    }
}

private fun availableBytesForVolume(
    context: android.content.Context,
    volumeName: String,
    matchedVolume: android.os.storage.StorageVolume?
): Long? = runCatching {
    val dir = matchedVolume?.directory
        ?: if (volumeName == android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY) {
            context.getExternalFilesDir(null) ?: android.os.Environment.getExternalStorageDirectory()
        } else {
            null
        }
    dir?.let { android.os.StatFs(it.absolutePath).availableBytes }
}.getOrNull()

internal actual fun availableExportVolumes(): List<ExportStorageVolume> {
    val context = cameraContext?.applicationContext ?: return emptyList()
    val mounted = runCatching {
        android.provider.MediaStore.getExternalVolumeNames(context)
    }.getOrNull() ?: return emptyList()
    val storageManager = context.getSystemService(android.os.storage.StorageManager::class.java)
    val storageVolumes = storageManager?.storageVolumes.orEmpty()
    return mounted.map { volumeName ->
        val isPrimary = volumeName == android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY
        val matched = storageVolumes.firstOrNull { sv ->
            if (isPrimary) sv.isPrimary
            else sv.mediaStoreVolumeName?.equals(volumeName, ignoreCase = true) == true ||
                sv.uuid?.equals(volumeName, ignoreCase = true) == true
        }
        val label = matched?.getDescription(context)?.takeIf { it.isNotBlank() }
            ?: if (isPrimary) "Internal storage" else volumeName
        ExportStorageVolume(
            id = volumeName,
            label = label,
            isRemovable = matched?.isRemovable == true && !isPrimary,
            availableBytes = availableBytesForVolume(context, volumeName, matched)
        )
    }.sortedWith(compareBy<ExportStorageVolume> { it.isRemovable }.thenBy { it.label })
}

internal actual fun selectedExportVolumeId(): String =
    readConfigText(EXPORT_VOLUME_CONFIG_FILE)?.trim()?.takeIf { it.isNotEmpty() }
        ?: android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY

internal actual fun setSelectedExportVolumeId(volumeId: String) {
    writeConfigText(EXPORT_VOLUME_CONFIG_FILE, volumeId.trim())
}

internal actual fun availableExportStorageBytes(): Long? {
    val context = cameraContext?.applicationContext ?: return null
    val targetVolume = resolveTargetExportVolume(context)
    val isPrimary = targetVolume == android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY
    val storageManager = context.getSystemService(android.os.storage.StorageManager::class.java)
    val matched = storageManager?.storageVolumes?.firstOrNull { sv ->
        if (isPrimary) sv.isPrimary
        else sv.mediaStoreVolumeName?.equals(targetVolume, ignoreCase = true) == true ||
            sv.uuid?.equals(targetVolume, ignoreCase = true) == true
    }
    return availableBytesForVolume(context, targetVolume, matched)
}

internal actual fun publishMediaToGallery(
    filePath: String,
    isVideo: Boolean,
    isCompressed: Boolean
): String? = runCatching {
    val context = cameraContext?.applicationContext ?: return@runCatching null
    val file = File(filePath)
    if (!file.exists() || !file.isFile || file.length() <= 0L) return@runCatching null

    val ext = file.extension.lowercase()
    val isRaw = !isVideo && (ext == "rw2" || ext == "raw")
    val mimeType = if (isVideo) {
        when (ext) {
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mts", "m2ts" -> "video/mp2t"
            else -> "video/mp4"
        }
    } else {
        when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "rw2", "raw" -> "image/x-panasonic-rw2"
            else -> "image/jpeg"
        }
    }
    val subfolder = if (isCompressed && !isRaw) "PanaFixed Compressed" else "PanaFixed"

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val targetVolume = resolveTargetExportVolume(context)
        val (collection, relativePath) = when {
            isVideo -> android.provider.MediaStore.Video.Media.getContentUri(
                targetVolume
            ) to "${android.os.Environment.DIRECTORY_DCIM}/$subfolder"
            isRaw -> android.provider.MediaStore.Downloads.getContentUri(
                targetVolume
            ) to "${android.os.Environment.DIRECTORY_DOWNLOADS}/$subfolder"
            else -> android.provider.MediaStore.Images.Media.getContentUri(
                targetVolume
            ) to "${android.os.Environment.DIRECTORY_DCIM}/$subfolder"
        }
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return@runCatching null
        try {
            val out = resolver.openOutputStream(uri)
                ?: throw java.io.IOException("Unable to open MediaStore output stream for $uri")
            out.use { output ->
                file.inputStream().use { input ->
                    android.os.FileUtils.copy(input, output)
                }
            }
            val ready = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, ready, null, null)
            if (isVideo) {
                // Pre-warm Android's MediaStore thumbnail cache off the publish worker thread.
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    runCatching { resolver.loadThumbnail(uri, android.util.Size(320, 320), null).recycle() }
                }
            }
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
        uri.toString()
    } else {
        @Suppress("DEPRECATION")
        val publicRoot = android.os.Environment.getExternalStoragePublicDirectory(
            if (isRaw) android.os.Environment.DIRECTORY_DOWNLOADS else android.os.Environment.DIRECTORY_DCIM
        )
        val targetDir = File(publicRoot, subfolder)
        if (!targetDir.exists() && !targetDir.mkdirs()) return@runCatching null
        if (!targetDir.canWrite()) return@runCatching null
        var dest = File(targetDir, file.name)
        var index = 1
        while (dest.exists()) dest = File(targetDir, "${file.nameWithoutExtension}_${index++}.${file.extension}")
        file.inputStream().use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output, bufferSize = 256 * 1024)
            }
        }
        android.media.MediaScannerConnection.scanFile(
            context,
            arrayOf(dest.absolutePath),
            arrayOf(mimeType),
            null
        )
        dest.absolutePath
    }
}.onFailure { error ->
    android.util.Log.w("PanaFixed", "Failed to publish media to gallery: $filePath", error)
}.getOrNull()

internal actual fun exportFolders() = listOf("DCIM/PanaFixed", "DCIM/PanaFixed Compressed", "Download/PanaFixed")

internal actual fun openExportFolder(path: String): Boolean {
    val context = cameraContext ?: return false
    val targetVolume = resolveTargetExportVolume(context.applicationContext)
    val docRoot = if (targetVolume == android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY) {
        "primary"
    } else {
        val storageManager = context.getSystemService(android.os.storage.StorageManager::class.java)
        val matched = storageManager?.storageVolumes?.firstOrNull { sv ->
            sv.mediaStoreVolumeName?.equals(targetVolume, ignoreCase = true) == true ||
                sv.uuid?.equals(targetVolume, ignoreCase = true) == true
        }
        matched?.uuid ?: "primary"
    }
    val uri = android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "$docRoot:$path")
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
        .setDataAndType(uri, android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent) }.isSuccess
}

internal actual fun openExportCopy(copy: ExportCopy): Boolean {
    val context = cameraContext ?: return false
    if (!copy.path.startsWith("content://") || !fileExistsOnDevice(copy.path)) return false
    return runCatching {
        val uri = android.net.Uri.parse(copy.path)
        val type = context.contentResolver.getType(uri)
            ?: if (copy.variant == DownloadVariant.VIDEO) "video/*" else "image/*"
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(uri, type)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

internal actual fun shareExportCopy(copy: ExportCopy): Boolean {
    val context = cameraContext ?: return false
    if (!copy.path.startsWith("content://") || !fileExistsOnDevice(copy.path)) return false
    return runCatching {
        val uri = android.net.Uri.parse(copy.path)
        val type = context.contentResolver.getType(uri)
            ?: if (copy.variant == DownloadVariant.VIDEO) "video/*" else "image/*"
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
            .setType(type)
            .putExtra(android.content.Intent.EXTRA_STREAM, uri)
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = android.content.Intent.createChooser(shareIntent, null)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }.isSuccess
}

internal actual fun exportThumbnail(path: String): ByteArray? = runCatching {
    val resolver = cameraContext?.contentResolver ?: return null
    if (!path.startsWith("content://")) return null
    val bitmap = resolver.loadThumbnail(android.net.Uri.parse(path), android.util.Size(192, 192), null)
    try {
        java.io.ByteArrayOutputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it)
            it.toByteArray()
        }
    } finally {
        bitmap.recycle()
    }
}.getOrNull()

internal actual fun exportDiagnosticReport(reportText: String): String? {
    val context = cameraContext ?: return null
    return runCatching {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
        val fileName = "panafixed-report-$stamp.txt"
        val logcatDump = runCatching {
            val proc = ProcessBuilder("logcat", "-d", "-v", "time", "-t", "600")
                .redirectErrorStream(true)
                .start()
            proc.inputStream.bufferedReader().use { it.readText() }.also {
                proc.waitFor()
            }
        }.getOrNull().orEmpty()
        val fullText = buildString {
            appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE}, SDK ${android.os.Build.VERSION.SDK_INT})")
            appendLine("Generated: $stamp")
            appendLine()
            append(reportText)
            if (logcatDump.isNotBlank()) {
                appendLine()
                appendLine("=== App Logcat (last 600 lines) ===")
                append(logcatDump)
            }
        }
        val bytes = fullText.toByteArray(Charsets.UTF_8)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_DOWNLOADS}/PanaFixed")
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching null
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            values.clear()
            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_SUBJECT, fileName)
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val chooser = android.content.Intent.createChooser(shareIntent, null)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            fileName
        } else {
            val dir = java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, "reports").apply { mkdirs() }
            val out = java.io.File(dir, fileName)
            out.writeBytes(bytes)
            out.absolutePath
        }
    }.getOrNull()
}

internal actual fun deleteAllExportedFiles(knownPaths: Collection<String>, compressedOnly: Boolean): Int {
    val context = cameraContext?.applicationContext ?: return 0
    val resolver = context.contentResolver
    var deleted = 0
    knownPaths.distinct().forEach { path ->
        runCatching {
            if (path.startsWith("content://")) {
                deleted += resolver.delete(android.net.Uri.parse(path), null, null)
            } else if (path.isNotBlank()) {
                val f = File(path)
                if (f.exists() && f.delete()) deleted++
            }
        }
    }
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        val collections = listOf(
            android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        )
        val (selection, args) = if (compressedOnly) {
            "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("%PanaFixed Compressed%")
        } else {
            ("${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
                "${android.provider.MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?") to
                arrayOf("%PanaFixed%", "%PanaFixed Compressed%")
        }
        collections.forEach { uri ->
            runCatching {
                deleted += resolver.delete(uri, selection, args)
            }
        }
    }
    if (!compressedOnly) {
        runCatching {
            File(mediaDirectory()).listFiles()?.forEach { f ->
                if (f.isFile && f.delete()) deleted++
            }
        }
    }
    return deleted
}

actual fun currentEpochMillis(): Long = System.currentTimeMillis()
