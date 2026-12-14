package com.panafixed.gh5.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.FileImageOutputStream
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
            val src = ImageIO.read(File(inputPath))
                ?: return@withContext CompressionResult(false, note = "Unsupported image format")

            val maxDim = preset.maxImageDimension.takeIf { it > 0 } ?: max(src.width, src.height)
            val scale = if (max(src.width, src.height) > maxDim) {
                maxDim.toDouble() / max(src.width, src.height).toDouble()
            } else {
                1.0
            }
            val targetW = (src.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (src.height * scale).roundToInt().coerceAtLeast(1)

            var scaled = BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB)
            val g2d = scaled.createGraphics()
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g2d.drawImage(src, 0, 0, targetW, targetH, null)
            g2d.dispose()

            outFile.parentFile?.mkdirs()

            var quality = preset.jpegQuality
            while (true) {
                val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
                try {
                    val param = writer.defaultWriteParam.apply {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = quality / 100f
                    }
                    FileImageOutputStream(outFile).use { fios ->
                        writer.output = fios
                        writer.write(null, IIOImage(scaled, null, null), param)
                    }
                } finally {
                    writer.dispose()
                }
                if (!preset.custom || outFile.length() <= checkNotNull(preset.maxBytes)) break
                check(outFile.delete())
                if (quality > 60) quality -= 8 else {
                    val smaller = BufferedImage(scaled.width * 3 / 4, scaled.height * 3 / 4, BufferedImage.TYPE_INT_RGB)
                    val graphics = smaller.createGraphics()
                    graphics.drawImage(scaled, 0, 0, smaller.width, smaller.height, null)
                    graphics.dispose()
                    scaled = smaller
                    quality = 84
                }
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

    actual suspend fun compressVideo(
        inputPath: String,
        outputPath: String,
        preset: ExportPreset,
        durationSec: Int?,
        trimStartMs: Long?,
        trimEndMs: Long?
    ): CompressionResult = withContext(Dispatchers.IO) {
        val hasTrim = (trimStartMs ?: 0L) > 0L || trimEndMs != null
        if (!preset.supportsVideoCompression && !hasTrim) {
            return@withContext CompressionResult(false, note = "Preset does not support video compression")
        }
        val startMs = (trimStartMs ?: 0L).coerceAtLeast(0L)
        val endMs = trimEndMs?.takeIf { it > startMs }
        val effectiveDurationSec = if (hasTrim && endMs != null) {
            ((endMs - startMs) / 1000L).toInt().coerceAtLeast(1)
        } else {
            durationSec ?: 20
        }
        val targetBitrate = preset.maxBytes?.let { calculateTargetVideoBitrateBps(it, effectiveDurationSec) }
        val outFile = File(outputPath).apply { parentFile?.mkdirs() }

        runCatching {
            val cmd = buildList {
                addAll(listOf("ffmpeg", "-y", "-i", inputPath))
                if (hasTrim && startMs > 0L) {
                    addAll(listOf("-ss", String.format(java.util.Locale.US, "%.3f", startMs / 1000.0)))
                }
                if (hasTrim && endMs != null) {
                    addAll(listOf("-to", String.format(java.util.Locale.US, "%.3f", endMs / 1000.0)))
                }
                if (preset.maxVideoHeight > 0) {
                    addAll(listOf("-vf", "scale=-2:'min(${preset.maxVideoHeight},ih)'"))
                }
                addAll(listOf("-c:v", "libx264"))
                if (preset == ExportPreset.ORIGINAL_ONLY) addAll(listOf("-crf", "0"))
                if (targetBitrate != null) {
                    addAll(
                        listOf(
                            "-b:v", targetBitrate.toString(),
                            "-maxrate", targetBitrate.toString(),
                            "-bufsize", (targetBitrate * 2).toString()
                        )
                    )
                }
                addAll(
                    listOf(
                        "-preset", "veryfast",
                        "-c:a", "aac", "-b:a", "128k",
                        "-movflags", "+faststart",
                        outFile.absolutePath
                    )
                )
            }
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            val exit = proc.waitFor()
            if (exit == 0 && outFile.exists() && outFile.length() > 0L) {
                CompressionResult(
                    success = true,
                    outputPath = outFile.absolutePath,
                    outputBytes = outFile.length()
                )
            } else {
                runCatching { if (outFile.exists()) outFile.delete() }
                CompressionResult(false, note = "ffmpeg exited with code $exit")
            }
        }.getOrElse { err ->
            runCatching { if (outFile.exists()) outFile.delete() }
            CompressionResult(false, note = "ffmpeg unavailable: ${err.message}")
        }
    }
}
