package com.example.data.export

import android.content.Context
import android.net.Uri
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports projects as real .zip archives through Android Storage Access Framework (SAF),
 * requiring zero broad storage permissions.
 */
object ProjectExporter {

    suspend fun writeProjectZip(
        context: Context,
        destinationUri: Uri,
        project: ProjectEntity,
        files: List<ProjectFileEntity>
    ): Int = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(destinationUri)
            ?: throw IllegalStateException("Could not open destination file for writing.")

        val safeRoot = sanitizeZipName(project.name)
        var entriesWritten = 0
        output.use { rawOut ->
            ZipOutputStream(rawOut).use { zip ->
                // Write manifest README metadata at archive root
                val manifestContent = buildProjectSummary(project, files)
                zip.putNextEntry(ZipEntry("$safeRoot/DEVMIND_MANIFEST.md"))
                zip.write(manifestContent.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                entriesWritten++

                val seenEntries = mutableSetOf("$safeRoot/DEVMIND_MANIFEST.md")
                files.forEach { file ->
                    val cleanPath = com.example.domain.model.OrchestrationPlanParser.sanitizeWorkspacePath(file.path)
                    val entryName = "$safeRoot/$cleanPath"
                    if (cleanPath.isNotEmpty() && seenEntries.add(entryName)) {
                        zip.putNextEntry(ZipEntry(entryName))
                        zip.write(file.content.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                        entriesWritten++
                    }
                }
            }
        }
        entriesWritten
    }

    fun buildProjectSummary(project: ProjectEntity, files: List<ProjectFileEntity>): String = buildString {
        appendLine("# ${project.name}")
        appendLine()
        appendLine("- **Type:** ${project.type}")
        appendLine("- **Stack:** ${project.stack}")
        appendLine("- **Files:** ${files.size}")
        appendLine("- **Exported by:** DevMind AI")
        appendLine()
        appendLine("## Description")
        appendLine(project.description.ifBlank { "No description provided." })
        if (project.architectureSummary.isNotBlank()) {
            appendLine()
            appendLine("## Architecture")
            appendLine(project.architectureSummary)
        }
        appendLine()
        appendLine("## File Tree")
        files.sortedBy { it.path }.forEach { file ->
            appendLine("- `${file.path}` (${file.content.lines().size} lines)")
        }
    }

    fun sanitizeZipName(name: String): String =
        name.lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .ifEmpty { "devmind_project" }
}
