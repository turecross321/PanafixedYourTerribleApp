package com.panafixed.gh5.protocol

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

actual object MediaCompressor {
    actual val supportsVideoCompression: Boolean = true

    actual suspend fun compressImage(
        inputPath: String,
        outputPath: String,
        preset: ExportPreset
    ): CompressionResult = withContext(Dispatchers.IO) {
        if (isVideoFilePath(inputPath)) {
            return@withContext CompressionResult(false, note = "Video files cannot be compressed with image compressor")
        }
        val outFile = File(outputPath)
        runCatching {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(inputPath, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                return@withContext CompressionResult(false, note = "Unable to decode image")
            }
            options.inJustDecodeBounds = false
            val target = preset.maxImageDimension.coerceAtLeast(1024)
            while (max(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) >= target * 2) {
                options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
            }
            val decoded = BitmapFactory.decodeFile(inputPath, options)
                ?: return@withContext CompressionResult(false, note = "Unable to decode image")

            val maxDim = preset.maxImageDimension.takeIf { it > 0 } ?: max(decoded.width, decoded.height)
            val scale = if (max(decoded.width, decoded.height) > maxDim) {
                maxDim.toDouble() / max(decoded.width, decoded.height).toDouble()
            } else {
                1.0
            }
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)

            var bitmap = if (scale < 1.0) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            try {
                outFile.parentFile?.mkdirs()
                var quality = preset.jpegQuality
                while (true) {
                    FileOutputStream(outFile).use { fos ->
                        check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos))
                    }
                    if (!preset.custom || outFile.length() <= checkNotNull(preset.maxBytes)) break
                    if (quality > 60) {
                        quality -= 8
                    } else {
                        check(bitmap.width > 1 && bitmap.height > 1)
                        val smaller = Bitmap.createScaledBitmap(bitmap, bitmap.width * 3 / 4, bitmap.height * 3 / 4, true)
                        bitmap.recycle()
                        bitmap = smaller
                        quality = 84
                    }
                }
            } finally {
                bitmap.recycle()
            }

            CompressionResult(
                success = true,
                outputPath = outFile.absolutePath,
                outputBytes = outFile.length()
            )
        }.getOrElse { err ->
            runCatching { if (outFile.exists()) outFile.delete() }
            CompressionResult(false, note = err.message)
        }
    }

    @OptIn(UnstableApi::class)
    actual suspend fun compressVideo(
        inputPath: String,
        outputPath: String,
        preset: ExportPreset,
        durationSec: Int?,
        trimStartMs: Long?,
        trimEndMs: Long?
    ): CompressionResult {
        val hasTrim = (trimStartMs ?: 0L) > 0L || trimEndMs != null
        if (!preset.supportsVideoCompression && !hasTrim) {
            return CompressionResult(
                success = false,
                outputPath = outputPath,
                outputBytes = 0L,
                note = "Preset does not support video compression"
            )
        }
        val inputFile = File(inputPath)
        if (!inputFile.exists() || inputFile.length() <= 0L) {
            return CompressionResult(
                success = false,
                outputPath = outputPath,
                outputBytes = 0L,
                note = "Input video file missing or empty"
            )
        }
        val ctx = cameraContext?.applicationContext
            ?: return CompressionResult(
                success = false,
                outputPath = outputPath,
                outputBytes = 0L,
                note = "Android context unavailable for video compression"
            )

        val outputFile = File(outputPath)

        val actualDurationMs = if (hasTrim || preset.maxBytes != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val reader = android.media.MediaMetadataRetriever()
                    try {
                        reader.setDataSource(inputPath)
                        reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    } finally {
                        reader.release()
                    }
                }.getOrNull()
            } ?: durationSec?.times(1000L)
        } else {
            null
        }

        var safeTrimStartMs = (trimStartMs ?: 0L).coerceAtLeast(0L)
        var safeTrimEndMs = trimEndMs?.let { end ->
            actualDurationMs?.let { dur -> end.coerceAtMost(dur) } ?: end
        }
        if (hasTrim && safeTrimEndMs != null && safeTrimEndMs - safeTrimStartMs < 1000L) {
            val dur = actualDurationMs
            if (dur != null && dur >= 1000L) {
                if (safeTrimStartMs + 1000L <= dur) {
                    safeTrimEndMs = safeTrimStartMs + 1000L
                } else {
                    safeTrimStartMs = (safeTrimEndMs - 1000L).coerceAtLeast(0L)
                }
            }
        }

        val targetDurationSec = preset.maxBytes?.let {
            val end = safeTrimEndMs ?: actualDurationMs ?: return CompressionResult(false, note = "Unknown duration")
            ((end - safeTrimStartMs + 999) / 1000).coerceAtLeast(1).toInt()
        }
        val initialBitrate = preset.maxBytes?.let { limit ->
            calculateTargetVideoBitrateBps(limit, checkNotNull(targetDurationSec)).toInt()
        }
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.fromFile(inputFile))
        if (hasTrim) {
            val clipBuilder = MediaItem.ClippingConfiguration.Builder()
            if (safeTrimStartMs > 0L) clipBuilder.setStartPositionMs(safeTrimStartMs)
            if (safeTrimEndMs != null && safeTrimEndMs > safeTrimStartMs) clipBuilder.setEndPositionMs(safeTrimEndMs)
            mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
        }
        val mediaItem = mediaItemBuilder.build()
        val useFastTrim = hasTrim && preset == ExportPreset.ORIGINAL_ONLY && preset.maxVideoHeight == 0

        val heightLadder = listOf(1080, 720, 480, 360, 240, 144)
        fun nextLowerHeight(currentHeight: Int): Int {
            val effective = if (currentHeight > 0) currentHeight else 1080
            return heightLadder.firstOrNull { it < effective } ?: 144
        }
        fun initialHeightForBitrate(baseHeight: Int, bitrateBps: Int?): Int {
            if (bitrateBps == null) return baseHeight
            val cap = when {
                bitrateBps < 250_000 -> 360
                bitrateBps < 650_000 -> 480
                bitrateBps < 1_800_000 -> 720
                else -> 1080
            }
            return if (baseHeight > 0) minOf(baseHeight, cap) else cap
        }

        suspend fun runTransform(
            fastTrim: Boolean,
            target: Int? = initialBitrate,
            maxHeight: Int = preset.maxVideoHeight,
            useCbr: Boolean = false,
            removeAudio: Boolean = false
        ): Pair<CompressionResult, Boolean> {
            withContext(Dispatchers.IO) {
                outputFile.parentFile?.mkdirs()
                if (outputFile.exists()) {
                    outputFile.delete()
                }
            }

            val editedMediaItemBuilder = EditedMediaItem.Builder(mediaItem)
            if (removeAudio) {
                editedMediaItemBuilder.setRemoveAudio(true)
            }
            if (maxHeight > 0) {
                editedMediaItemBuilder.setEffects(
                    Effects(emptyList(), listOf(Presentation.createForHeight(maxHeight)))
                )
            }
            val editedMediaItem = editedMediaItemBuilder.build()

            val deferred = CompletableDeferred<Pair<CompressionResult, Boolean>>()
            val mainHandler = Handler(Looper.getMainLooper())
            var transformer: Transformer? = null

            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (outputFile.exists() && outputFile.length() > 0L) {
                        val note = when {
                            fastTrim -> "Fast-trimmed (remuxed)"
                            maxHeight > 0 -> "Transcoded to ${maxHeight}p H.264"
                            else -> "Transcoded to H.264"
                        }
                        deferred.complete(
                            CompressionResult(
                                success = true,
                                outputPath = outputFile.absolutePath,
                                outputBytes = outputFile.length(),
                                note = note
                            ) to false
                        )
                    } else {
                        runCatching { if (outputFile.exists()) outputFile.delete() }
                        deferred.complete(
                            CompressionResult(
                                success = false,
                                outputPath = outputPath,
                                outputBytes = 0L,
                                note = "Transcoded video file is missing or empty"
                            ) to false
                        )
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    android.util.Log.e(
                        "PanaFixed[TRANSFER]",
                        "Transformer error code=${exportException.errorCode} (${exportException.errorCodeName}) fastTrim=$fastTrim height=$maxHeight bitrate=$target cbr=$useCbr trim=[$safeTrimStartMs,$safeTrimEndMs] dur=$actualDurationMs",
                        exportException
                    )
                    runCatching { if (outputFile.exists()) outputFile.delete() }
                    deferred.complete(
                        CompressionResult(
                            success = false,
                            outputPath = outputPath,
                            outputBytes = 0L,
                            note = exportException.message ?: "Video transcode failed"
                        ) to true
                    )
                }
            }

            mainHandler.post {
                if (deferred.isCompleted) return@post
                try {
                    val builder = Transformer.Builder(ctx)
                        .setLooper(Looper.getMainLooper())
                        .addListener(listener)
                    if (fastTrim) {
                        builder.experimentalSetTrimOptimizationEnabled(true)
                    } else if (preset != ExportPreset.ORIGINAL_ONLY) {
                        builder
                            .setVideoMimeType(MimeTypes.VIDEO_H264)
                            .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    }
                    if (target != null) {
                        val settingsBuilder = VideoEncoderSettings.Builder().setBitrate(target)
                        if (useCbr) {
                            settingsBuilder.setBitrateMode(android.media.MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                        }
                        builder.setEncoderFactory(
                            DefaultEncoderFactory.Builder(ctx)
                                .setRequestedVideoEncoderSettings(settingsBuilder.build())
                                .build()
                        )
                    }
                    val built = builder.build()
                    transformer = built
                    built.start(editedMediaItem, outputFile.absolutePath)
                } catch (err: Throwable) {
                    runCatching { if (outputFile.exists()) outputFile.delete() }
                    deferred.complete(
                        CompressionResult(
                            success = false,
                            outputPath = outputPath,
                            outputBytes = 0L,
                            note = err.message ?: "Video transcode failed"
                        ) to (err is ExportException)
                    )
                }
            }

            return try {
                deferred.await()
            } catch (ce: CancellationException) {
                deferred.cancel(ce)
                mainHandler.post {
                    runCatching { transformer?.cancel() }
                    runCatching { if (outputFile.exists()) outputFile.delete() }
                }
                throw ce
            }
        }

        if (useFastTrim) {
            val (fastResult, failedWithExportException) = runTransform(fastTrim = true, target = null, maxHeight = 0)
            if (fastResult.success || !failedWithExportException) {
                return fastResult
            }
        }

        val limit = preset.maxBytes
        var currentHeight = initialHeightForBitrate(preset.maxVideoHeight, initialBitrate)
        var currentBitrate = initialBitrate
        var useCbr = false
        var removeAudio = false
        val maxAttempts = if (limit != null && initialBitrate != null) 5 else 1
        var lastResult = CompressionResult(false, note = "Video transcode did not run")

        for (attempt in 1..maxAttempts) {
            var (res, failedWithExport) = runTransform(
                fastTrim = false,
                target = currentBitrate,
                maxHeight = currentHeight,
                useCbr = useCbr,
                removeAudio = removeAudio
            )
            // If the hardware encoder rejected CBR mode, immediately fall back to VBR for this attempt.
            if (!res.success && failedWithExport && useCbr) {
                useCbr = false
                res = runTransform(
                    fastTrim = false,
                    target = currentBitrate,
                    maxHeight = currentHeight,
                    useCbr = false,
                    removeAudio = removeAudio
                ).first
            }
            lastResult = res
            if (!res.success || limit == null || currentBitrate == null) return res
            if (res.outputBytes <= limit) return res
            if (attempt >= maxAttempts) break

            val ratio = (limit.toDouble() / res.outputBytes.toDouble()).coerceIn(0.25, 0.90)
            val scaledBitrate = (currentBitrate * ratio * 0.80).toInt()
            val nextBitrate = minOf(scaledBitrate, (currentBitrate * 0.72).toInt()).coerceAtLeast(48_000)
            val nextHeight = nextLowerHeight(currentHeight)
            val audioTooHeavy = attempt >= maxAttempts - 1 &&
                targetDurationSec != null &&
                (targetDurationSec.toLong() * 16_000L) > (limit * 65L / 100L)
            android.util.Log.i(
                "PanaFixed[TRANSFER]",
                "Video exceeded size limit on attempt $attempt/$maxAttempts (${res.outputBytes} > $limit bytes at ${currentHeight}p / ${currentBitrate / 1000}kbps); retrying at ${nextHeight}p / ${nextBitrate / 1000}kbps (cbr=true, removeAudio=$audioTooHeavy)"
            )
            currentBitrate = nextBitrate
            currentHeight = nextHeight
            useCbr = true
            if (audioTooHeavy) removeAudio = true
        }
        return lastResult
    }
}
