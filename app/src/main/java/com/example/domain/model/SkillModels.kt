package com.example.domain.model

import com.example.core.validation.DevMindInputValidator
import com.example.data.local.SkillEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Result of automatic Main Agent skill resolution for a given project, role, and prompt.
 */
data class SkillResolutionResult(
    val selectedSkills: List<SkillEntity>,
    val autoLoadedIds: Set<String>,
    val matchReasons: Map<String, String>
)

/**
 * Returns the 10 required structured sections as ordered label-value pairs.
 */
fun SkillEntity.structuredSections(): List<Pair<String, String>> = listOf(
    "Role and Expertise" to roleAndExpertise,
    "Technology Knowledge" to technologyKnowledge,
    "Architecture Guidelines" to architectureGuidelines,
    "Development Workflow" to developmentWorkflow,
    "Coding Standards" to codingStandards,
    "Best Practices" to bestPractices,
    "Testing Procedures" to testingProcedures,
    "Debugging Procedures" to debuggingProcedures,
    "Common Mistakes" to commonMistakes,
    "Quality Checklist" to qualityChecklist
)

fun SkillEntity.filledSectionCount(): Int =
    structuredSections().count { it.second.isNotBlank() }

fun SkillEntity.hasStructuredSections(): Boolean =
    filledSectionCount() >= 3

fun SkillEntity.matchedProjectTypesList(): List<String> =
    matchedProjectTypes.split(',')
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }

fun SkillEntity.keywordsList(): List<String> =
    keywords.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }

fun SkillEntity.matchesSearchQuery(rawQuery: String): Boolean {
    val q = rawQuery.trim().lowercase()
    if (q.isEmpty()) return true
    return name.lowercase().contains(q) ||
        category.lowercase().contains(q) ||
        description.lowercase().contains(q) ||
        keywords.lowercase().contains(q) ||
        matchedProjectTypes.lowercase().contains(q) ||
        instructions.lowercase().contains(q) ||
        roleAndExpertise.lowercase().contains(q) ||
        technologyKnowledge.lowercase().contains(q) ||
        bestPractices.lowercase().contains(q)
}

/**
 * Produces a Firestore-safe compact instructions string (<= 1950 chars) so deployed
 * firestore.rules `validStr(data.instructions, 1, 2000)` never rejects rich skills.
 */
fun SkillEntity.toCloudCompactInstructions(): String {
    val base = instructions.trim().ifBlank {
        buildString {
            if (roleAndExpertise.isNotBlank()) append("Role: $roleAndExpertise. ")
            if (architectureGuidelines.isNotBlank()) append("Arch: $architectureGuidelines. ")
            if (bestPractices.isNotBlank()) append("Best: $bestPractices")
        }
    }
    return base.trim().ifBlank { "Engineering skill guidelines for $name." }.take(1950)
}

/**
 * Formats a skill into a structured prompt directive for the Main Agent.
 * Uses compact mode automatically when many skills are loaded to preserve context budget.
 */
fun SkillEntity.toAgentPromptBlock(compact: Boolean = false): String {
    if (!hasStructuredSections()) {
        return "### $name ($category)\n${instructions.trim()}"
    }
    if (compact) {
        return buildString {
            appendLine("### $name ($category)")
            if (roleAndExpertise.isNotBlank()) appendLine("- Role: ${roleAndExpertise.take(220)}")
            if (architectureGuidelines.isNotBlank()) appendLine("- Architecture: ${architectureGuidelines.take(240)}")
            if (codingStandards.isNotBlank()) appendLine("- Standards: ${codingStandards.take(200)}")
            if (commonMistakes.isNotBlank()) appendLine("- Avoid: ${commonMistakes.take(180)}")
            if (qualityChecklist.isNotBlank()) {
                val topChecks = qualityChecklist.lineSequence().take(3).joinToString("; ")
                appendLine("- Checks: ${topChecks.take(180)}")
            }
        }.trimEnd()
    }
    return buildString {
        appendLine("### $name ($category · v$version)")
        structuredSections().forEach { (title, body) ->
            if (body.isNotBlank()) {
                appendLine("**$title:** ${body.trim()}")
            }
        }
    }.trimEnd()
}

