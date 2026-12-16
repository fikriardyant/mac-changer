package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InterfaceParserTest {

    private val sampleIpLink = """
        1: lo: <LOOPBACK,UP,LOWER_UP> mtu 65536 qdisc noqueue state UNKNOWN mode DEFAULT group default qlen 1000\    link/loopback 00:00:00:00:00:00 brd 00:00:00:00:00:00
        2: dummy0: <BROADCAST,NOARP,UP,LOWER_UP> mtu 1500 qdisc noqueue state UNKNOWN mode DEFAULT group default qlen 1000\    link/ether 2a:11:22:33:44:55 brd ff:ff:ff:ff:ff:ff
        24: wifi-aware0: <BROADCAST,MULTICAST> mtu 1500 qdisc noop state DOWN mode DEFAULT group default qlen 1000\    link/ether a6:c3:be:9e:19:16 brd ff:ff:ff:ff:ff:ff
        25: wlan0: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 qdisc mq state UP mode DORMANT group default qlen 3000\    link/ether 8c:d9:d6:e7:a0:94 brd ff:ff:ff:ff:ff:ff
    """.trimIndent()

    private val sampleIpAddr = """
        1: lo    inet 127.0.0.1/8 scope host lo\       valid_lft forever preferred_lft forever
        25: wlan0    inet 192.168.100.100/24 brd 192.168.100.255 scope global wlan0\       valid_lft 86400sec preferred_lft 86400sec
    """.trimIndent()

    @Test
    fun `parses wifi-only interfaces with IPv4 and UP state`() {
        val interfaces = InterfaceParser.parseIpLinkOutput(sampleIpLink, sampleIpAddr, wifiOnly = true)
        assertEquals(2, interfaces.size)

        val wifiAware = interfaces.first { it.name == "wifi-aware0" }
        assertEquals("A6:C3:BE:9E:19:16", wifiAware.currentMac)
        assertFalse(wifiAware.isUp)
        assertNull(wifiAware.ipv4Address)

        val wlan0 = interfaces.first { it.name == "wlan0" }
        assertEquals("8C:D9:D6:E7:A0:94", wlan0.currentMac)
        assertTrue(wlan0.isUp)
        assertEquals("192.168.100.100", wlan0.ipv4Address)
    }

    @Test
    fun `includes non-wifi ethernet interfaces when wifiOnly is false`() {
        val interfaces = InterfaceParser.parseIpLinkOutput(sampleIpLink, sampleIpAddr, wifiOnly = false)
        assertEquals(3, interfaces.size)
        assertTrue(interfaces.any { it.name == "dummy0" })
        assertFalse(interfaces.any { it.name == "lo" })
    }
}
