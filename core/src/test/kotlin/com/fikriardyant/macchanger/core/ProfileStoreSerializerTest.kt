package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProfileStoreSerializerTest {

    @Test
    fun `round-trips profile list through JSON`() {
        val profiles = listOf(
            MacProfile(id = "1", name = "5001", interfaceName = "wlan0", macAddress = "E4:C4:83:73:4E:B5"),
            MacProfile(id = "2", name = "5002", interfaceName = "wlan0", macAddress = "04:C8:07:A0:60:5A")
        )
        val encoded = ProfileStoreSerializer.encode(profiles)
        val decoded = ProfileStoreSerializer.decode(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals(profiles, decoded.getOrThrow())
    }

    @Test
    fun `decodes empty or blank string as empty list`() {
        assertEquals(emptyList<MacProfile>(), ProfileStoreSerializer.decode("").getOrThrow())
        assertEquals(emptyList<MacProfile>(), ProfileStoreSerializer.decode("   ").getOrThrow())
    }

    @Test
    fun `returns failure on corrupt JSON without throwing`() {
        val decoded = ProfileStoreSerializer.decode("{not-valid-json")
        assertTrue(decoded.isFailure)
    }

    @Test
    fun `validates profile name, interface, and MAC`() {
        assertTrue(ProfileValidator.validate("5001", "wlan0", "E4:C4:83:73:4E:B5").isSuccess)
        assertTrue(ProfileValidator.validate("   ", "wlan0", "E4:C4:83:73:4E:B5").isFailure)
        assertTrue(ProfileValidator.validate("5001", "wlan0;id", "E4:C4:83:73:4E:B5").isFailure)
        assertTrue(ProfileValidator.validate("5001", "wlan0", "01:00:5E:00:00:01").isFailure)
    }
}
