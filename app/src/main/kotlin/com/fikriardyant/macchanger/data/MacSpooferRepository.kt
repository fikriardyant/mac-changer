package com.fikriardyant.macchanger.data

import com.fikriardyant.macchanger.core.InterfaceParser
import com.fikriardyant.macchanger.core.MacApplyOutcome
import com.fikriardyant.macchanger.core.MacApplyVerification
import com.fikriardyant.macchanger.core.NetworkInterfaceInfo
import com.fikriardyant.macchanger.core.ShellCommandBuilder
import com.fikriardyant.macchanger.core.ShellTool

sealed interface MacApplyResult {
    data class Success(val appliedMac: String) : MacApplyResult
    data class RevertedByAndroid(val requestedMac: String, val actualMac: String) : MacApplyResult
    data class Error(val message: String) : MacApplyResult
}

class MacSpooferRepository(
    private val shell: RootShellExecutor = RootShellExecutor()
) {
    suspend fun loadInterfaces(wifiOnly: Boolean): Result<List<NetworkInterfaceInfo>> {
        val linkResult = shell.execRoot("ip -o link show").let { rootRes ->
            if (rootRes.isSuccess && rootRes.stdout.isNotBlank()) rootRes
            else shell.execNonRoot("ip -o link show")
        }
        if (!linkResult.isSuccess) {
            return Result.failure(
                IllegalStateException(linkResult.stderr.ifBlank { "Unable to list network interfaces" })
            )
        }

        val addrResult = shell.execRoot("ip -o -4 addr show").let { rootRes ->
            if (rootRes.isSuccess) rootRes else shell.execNonRoot("ip -o -4 addr show")
        }

        val parsed = InterfaceParser.parseIpLinkOutput(
            ipLinkOutput = linkResult.stdout,
            ipAddrOutput = if (addrResult.isSuccess) addrResult.stdout else "",
            wifiOnly = wifiOnly
        )
        return Result.success(parsed)
    }

    suspend fun applyMac(iface: String, newMac: String): MacApplyResult {
        val preferredTool = if (shell.execRoot("which ip").isSuccess) {
            ShellTool.IP_LINK
        } else {
            ShellTool.IFCONFIG
        }

        val cmd = ShellCommandBuilder.buildSetMacCommand(iface, newMac, preferredTool)
            .getOrElse { return MacApplyResult.Error(it.message ?: "Invalid MAC or interface") }

        val execRes = shell.execRoot(cmd)
        if (!execRes.isSuccess) {
            val detail = execRes.stderr.ifBlank { "Root command failed (exit ${execRes.exitCode})" }
            return MacApplyResult.Error(detail)
        }

        val readCmd = ShellCommandBuilder.buildReadMacCommand(iface)
            .getOrElse { return MacApplyResult.Error(it.message ?: "Invalid interface") }
        val verifyRes = shell.execRoot(readCmd)
        val actualMac = verifyRes.stdout.takeIf { verifyRes.isSuccess && it.isNotBlank() }

        return when (val outcome = MacApplyVerification.evaluate(newMac, actualMac)) {
            is MacApplyOutcome.Applied -> MacApplyResult.Success(outcome.mac)
            is MacApplyOutcome.RevertedBySystem -> MacApplyResult.RevertedByAndroid(
                requestedMac = outcome.requestedMac,
                actualMac = outcome.actualMac
            )
            is MacApplyOutcome.VerificationFailed -> MacApplyResult.Error(outcome.reason)
        }
    }
}
