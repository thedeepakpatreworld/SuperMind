package com.example.data.workspace

import com.example.domain.model.CodeSearchHit
import com.example.domain.model.OrchestrationPlanParser
import com.example.domain.model.WorkspaceFileStat
import java.io.File
import java.io.IOException

/**
 * Sandboxed real-filesystem backend workspace manager.
 * Every operation is strictly jailed inside `<rootDir>/<safeProjectId>/` and verified
 * via canonical path checks so AI agents can never traverse outside the active project.
 */
class WorkspaceFilesystem(private val workspacesRootDir: File) {

    init {
        if (!workspacesRootDir.exists()) {
            workspacesRootDir.mkdirs()
        }
    }

    private fun safeProjectId(projectId: String): String {
        val clean = projectId.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        if (clean.isBlank()) throw IllegalArgumentException("Invalid project identifier.")
        return clean.take(96)
    }

    fun getProjectRoot(projectId: String): File {
        val rootCanonical = workspacesRootDir.canonicalFile
        val projectDir = File(rootCanonical, safeProjectId(projectId))
        if (!projectDir.exists()) {
            projectDir.mkdirs()
        }
        val projectCanonical = projectDir.canonicalFile
        if (!projectCanonical.path.startsWith(rootCanonical.path + File.separator)) {
            throw SecurityException("Project directory escaped workspace sandbox.")
        }
        return projectCanonical
    }

    fun resolveSafeFile(projectId: String, relativePath: String): File {
        val sanitized = OrchestrationPlanParser.sanitizeWorkspacePath(relativePath)
        if (sanitized.isBlank()) {
            throw SecurityException("Unsafe workspace path rejected: '$relativePath'")
        }
        val projectRoot = getProjectRoot(projectId)
        val candidate = File(projectRoot, sanitized)
        val canonicalCandidate = candidate.canonicalFile
        if (!canonicalCandidate.path.startsWith(projectRoot.path + File.separator)) {
            throw SecurityException("Path traversal blocked for '$relativePath'")
        }
        return canonicalCandidate
    }

    fun createFolder(projectId: String, relativePath: String): Boolean {
        val dir = resolveSafeFile(projectId, relativePath)
        if (dir.exists()) return dir.isDirectory
        val created = dir.mkdirs()
        return created && dir.exists() && dir.isDirectory
    }

