package com.echidna.control.service

import android.util.Log

private const val PRIV_TAG = "EchidnaPriv"
private const val MODULE_ID = "echidna"
private const val MODULE_DIR = "/data/adb/modules/$MODULE_ID"
private const val ZYGISK_NEXT_MODULE_ID = "zygisksu"
private const val REZYGISK_MODULE_ID = "rezygisk"

private enum class RootProvider {
    KERNELSU,
    APATCH,
    MAGISK,
    UNKNOWN,
}

private val ROOT_PROVIDER_PROBE = """
    # echidna-root-provider-probe
    if command -v ksud >/dev/null 2>&1 || \
       [ -x /data/adb/ksud ] || [ -x /data/adb/ksu/bin/ksud ] || [ -d /data/adb/ksu ]; then
      printf '%s\n' kernelsu
    elif command -v apd >/dev/null 2>&1 || \
       [ -x /data/adb/apd ] || [ -d /data/adb/ap ] || [ -d /data/adb/apatch ]; then
      printf '%s\n' apatch
    elif command -v magisk >/dev/null 2>&1 && \
       magisk --sqlite "SELECT value FROM settings WHERE key='zygisk'" >/dev/null 2>&1; then
      printf '%s\n' magisk
    else
      printf '%s\n' unknown
    fi
""".trimIndent()

private val STANDALONE_ZYGISK_PROBE = """
    for prop in /data/adb/modules/*/module.prop; do
      [ -f "${'$'}prop" ] || continue
      dir="${'$'}{prop%/module.prop}"
      [ -e "${'$'}dir/disable" ] && continue
      if grep -Eiq '^id=(${ZYGISK_NEXT_MODULE_ID}|${REZYGISK_MODULE_ID})' "${'$'}prop"; then
        exit 0
      fi
      if grep -Eiq '^name=.*(Zygisk Next|ReZygisk)' "${'$'}prop"; then
        exit 0
      fi
      if grep -Eiq '^description=.*Standalone implementation of Zygisk' "${'$'}prop"; then
        exit 0
      fi
    done
    exit 1
""".trimIndent()

/**
 * Bridges Binder requests with privileged KernelSU / APatch / Magisk operations.
 */
