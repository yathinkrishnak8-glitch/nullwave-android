package dev.nullwave.app

import dev.nullwave.app.data.download.DownloadStatus
import dev.nullwave.app.data.download.ModelDownloadManager
import dev.nullwave.app.data.model.ModelArtifact
import dev.nullwave.app.data.model.ModelCatalog
import dev.nullwave.app.data.model.ModelKind
import dev.nullwave.app.data.model.ModelSpec
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class ModelDownloadManagerTest {
    private lateinit var server: MockWebServer
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = Files.createTempDirectory("nullwave_dl_test").toFile()
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `downloads artifact verifies sha256 and marks installed`() = runTest {
        val payload = "NULLWAVE_GGUF_VERIFIED_PAYLOAD_DATA".repeat(200).toByteArray()
        val expectedHash = sha256(payload)
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))

        val spec = ModelSpec(
            id = "test-default",
            displayName = "Test Model",
            shortLabel = "Test",
            versionTag = "v1",
            kind = ModelKind.CHAT_LLM,
            summary = "Test",
            ramEstimateMb = 100,
            isDefault = true,
            isExperimental = false,
            artifacts = listOf(
                ModelArtifact(
                    fileName = "model.gguf",
                    url = server.url("/model.gguf").toString(),
                    sizeBytes = payload.size.toLong(),
                    sha256 = expectedHash
                )
            )
        )

        val manager = ModelDownloadManager(
            modelsDir = tempDir,
            storageInspector = { 500L * 1024L * 1024L },
            ioDispatcher = StandardTestDispatcher(testScheduler),
            catalog = listOf(spec),
            safetyHeadroomBytes = 1024L
        )

        manager.downloadBlockingForTest(spec.id)

        val state = manager.states.value[spec.id]
        assertEquals(DownloadStatus.INSTALLED, state?.status)
        assertTrue(manager.isModelInstalled(spec.id))

        manager.delete(spec.id)
        assertFalse(manager.isModelInstalled(spec.id))
        assertEquals(DownloadStatus.IDLE, manager.states.value[spec.id]?.status)
    }

    @Test
    fun `rejects corrupted payload on sha256 mismatch`() = runTest {
        val payload = "CORRUPTED_BYTES".toByteArray()
        server.enqueue(MockResponse().setResponseCode(200).setBody(Buffer().write(payload)))

        val spec = ModelSpec(
            id = "test-corrupt",
            displayName = "Corrupt Model",
            shortLabel = "Corrupt",
            versionTag = "v1",
            kind = ModelKind.CHAT_LLM,
            summary = "Test",
            ramEstimateMb = 100,
            isDefault = true,
            isExperimental = false,
            artifacts = listOf(
                ModelArtifact(
                    fileName = "model.gguf",
                    url = server.url("/corrupt.gguf").toString(),
                    sizeBytes = payload.size.toLong(),
                    sha256 = "0000000000000000000000000000000000000000000000000000000000000000"
                )
            )
        )

        val manager = ModelDownloadManager(
            modelsDir = tempDir,
            storageInspector = { 500L * 1024L * 1024L },
            ioDispatcher = StandardTestDispatcher(testScheduler),
            catalog = listOf(spec),
            safetyHeadroomBytes = 1024L
        )

        manager.downloadBlockingForTest(spec.id)

        val state = manager.states.value[spec.id]
        assertEquals(DownloadStatus.ERROR, state?.status)
        assertTrue(state?.errorMessage?.contains("Checksum mismatch") == true)
        assertFalse(manager.isModelInstalled(spec.id))
    }

    @Test
    fun `blocks download when free storage is insufficient`() = runTest {
        val spec = ModelSpec(
            id = "test-space",
            displayName = "Large Model",
            shortLabel = "Large",
            versionTag = "v1",
            kind = ModelKind.CHAT_LLM,
            summary = "Test",
            ramEstimateMb = 760,
            isDefault = true,
            isExperimental = false,
            artifacts = listOf(
                ModelArtifact(
                    fileName = "big.gguf",
                    url = server.url("/big.gguf").toString(),
                    sizeBytes = 700L * 1024L * 1024L,
                    sha256 = "abc"
                )
            )
        )

        val manager = ModelDownloadManager(
            modelsDir = tempDir,
            storageInspector = { 100L * 1024L * 1024L },
            ioDispatcher = StandardTestDispatcher(testScheduler),
            catalog = listOf(spec),
            safetyHeadroomBytes = 50L * 1024L * 1024L
        )

        manager.downloadBlockingForTest(spec.id)

        val state = manager.states.value[spec.id]
        assertEquals(DownloadStatus.ERROR, state?.status)
        assertTrue(state?.errorMessage?.contains("Not enough free storage") == true)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `resumes partial download using http range header`() = runTest {
        val firstHalf = "PART_ONE_DATA_".repeat(50).toByteArray()
        val secondHalf = "PART_TWO_DATA_".repeat(50).toByteArray()
        val fullPayload = firstHalf + secondHalf
        val expectedHash = sha256(fullPayload)

        val spec = ModelSpec(
            id = "test-resume",
            displayName = "Resume Model",
            shortLabel = "Resume",
            versionTag = "v1",
            kind = ModelKind.VOICE_TTS,
            summary = "Test",
            ramEstimateMb = 190,
            isDefault = true,
            isExperimental = false,
            artifacts = listOf(
                ModelArtifact(
                    fileName = "voice.safetensors",
                    url = server.url("/voice.safetensors").toString(),
                    sizeBytes = fullPayload.size.toLong(),
                    sha256 = expectedHash
                )
            )
        )

        val modelDir = File(tempDir, spec.id).apply { mkdirs() }
        File(modelDir, "voice.safetensors.part").writeBytes(firstHalf)

        server.enqueue(
            MockResponse()
                .setResponseCode(206)
                .setBody(Buffer().write(secondHalf))
        )

        val manager = ModelDownloadManager(
            modelsDir = tempDir,
            storageInspector = { 500L * 1024L * 1024L },
            ioDispatcher = StandardTestDispatcher(testScheduler),
            catalog = listOf(spec),
            safetyHeadroomBytes = 1024L
        )

        assertEquals(DownloadStatus.PAUSED, manager.states.value[spec.id]?.status)
        manager.downloadBlockingForTest(spec.id)

        val recorded = server.takeRequest()
        assertEquals("bytes=${firstHalf.size}-", recorded.getHeader("Range"))
        assertEquals(DownloadStatus.INSTALLED, manager.states.value[spec.id]?.status)
    }

    @Test
    fun `exports moves and re-imports local model with sha256 verification`() = runTest {
        val payload = "LOCAL_SIDELOAD_GGUF_DATA".repeat(120).toByteArray()
        val expectedHash = sha256(payload)
        val spec = ModelSpec(
            id = "test-portability",
            displayName = "Portable Model",
            shortLabel = "Portable",
            versionTag = "v1",
            kind = ModelKind.CHAT_LLM,
            summary = "Test",
            ramEstimateMb = 100,
            isDefault = true,
            isExperimental = false,
            artifacts = listOf(
                ModelArtifact(
                    fileName = "portable.gguf",
                    url = server.url("/portable.gguf").toString(),
                    sizeBytes = payload.size.toLong(),
                    sha256 = expectedHash
                )
            )
        )

        val manager = ModelDownloadManager(
            modelsDir = tempDir,
            storageInspector = { 500L * 1024L * 1024L },
            ioDispatcher = StandardTestDispatcher(testScheduler),
            catalog = listOf(spec),
            safetyHeadroomBytes = 1024L
        )

        // Reject bad checksum on import
        val badRes = manager.importPrimaryArtifact(spec.id, ByteArrayInputStream("WRONG".toByteArray()))
        assertTrue(badRes.isFailure)
        assertFalse(manager.isModelInstalled(spec.id))

        // Accept valid checksum on import
        val goodRes = manager.importPrimaryArtifact(spec.id, ByteArrayInputStream(payload))
        assertTrue(goodRes.isSuccess)
        assertTrue(manager.isModelInstalled(spec.id))

        // Export & move out (deleteAfterExport = true)
        val exportedBytes = ByteArrayOutputStream()
        val moveRes = manager.exportPrimaryArtifact(spec.id, exportedBytes, deleteAfterExport = true)
        assertTrue(moveRes.isSuccess)
        assertArrayEquals(payload, exportedBytes.toByteArray())
        assertFalse(manager.isModelInstalled(spec.id))
    }

    @Test
    fun `both 18M and 100M audio weight tiers are downloadable with pinned sha256`() {
        assertEquals(2, ModelCatalog.downloadableVoiceModels.size)
        ModelCatalog.downloadableVoiceModels.forEach { spec ->
            assertTrue(spec.canDownload)
            assertFalse(spec.isExperimental)
            assertTrue(spec.artifacts.all { it.sha256.length == 64 })
        }
        assertEquals("18M", ModelCatalog.defaultVoiceModel.shortLabel)
        assertEquals("100M", ModelCatalog.highCapacityVoiceModel.shortLabel)
    }

    @Test
    fun `experimental chat models cannot be downloaded`() {
        ModelCatalog.experimentalModels.forEach { exp ->
            assertFalse(exp.canDownload)
            assertTrue(exp.isExperimental)
        }
    }
}
