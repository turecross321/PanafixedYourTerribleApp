package com.panafixed.gh5.protocol

/**
 * Decodes Panasonic Lumix UDP Live View packets (big-endian 32-byte common header
 * + variable extension header + JPEG/G.711 payload).
 */
class LumixUdpLiveViewParser {
    private var frameCounter = 0L
    private var lastHistogram: List<Int> = emptyList()
    private var lastAfBoxes: List<AfBox> = emptyList()

    fun parsePacket(packet: ByteArray, length: Int = packet.size): LiveViewFrame? {
        if (length < 32 || length > packet.size) return null

        val totalLen = readUint16Be(packet, 0)
        if (totalLen < 32 || totalLen > length) return null

        val payloadType = packet[16].toInt() and 0xFF
        val pts45k = readUint32Be(packet, 18)
        val extLen = readUint16Be(packet, 30)

        if (payloadType != PAYLOAD_JPEG) {
            return null
        }

        val jpegStart = 32 + extLen
        if (jpegStart >= totalLen) return null

        var orientation = 0
        var paused = false
        var afBoxes = lastAfBoxes
        var histogram = lastHistogram

        if (extLen >= 12) {
            val extType = readInt16Be(packet, 32)
            val stateByte = packet[43].toInt() and 0xFF
            paused = stateByte == 7

            val exifRot = packet[42].toInt() and 0xFF
            orientation = when (exifRot) {
                3 -> 180
                6 -> 90
                8 -> 270
                else -> 0
            }
            val stride = if (extType == 10 || extType == 12) 16 else 12
            if (extLen >= 16 && (extType == 1 || extType in 5..6 || extType in 8..10 || extType == 12)) {
                val boxCount = packet[47].toInt() and 0xFF
                val parsedBoxes = mutableListOf<AfBox>()
                var cursor = 48
                if (cursor + boxCount * stride <= jpegStart) {
                    repeat(boxCount) {
                        val x1 = readUint16Be(packet, cursor).coerceIn(0, 1000)
                        val y1 = readUint16Be(packet, cursor + 2).coerceIn(0, 1000)
                        val x2 = readUint16Be(packet, cursor + 4).coerceIn(0, 1000)
                        val y2 = readUint16Be(packet, cursor + 6).coerceIn(0, 1000)
                        val green = packet[cursor + 9].toInt() and 0xFF
                        if (x2 > x1 && y2 > y1) {
                            parsedBoxes += AfBox(
                                xPerMille = x1,
                                yPerMille = y1,
                                widthPerMille = x2 - x1,
                                heightPerMille = y2 - y1,
                                isFocused = green >= 128
                            )
                        }
                        cursor += stride
                    }
                    afBoxes = parsedBoxes
                    lastAfBoxes = parsedBoxes
                    // Type 1 updates AF only. Preserve the most recent full histogram.
                    if (extType != 1 && cursor + 44 <= jpegStart) {
                        val count = packet[cursor + 43].toInt() and 0xFF
                        if (cursor + 44 + count <= jpegStart) {
                            histogram = List(count) { packet[cursor + 44 + it].toInt() and 0xFF }
                            lastHistogram = histogram
                        }
                    }
                }
            }
        }

        val jpegBytes = packet.copyOfRange(jpegStart, totalLen)
        frameCounter += 1
        return LiveViewFrame(
            frameNumber = frameCounter,
            jpegBytes = jpegBytes,
            pts45k = pts45k,
            orientationDegrees = orientation,
            afBoxes = afBoxes,
            histogramBins = histogram,
            isLiveViewPaused = paused
        )
    }

    private fun readUint16Be(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun readInt16Be(buf: ByteArray, offset: Int): Int {
        val u = readUint16Be(buf, offset)
        return if (u >= 0x8000) u - 0x10000 else u
    }

    private fun readUint32Be(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFF) shl 24) or
            ((buf[offset + 1].toLong() and 0xFF) shl 16) or
            ((buf[offset + 2].toLong() and 0xFF) shl 8) or
            (buf[offset + 3].toLong() and 0xFF)

    companion object {
        const val PAYLOAD_JPEG = 33
        const val PAYLOAD_AUDIO_G711 = 97
        const val PAYLOAD_MUXED = 68
    }
}
