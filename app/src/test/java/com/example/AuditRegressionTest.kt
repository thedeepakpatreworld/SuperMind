package com.example

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.export.ProjectExporter
import com.example.data.local.ModelConfigEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
class AuditRegressionTest {

    @Test
    fun projectExporter_sanitizesZipSlipPathsAndDeduplicatesEntries() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val zipFile = File.createTempFile("devmind_export_audit_", ".zip")
        zipFile.deleteOnExit()

        val project = ProjectEntity(
            id = "p_audit",
            name = "Audit App!",
            description = "Export verification project",
            type = "ANDROID_APP",
            stack = "Kotlin + Compose"
        )
        val files = listOf(
            ProjectFileEntity("f1", "p_audit", "src/Main.kt", "kotlin", "fun main() = Unit"),
            ProjectFileEntity("f2", "p_audit", "src/Main.kt", "kotlin", "fun main() = println(1)"),
            ProjectFileEntity("f3", "p_audit", "../../evil/escape.txt", "text", "blocked")
        )

        val entriesWritten = ProjectExporter.writeProjectZip(
            context = context,
            destinationUri = Uri.fromFile(zipFile),
            project = project,
            files = files
        )

        val entryNames = mutableListOf<String>()
        ZipInputStream(zipFile.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                entry = zis.nextEntry
            }
        }

        // Manifest + unique Main.kt + sanitized non-traversal entry
        assertEquals(entryNames.size, entriesWritten)
        assertTrue(entryNames.any { it.endsWith("/DEVMIND_MANIFEST.md") })
        assertEquals(1, entryNames.count { it.endsWith("/src/Main.kt") })
        assertTrue(entryNames.none { it.contains("..") })
        assertTrue(zipFile.length() > 0L)
    }

    @Test
    fun modelConfigCopy_preservesCapabilitiesDuringCloudMerge() {
        val local = ModelConfigEntity(
            id = "openrouter_qwen",
            providerType = "CUSTOM_BACKEND",
            adapter = "OPENAI_COMPATIBLE",
            category = "OPEN_WEIGHT",
            displayName = "OpenRouter Qwen",
            endpointUrl = "https://openrouter.ai/api/v1",
            modelName = "qwen/qwen-2.5-coder-32b-instruct:free",
            contextWindowTokens = 131_072,
            supportsCoding = true,
            supportsVision = false,
            isFreeTier = true,
            requiresAuth = true,
            isActive = true,
            availabilityState = "AVAILABLE",
            lastStatus = "Connected",
            lastLatencyMs = 145L,
            lastCheckedAt = 100L
        )
        val merged = local.copy(
            lastStatus = "Synced OK",
            lastCheckedAt = 200L
        )
        assertEquals("OPENAI_COMPATIBLE", merged.adapter)
        assertEquals("OPEN_WEIGHT", merged.category)
        assertEquals(131_072, merged.contextWindowTokens)
        assertEquals(true, merged.supportsCoding)
        assertEquals(true, merged.isFreeTier)
        assertEquals(true, merged.requiresAuth)
        assertEquals("AVAILABLE", merged.availabilityState)
        assertEquals(145L, merged.lastLatencyMs)
        assertEquals("Synced OK", merged.lastStatus)
    }
}
