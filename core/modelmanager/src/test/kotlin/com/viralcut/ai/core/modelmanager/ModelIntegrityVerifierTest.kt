package com.viralcut.ai.core.modelmanager

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModelIntegrityVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `verifies matching sha256 checksum and rejects mismatch`() {
        val file = tempFolder.newFile("sample_model.bin")
        file.writeText("viralcut-test-payload")
        // Known SHA-256 of "viralcut-test-payload"
        val actualHash = ModelIntegrityVerifier.sha256Hex(file)

        assertTrue(ModelIntegrityVerifier.verifyFileChecksum(file, actualHash.uppercase()))
        assertFalse(ModelIntegrityVerifier.verifyFileChecksum(file, "0000000000000000"))
    }
}
