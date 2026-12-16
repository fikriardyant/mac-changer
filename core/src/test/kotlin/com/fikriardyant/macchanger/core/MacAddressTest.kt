package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class MacAddressTest {

    @Test
    fun `normalizes lowercase and hyphenated valid unicast MAC`() {
        val result = MacAddress.validate("e4-c4-83-73-4e-b5")
        assertEquals(MacValidationResult.Valid("E4:C4:83:73:4E:B5"), result)
        assertTrue(MacAddress.isValid("e4:c4:83:73:4e:b5"))
    }

    @Test
    fun `trims surrounding whitespace on valid MAC`() {
        val result = MacAddress.validate("  04:C8:07:A0:60:5A  ")
        assertEquals(MacValidationResult.Valid("04:C8:07:A0:60:5A"), result)
    }

    @Test
    fun `rejects all-zero and broadcast MACs`() {
        assertTrue(MacAddress.validate("00:00:00:00:00:00") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("FF:FF:FF:FF:FF:FF") is MacValidationResult.Invalid)
        assertFalse(MacAddress.isValid("00:00:00:00:00:00"))
        assertFalse(MacAddress.isValid("ff:ff:ff:ff:ff:ff"))
    }

    @Test
    fun `rejects multicast MAC where LSB of first octet is 1`() {
        assertTrue(MacAddress.validate("01:23:45:67:89:AB") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("33:33:00:00:00:01") is MacValidationResult.Invalid)
    }

    @Test
    fun `rejects malformed length or non-hex characters`() {
        assertTrue(MacAddress.validate("ZZ:11:22:33:44:55") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("AA:BB:CC:DD:EE") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("") is MacValidationResult.Invalid)
    }

    @Test
    fun `generateRandom always produces valid unicast locally-administered MAC`() {
        val seeded = Random(42)
        repeat(100) {
            val mac = MacAddress.generateRandom(seeded)
            assertEquals(MacValidationResult.Valid(mac), MacAddress.validate(mac))
            val firstByte = mac.substring(0, 2).toInt(16)
            assertEquals(0, firstByte and 0x01, "Must be unicast: $mac")
            assertEquals(0x02, firstByte and 0x02, "Must be locally administered: $mac")
        }
    }
}
