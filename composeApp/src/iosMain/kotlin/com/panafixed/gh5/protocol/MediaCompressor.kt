package com.panafixed.gh5.protocol

import kotlin.concurrent.AtomicInt
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVEncoderBitRateKey
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVLinearPCMIsNonInterleaved
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.AVFoundation.AVAssetExportPresetPassthrough
import platform.AVFoundation.AVAssetExportSession
import platform.AVFoundation.AVAssetExportSessionStatusCancelled
import platform.AVFoundation.AVAssetExportSessionStatusCompleted
import platform.AVFoundation.AVAssetReader
import platform.AVFoundation.AVAssetReaderStatusFailed
import platform.AVFoundation.AVAssetReaderStatusReading
import platform.AVFoundation.AVAssetReaderTrackOutput
import platform.AVFoundation.AVAssetTrack
import platform.AVFoundation.AVAssetWriter
import platform.AVFoundation.AVAssetWriterInput
import platform.AVFoundation.AVAssetWriterStatusCompleted
import platform.AVFoundation.AVAssetWriterStatusFailed
import platform.AVFoundation.AVAssetWriterStatusWriting
import platform.AVFoundation.AVFileTypeMPEG4
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVURLAssetPreferPreciseDurationAndTimingKey
import platform.AVFoundation.AVVideoAverageBitRateKey
import platform.AVFoundation.AVVideoCodecKey
import platform.AVFoundation.AVVideoCodecTypeH264
import platform.AVFoundation.AVVideoCompressionPropertiesKey
import platform.AVFoundation.AVVideoExpectedSourceFrameRateKey
import platform.AVFoundation.AVVideoHeightKey
import platform.AVFoundation.AVVideoProfileLevelH264HighAutoLevel
import platform.AVFoundation.AVVideoProfileLevelKey
import platform.AVFoundation.AVVideoScalingModeKey
import platform.AVFoundation.AVVideoScalingModeResizeAspect
import platform.AVFoundation.AVVideoWidthKey
import platform.AVFoundation.naturalSize
import platform.AVFoundation.nominalFrameRate
import platform.AVFoundation.preferredTransform
import platform.AVFoundation.supportedFileTypes
import platform.AVFoundation.timeRange
import platform.AVFoundation.tracksWithMediaType
import platform.AVFoundation.transform
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.CoreFoundation.CFRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeApplyAffineTransform
import platform.CoreGraphics.CGSizeMake
import platform.CoreMedia.CMTime
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.CoreMedia.CMTimeRange
import platform.CoreMedia.CMTimeRangeMake
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.writeToFile
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.darwin.dispatch_async
import platform.darwin.dispatch_group_create
import platform.darwin.dispatch_group_enter
import platform.darwin.dispatch_group_leave
import platform.darwin.dispatch_group_notify
import platform.darwin.dispatch_group_t
import platform.darwin.dispatch_queue_create
import platform.darwin.dispatch_queue_t