/**
 * Exports a single skill to reusable AGENTS.md / SKILL.md Markdown format.
 */
fun SkillEntity.toExportMarkdown(): String = buildString {
    appendLine("# $name")
    appendLine()
    appendLine("- **ID:** `$id`")
    appendLine("- **Category:** $category")
    appendLine("- **Version:** $version")
    if (matchedProjectTypes.isNotBlank()) appendLine("- **Project Types:** $matchedProjectTypes")
    if (keywords.isNotBlank()) appendLine("- **Keywords:** $keywords")
    appendLine()
    appendLine("> ${description.trim()}")
    appendLine()
    if (hasStructuredSections()) {
        structuredSections().forEach { (title, body) ->
            appendLine("## $title")
            appendLine(body.trim().ifBlank { "_Not specified._" })
            appendLine()
        }
    } else {
        appendLine("## Instructions")
        appendLine(instructions.trim())
        appendLine()
    }
}.trimEnd()

/**
 * Main Agent automatic skill loader.
 * Identifies project type, stack, file extensions, agent role, and prompt keywords
 * to automatically select the most relevant domain and cross-cutting skills.
 */
object SkillAutoRouter {

    private val debuggingTriggers = listOf(
        "debug", "bug", "crash", "exception", "stacktrace", "stack trace",
        "error", "fix", "anr", "freeze", "hang", "deadlock", "race", "leak", "broken", "fail"
    )
    private val testingTriggers = listOf(
        "test", "unit test", "robolectric", "pytest", "vitest", "jest",
        "playwright", "qa", "coverage", "assertion", "edge case", "verify"
    )
    private val securityTriggers = listOf(
        "security", "audit", "auth", "login", "token", "key", "secret", "password",
        "xss", "sql injection", "sqli", "ssrf", "csrf", "encrypt", "keystore", "permission", "rule", "owasp"
    )
    private val performanceTriggers = listOf(
        "performance", "optimize", "slow", "lag", "jank", "fps", "latency",
        "memory", "gc", "startup", "bundle", "apk size", "profile", "benchmark", "cache"
    )

    fun resolve(
        allSkills: List<SkillEntity>,
        projectType: ProjectType?,
        projectStack: String = "",
        filePaths: List<String> = emptyList(),
        agentRole: AgentRole? = null,
        promptText: String = "",
        autoLoadEnabled: Boolean = true,
        maxPromptSkills: Int = 6
    ): SkillResolutionResult {
        if (allSkills.isEmpty()) {
            return SkillResolutionResult(emptyList(), emptySet(), emptyMap())
        }

        val reasons = linkedMapOf<String, String>()
        val autoIds = linkedSetOf<String>()
        val scores = mutableMapOf<String, Int>()

        val normalizedStack = projectStack.lowercase()
        val normalizedPrompt = promptText.lowercase()
        val extensions = filePaths.mapNotNull { path ->
            path.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() && it != path.lowercase() }
        }.toSet()

