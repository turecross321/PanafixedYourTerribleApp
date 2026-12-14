package com.panafixed.gh5.protocol

expect class PcmAudioPlayer(sampleRateHz: Int = 8000) {
    fun writePcm16(samples: ShortArray, count: Int)
    fun pause()
    fun resume()
    fun close()
}
