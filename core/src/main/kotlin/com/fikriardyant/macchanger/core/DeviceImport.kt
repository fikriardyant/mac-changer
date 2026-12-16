package com.fikriardyant.macchanger.core

import java.util.UUID

/**
 * One row of the desktop app's `devices` table — only the four columns the
 * MAC Changer import feature is allowed to read. Wi-Fi passwords and every
 * other table/column are intentionally never touched.
 */
data class DeviceRow(
    val mac: String?,
    val category: String?,
    val brand: String?,
    val vendor: String?
)

/** Inverse of [DeviceRow] for export: profile name "Phone/Xiaomi" split back to columns. */
data class DeviceExportRow(
    val mac: String,
    val category: String,
    val brand: String,
    val vendor: String
)

data class DeviceImportOutcome(
    val profiles: List<MacProfile>,
    val skippedNotPassed: Int = 0,
    val skippedInvalidMac: Int = 0,
    val skippedDuplicateMac: Int = 0
)

object DeviceProfileMapper {

    /**
     * Turns a raw desktop category into a readable singular type name.
     * "Phones" -> "Phone", "Laptops / PCs" -> "Laptop / PC",
     * "TV / Smart / IoT" -> unchanged, blank -> "Unknown".
     */
    fun humanizeCategory(rawCategory: String?): String {
        val category = rawCategory?.trim().orEmpty()
        if (category.isEmpty()) return "Unknown"
        return category.split(Regex("\\s+")).joinToString(" ") { token ->
            if ('/' in token) {
                token.split('/').joinToString("/") { singularize(it) }
            } else {
                singularize(token)
            }
        }
    }

    private fun singularize(word: String): String {
        if (word.length <= 2) return word
        val lower = word.lowercase()
        return when {
            lower.endsWith("ies") -> word.dropLast(3) + "y"
            lower.endsWith("sses") || lower.endsWith("xes") || lower.endsWith("zes") ||
                lower.endsWith("ches") || lower.endsWith("shes") -> word.dropLast(2)
            (lower.endsWith("s") && !lower.endsWith("ss")) -> word.dropLast(1)
            else -> word
        }
    }

    /** Brand wins; blank or literal "Unknown" brands fall back to vendor, then "Unknown". */
    fun brandOrVendor(row: DeviceRow): String =
        meaningful(row.brand) ?: meaningful(row.vendor) ?: "Unknown"

    private fun meaningful(value: String?): String? {
        val trimmed = value?.trim()
        return trimmed?.takeIf { it.isNotEmpty() && !it.equals("Unknown", ignoreCase = true) }
    }

    /** "Phone/Xiaomi" style profile name, e.g. category Phones + brand Xiaomi. */
    fun profileName(row: DeviceRow): String =
        "${humanizeCategory(row.category)}/${brandOrVendor(row)}"

    /**
     * Builds profiles from desktop [rows], keeping only devices whose MAC is in
     * [passedMacs] (normalized via [MacAddress]) and not already present in
     * [existingMacs] or earlier in the same import. First occurrence wins.
     */
    fun buildProfiles(
        rows: List<DeviceRow>,
        passedMacs: Set<String>,
        existingMacs: Set<String>,
        interfaceName: String,
        newId: () -> String = { UUID.randomUUID().toString() }
    ): DeviceImportOutcome {
        val passed = passedMacs.mapNotNullTo(mutableSetOf()) { mac ->
            (MacAddress.validate(mac) as? MacValidationResult.Valid)?.normalized
        }
        val existing = existingMacs.mapNotNullTo(mutableSetOf()) { mac ->
            (MacAddress.validate(mac) as? MacValidationResult.Valid)?.normalized
        }
        val seen = mutableSetOf<String>()
        val profiles = mutableListOf<MacProfile>()
        var notPassed = 0
        var invalid = 0
        var duplicate = 0

        for (row in rows) {
            val valid = row.mac?.let { MacAddress.validate(it) }
            if (valid !is MacValidationResult.Valid) {
                invalid++
                continue
            }
            val mac = valid.normalized
            if (mac !in passed) {
                notPassed++
                continue
            }
            if (mac in seen || mac in existing) {
                duplicate++
                continue
            }
            seen += mac
            profiles += MacProfile(
                id = newId(),
                name = profileName(row),
                interfaceName = interfaceName,
                macAddress = mac
            )
        }
        return DeviceImportOutcome(
            profiles = profiles,
            skippedNotPassed = notPassed,
            skippedInvalidMac = invalid,
            skippedDuplicateMac = duplicate
        )
    }

    /** Splits a "Type/Brand" profile name back into export columns (last slash wins). */
    fun exportRowFor(profile: MacProfile): DeviceExportRow {
        val slash = profile.name.lastIndexOf('/')
        val category = if (slash > 0) profile.name.substring(0, slash).trim() else ""
        val brand = if (slash >= 0) {
            profile.name.substring(slash + 1).trim().ifBlank { "Unknown" }
        } else {
            profile.name.trim().ifBlank { "Unknown" }
        }
        return DeviceExportRow(
            mac = profile.macAddress,
            category = category,
            brand = brand,
            vendor = brand
        )
    }
}
