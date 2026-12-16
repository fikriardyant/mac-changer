package com.fikriardyant.macchanger.core

enum class CheckStatus {
    PASS,
    WARN,
    FAIL
}

data class CheckItem(
    val title: String,
    val status: CheckStatus,
    val detail: String
)

data class ToolLink(
    val name: String,
    val description: String,
    val url: String
)

data class EnvironmentSnapshot(
    val sdkInt: Int,
    val hasRoot: Boolean,
    val rootProviderHint: String?,
    val hasIpCommand: Boolean,
    val hasIfconfigCommand: Boolean,
    val installedMacHooks: List<String>
)

data class CompatibilityReport(
    val checks: List<CheckItem>,
    val isReady: Boolean
)

object CompatibilityEvaluator {
    const val ANDROID_12_API = 31

    val KNOWN_HOOK_PACKAGES: Map<String, String> = mapOf(
        "com.berdik.macsposed" to "MACsposed",
        "io.github.libresposed" to "Libresposed",
        "com.matu6968.libresposed" to "Libresposed"
    )

    val RECOMMENDED_TOOLS: List<ToolLink> = listOf(
        ToolLink(
            name = "MACsposed",
            description = "LSPosed module that disables Android 12–17 MAC randomization (paid / Play Store & GitHub).",
            url = "https://github.com/DavidBerdik/MACsposed"
        ),
        ToolLink(
            name = "Libresposed",
            description = "Open-source fork of MACsposed for Android 12–17 using LSPosed / Vector API 101.",
            url = "https://github.com/matu6968/libresposed"
        ),
        ToolLink(
            name = "LSPosed",
            description = "ART hooking framework required to run MACsposed or Libresposed on rooted Android.",
            url = "https://github.com/LSPosed/LSPosed"
        )
    )

    fun evaluate(snapshot: EnvironmentSnapshot): CompatibilityReport {
        val checks = mutableListOf<CheckItem>()

        // 1. Root check
        checks += if (snapshot.hasRoot) {
            CheckItem(
                title = "Root Access (su)",
                status = CheckStatus.PASS,
                detail = snapshot.rootProviderHint?.takeIf { it.isNotBlank() }
                    ?: "Root shell access granted."
            )
        } else {
            CheckItem(
                title = "Root Access (su)",
                status = CheckStatus.FAIL,
                detail = "Root access not detected or denied. Grant superuser permission via Magisk, KernelSU, or APatch."
            )
        }

        // 2. Shell networking tool check
        checks += when {
            snapshot.hasIpCommand -> CheckItem(
                title = "Network Shell Tools",
                status = CheckStatus.PASS,
                detail = if (snapshot.hasIfconfigCommand) {
                    "Both 'ip' (iproute2) and 'ifconfig' are available."
                } else {
                    "'ip' (iproute2) is available."
                }
            )
            snapshot.hasIfconfigCommand -> CheckItem(
                title = "Network Shell Tools",
                status = CheckStatus.PASS,
                detail = "'ifconfig' fallback is available ('ip' not found)."
            )
            else -> CheckItem(
                title = "Network Shell Tools",
                status = CheckStatus.FAIL,
                detail = "Neither 'ip' nor 'ifconfig' was found in root PATH. Install BusyBox or Toybox."
            )
        }

        // 3. Android 12+ MAC randomization hook check
        checks += if (snapshot.sdkInt >= ANDROID_12_API) {
            if (snapshot.installedMacHooks.isNotEmpty()) {
                CheckItem(
                    title = "MACsposed / Libresposed Hook (Android 12+)",
                    status = CheckStatus.PASS,
                    detail = "Detected: ${snapshot.installedMacHooks.distinct().joinToString(", ")}. Make sure the module is enabled in LSPosed."
                )
            } else {
                CheckItem(
                    title = "MACsposed / Libresposed Hook (Android 12+)",
                    status = CheckStatus.WARN,
                    detail = "Android API ${snapshot.sdkInt} enforces MAC randomization. Install and enable MACsposed or Libresposed in LSPosed if MAC changes revert."
                )
            }
        } else {
            CheckItem(
                title = "MACsposed / Libresposed Hook",
                status = CheckStatus.PASS,
                detail = "Android API ${snapshot.sdkInt} does not require an LSPosed MAC randomization hook."
            )
        }

        val isReady = checks.none { it.status == CheckStatus.FAIL }
        return CompatibilityReport(checks = checks, isReady = isReady)
    }
}
