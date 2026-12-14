package com.panafixed.gh5.protocol

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

actual class PcmAudioPlayer actual constructor(sampleRateHz: Int) {
    private val lock = Any()
    private var line: SourceDataLine? = null
    private var paused = false
    private var closed = false
    private var byteBuffer = ByteArray(0)

    init {
        runCatching {
            val format = AudioFormat(
                sampleRateHz.toFloat(),
                16,
                1,
                true,
                false
            )
            val info = DataLine.Info(SourceDataLine::class.java, format)
            if (AudioSystem.isLineSupported(info)) {
                val dataLine = AudioSystem.getLine(info) as SourceDataLine
                dataLine.open(format)
                dataLine.start()
                line = dataLine
            }
        }
    }

    actual fun writePcm16(samples: ShortArray, count: Int) {
        if (count <= 0) return
        val n = count.coerceAtMost(samples.size)
        synchronized(lock) {
            if (closed || paused) return
            val activeLine = line ?: return
            val bytesNeeded = n * 2
            if (byteBuffer.size < bytesNeeded) {
                byteBuffer = ByteArray(bytesNeeded)
            }
            for (i in 0 until n) {
                val sample = samples[i].toInt()
                byteBuffer[i * 2] = (sample and 0xFF).toByte()
                byteBuffer[i * 2 + 1] = ((sample ushr 8) and 0xFF).toByte()
            }
            runCatching {
                activeLine.write(byteBuffer, 0, bytesNeeded)
            }
        }
    }

    actual fun pause() {
        synchronized(lock) {
            if (closed) return
            paused = true
            runCatching {
                line?.stop()
                line?.flush()
            }
        }
    }

    actual fun resume() {
        synchronized(lock) {
            if (closed) return
            paused = false
            runCatching {
                line?.start()
            }
        }
    }

    actual fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            val l = line
            line = null
            runCatching {
                l?.stop()
                l?.flush()
                l?.close()
            }
        }
    }
}