        if (autoLoadEnabled) {
            for (skill in allSkills) {
                var score = 0
                val matched = mutableListOf<String>()

                // 1. Direct ProjectType match (highest confidence)
                if (projectType != null && projectType.name in skill.matchedProjectTypesList()) {
                    score += 100
                    matched.add("Project: ${projectType.shortLabel}")
                }

                // 2. File extension & stack keyword match
                val skillKeywords = skill.keywordsList()
                val stackHit = skillKeywords.firstOrNull { kw ->
                    kw.length >= 3 && normalizedStack.contains(kw)
                }
                if (stackHit != null) {
                    score += 45
                    matched.add("Stack: $stackHit")
                }

                val extMatch = when (skill.id) {
                    "skill_android_dev" -> "kt" in extensions || "kts" in extensions
                    "skill_web_dev" -> "html" in extensions || "tsx" in extensions || "jsx" in extensions || "css" in extensions
                    "skill_python_dev" -> "py" in extensions
                    "skill_unity_dev" -> "cs" in extensions
                    "skill_unreal_dev" -> "cpp" in extensions || "h" in extensions
                    "skill_database_eng" -> "sql" in extensions
                    else -> false
                }
                if (extMatch && score < 100) {
                    score += 35
                    matched.add("Files")
                }

                // 3. Cross-cutting role triggers
                when (agentRole) {
                    AgentRole.DEBUGGER -> if (skill.id == "skill_debugging") {
                        score += 85; matched.add("Role: Debugger")
                    }
                    AgentRole.TESTER -> if (skill.id == "skill_software_testing") {
                        score += 85; matched.add("Role: Tester")
                    }
                    AgentRole.REVIEWER -> if (skill.id == "skill_security_auditing" || skill.id == "skill_perf_optimization") {
                        score += 65; matched.add("Role: Reviewer")
                    }
                    else -> Unit
                }

                // 4. Prompt intent triggers
                if (normalizedPrompt.isNotBlank()) {
                    when (skill.id) {
                        "skill_debugging" -> if (debuggingTriggers.any { normalizedPrompt.contains(it) }) {
                            score += 60; matched.add("Prompt: debug")
                        }
                        "skill_software_testing" -> if (testingTriggers.any { normalizedPrompt.contains(it) }) {
                            score += 60; matched.add("Prompt: test")
                        }
                        "skill_security_auditing" -> if (securityTriggers.any { normalizedPrompt.contains(it) }) {
                            score += 65; matched.add("Prompt: security")
                        }
                        "skill_perf_optimization" -> if (performanceTriggers.any { normalizedPrompt.contains(it) }) {
                            score += 60; matched.add("Prompt: perf")
                        }
                        else -> {
                            val promptHit = skillKeywords.firstOrNull { kw ->
                                kw.length >= 4 && normalizedPrompt.contains(kw)
                            }
                            if (promptHit != null) {
                                score += 30
                                matched.add("Keyword: $promptHit")
                            }
                        }
                    }
                }

                if (score >= 40) {
                    autoIds.add(skill.id)
                    scores[skill.id] = score
                    reasons[skill.id] = matched.distinct().take(2).joinToString(" · ")
                }
            }
        }

        // Merge auto-matched skills with manually enabled skills, sorted by relevance
        val selected = allSkills
            .filter { it.id in autoIds || it.isEnabled }
            .sortedWith(
                compareByDescending<SkillEntity> { scores[it.id] ?: 0 }
                    .thenByDescending { it.isEnabled }
                    .thenBy { it.name }
            )
            .take(maxPromptSkills)

        selected.forEach { s ->
            if (s.id !in reasons && s.isEnabled) {
                reasons[s.id] = "Enabled"
            }
        }

        return SkillResolutionResult(
            selectedSkills = selected,
            autoLoadedIds = autoIds,
            matchReasons = reasons
        )
    }
}

/**
 * Safe, bounded JSON & Markdown importer/exporter for reusable Developer Skills.
 * Rejects oversized payloads (> 256 KB) and caps batch imports at 50 skills.
 */
object SkillCodec {
    const val MAX_IMPORT_BYTES = 256 * 1024
    const val MAX_IMPORT_SKILLS = 50
    private const val MAX_SECTION_CHARS = 4000

