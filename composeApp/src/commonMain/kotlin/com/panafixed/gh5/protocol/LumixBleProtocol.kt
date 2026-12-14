package com.panafixed.gh5.protocol

/**
 * Panasonic Lumix BLE GATT UUIDs and binary payload codecs,
 * verified against Panasonic Image App v1.10.30.
 */
object LumixBleProtocol {
    const val PANASONIC_COMPANY_ID = 0x003A
    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    // Primary Control Service
    const val SERVICE_CONTROL = "054ac620-3214-11e6-ac0d-0002a5d5c51b"
    const val CHAR_CLIENT_UUID = "8d08a420-3213-11e6-8aca-0002a5d5c51b"
    const val CHAR_DEVICE_NAME = "cd7a71a0-3213-11e6-8f56-0002a5d5c51b"
    const val CHAR_WAKE_STATUS = "69e4d998-54b7-40f5-a5f8-4cc236cd2347"
    const val CHAR_ACTION_MODE = "e182ec40-3213-11e6-ab07-0002a5d5c51b"
    const val CHAR_ACTION_RESULT_NOTIFY = "e182ec41-3213-11e6-ab07-0002a5d5c51b"
    const val CHAR_EVENT_NOTIFY = "e182ec43-3213-11e6-ab07-0002a5d5c51b"
    const val CHAR_SOFTAP_SSID = "e206a5c0-3214-11e6-afe4-0002a5d5c51b"
    const val CHAR_SOFTAP_PASS_ENC = "c97cf1a5-3c03-4290-8c1b-9e74b9500f54"
    const val CHAR_SOFTAP_PASS_LEGACY = "a09fad60-3215-11e6-bdc0-0002a5d5c51b"
    const val CHAR_SOFTAP_PASS_SEED = "03e23a31-a54c-40fa-a668-de9acdc910bb"

    // Wi-Fi Handover Service
    const val SERVICE_WIFI_HANDOVER = "5ae57260-3214-11e6-979e-0002a5d5c51b"
    const val CHAR_WIFI_MODE_CMD = "0d6f1880-3217-11e6-a4cb-0002a5d5c51b"
    const val CHAR_PHONE_STA_SSID = "18345be0-3217-11e6-b56c-0002a5d5c51b"
    const val CHAR_WIFI_NEGOTIATION_NOTIFY = "18345be1-3217-11e6-b56c-0002a5d5c51b"

    // Auto Transfer Service
    const val SERVICE_TRANSFER = "6b005f20-3214-11e6-a5ac-0002a5d5c51b"
    const val CHAR_CAMERA_IP = "e1392720-3215-11e6-a035-0002a5d5c51b"
    const val CHAR_AUTO_TRANSFER_NOTIFY = "48669da0-3217-11e6-b08d-0002a5d5c51b"

    // GPS & Time Sync Services
    const val SERVICE_GPS = "1d74afe0-3214-11e6-8ab4-0002a5d5c51b"
    const val CHAR_GPS_WRITE = "daff1bc0-3216-11e6-91c8-0002a5d5c51b"
    const val CHAR_GPS_REQ_NOTIFY = "37701b80-32a7-11e6-bb83-0002a5d5c51b"
    const val SERVICE_TIME = "34738720-3214-11e6-b66b-0002a5d5c51b"
    const val CHAR_TIME_WRITE = "ead55e60-3216-11e6-a42e-0002a5d5c51b"
    const val CHAR_TIME_REQ_NOTIFY = "4cf487c0-32a7-11e6-a50d-0002a5d5c51b"

    // BLE Remote Shutter Service
    const val SERVICE_REMOTE_SHUTTER = "7be5faae-475b-11e7-a919-92ebcb67fe33"
    const val CHAR_REMOTE_CMD = "7be5fd56-475b-11e7-a919-92ebcb67fe33"
    const val CHAR_REMOTE_STATUS_NOTIFY = "7be5fe6e-475b-11e7-a919-92ebcb67fe33"

    private const val FALLBACK_PASSWORD_XOR_KEY = 0x9031906CL

    enum class CameraBleState(val code: Int, val label: String) {
        NORMAL(0, "Awake"),
        SLEEP(1, "Sleeping"),
        WAKEUP(2, "Waking Up"),
        PAIRING(3, "Pairing Mode"),
        SLEEP_POW_OFF(4, "Standby (Off)"),
        SLEEP_POW_ON(5, "Standby (Wake Ready)"),
        SLEEP_POW_OFF_FAST(6, "Fast Standby (Off)"),
        SLEEP_POW_ON_FAST(7, "Fast Standby (Wake Ready)"),
        UNKNOWN(-1, "Unknown");

        val isFastStandby: Boolean
            get() = this == SLEEP_POW_OFF_FAST || this == SLEEP_POW_ON_FAST

        companion object {
            fun fromCode(code: Int): CameraBleState =
                entries.firstOrNull { it.code == code } ?: UNKNOWN
        }
    }