class PrivilegedController(
    private val rootExecutor: PrivilegedCommandRunner,
    private val selinuxChecker: SelinuxStateProbe,
) {
    @Volatile
    private var cachedStatus: ModuleStatus = ModuleStatus(
        magiskModuleInstalled = false,
        zygiskEnabled = false,
        selinuxState = SelinuxState.DISABLED,
        policyToolAvailable = false,
        policyAppliedVerified = false,
        nativeRouteVerified = false,
        javaFallbackRecommended = true,
        lastError = "status not yet queried",
    )

    fun installModule(moduleArchivePath: String?): ModuleStatus {
        if (moduleArchivePath.isNullOrBlank()) {
            Log.w(PRIV_TAG, "Cannot install module: archive path is empty")
            return updateStatus(lastError = "module archive missing")
        }
        val sanitizedPath = moduleArchivePath.trim()
        val rootProvider = queryRootProvider()
        blockUnsupportedRootOperation(rootProvider, "Install")?.let { return it }
        val command = when (rootProvider) {
            RootProvider.KERNELSU -> listOf(
                "sh",
                "-c",
                "KSU_BIN=\$(command -v ksud 2>/dev/null || ([ -x /data/adb/ksud ] && echo /data/adb/ksud) || echo /data/adb/ksu/bin/ksud); "\$KSU_BIN" module install "\$1"",
                "--",
                sanitizedPath,
            )
            RootProvider.APATCH -> listOf(
                "sh",
                "-c",
                "AP_BIN=\$(command -v apd 2>/dev/null || echo /data/adb/apd); "\$AP_BIN" module install "\$1"",
                "--",
                sanitizedPath,
            )
            RootProvider.MAGISK -> listOf("magisk", "--install-module", sanitizedPath)
            RootProvider.UNKNOWN -> return updateStatus(lastError = "unsupported root provider")
        }
        val result = rootExecutor.runCommand(command)
        if (!result.success) {
            return updateStatus(lastError = "install failed: ${result.stderr}")
        }
        Log.i(PRIV_TAG, "Requested $rootProvider installation from $moduleArchivePath")
        return refreshStatus()
    }

    fun disableModule(): Boolean {
        val result = rootExecutor.runCommand(
            listOf(
                "sh",
                "-c",
                "if [ -d $MODULE_DIR ]; then touch $MODULE_DIR/disable && " +
                    "test -f $MODULE_DIR/disable; else exit 0; fi",
            ),
        )
        if (!result.success) {
            Log.w(PRIV_TAG, "Failed to write module disable marker: ${result.stderr}")
            updateStatus(lastError = "disable failed: ${result.stderr}")
        } else {
            Log.i(PRIV_TAG, "Wrote disable marker for $MODULE_ID")
        }
        return result.success
    }

    fun rebootDevice(): Boolean {
        val graceful = rootExecutor.runCommand(listOf("svc", "power", "reboot"))
        if (graceful.success) {
            Log.i(PRIV_TAG, "Requested reboot via svc power reboot")
            return true
        }
        val fallback = rootExecutor.runCommand(listOf("reboot"))
        if (fallback.success) {
            Log.i(PRIV_TAG, "Requested reboot via reboot binary")
        } else {
            Log.w(PRIV_TAG, "Reboot request failed: ${fallback.stderr}")
        }
        return fallback.success
    }

    fun uninstallModule(): ModuleStatus {
        val rootProvider = queryRootProvider()
        blockUnsupportedRootOperation(rootProvider, "Uninstall")?.let { return it }
        val command = when (rootProvider) {
            RootProvider.KERNELSU -> listOf(
                "sh",
                "-c",
                "KSU_BIN=\$(command -v ksud 2>/dev/null || ([ -x /data/adb/ksud ] && echo /data/adb/ksud) || echo /data/adb/ksu/bin/ksud); "\$KSU_BIN" module uninstall $MODULE_ID || touch $MODULE_DIR/remove",
            )
            RootProvider.APATCH -> listOf(
                "sh",
                "-c",
                "AP_BIN=\$(command -v apd 2>/dev/null || echo /data/adb/apd); "\$AP_BIN" module uninstall $MODULE_ID || touch $MODULE_DIR/remove",
            )
            RootProvider.MAGISK -> listOf("magisk", "--remove-modules", MODULE_ID)
            RootProvider.UNKNOWN -> return updateStatus(lastError = "unsupported root provider")
        }
        val result = rootExecutor.runCommand(command)
        if (!result.success) {
            return updateStatus(lastError = "uninstall failed: ${result.stderr}")
        }
        Log.i(PRIV_TAG, "Requested $rootProvider removal for $MODULE_ID")
        return refreshStatus()
    }

    fun refreshStatus(): ModuleStatus {
        val rootProvider = queryRootProvider()
        val (installed, installError) = queryModuleInstallationState()
        val zygiskActive = queryZygisk()
        val selinux = selinuxChecker.evaluate()
        val diagnostic = listOfNotNull(
            rootProviderDiagnostic(rootProvider),
            installError,
        ).joinToString("; ").takeIf { it.isNotEmpty() }
        val supportedRoot = rootProvider == RootProvider.KERNELSU ||
            rootProvider == RootProvider.APATCH ||
            rootProvider == RootProvider.MAGISK
        val status = ModuleStatus(
            magiskModuleInstalled = installed && supportedRoot,
            zygiskEnabled = zygiskActive,
            selinuxState = selinux.state,
            policyToolAvailable = selinux.policyToolAvailable,
            policyAppliedVerified = false,
            nativeRouteVerified = false,
            javaFallbackRecommended = selinux.state == SelinuxState.ENFORCING && !selinux.policyToolAvailable,
            lastError = diagnostic,
        )
        cachedStatus = status
        return status
    }

    fun lastKnownStatus(): ModuleStatus = cachedStatus

    private fun updateStatus(lastError: String? = null): ModuleStatus {
        val refreshed = cachedStatus.copy(lastError = lastError ?: cachedStatus.lastError)
        cachedStatus = refreshed
        return refreshed
    }

    private fun queryZygisk(): Boolean {
        if (queryStandaloneZygiskModule()) {
            return true
        }
        return queryMagiskBuiltinZygisk()
    }

    private fun queryRootProvider(): RootProvider {
        val result = rootExecutor.runCommand(ROOT_PROVIDER_PROBE)
        if (!result.success) {
            return RootProvider.UNKNOWN
        }
        return when (
            result.stdout.lineSequence()
                .map { it.trim() }
                .firstOrNull {
                    it == "magisk" || it == "kernelsu" || it == "apatch" || it == "unknown"
                }
        ) {
            "kernelsu" -> RootProvider.KERNELSU
            "apatch" -> RootProvider.APATCH
            "magisk" -> RootProvider.MAGISK
            else -> RootProvider.UNKNOWN
        }
    }

    private fun rootProviderDiagnostic(provider: RootProvider): String? = when (provider) {
        RootProvider.KERNELSU, RootProvider.APATCH, RootProvider.MAGISK -> null
        RootProvider.UNKNOWN ->
            "Root provider not detected (KernelSU, APatch, or Magisk required)."
    }

    private fun blockUnsupportedRootOperation(
        provider: RootProvider,
        operation: String,
    ): ModuleStatus? {
        val providerDiagnostic = rootProviderDiagnostic(provider) ?: return null
        val blocked = cachedStatus.copy(
            magiskModuleInstalled = false,
            policyAppliedVerified = false,
            nativeRouteVerified = false,
            lastError = "$operation blocked. $providerDiagnostic",
        )
        cachedStatus = blocked
        return blocked
    }

    private fun queryMagiskBuiltinZygisk(): Boolean {
        val result = rootExecutor.runCommand(
            listOf("magisk", "--sqlite", "SELECT value FROM settings WHERE key='zygisk'"),
        )
        if (!result.success) {
            return false
        }
        val out = result.stdout.trim()
        val value = out
            .lineSequence()
            .mapNotNull { line ->
                line.substringAfter("value=", missingDelimiterValue = "")
                    .takeIf { it.isNotEmpty() }
            }
            .firstOrNull()
            ?.trim()
        return value == "1"
    }

    private fun queryStandaloneZygiskModule(): Boolean {
        val result = rootExecutor.runCommand(STANDALONE_ZYGISK_PROBE)
        if (result.success) {
            Log.i(PRIV_TAG, "Standalone Zygisk module detected")
            return true
        }
        return false
    }

    private fun queryModuleInstallationState(): Pair<Boolean, String?> {
        val result = rootExecutor.runCommand(
            listOf(
                "sh",
                "-c",
                "test -f /data/adb/modules/$MODULE_ID/module.prop && ! test -e /data/adb/modules/$MODULE_ID/disable",
            ),
        )
        if (result.exitCode == 0) {
            return true to null
        }
        if (result.exitCode == 1) {
            return false to null
        }
        val message = if (result.stderr.isNotEmpty()) {
            "unable to verify module installation: ${result.stderr}"
        } else {
            "unable to verify module installation (exit ${result.exitCode})"
        }
        Log.w(PRIV_TAG, message)
        return false to message
    }
}
