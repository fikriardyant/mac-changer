package com.fikriardyant.macchanger.core

import kotlin.random.Random

sealed interface MacValidationResult {
    data class Valid(val normalized: String) : MacValidationResult
    data class Invalid(val reason: String) : MacValidationResult
}

object MacAddress {
    private val MAC_REGEX = Regex("^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$")
    private const val ZERO_MAC = "00:00:00:00:00:00"
    private const val BROADCAST_MAC = "FF:FF:FF:FF:FF:FF"

    fun validate(input: String): MacValidationResult {
        val trimmed = input.trim()
        if (!MAC_REGEX.matches(trimmed)) {
            return MacValidationResult.Invalid("MAC address must be 6 hex octets (e.g., E4:C4:83:73:4E:B5)")
        }

        val normalized = trimmed.replace('-', ':').uppercase()
        if (normalized == ZERO_MAC) {
            return MacValidationResult.Invalid("All-zero MAC address is not allowed")
        }
        if (normalized == BROADCAST_MAC) {
            return MacValidationResult.Invalid("Broadcast MAC address is not allowed")
        }

        val firstOctet = normalized.substring(0, 2).toInt(16)
        if ((firstOctet and 0x01) != 0) {
            return MacValidationResult.Invalid("Multicast MAC addresses (odd first octet) are not valid for interfaces")
        }

        return MacValidationResult.Valid(normalized)
    }

    fun isValid(input: String): Boolean = validate(input) is MacValidationResult.Valid

    fun generateRandom(random: Random = Random.Default): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        // Clear multicast bit (bit 0 = 0), set locally-administered bit (bit 1 = 1)
        bytes[0] = ((bytes[0].toInt() and 0xFE) or 0x02).toByte()
        return bytes.joinToString(":") { b ->
            "%02X".format(b.toInt() and 0xFF)
        }
    }
}