    fun exportToJson(skills: List<SkillEntity>): String {
        val arr = JSONArray()
        skills.forEach { s ->
            val obj = JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("category", s.category)
                put("version", s.version)
                put("description", s.description)
                put("instructions", s.instructions)
                put("isEnabled", s.isEnabled)
                put("matchedProjectTypes", s.matchedProjectTypes)
                put("keywords", s.keywords)
                put("roleAndExpertise", s.roleAndExpertise)
                put("technologyKnowledge", s.technologyKnowledge)
                put("architectureGuidelines", s.architectureGuidelines)
                put("developmentWorkflow", s.developmentWorkflow)
                put("codingStandards", s.codingStandards)
                put("bestPractices", s.bestPractices)
                put("testingProcedures", s.testingProcedures)
                put("debuggingProcedures", s.debuggingProcedures)
                put("commonMistakes", s.commonMistakes)
                put("qualityChecklist", s.qualityChecklist)
            }
            arr.put(obj)
        }
        val root = JSONObject().apply {
            put("schemaVersion", 1)
            put("format", "devmind-skills")
            put("skills", arr)
        }
        return root.toString(2)
    }

    fun exportToMarkdownBundle(skills: List<SkillEntity>): String =
        skills.joinToString("\n\n---\n\n") { it.toExportMarkdown() }

    fun importFromText(rawContent: String): Result<List<SkillEntity>> {
        val bytes = rawContent.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Imported file is empty."))
        }
        if (bytes.size > MAX_IMPORT_BYTES) {
            return Result.failure(IllegalArgumentException("Skill file exceeds the 256 KB safety limit."))
        }
        val trimmed = rawContent.trim()
        return if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            parseJsonSkills(trimmed)
        } else {
            parseMarkdownSkill(trimmed).map { listOf(it) }
        }
    }

    private fun parseJsonSkills(rawJson: String): Result<List<SkillEntity>> = runCatching {
        val items: JSONArray = when {
            rawJson.startsWith("[") -> JSONArray(rawJson)
            else -> {
                val root = JSONObject(rawJson)
                if (root.has("skills") && root.get("skills") is JSONArray) {
                    root.getJSONArray("skills")
                } else {
                    JSONArray().put(root)
                }
            }
        }
        require(items.length() > 0) { "No skill entries found in JSON." }
        require(items.length() <= MAX_IMPORT_SKILLS) {
            "Import exceeds max batch limit of $MAX_IMPORT_SKILLS skills."
        }

        val parsed = mutableListOf<SkillEntity>()
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().take(100)
            require(name.isNotEmpty()) { "Skill entry #${i + 1} is missing a 'name'." }
            val rawId = obj.optString("id", "").trim()
            val safeId = if (rawId.isNotEmpty()) {
                DevMindInputValidator.sanitizeId("imp_${rawId.removePrefix("imp_")}")
            } else {
                "imp_${UUID.randomUUID().toString().take(8)}"
            }
            val category = obj.optString("category", "Custom").trim().ifBlank { "Custom" }.take(48)
            val description = obj.optString("description", "").trim().take(300)
            val role = obj.optString("roleAndExpertise", "").trim().take(MAX_SECTION_CHARS)
            val tech = obj.optString("technologyKnowledge", "").trim().take(MAX_SECTION_CHARS)
            val arch = obj.optString("architectureGuidelines", "").trim().take(MAX_SECTION_CHARS)
            val workflow = obj.optString("developmentWorkflow", "").trim().take(MAX_SECTION_CHARS)
            val standards = obj.optString("codingStandards", "").trim().take(MAX_SECTION_CHARS)
            val best = obj.optString("bestPractices", "").trim().take(MAX_SECTION_CHARS)
            val testing = obj.optString("testingProcedures", "").trim().take(MAX_SECTION_CHARS)
            val debugging = obj.optString("debuggingProcedures", "").trim().take(MAX_SECTION_CHARS)
            val mistakes = obj.optString("commonMistakes", "").trim().take(MAX_SECTION_CHARS)
            val checklist = obj.optString("qualityChecklist", "").trim().take(MAX_SECTION_CHARS)
            val instructions = obj.optString("instructions", "").trim().take(1950).ifBlank {
                listOf(role, arch, best).filter { it.isNotBlank() }.joinToString(" ").take(1950)
            }.ifBlank { "Custom reusable skill instructions for $name." }

            parsed.add(
                SkillEntity(
                    id = safeId,
                    name = name,
                    category = category,
                    description = description.ifBlank { "Imported reusable developer skill." },
                    instructions = instructions,
                    isEnabled = obj.optBoolean("isEnabled", false),
                    isBuiltIn = false,
                    updatedAt = System.currentTimeMillis(),
                    roleAndExpertise = role,
                    technologyKnowledge = tech,
                    architectureGuidelines = arch,
                    developmentWorkflow = workflow,
                    codingStandards = standards,
                    bestPractices = best,
                    testingProcedures = testing,
                    debuggingProcedures = debugging,
                    commonMistakes = mistakes,
                    qualityChecklist = checklist,
                    matchedProjectTypes = obj.optString("matchedProjectTypes", "").trim().take(240),
                    keywords = obj.optString("keywords", "").trim().take(300),
                    version = obj.optString("version", "1.0.0").trim().ifBlank { "1.0.0" }.take(24)
                )
            )
        }
        require(parsed.isNotEmpty()) { "No valid skill objects could be parsed." }
        parsed
    }

    private fun parseMarkdownSkill(markdown: String): Result<SkillEntity> = runCatching {
        val lines = markdown.lines()
        val title = lines.firstOrNull { it.trim().startsWith("# ") }
            ?.removePrefix("# ")?.trim()?.take(100)
            ?: error("Markdown skill must start with a '# Skill Name' heading.")

        var category = "Custom"
        var version = "1.0.0"
        var projectTypes = ""
        var keywords = ""
        var description = ""

        val sections = mutableMapOf<String, StringBuilder>()
        var currentHeader: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.startsWith("## ") -> {
                    currentHeader = line.removePrefix("## ").trim().lowercase()
                    sections.putIfAbsent(currentHeader, StringBuilder())
                }
                currentHeader != null -> {
                    sections[currentHeader]?.appendLine(rawLine)
                }
                line.startsWith("- **Category:**") -> category = line.substringAfter(":**").trim().ifBlank { "Custom" }.take(48)
                line.startsWith("- **Version:**") -> version = line.substringAfter(":**").trim().ifBlank { "1.0.0" }.take(24)
                line.startsWith("- **Project Types:**") -> projectTypes = line.substringAfter(":**").trim().take(240)
                line.startsWith("- **Keywords:**") -> keywords = line.substringAfter(":**").trim().take(300)
                line.startsWith("> ") && description.isEmpty() -> description = line.removePrefix("> ").trim().take(300)
            }
        }

        fun sec(vararg aliases: String): String =
            aliases.firstNotNullOfOrNull { key ->
                sections.entries.firstOrNull { it.key.contains(key) }?.value?.toString()?.trim()
            }.orEmpty().take(MAX_SECTION_CHARS)

        val role = sec("role")
        val tech = sec("technology", "tech stack")
        val arch = sec("architecture")
        val workflow = sec("workflow")
        val standards = sec("coding standard", "standard")
        val best = sec("best practice")
        val testing = sec("testing", "test")
        val debugging = sec("debugging", "debug")
        val mistakes = sec("common mistake", "mistake", "pitfall")
        val checklist = sec("checklist", "quality")
        val fallbackInstr = sec("instruction").ifBlank {
            listOf(role, arch, best).filter { it.isNotBlank() }.joinToString(" ")
        }.ifBlank { "Imported instructions for $title." }.take(1950)

        SkillEntity(
            id = "imp_${UUID.randomUUID().toString().take(8)}",
            name = title,
            category = category,
            description = description.ifBlank { "Imported Markdown developer skill." },
            instructions = fallbackInstr,
            isEnabled = false,
            isBuiltIn = false,
            updatedAt = System.currentTimeMillis(),
            roleAndExpertise = role,
            technologyKnowledge = tech,
            architectureGuidelines = arch,
            developmentWorkflow = workflow,
            codingStandards = standards,
            bestPractices = best,
            testingProcedures = testing,
            debuggingProcedures = debugging,
            commonMistakes = mistakes,
            qualityChecklist = checklist,
            matchedProjectTypes = projectTypes,
            keywords = keywords,
            version = version
        )
    }
}
