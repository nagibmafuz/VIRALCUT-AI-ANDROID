package com.viralcut.ai.core.modelmanager

import android.os.Build
import com.viralcut.ai.core.common.util.TimeAndFormatters
import javax.inject.Inject
import javax.inject.Singleton

enum class CompatibilityStatus(val label: String) {
    COMPATIBLE("Compatible"),
    COMPATIBLE_WITH_WARNING("Compatible with warning"),
    NOT_COMPATIBLE("Not compatible")
}

data class ModelCompatibilityResult(
    val status: CompatibilityStatus,
    val reasons: List<String>
)

@Singleton
class ModelCompatibilityChecker @Inject constructor(
    private val runtimeRegistry: ModelRuntimeRegistry
) {
    fun evaluate(
        model: ManagedAiModel,
        memoryInfo: DeviceMemoryInfo,
        storageCheck: ModelStorageCheck,
        sdkInt: Int = Build.VERSION.SDK_INT,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList()
    ): ModelCompatibilityResult {
        val blockingReasons = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (sdkInt < 26) {
            blockingReasons += "Requires Android 8.0 (API 26) or higher (device is API $sdkInt)."
        }

        val hasArm64 = supportedAbis.any { it == "arm64-v8a" || it == "x86_64" }
        if (!hasArm64 && model.requiredRamMb >= 1000) {
            blockingReasons += "Requires a 64-bit CPU ABI (arm64-v8a) for ${model.requiredRamMb} MB model."
        } else if (!hasArm64) {
            warnings += "32-bit ABI detected (${supportedAbis.joinToString()}); performance may be limited."
        }

        val totalRamMb = memoryInfo.totalRamBytes / (1024L * 1024L)
        val availRamMb = memoryInfo.availableRamBytes / (1024L * 1024L)
        if (totalRamMb > 0L && totalRamMb < model.requiredRamMb) {
            blockingReasons += "Estimated ${model.requiredRamMb} MB RAM exceeds device total RAM (${totalRamMb} MB)."
        } else if (availRamMb > 0L && availRamMb < model.requiredRamMb) {
            warnings += "Currently available RAM (${availRamMb} MB) is below ${model.requiredRamMb} MB; close background apps before running."
        }

        if (!storageCheck.hasEnoughSpace) {
            blockingReasons += "Insufficient storage: ${TimeAndFormatters.formatBytes(storageCheck.availableBytes)} free, " +
                "${TimeAndFormatters.formatBytes(storageCheck.requiredBytes)} required (including safety margin)."
        }

        val runtime = runtimeRegistry.runtimeFor(model.category)
        if (runtime == null || !runtime.isRuntimeIntegrated) {
            warnings += "Model file can be downloaded and verified, but native inference runtime (${runtime?.familyId ?: model.category.displayName}) is not yet integrated in this build."
        }

        return when {
            blockingReasons.isNotEmpty() -> ModelCompatibilityResult(
                status = CompatibilityStatus.NOT_COMPATIBLE,
                reasons = blockingReasons + warnings
            )
            warnings.isNotEmpty() -> ModelCompatibilityResult(
                status = CompatibilityStatus.COMPATIBLE_WITH_WARNING,
                reasons = warnings
            )
            else -> ModelCompatibilityResult(
                status = CompatibilityStatus.COMPATIBLE,
                reasons = listOf("Device meets Android, CPU ABI, RAM, and storage requirements.")
            )
        }
    }
}
