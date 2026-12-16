package com.fikriardyant.macchanger.core

enum class ShellTool {
    IP_LINK,
    IFCONFIG
}

sealed interface MacApplyOutcome {
    data class Applied(val mac: String) : MacApplyOutcome
    data class RevertedBySystem(val requestedMac: String, val actualMac: String) : MacApplyOutcome
    data class VerificationFailed(val reason: String) : MacApplyOutcome
}

object ShellCommandBuilder {
    private val IFACE_REGEX = Regex("^[a-zA-Z0-9._-]+$")

    fun isValidInterfaceName(name: String): Boolean =
        name.isNotEmpty() && IFACE_REGEX.matches(name)

    fun buildSetMacCommand(
        iface: String,
        newMac: String,
        tool: ShellTool = ShellTool.IP_LINK
    ): Result<String> {
        if (!isValidInterfaceName(iface)) {
            return Result.failure(IllegalArgumentException("Invalid network interface name: $iface"))
        }
        val validatedMac = when (val validation = MacAddress.validate(newMac)) {
            is MacValidationResult.Valid -> validation.normalized
            is MacValidationResult.Invalid -> return Result.failure(IllegalArgumentException(validation.reason))
        }

        val cmd = when (tool) {
            ShellTool.IP_LINK ->
                "ip link set dev $iface down && ip link set dev $iface address $validatedMac && ip link set dev $iface up"
            ShellTool.IFCONFIG ->
                "ifconfig $iface down && ifconfig $iface hw ether $validatedMac && ifconfig $iface up"
        }
        return Result.success(cmd)
    }

    fun buildReadMacCommand(iface: String): Result<String> {
        if (!isValidInterfaceName(iface)) {
            return Result.failure(IllegalArgumentException("Invalid network interface name: $iface"))
        }
        return Result.success("cat /sys/class/net/$iface/address")
    }
}

object MacApplyVerification {
    fun evaluate(requestedMac: String, actualMacAfterApply: String?): MacApplyOutcome {
        val reqNormalized = when (val v = MacAddress.validate(requestedMac)) {
            is MacValidationResult.Valid -> v.normalized
            is MacValidationResult.Invalid -> return MacApplyOutcome.VerificationFailed(v.reason)
        }
        if (actualMacAfterApply.isNullOrBlank()) {
            return MacApplyOutcome.VerificationFailed("Could not read MAC address after applying")
        }
        val actualNormalized = actualMacAfterApply.trim().replace('-', ':').uppercase()
        return if (actualNormalized == reqNormalized) {
            MacApplyOutcome.Applied(actualNormalized)
        } else {
            MacApplyOutcome.RevertedBySystem(
                requestedMac = reqNormalized,
                actualMac = actualNormalized
            )
        }
    }
}
