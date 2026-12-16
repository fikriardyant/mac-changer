package com.fikriardyant.macchanger.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompatibilityEvaluatorTest {

    @Test
    fun `reports all PASS on Android 15 with root, ip, and MACsposed`() {
        val report = CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = 35,
                hasRoot = true,
                rootProviderHint = "uid=0(root)",
                hasIpCommand = true,
                hasIfconfigCommand = true,
                installedMacHooks = listOf("MACsposed")
            )
        )
        assertTrue(report.isReady)
        assertTrue(report.checks.all { it.status == CheckStatus.PASS })
    }

    @Test
    fun `warns on Android 12+ when no MACsposed or Libresposed hook is detected`() {
        val report = CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = 35,
                hasRoot = true,
                rootProviderHint = "uid=0(root)",
                hasIpCommand = true,
                hasIfconfigCommand = false,
                installedMacHooks = emptyList()
            )
        )
        assertTrue(report.isReady)
        val hookCheck = report.checks.first { it.title.contains("MACsposed", ignoreCase = true) }
        assertEquals(CheckStatus.WARN, hookCheck.status)
    }

    @Test
    fun `passes hook check below Android 12 even without MACsposed`() {
        val report = CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = 30,
                hasRoot = true,
                rootProviderHint = "uid=0(root)",
                hasIpCommand = true,
                hasIfconfigCommand = false,
                installedMacHooks = emptyList()
            )
        )
        assertTrue(report.isReady)
        assertTrue(report.checks.all { it.status == CheckStatus.PASS })
    }

    @Test
    fun `fails when root or shell tools are missing`() {
        val noRoot = CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = 35,
                hasRoot = false,
                rootProviderHint = null,
                hasIpCommand = true,
                hasIfconfigCommand = true,
                installedMacHooks = listOf("Libresposed")
            )
        )
        assertFalse(noRoot.isReady)
        assertTrue(noRoot.checks.any { it.status == CheckStatus.FAIL })

        val noTools = CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = 35,
                hasRoot = true,
                rootProviderHint = "uid=0(root)",
                hasIpCommand = false,
                hasIfconfigCommand = false,
                installedMacHooks = listOf("MACsposed")
            )
        )
        assertFalse(noTools.isReady)
        assertTrue(noTools.checks.any { it.status == CheckStatus.FAIL })
    }

    @Test
    fun `provides valid tool links for MACsposed, Libresposed, and LSPosed`() {
        val names = CompatibilityEvaluator.RECOMMENDED_TOOLS.map { it.name }
        assertTrue(names.contains("MACsposed"))
        assertTrue(names.contains("Libresposed"))
        assertTrue(names.contains("LSPosed"))
        assertTrue(CompatibilityEvaluator.RECOMMENDED_TOOLS.all { it.url.startsWith("https://github.com/") })
    }
}
