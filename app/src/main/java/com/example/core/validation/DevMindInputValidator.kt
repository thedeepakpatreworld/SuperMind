package com.example.core.validation

/**
 * Client-side input validation matching firestore.rules constraints 1:1
 * and blocking accidental credential storage inside synced documents.
 */
object DevMindInputValidator {
    private val secretQueryRegex = Regex("(?i)(api_key|apikey|token|secret|password|bearer)=")
    private val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .ifBlank { "id_${System.currentTimeMillis()}" }
            .take(128)

    fun isValidId(id: String): Boolean =
        id.length in 1..128 && validIdRegex.matches(id)

    fun validateDisplayName(raw: String): Result<String> {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> Result.failure(IllegalArgumentException("Display name cannot be empty."))
            clean.length > 80 -> Result.failure(IllegalArgumentException("Display name must be 80 characters or fewer."))
            else -> Result.success(clean)
        }
    }

    fun validateBio(raw: String): Result<String> {
        val clean = raw.trim()
        return if (clean.length > 240) {
            Result.failure(IllegalArgumentException("Bio must be 240 characters or fewer."))
        } else {
            Result.success(clean)
        }
    }

    fun validateProjectName(raw: String): Result<String> {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> Result.failure(IllegalArgumentException("Project name is required."))
            clean.length > 120 -> Result.failure(IllegalArgumentException("Project name must be 120 characters or fewer."))
            else -> Result.success(clean)
        }
    }

    fun validateEndpointUrl(raw: String, allowLoopbackHttp: Boolean): Result<String> {
        val clean = raw.trim()
        if (clean.isEmpty()) return Result.success("")
        if (clean.length > 300) {
            return Result.failure(IllegalArgumentException("Endpoint URL must be 300 characters or fewer."))
        }
        if (secretQueryRegex.containsMatchIn(clean)) {
            return Result.failure(IllegalArgumentException("Do not embed API keys, tokens, or secrets in endpoint URLs."))
        }
        val lower = clean.lowercase()
        val isHttps = lower.startsWith("https://")
        val isLocalHttp = allowLoopbackHttp && (
            lower.startsWith("http://localhost") ||
                lower.startsWith("http://127.0.0.1") ||
                lower.startsWith("http://10.0.2.2") ||
                lower.startsWith("http://10.0.3.2")
            )
        return if (isHttps || isLocalHttp) {
            Result.success(clean)
        } else {
            Result.failure(
                IllegalArgumentException(
                    if (allowLoopbackHttp) "Use https:// or loopback/emulator http:// URLs."
                    else "Custom backend servers must use https://."
                )
            )
        }
    }

    fun validateMessageContent(raw: String): Result<String> {
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> Result.failure(IllegalArgumentException("Message content cannot be empty."))
            clean.length > 20000 -> Result.failure(IllegalArgumentException("Message exceeds 20,000 character limit."))
            else -> Result.success(clean)
        }
    }

    fun validateSkill(name: String, category: String, instructions: String): Result<Triple<String, String, String>> {
        val cleanName = name.trim()
        val cleanCategory = category.trim().ifBlank { "Custom" }
        val cleanInstr = instructions.trim()
        return when {
            cleanName.isEmpty() -> Result.failure(IllegalArgumentException("Skill name is required."))
            cleanName.length > 100 -> Result.failure(IllegalArgumentException("Skill name must be 100 characters or fewer."))
            cleanCategory.length > 48 -> Result.failure(IllegalArgumentException("Category must be 48 characters or fewer."))
            cleanInstr.isEmpty() -> Result.failure(IllegalArgumentException("Skill instructions are required."))
            cleanInstr.length > 2000 -> Result.failure(IllegalArgumentException("Instructions must be 2,000 characters or fewer."))
            else -> Result.success(Triple(cleanName, cleanCategory, cleanInstr))
        }
    }

    fun validateFontSize(sizeSp: Int): Int = sizeSp.coerceIn(10, 20)

    fun validateTaskStatus(status: String): String =
        if (status in setOf("PENDING", "RUNNING", "DONE", "FAILED")) status else "PENDING"
}