@OptIn(ExperimentalForeignApi::class)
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
        try {
            val decoded = UIImage.imageWithContentsOfFile(inputPath)
                ?: return@withContext CompressionResult(false, note = "Unable to decode image")

            val (ptW, ptH) = decoded.size.useContents { width to height }
            val imgScale = decoded.scale.takeIf { it > 0.0 } ?: 1.0
            val srcW = (ptW * imgScale).roundToInt()
            val srcH = (ptH * imgScale).roundToInt()
            if (srcW <= 0 || srcH <= 0) {
                return@withContext CompressionResult(false, note = "Unable to decode image")
            }

            val maxDim = preset.maxImageDimension.takeIf { it > 0 } ?: max(srcW, srcH)
            val scale = if (max(srcW, srcH) > maxDim) {
                maxDim.toDouble() / max(srcW, srcH).toDouble()
            } else {
                1.0
            }
            val targetW = (srcW * scale).roundToInt().coerceAtLeast(1)
            val targetH = (srcH * scale).roundToInt().coerceAtLeast(1)

            // Normalize to scale=1.0 pixel coordinates whenever resizing or source has non-unit scale.
            var current = if (scale < 1.0 || imgScale != 1.0) {
                autoreleasepool { renderScaledUiImage(decoded, targetW, targetH) }
            } else {
                decoded
            }

            ensureParentDirectory(outputPath)
            deleteFileQuietly(outputPath)

            var quality = preset.jpegQuality
            while (true) {
                var writtenBytes = 0L
                var fitsLimit = false
                autoreleasepool {
                    val jpegData = UIImageJPEGRepresentation(current, (quality / 100.0).coerceIn(0.0, 1.0))
                        ?: error("Failed to encode JPEG")
                    check(jpegData.writeToFile(outputPath, atomically = true)) {
                        "Failed to write compressed image"
                    }
                    writtenBytes = fileSizeBytes(outputPath).takeIf { it > 0L } ?: jpegData.length.toLong()
                    fitsLimit = !preset.custom || writtenBytes <= checkNotNull(preset.maxBytes)
                }
                if (fitsLimit) break
                if (quality > 60) {
                    quality -= 8
                } else {
                    val (curW, curH) = current.size.useContents { width.roundToInt() to height.roundToInt() }
                    check(curW > 1 && curH > 1) { "Image cannot be scaled smaller" }
                    val nextW = (curW * 3 / 4).coerceAtLeast(1)
                    val nextH = (curH * 3 / 4).coerceAtLeast(1)
                    current = autoreleasepool { renderScaledUiImage(current, nextW, nextH) }
                    quality = 84
                }
            }

            CompressionResult(
                success = true,
                outputPath = outputPath,
                outputBytes = fileSizeBytes(outputPath)
            )
        } catch (ce: CancellationException) {
            deleteFileQuietly(outputPath)
            throw ce
        } catch (err: Throwable) {
            deleteFileQuietly(outputPath)
            CompressionResult(false, note = err.message)
        }
    }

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
        if (!NSFileManager.defaultManager.fileExistsAtPath(inputPath) || fileSizeBytes(inputPath) <= 0L) {
            return CompressionResult(
                success = false,
                outputPath = outputPath,
                outputBytes = 0L,
                note = "Input video file missing or empty"
            )
        }

        val asset = AVURLAsset.URLAssetWithURL(
            URL = NSURL.fileURLWithPath(inputPath),
            options = mapOf(AVURLAssetPreferPreciseDurationAndTimingKey to true)
        )

        val assetDurationSec = CMTimeGetSeconds(asset.duration)
        val actualDurationMs = if (assetDurationSec.isFinite() && assetDurationSec > 0.0) {
            (assetDurationSec * 1000.0).toLong()
        } else {
            durationSec?.times(1000L)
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
            ((end - safeTrimStartMs + 999L) / 1000L).coerceAtLeast(1L).toInt()
        }
        val initialBitrate = preset.maxBytes?.let { limit ->
            calculateTargetVideoBitrateBps(limit, checkNotNull(targetDurationSec)).toInt()
        }

        val timescale = 600
        val trimStartTime = if (hasTrim) CMTimeMakeWithSeconds(safeTrimStartMs / 1000.0, timescale) else null
        val trimTimeRange = if (hasTrim && trimStartTime != null) {
            val endMs = safeTrimEndMs ?: actualDurationMs
            val durationTime = if (endMs != null && endMs > safeTrimStartMs) {
                CMTimeMakeWithSeconds((endMs - safeTrimStartMs) / 1000.0, timescale)
            } else if (assetDurationSec.isFinite() && assetDurationSec > safeTrimStartMs / 1000.0) {
                CMTimeMakeWithSeconds(assetDurationSec - safeTrimStartMs / 1000.0, timescale)
            } else {
                null
            }
            durationTime?.let { CMTimeRangeMake(start = trimStartTime, duration = it) }
        } else {
            null
        }

        val useFastTrim = hasTrim && preset == ExportPreset.ORIGINAL_ONLY && preset.maxVideoHeight == 0
        if (useFastTrim) {
            val (fastResult, canFallbackToTranscode) = runPassthroughTrim(
                asset = asset,
                outputPath = outputPath,
                trimTimeRange = trimTimeRange
            )
            if (fastResult.success || !canFallbackToTranscode) {
                return fastResult
            }
        }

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

        val limit = preset.maxBytes
        var currentHeight = initialHeightForBitrate(preset.maxVideoHeight, initialBitrate)
        var currentBitrate = initialBitrate
        var removeAudio = false
        val maxAttempts = if (limit != null && initialBitrate != null) 5 else 1
        var lastResult = CompressionResult(false, note = "Video transcode did not run")

        for (attempt in 1..maxAttempts) {
            val res = runAvAssetTranscode(
                asset = asset,
                outputPath = outputPath,
                trimStartTime = trimStartTime,
                trimTimeRange = trimTimeRange,
                targetBitrate = currentBitrate,
                maxHeight = currentHeight,
                removeAudio = removeAudio
            )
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
            println(
                "PanaFixed[TRANSFER]: Video exceeded size limit on attempt $attempt/$maxAttempts " +
                    "(${res.outputBytes} > $limit bytes at ${currentHeight}p / ${currentBitrate / 1000}kbps); " +
                    "retrying at ${nextHeight}p / ${nextBitrate / 1000}kbps (removeAudio=$audioTooHeavy)"
            )
            currentBitrate = nextBitrate
            currentHeight = nextHeight
            if (audioTooHeavy) removeAudio = true
        }
        return lastResult
    }

    /** Renders [image] into an upright pixel buffer of exact dimensions [width] x [height] at scale 1.0. */
    private fun renderScaledUiImage(image: UIImage, width: Int, height: Int): UIImage {
        val format = UIGraphicsImageRendererFormat.defaultFormat().apply {
            scale = 1.0
            opaque = true
        }
        val renderer = UIGraphicsImageRenderer(
            size = CGSizeMake(width.toDouble(), height.toDouble()),
            format = format
        )
        return renderer.imageWithActions { _ ->
            image.drawInRect(CGRectMake(0.0, 0.0, width.toDouble(), height.toDouble()))
        }
    }

    /** Fast remuxed trim via [AVAssetExportPresetPassthrough]; returns result and whether transcode fallback is safe. */
    private suspend fun runPassthroughTrim(
        asset: AVURLAsset,
        outputPath: String,
        trimTimeRange: CValue<CMTimeRange>?
    ): Pair<CompressionResult, Boolean> {
        withContext(Dispatchers.IO) {
            ensureParentDirectory(outputPath)
            deleteFileQuietly(outputPath)
        }
        val session = AVAssetExportSession(
            asset = asset,
            presetName = AVAssetExportPresetPassthrough
        ) ?: return CompressionResult(false, outputPath, 0L, "AVAssetExportSession unavailable") to true

        if (AVFileTypeMPEG4 !in session.supportedFileTypes) {
            return CompressionResult(false, outputPath, 0L, "Passthrough MP4 export unsupported for asset") to true
        }
        session.outputURL = NSURL.fileURLWithPath(outputPath)
        session.outputFileType = AVFileTypeMPEG4
        session.shouldOptimizeForNetworkUse = true
        if (trimTimeRange != null) {
            session.timeRange = trimTimeRange
        }

        return suspendCancellableCoroutine { continuation ->
            val resumed = AtomicInt(0)
            continuation.invokeOnCancellation {
                session.cancelExport()
                deleteFileQuietly(outputPath)
            }
            session.exportAsynchronouslyWithCompletionHandler {
                if (!resumed.compareAndSet(0, 1)) return@exportAsynchronouslyWithCompletionHandler
                when (session.status) {
                    AVAssetExportSessionStatusCompleted -> {
                        val bytes = fileSizeBytes(outputPath)
                        if (bytes > 0L) {
                            continuation.resume(
                                CompressionResult(
                                    success = true,
                                    outputPath = outputPath,
                                    outputBytes = bytes,
                                    note = "Fast-trimmed (remuxed)"
                                ) to false
                            )
                        } else {
                            deleteFileQuietly(outputPath)
                            continuation.resume(
                                CompressionResult(false, outputPath, 0L, "Passthrough export produced empty file") to true
                            )
                        }
                    }
                    AVAssetExportSessionStatusCancelled -> {
                        deleteFileQuietly(outputPath)
                        continuation.resume(
                            CompressionResult(false, outputPath, 0L, "Export cancelled") to false
                        )
                    }
                    else -> {
                        val errMsg = session.error?.localizedDescription ?: "Passthrough export failed"
                        deleteFileQuietly(outputPath)
                        continuation.resume(
                            CompressionResult(false, outputPath, 0L, errMsg) to true
                        )
                    }
                }
            }
        }
    }

    /** Hardware-accelerated H.264 + AAC transcode using [AVAssetReader] and [AVAssetWriter]. */
    private suspend fun runAvAssetTranscode(
        asset: AVURLAsset,
        outputPath: String,
        trimStartTime: CValue<CMTime>?,
        trimTimeRange: CValue<CMTimeRange>?,
        targetBitrate: Int?,
        maxHeight: Int,
        removeAudio: Boolean
    ): CompressionResult {
        withContext(Dispatchers.IO) {
            ensureParentDirectory(outputPath)
            deleteFileQuietly(outputPath)
        }

        val videoTrack = asset.tracksWithMediaType(AVMediaTypeVideo).firstOrNull() as? AVAssetTrack
            ?: return CompressionResult(false, outputPath, 0L, "No video track found")
        val audioTrack = if (!removeAudio) {
            asset.tracksWithMediaType(AVMediaTypeAudio).firstOrNull() as? AVAssetTrack
        } else {
            null
        }

        val (natW, natH) = videoTrack.naturalSize.useContents { width to height }
        if (natW <= 0.0 || natH <= 0.0) {
            return CompressionResult(false, outputPath, 0L, "Invalid video dimensions")
        }
        val preferredTransform = videoTrack.preferredTransform
        val dispH = CGSizeApplyAffineTransform(videoTrack.naturalSize, preferredTransform)
            .useContents { abs(height) }
        val effectiveDispH = if (dispH > 0.0) dispH else natH
        val scale = if (maxHeight > 0 && effectiveDispH > maxHeight.toDouble()) {
            maxHeight.toDouble() / effectiveDispH
        } else {
            1.0
        }
        val outStorageW = makeEven((natW * scale).roundToInt())
        val outStorageH = makeEven((natH * scale).roundToInt())

        val reader = memScoped {
            val errPtr = alloc<ObjCObjectVar<NSError?>>()
            AVAssetReader.assetReaderWithAsset(asset, errPtr.ptr)
                ?: return CompressionResult(
                    false,
                    outputPath,
                    0L,
                    errPtr.value?.localizedDescription ?: "Failed to create AVAssetReader"
                )
        }
        if (trimTimeRange != null) {
            reader.timeRange = trimTimeRange
        }

        val writer = memScoped {
            val errPtr = alloc<ObjCObjectVar<NSError?>>()
            AVAssetWriter.assetWriterWithURL(
                outputURL = NSURL.fileURLWithPath(outputPath),
                fileType = AVFileTypeMPEG4,
                error = errPtr.ptr
            ) ?: return CompressionResult(
                false,
                outputPath,
                0L,
                errPtr.value?.localizedDescription ?: "Failed to create AVAssetWriter"
            )
        }
        writer.shouldOptimizeForNetworkUse = true

        val videoReaderOutput = AVAssetReaderTrackOutput(
            track = videoTrack,
            outputSettings = mapOf<Any?, Any?>(
                kCVPixelBufferPixelFormatTypeKey to kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange.toInt()
            )
        ).apply {
            alwaysCopiesSampleData = false
        }
        if (!reader.canAddOutput(videoReaderOutput)) {
            return CompressionResult(false, outputPath, 0L, "Cannot add video reader output")
        }
        reader.addOutput(videoReaderOutput)

        val compressionProps = buildMap<Any?, Any?> {
            if (targetBitrate != null) {
                put(AVVideoAverageBitRateKey, targetBitrate)
            }
            put(AVVideoProfileLevelKey, AVVideoProfileLevelH264HighAutoLevel)
            val fps = videoTrack.nominalFrameRate
            if (fps > 0f) {
                put(AVVideoExpectedSourceFrameRateKey, fps.toDouble())
            }
        }
        val videoWriterInput = AVAssetWriterInput(
            mediaType = AVMediaTypeVideo,
            outputSettings = mapOf<Any?, Any?>(
                AVVideoCodecKey to AVVideoCodecTypeH264,
                AVVideoWidthKey to outStorageW,
                AVVideoHeightKey to outStorageH,
                AVVideoScalingModeKey to AVVideoScalingModeResizeAspect,
                AVVideoCompressionPropertiesKey to compressionProps
            )
        ).apply {
            expectsMediaDataInRealTime = false
            transform = preferredTransform
        }
        if (!writer.canAddInput(videoWriterInput)) {
            return CompressionResult(false, outputPath, 0L, "Cannot add video writer input")
        }
        writer.addInput(videoWriterInput)

        var audioReaderOutput: AVAssetReaderTrackOutput? = null
        var audioWriterInput: AVAssetWriterInput? = null
        if (audioTrack != null) {
            val candidateReaderOutput = AVAssetReaderTrackOutput(
                track = audioTrack,
                outputSettings = mapOf<Any?, Any?>(
                    AVFormatIDKey to kAudioFormatLinearPCM.toInt(),
                    AVLinearPCMBitDepthKey to 16,
                    AVLinearPCMIsBigEndianKey to false,
                    AVLinearPCMIsFloatKey to false,
                    AVLinearPCMIsNonInterleaved to false,
                    AVSampleRateKey to 48000.0,
                    AVNumberOfChannelsKey to 2
                )
            ).apply {
                alwaysCopiesSampleData = false
            }
            val candidateWriterInput = AVAssetWriterInput(
                mediaType = AVMediaTypeAudio,
                outputSettings = mapOf<Any?, Any?>(
                    AVFormatIDKey to kAudioFormatMPEG4AAC.toInt(),
                    AVSampleRateKey to 48000.0,
                    AVNumberOfChannelsKey to 2,
                    AVEncoderBitRateKey to 128_000
                )
            ).apply {
                expectsMediaDataInRealTime = false
            }
            if (reader.canAddOutput(candidateReaderOutput) && writer.canAddInput(candidateWriterInput)) {
                reader.addOutput(candidateReaderOutput)
                writer.addInput(candidateWriterInput)
                audioReaderOutput = candidateReaderOutput
                audioWriterInput = candidateWriterInput
            }
        }

        if (!reader.startReading()) {
            return CompressionResult(
                false,
                outputPath,
                0L,
                reader.error?.localizedDescription ?: "Failed to start AVAssetReader"
            )
        }
        if (!writer.startWriting()) {
            reader.cancelReading()
            deleteFileQuietly(outputPath)
            return CompressionResult(
                false,
                outputPath,
                0L,
                writer.error?.localizedDescription ?: "Failed to start AVAssetWriter"
            )
        }

        // Align writer session start with the trimmed reader start time so no leading gap is written.
        writer.startSessionAtSourceTime(trimStartTime ?: CMTimeMake(0L, 600))

        return suspendCancellableCoroutine { continuation ->
            val cancelled = AtomicInt(0)
            val resumed = AtomicInt(0)
            val videoLeft = AtomicInt(0)
            val audioLeft = AtomicInt(0)
            val videoQueue = dispatch_queue_create("com.panafixed.gh5.videoWriter", null)
            val audioQueue = dispatch_queue_create("com.panafixed.gh5.audioWriter", null)
            val notifyQueue = dispatch_queue_create("com.panafixed.gh5.exportNotify", null)
            val group = dispatch_group_create()

            fun finishWith(result: CompressionResult) {
                if (resumed.compareAndSet(0, 1)) {
                    continuation.resume(result)
                }
            }

            fun leaveGroupOnce(flag: AtomicInt) {
                if (flag.compareAndSet(0, 1)) {
                    dispatch_group_leave(group)
                }
            }

            continuation.invokeOnCancellation {
                cancelled.value = 1
                dispatch_async(notifyQueue) {
                    reader.cancelReading()
                    writer.cancelWriting()
                    deleteFileQuietly(outputPath)
                }
                dispatch_async(videoQueue) { leaveGroupOnce(videoLeft) }
                if (audioReaderOutput != null && audioWriterInput != null) {
                    dispatch_async(audioQueue) { leaveGroupOnce(audioLeft) }
                }
            }

            pumpTrackToWriterInput(
                reader = reader,
                readerOutput = videoReaderOutput,
                writerInput = videoWriterInput,
                queue = videoQueue,
                group = group,
                leftFlag = videoLeft,
                cancelled = cancelled,
                leaveGroupOnce = ::leaveGroupOnce
            )

            if (audioReaderOutput != null && audioWriterInput != null) {
                pumpTrackToWriterInput(
                    reader = reader,
                    readerOutput = audioReaderOutput,
                    writerInput = audioWriterInput,
                    queue = audioQueue,
                    group = group,
                    leftFlag = audioLeft,
                    cancelled = cancelled,
                    leaveGroupOnce = ::leaveGroupOnce
                )
            }

            dispatch_group_notify(group, notifyQueue) {
                if (cancelled.value != 0 || !continuation.isActive) {
                    deleteFileQuietly(outputPath)
                    return@dispatch_group_notify
                }
                if (reader.status == AVAssetReaderStatusFailed || writer.status == AVAssetWriterStatusFailed) {
                    val errMsg = writer.error?.localizedDescription
                        ?: reader.error?.localizedDescription
                        ?: "Video transcode failed"
                    reader.cancelReading()
                    if (writer.status == AVAssetWriterStatusWriting) {
                        writer.cancelWriting()
                    }
                    deleteFileQuietly(outputPath)
                    finishWith(CompressionResult(false, outputPath, 0L, errMsg))
                    return@dispatch_group_notify
                }
                writer.finishWritingWithCompletionHandler {
                    if (cancelled.value != 0 || !continuation.isActive) {
                        deleteFileQuietly(outputPath)
                        return@finishWritingWithCompletionHandler
                    }
                    if (writer.status == AVAssetWriterStatusCompleted) {
                        val bytes = fileSizeBytes(outputPath)
                        if (bytes > 0L) {
                            val note = if (maxHeight > 0) "Transcoded to ${maxHeight}p H.264" else "Transcoded to H.264"
                            finishWith(CompressionResult(true, outputPath, bytes, note))
                        } else {
                            deleteFileQuietly(outputPath)
                            finishWith(
                                CompressionResult(false, outputPath, 0L, "Transcoded video file is missing or empty")
                            )
                        }
                    } else {
                        val errMsg = writer.error?.localizedDescription ?: "Video transcode failed"
                        deleteFileQuietly(outputPath)
                        finishWith(CompressionResult(false, outputPath, 0L, errMsg))
                    }
                }
            }
        }
    }

    private fun pumpTrackToWriterInput(
        reader: AVAssetReader,
        readerOutput: AVAssetReaderTrackOutput,
        writerInput: AVAssetWriterInput,
        queue: dispatch_queue_t,
        group: dispatch_group_t,
        leftFlag: AtomicInt,
        cancelled: AtomicInt,
        leaveGroupOnce: (AtomicInt) -> Unit
    ) {
        dispatch_group_enter(group)
        writerInput.requestMediaDataWhenReadyOnQueue(queue) {
            if (leftFlag.value != 0) return@requestMediaDataWhenReadyOnQueue
            autoreleasepool {
                while (writerInput.readyForMoreMediaData) {
                    if (cancelled.value != 0) {
                        leaveGroupOnce(leftFlag)
                        break
                    }
                    if (reader.status != AVAssetReaderStatusReading) {
                        writerInput.markAsFinished()
                        leaveGroupOnce(leftFlag)
                        break
                    }
                    val sampleBuffer = readerOutput.copyNextSampleBuffer()
                    if (sampleBuffer != null) {
                        val appended = try {
                            writerInput.appendSampleBuffer(sampleBuffer)
                        } finally {
                            CFRelease(sampleBuffer)
                        }
                        if (!appended) {
                            reader.cancelReading()
                            writerInput.markAsFinished()
                            leaveGroupOnce(leftFlag)
                            break
                        }
                    } else {
                        writerInput.markAsFinished()
                        leaveGroupOnce(leftFlag)
                        break
                    }
                }
            }
        }
    }

    private fun makeEven(value: Int): Int = (value.coerceAtLeast(2) / 2) * 2

    private fun ensureParentDirectory(path: String) {
        val parentUrl = NSURL.fileURLWithPath(path).URLByDeletingLastPathComponent ?: return
        NSFileManager.defaultManager.createDirectoryAtURL(
            url = parentUrl,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
    }

    private fun deleteFileQuietly(path: String) {
        val fm = NSFileManager.defaultManager
        if (fm.fileExistsAtPath(path)) {
            fm.removeItemAtPath(path, error = null)
        }
    }

    private fun fileSizeBytes(path: String): Long {
        val fm = NSFileManager.defaultManager
        if (!fm.fileExistsAtPath(path)) return 0L
        val attrs = fm.attributesOfItemAtPath(path, error = null) ?: return 0L
        return (attrs[NSFileSize] as? NSNumber)?.longLongValue ?: 0L
    }
}