    fun writeFile(projectId: String, relativePath: String, content: String): WorkspaceFileStat {
        val target = resolveSafeFile(projectId, relativePath)
        target.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw IOException("Failed to create parent directory for '$relativePath'")
            }
        }
        // Atomic write via sibling temp file to prevent truncated reads/writes
        val tempFile = File(target.parentFile, ".${target.name}.tmp_${System.nanoTime()}")
        try {
            tempFile.writeText(content, Charsets.UTF_8)
            if (target.exists() && !target.delete()) {
                // Fall back to direct overwrite if platform blocks unlink before rename
                target.writeText(content, Charsets.UTF_8)
                tempFile.delete()
            } else if (!tempFile.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
        if (!target.exists() || !target.isFile) {
            throw IOException("Post-write verification failed: '$relativePath' does not exist on disk.")
        }
        return WorkspaceFileStat(
            path = relativePathOf(projectId, target),
            sizeBytes = target.length(),
            modifiedAt = target.lastModified()
        )
    }

    fun readFile(projectId: String, relativePath: String): String? {
        val target = resolveSafeFile(projectId, relativePath)
        if (!target.exists() || !target.isFile) return null
        return target.readText(Charsets.UTF_8)
    }

    fun fileExists(projectId: String, relativePath: String): Boolean {
        return runCatching {
            val target = resolveSafeFile(projectId, relativePath)
            target.exists() && target.isFile
        }.getOrDefault(false)
    }

    fun folderExists(projectId: String, relativePath: String): Boolean {
        return runCatching {
            val target = resolveSafeFile(projectId, relativePath)
            target.exists() && target.isDirectory
        }.getOrDefault(false)
    }

    fun renameFile(projectId: String, oldRelativePath: String, newRelativePath: String): Boolean {
        val source = resolveSafeFile(projectId, oldRelativePath)
        val destination = resolveSafeFile(projectId, newRelativePath)
        if (!source.exists() || !source.isFile) return false
        if (destination.exists()) {
            throw IOException("Destination '$newRelativePath' already exists. Refusing to overwrite.")
        }
        destination.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val renamed = source.renameTo(destination)
        if (renamed) {
            return destination.exists() && !source.exists()
        }
        // Fallback copy + delete across volumes
        source.copyTo(destination, overwrite = false)
        if (destination.exists() && destination.length() == source.length()) {
            return source.delete()
        }
        return false
    }

    fun deleteFile(projectId: String, relativePath: String): Boolean {
        val target = resolveSafeFile(projectId, relativePath)
        if (!target.exists()) return false
        val deleted = if (target.isFile) target.delete() else false
        return deleted && !target.exists()
    }

    fun deleteProjectWorkspace(projectId: String): Boolean {
        val dir = getProjectRoot(projectId)
        return if (dir.exists()) dir.deleteRecursively() else true
    }

    fun listFiles(projectId: String): List<WorkspaceFileStat> {
        val root = getProjectRoot(projectId)
        return root.walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".tmp") && !it.name.startsWith(".") }
            .map { file ->
                WorkspaceFileStat(
                    path = relativePathOf(projectId, file),
                    sizeBytes = file.length(),
                    modifiedAt = file.lastModified()
                )
            }
            .sortedBy { it.path.lowercase() }
            .toList()
    }

    fun listFolders(projectId: String): List<String> {
        val root = getProjectRoot(projectId)
        return root.walkTopDown()
            .filter { it.isDirectory && it != root }
            .map { relativePathOf(projectId, it) }
            .sortedBy { it.lowercase() }
            .toList()
    }

    fun searchCode(
        projectId: String,
        query: String,
        caseSensitive: Boolean = false,
        maxHits: Int = 100
    ): List<CodeSearchHit> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()
        val root = getProjectRoot(projectId)
        val hits = mutableListOf<CodeSearchHit>()
        val comparison = if (caseSensitive) cleanQuery else cleanQuery.lowercase()

        for (file in root.walkTopDown().filter { it.isFile && it.length() < 512_000 }) {
            val relPath = relativePathOf(projectId, file)
            if (relPath.startsWith(".")) continue
            val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: continue
            lines.forEachIndexed { idx, line ->
                val haystack = if (caseSensitive) line else line.lowercase()
                if (haystack.contains(comparison)) {
                    hits.add(
                        CodeSearchHit(
                            path = relPath,
                            lineNumber = idx + 1,
                            lineSnippet = line.trim().take(180)
                        )
                    )
                    if (hits.size >= maxHits) return hits
                }
            }
        }
        return hits
    }

    fun buildProjectTreeSummary(projectId: String): String {
        val folders = listFolders(projectId)
        val files = listFiles(projectId)
        return buildString {
            if (folders.isNotEmpty()) {
                appendLine("Folders (${folders.size}): ${folders.joinToString(", ")}")
            }
            if (files.isEmpty()) {
                appendLine("Files: (empty workspace)")
            } else {
                appendLine("Files (${files.size}):")
                files.take(60).forEach { stat ->
                    appendLine("- ${stat.path} (${stat.sizeBytes} B)")
                }
                if (files.size > 60) {
                    appendLine("... and ${files.size - 60} more files")
                }
            }
        }.trimEnd()
    }

    private fun relativePathOf(projectId: String, file: File): String {
        val rootPath = getProjectRoot(projectId).path
        return file.canonicalFile.path
            .removePrefix(rootPath)
            .trimStart(File.separatorChar)
            .replace('\\', '/')
    }
}
