package com.viralcut.ai.core.modelmanager

import com.viralcut.ai.core.ai.ModelRuntime
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

class WhisperCppModelRuntime @Inject constructor() : ModelRuntime {
    override val familyId: String = "whisper.cpp (GGML)"
    override val isLoaded: Boolean = false
    override val isRuntimeIntegrated: Boolean = false

    override suspend fun loadModel(modelPath: String): Result<Unit> {
        val file = File(modelPath)
        if (!file.exists() || !ModelIntegrityVerifier.validateModelFormat(file, ModelFormat.GGML)) {
            return Result.failure(IllegalStateException("Invalid or missing GGML Whisper model at $modelPath"))
        }
        return Result.failure(
            UnsupportedOperationException(
                "Whisper model verified on disk, but native whisper.cpp JNI runtime is not bundled yet."
            )
        )
    }

    override suspend fun unloadModel() = Unit
}

class LlamaCppModelRuntime @Inject constructor() : ModelRuntime {
    override val familyId: String = "llama.cpp (GGUF)"
    override val isLoaded: Boolean = false
    override val isRuntimeIntegrated: Boolean = false

    override suspend fun loadModel(modelPath: String): Result<Unit> {
        val file = File(modelPath)
        if (!file.exists() || !ModelIntegrityVerifier.validateModelFormat(file, ModelFormat.GGUF)) {
            return Result.failure(IllegalStateException("Invalid or missing GGUF model at $modelPath"))
        }
        return Result.failure(
            UnsupportedOperationException(
                "GGUF model verified on disk, but native llama.cpp JNI runtime is not bundled yet."
            )
        )
    }

    override suspend fun unloadModel() = Unit
}

class TranslationModelRuntime @Inject constructor() : ModelRuntime {
    override val familyId: String = "Offline Translation Runtime"
    override val isLoaded: Boolean = false
    override val isRuntimeIntegrated: Boolean = false

    override suspend fun loadModel(modelPath: String): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException(
                "Offline translation runtime is not integrated in this build."
            )
        )
    }

    override suspend fun unloadModel() = Unit
}

@Singleton
class ModelRuntimeRegistry @Inject constructor(
    private val whisperRuntime: WhisperCppModelRuntime,
    private val llamaRuntime: LlamaCppModelRuntime,
    private val translationRuntime: TranslationModelRuntime
) {
    fun runtimeFor(category: ModelCategory): ModelRuntime? = when (category) {
        ModelCategory.SPEECH_RECOGNITION -> whisperRuntime
        ModelCategory.TEXT_INTELLIGENCE -> llamaRuntime
        ModelCategory.TRANSLATION -> translationRuntime
        ModelCategory.VISION_ANALYSIS -> null
    }
}
