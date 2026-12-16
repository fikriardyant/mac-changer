package com.fikriardyant.macchanger.core

import kotlinx.serialization.Serializable

@Serializable
data class MacProfile(
    val id: String,
    val name: String,
    val interfaceName: String,
    val macAddress: String
)

object ProfileValidator {
    fun validate(name: String, interfaceName: String, macAddress: String): Result<Unit> {
        if (name.isBlank()) {
            return Result.failure(IllegalArgumentException("Profile name cannot be blank"))
        }
        if (!ShellCommandBuilder.isValidInterfaceName(interfaceName.trim())) {
            return Result.failure(IllegalArgumentException("Invalid interface name: $interfaceName"))
        }
        return when (val v = MacAddress.validate(macAddress)) {
            is MacValidationResult.Valid -> Result.success(Unit)
            is MacValidationResult.Invalid -> Result.failure(IllegalArgumentException(v.reason))
        }
    }
}
