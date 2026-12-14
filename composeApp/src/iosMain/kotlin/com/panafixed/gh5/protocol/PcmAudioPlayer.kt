package com.panafixed.gh5.protocol

actual class PcmAudioPlayer actual constructor(sampleRateHz: Int) {
    actual fun writePcm16(samples: ShortArray, count: Int) = Unit
    actual fun pause() = Unit
    actual fun resume() = Unit
    actual fun close() = Unit
}
