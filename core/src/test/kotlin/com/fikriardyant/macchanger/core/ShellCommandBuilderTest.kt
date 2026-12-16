package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ShellCommandBuilderTest {

    @Test
    fun `rejects shell injection and malformed interface names`() {
        assertFalse(ShellCommandBuilder.isValidInterfaceName("wlan0; rm -rf /"))
        assertFalse(ShellCommandBuilder.isValidInterfaceName("wlan0 && reboot"))
        assertFalse(ShellCommandBuilder.isValidInterfaceName("`id`"))
        assertFalse(ShellCommandBuilder.isValidInterfaceName("wlan 0"))
        assertFalse(ShellCommandBuilder.isValidInterfaceName(""))
        assertTrue(ShellCommandBuilder.isValidInterfaceName("wlan0"))
        assertTrue(ShellCommandBuilder.isValidInterfaceName("wifi-aware0"))
        assertTrue(ShellCommandBuilder.isValidInterfaceName("eth0.1"))
    }

    @Test
    fun `builds safe ip link down-address-up sequence`() {
        val result = ShellCommandBuilder.buildSetMacCommand(
            iface = "wlan0",
            newMac = "e4-c4-83-73-4e-b5",
            tool = ShellTool.IP_LINK
        )
        assertTrue(result.isSuccess)
        assertEquals(
            "ip link set dev wlan0 down && ip link set dev wlan0 address E4:C4:83:73:4E:B5 && ip link set dev wlan0 up",
            result.getOrThrow()
        )
    }

    @Test
    fun `builds safe ifconfig fallback sequence`() {
        val result = ShellCommandBuilder.buildSetMacCommand(
            iface = "wlan0",
            newMac = "58:24:29:e0:ee:33",
            tool = ShellTool.IFCONFIG
        )
        assertTrue(result.isSuccess)
        assertEquals(
            "ifconfig wlan0 down && ifconfig wlan0 hw ether 58:24:29:E0:EE:33 && ifconfig wlan0 up",
            result.getOrThrow()
        )
    }

    @Test
    fun `fails when interface name or MAC is invalid`() {
        assertTrue(ShellCommandBuilder.buildSetMacCommand("wlan0;id", "E4:C4:83:73:4E:B5").isFailure)
        assertTrue(ShellCommandBuilder.buildSetMacCommand("wlan0", "01:23:45:67:89:AB").isFailure)
        assertTrue(ShellCommandBuilder.buildReadMacCommand("wlan0;id").isFailure)
    }

    @Test
    fun `evaluates post-apply MAC verification outcomes`() {
        assertEquals(
            MacApplyOutcome.Applied("E4:C4:83:73:4E:B5"),
            MacApplyVerification.evaluate("e4:c4:83:73:4e:b5", "E4:C4:83:73:4E:B5")
        )
        assertEquals(
            MacApplyOutcome.RevertedBySystem(
                requestedMac = "E4:C4:83:73:4E:B5",
                actualMac = "A6:C3:BE:9E:19:16"
            ),
            MacApplyVerification.evaluate("E4:C4:83:73:4E:B5", "a6:c3:be:9e:19:16")
        )
        assertTrue(
            MacApplyVerification.evaluate("E4:C4:83:73:4E:B5", null) is MacApplyOutcome.VerificationFailed
        )
    }
}