    data class BleCameraAdvertisement(
        val state: CameraBleState,
        val publicAddressKey: String,
        val normalizedCameraId: String = ""
    )

    fun parseManufacturerData(data: ByteArray, isStripped: Boolean = false): BleCameraAdvertisement? {
        if (data.isEmpty()) return null
        val hasCompanyPrefix = data.size >= 3 &&
            (data[0].toInt() and 0xFF) == PANASONIC_COMPANY_ID &&
            data[1].toInt() == 0
        val offset = when {
            isStripped -> 0
            hasCompanyPrefix -> 2
            data.size in 1..8 -> 0
            else -> return null
        }
        val payloadLen = data.size - offset
        if (payloadLen <= 0) return null

        val state = CameraBleState.fromCode(data[offset].toInt() and 0xFF)
        val idBytes = ByteArray(6)
        val copyLen = minOf(6, payloadLen - 1)
        for (i in 0 until copyLen) {
            idBytes[i] = data[offset + 1 + i]
        }
        val addrKey = buildString {
            for (b in idBytes) append(b.toInt())
        }
        val hasNonZeroId = idBytes.any { it != 0.toByte() }
        val normalizedId = if (!hasNonZeroId) {
            ""
        } else if (idBytes[5] != 0.toByte()) {
            // Panasonic ImageAppTotalService.java:673-681: drop first byte when last byte is nonzero
            buildString {
                for (i in 1..5) append(idBytes[i].toInt())
            }
        } else {
            // Otherwise drop trailing zero byte
            buildString {
                for (i in 0..4) append(idBytes[i].toInt())
            }
        }
        return BleCameraAdvertisement(
            state = state,
            publicAddressKey = addrKey,
            normalizedCameraId = normalizedId
        )
    }

    /**
     * De-obfuscates the SoftAP Wi-Fi password read from CHAR_SOFTAP_PASS_ENC
     * using the 4-byte big-endian seed from CHAR_SOFTAP_PASS_SEED.
     */
    fun decodeSoftApPassword(seedBytes: ByteArray, encryptedBytes: ByteArray): String {
        if (encryptedBytes.isEmpty() || encryptedBytes.size % 4 != 0) return ""
        val key: Long = if (seedBytes.size >= 4) {
            val raw = ((seedBytes[0].toLong() and 0xFF) shl 24) or
                ((seedBytes[1].toLong() and 0xFF) shl 16) or
                ((seedBytes[2].toLong() and 0xFF) shl 8) or
                (seedBytes[3].toLong() and 0xFF)
            if (raw == 0L) FALLBACK_PASSWORD_XOR_KEY else raw
        } else {
            FALLBACK_PASSWORD_XOR_KEY
        }

        val out = StringBuilder()
        var i = 0
        while (i + 3 < encryptedBytes.size) {
            val block = ((encryptedBytes[i].toLong() and 0xFF) shl 24) or
                ((encryptedBytes[i + 1].toLong() and 0xFF) shl 16) or
                ((encryptedBytes[i + 2].toLong() and 0xFF) shl 8) or
                (encryptedBytes[i + 3].toLong() and 0xFF)
            val decoded = block xor key
            for (byteIdx in 0..3) {
                if (i == 0 && byteIdx == 0) continue
                val ch = ((decoded ushr (byteIdx * 8)) and 0xFF).toInt()
                if (ch == 0xFF || ch == 0x00) {
                    return out.toString().trim()
                }
                out.append(ch.toChar())
            }
            i += 4
        }
        return out.toString().trim()
    }

    fun decodeLegacyPassword(bytes: ByteArray): String =
        bytes.decodeToString().substringBefore('\u0000').trim()

    fun encodeGpsPayload(
        gpsEpochSeconds: Int,
        latitudeDeg: Double,
        longitudeDeg: Double,
        altitudeMeters: Short,
        isValid: Boolean = true
    ): ByteArray {
        val out = ByteArray(16)
        writeInt32Le(out, 0, gpsEpochSeconds)
        writeInt32Le(out, 4, (latitudeDeg * 1e7).toInt())
        writeInt32Le(out, 8, (longitudeDeg * 1e7).toInt())
        writeInt16Le(out, 12, altitudeMeters.toInt())
        out[14] = if (isValid) 0x41 else 0x56
        out[15] = 0x00
        return out
    }

    fun encodeTimeSyncPayload(
        year: Int,
        month1To12: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int,
        tzOffsetMinutes: Int,
        isDst: Boolean
    ): ByteArray {
        val out = ByteArray(10)
        writeInt16Le(out, 0, year)
        out[2] = month1To12.toByte()
        out[3] = day.toByte()
        out[4] = hour.toByte()
        out[5] = minute.toByte()
        out[6] = second.toByte()
        writeInt16Le(out, 7, tzOffsetMinutes)
        out[9] = if (isDst) 0x01 else 0x00
        return out
    }

    private fun writeInt16Le(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun writeInt32Le(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }
}
