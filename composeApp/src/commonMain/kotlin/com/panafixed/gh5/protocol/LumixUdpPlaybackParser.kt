package com.panafixed.gh5.protocol

data class UdpPlaybackPacket(
    val jpegBytes: ByteArray?,
    val orientationDegrees: Int,
    val pts45k: Long,
    val audioChunks: List<ByteArray>
)

/**
 * Parses Panasonic Lumix on-camera UDP video playback (`playcmd` / `liveview_av_mix`)
 * datagrams (big-endian 32-byte header + extended header + MJPEG/G.711/AV-Mix payload)
 * and decodes ITU-T G.711 u-law audio bytes into 16-bit linear PCM.
 */
object LumixUdpPlaybackParser {
    const val PACKET_TYPE_VIDEO_MJPEG = 33
    const val PACKET_TYPE_AUDIO_G711 = 97
    const val PACKET_TYPE_AV_MIX = 68

    private val MU_LAW_DECODE_TABLE: ShortArray = ShortArray(256) { index ->
        val u = index.inv() and 0xFF
        val sign = u and 0x80
        val exponent = (u ushr 4) and 0x07
        val mantissa = u and 0x0F
        val magnitude = (((mantissa shl 3) + 0x84) shl exponent) - 0x84
        (if (sign != 0) -magnitude else magnitude).toShort()
    }

    fun decodeMuLaw(bytes: ByteArray, offset: Int, length: Int): ShortArray {
        val start = offset.coerceIn(0, bytes.size)
        val count = length.coerceIn(0, bytes.size - start)
        return ShortArray(count) { i ->
            MU_LAW_DECODE_TABLE[bytes[start + i].toInt() and 0xFF]
        }
    }

    fun parsePacket(packet: ByteArray, length: Int = packet.size): UdpPlaybackPacket? {
        if (length < 32 || length > packet.size) return null

        val totalLen = readUint16Be(packet, 0)
        if (totalLen < 32 || totalLen > length) return null

        val packetType = packet[16].toInt() and 0xFF
        val pts45k = readInt32Be(packet, 18).toLong()
        val extLen = readUint16Be(packet, 30)

        val payloadOffset = 32 + extLen
        if (payloadOffset > totalLen) return null

        val orientationDegrees = if (extLen >= 11 && 42 < totalLen) {
            when (packet[42].toInt() and 0xFF) {
                3 -> 180
                6 -> 90
                8 -> 270
                else -> 0
            }
        } else {
            0
        }

        return when (packetType) {
            PACKET_TYPE_VIDEO_MJPEG -> {
                if (payloadOffset >= totalLen) return null
                UdpPlaybackPacket(
                    jpegBytes = packet.copyOfRange(payloadOffset, totalLen),
                    orientationDegrees = orientationDegrees,
                    pts45k = pts45k,
                    audioChunks = emptyList()
                )
            }

            PACKET_TYPE_AUDIO_G711 -> {
                if (payloadOffset >= totalLen) return null
                UdpPlaybackPacket(
                    jpegBytes = null,
                    orientationDegrees = orientationDegrees,
                    pts45k = pts45k,
                    audioChunks = listOf(packet.copyOfRange(payloadOffset, totalLen))
                )
            }

            PACKET_TYPE_AV_MIX -> {
                if (payloadOffset + 2 > totalLen) return null
                val jpegLen = readUint16Be(packet, payloadOffset)
                val jpegStart = payloadOffset + 2
                val jpegEnd = jpegStart + jpegLen
                if (jpegEnd > totalLen) return null

                val jpegBytes = if (jpegLen > 0) packet.copyOfRange(jpegStart, jpegEnd) else null
                var q = jpegEnd
                val audioChunks = mutableListOf<ByteArray>()
                if (q < totalLen) {
                    val audioCount = packet[q].toInt() and 0xFF
                    q += 1
                    for (i in 0 until audioCount) {
                        if (q + 10 > totalLen) break
                        val audioLen = readUint16Be(packet, q)
                        // bytes q+2..q+5: audioPts (i32), bytes q+6..q+9: 4 reserved bytes
                        q += 10
                        if (q + audioLen > totalLen) break
                        if (audioLen > 0) {
                            audioChunks += packet.copyOfRange(q, q + audioLen)
                        }
                        q += audioLen
                    }
                }
                UdpPlaybackPacket(
                    jpegBytes = jpegBytes,
                    orientationDegrees = orientationDegrees,
                    pts45k = pts45k,
                    audioChunks = audioChunks
                )
            }

            else -> null
        }
    }

    private fun readUint16Be(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun readInt32Be(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)
}
