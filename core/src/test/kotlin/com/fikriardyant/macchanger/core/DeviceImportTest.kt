package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DeviceImportTest {

    private fun row(
        mac: String?,
        category: String?,
        brand: String?,
        vendor: String?
    ) = DeviceRow(mac = mac, category = category, brand = brand, vendor = vendor)

    @Test
    fun `humanizes categories to readable singular type names`() {
        assertEquals("Phone", DeviceProfileMapper.humanizeCategory("Phones"))
        assertEquals("Laptop / PC", DeviceProfileMapper.humanizeCategory("Laptops / PCs"))
        assertEquals("TV / Smart / IoT", DeviceProfileMapper.humanizeCategory("TV / Smart / IoT"))
        assertEquals("Randomized", DeviceProfileMapper.humanizeCategory("Randomized"))
        assertEquals("Category", DeviceProfileMapper.humanizeCategory("Categories"))
        assertEquals("Unknown", DeviceProfileMapper.humanizeCategory(null))
        assertEquals("Unknown", DeviceProfileMapper.humanizeCategory("  "))
    }

    @Test
    fun `profile name is Type slash Brand with vendor fallback`() {
        assertEquals(
            "Phone/Xiaomi",
            DeviceProfileMapper.profileName(row("04:C8:07:A0:60:5A", "Phones", "Xiaomi", "Xiaomi Communications"))
        )
        assertEquals(
            "Phone/Samsung Electronics",
            DeviceProfileMapper.profileName(row("04:C8:07:A0:60:5A", "Phones", "Unknown", "Samsung Electronics"))
        )
        assertEquals(
            "Phone/Unknown",
            DeviceProfileMapper.profileName(row("04:C8:07:A0:60:5A", "Phones", "Unknown", "Unknown"))
        )
        assertEquals(
            "Unknown/Apple",
            DeviceProfileMapper.profileName(row("04:C8:07:A0:60:5A", null, "", "Apple"))
        )
    }

    @Test
    fun `only passed devices with valid unique MACs become profiles`() {
        var seq = 0
        val outcome = DeviceProfileMapper.buildProfiles(
            rows = listOf(
                row("04:c8:07:a0:60:5a", "Phones", "Xiaomi", "Xiaomi Communications"),
                row("04:C8:07:A0:60:5A", "Phones", "FakeBrand", "Ignored"), // duplicate MAC
                row("14:99:3E:03:F3:63", "Phones", "Xiaomi", "Xiaomi"), // not passed
                row("ZZ:99:3E:03:F3:63", "Phones", "Xiaomi", "Xiaomi"), // invalid MAC
                row("00:C3:0A:20:A9:75", "Phones", "Xiaomi", "Xiaomi") // already saved
            ),
            passedMacs = setOf("04:C8:07:A0:60:5A", "00:C3:0A:20:A9:75"),
            existingMacs = setOf("00:c3:0a:20:a9:75"),
            interfaceName = "wlan0",
            newId = { "id-${seq++}" }
        )

        assertEquals(1, outcome.profiles.size)
        assertEquals("Phone/Xiaomi", outcome.profiles.single().name)
        assertEquals("04:C8:07:A0:60:5A", outcome.profiles.single().macAddress)
        assertEquals("wlan0", outcome.profiles.single().interfaceName)
        assertEquals(1, outcome.skippedNotPassed)
        assertEquals(1, outcome.skippedInvalidMac)
        assertEquals(2, outcome.skippedDuplicateMac)
    }

    @Test
    fun `export splits profile name on the last slash`() {
        val phone = DeviceProfileMapper.exportRowFor(
            MacProfile("1", "Phone/Xiaomi", "wlan0", "04:C8:07:A0:60:5A")
        )
        assertEquals("Phone", phone.category)
        assertEquals("Xiaomi", phone.brand)
        assertEquals("Xiaomi", phone.vendor)

        val tv = DeviceProfileMapper.exportRowFor(
            MacProfile("2", "TV / Smart / IoT/Unknown", "wlan0", "04:C8:07:A0:60:5A")
        )
        assertEquals("TV / Smart / IoT", tv.category)
        assertEquals("Unknown", tv.brand)
    }
}
