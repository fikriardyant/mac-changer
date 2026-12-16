package com.fikriardyant.macchanger.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.fikriardyant.macchanger.core.CompatibilityEvaluator
import com.fikriardyant.macchanger.core.CompatibilityReport
import com.fikriardyant.macchanger.core.EnvironmentSnapshot

class AndroidCompatibilityChecker(
    private val context: Context,
    private val shell: RootShellExecutor = RootShellExecutor()
) {
    suspend fun runDiagnostics(): CompatibilityReport {
        val rootCheck = shell.execRoot("id")
        val hasRoot = rootCheck.isSuccess && rootCheck.stdout.contains("uid=0")

        val hasIp = if (hasRoot) {
            shell.execRoot("which ip").isSuccess
        } else {
            shell.execNonRoot("which ip").isSuccess
        }

        val hasIfconfig = if (hasRoot) {
            shell.execRoot("which ifconfig").isSuccess
        } else {
            shell.execNonRoot("which ifconfig").isSuccess
        }

        val detectedHooks = detectInstalledHooks(hasRoot)

        return CompatibilityEvaluator.evaluate(
            EnvironmentSnapshot(
                sdkInt = Build.VERSION.SDK_INT,
                hasRoot = hasRoot,
                rootProviderHint = rootCheck.stdout.takeIf { hasRoot && it.isNotBlank() },
                hasIpCommand = hasIp,
                hasIfconfigCommand = hasIfconfig,
                installedMacHooks = detectedHooks
            )
        )
    }

    private suspend fun detectInstalledHooks(hasRoot: Boolean): List<String> {
        val found = mutableListOf<String>()
        val pm = context.packageManager

        for ((pkg, displayName) in CompatibilityEvaluator.KNOWN_HOOK_PACKAGES) {
            if (isPackageInstalled(pm, pkg)) {
                found += displayName
            }
        }

        // Fallback check via root `pm list packages` in case a fork uses a variant package name
        if (found.isEmpty() && hasRoot) {
            val pmResult = shell.execRoot("pm list packages")
            if (pmResult.isSuccess) {
                val lower = pmResult.stdout.lowercase()
                if (lower.contains("macsposed")) found += "MACsposed"
                if (lower.contains("libresposed")) found += "Libresposed"
            }
        }

        return found.distinct()
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
