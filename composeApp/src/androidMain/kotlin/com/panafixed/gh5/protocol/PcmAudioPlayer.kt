package com.panafixed.gh5.protocol

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

actual class PcmAudioPlayer actual constructor(sampleRateHz: Int) {
    private val lock = Any()
    private var track: AudioTrack? = null
    private var paused = false
    private var closed = false

    init {
        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRateHz,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufferSize = maxOf(minBuf, 4096)
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRateHz)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .also { it.play() }
        }
    }

    actual fun writePcm16(samples: ShortArray, count: Int) {
        if (count <= 0) return
        val n = count.coerceAtMost(samples.size)
        synchronized(lock) {
            if (closed || paused) return
            val activeTrack = track ?: return
            runCatching {
                activeTrack.write(samples, 0, n)
            }
        }
    }

    actual fun pause() {
        synchronized(lock) {
            if (closed) return
            paused = true
            runCatching {
                track?.pause()
                track?.flush()
            }
        }
    }

    actual fun resume() {
        synchronized(lock) {
            if (closed) return
            paused = false
            runCatching {
                track?.play()
            }
        }
    }

    actual fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            val t = track
            track = null
            runCatching {
                t?.pause()
                t?.flush()
                t?.stop()
                t?.release()
            }
        }
    }
}
