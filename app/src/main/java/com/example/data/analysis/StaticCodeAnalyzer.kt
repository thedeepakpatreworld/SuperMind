package com.example.data.analysis

import com.example.data.local.ProjectFileEntity
import com.example.domain.model.DebugIssue
import com.example.domain.model.IssueSeverity
import java.util.UUID

/**
 * Deterministic local static analyzer that inspects project source files for real syntax,
 * structural, hygiene, and security issues without requiring network calls.
 */
object StaticCodeAnalyzer {

    private val secretPatterns = listOf(
        Regex("""AIza[0-9A-Za-z\-_]{25,}""") to "Possible hardcoded Google API key detected.",
        Regex("""sk-[0-9A-Za-z]{20,}""") to "Possible hardcoded OpenAI-style secret key detected.",
        Regex("""(?:api_key|secret_key|password)\s*=\s*["'][^"']{8,}["']""", RegexOption.IGNORE_CASE) to
            "Potential hardcoded credential assignment."
    )

    private val markerRegex = Regex("""\b(TODO|FIXME|HACK|BUG)\b[:\s-]*(.*)""")

    fun analyzeFiles(files: List<ProjectFileEntity>): List<DebugIssue> {
        val issues = mutableListOf<DebugIssue>()
        files.forEach { file ->
            issues += analyzeFile(file)
        }
        return issues.sortedWith(compareBy({ it.severity.ordinal }, { it.filePath }, { it.lineNumber }))
    }

    fun analyzeFile(file: ProjectFileEntity): List<DebugIssue> {
        val issues = mutableListOf<DebugIssue>()
        val content = file.content
        if (content.isBlank()) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.WARNING,
                filePath = file.path,
                lineNumber = 1,
                message = "File is empty.",
                suggestion = "Add implementation or run the Coder agent to populate this file.",
                source = "StaticAnalyzer"
            )
            return issues
        }

        val lines = content.lines()
        var curlyBalance = 0
        var parenBalance = 0
        var bracketBalance = 0
        var firstCurlyMismatch = -1
        var firstParenMismatch = -1
        var firstBracketMismatch = -1
        var inBlockComment = false

        lines.forEachIndexed { idx, line ->
            val lineNum = idx + 1

            // Secret leak check
            secretPatterns.forEach { (pattern, msg) ->
                if (pattern.containsMatchIn(line)) {
                    issues += DebugIssue(
                        id = UUID.randomUUID().toString(),
                        severity = IssueSeverity.ERROR,
                        filePath = file.path,
                        lineNumber = lineNum,
                        message = msg,
                        suggestion = "Move secrets to server-side environment variables or platform Secrets Manager.",
                        source = "SecurityScan"
                    )
                }
            }

            // TODO / FIXME hygiene
            val markerMatch = markerRegex.find(line)
            if (markerMatch != null) {
                val tag = markerMatch.groupValues[1]
                val detail = markerMatch.groupValues[2].trim().ifEmpty { "Unresolved task marker" }
                issues += DebugIssue(
                    id = UUID.randomUUID().toString(),
                    severity = if (tag == "FIXME" || tag == "BUG") IssueSeverity.WARNING else IssueSeverity.INFO,
                    filePath = file.path,
                    lineNumber = lineNum,
                    message = "$tag: $detail",
                    suggestion = "Resolve or create a tracked task before release.",
                    source = "StaticAnalyzer"
                )
            }

            // Delimiter balance scanning (skips string literals & basic comments)
            var i = 0
            var inDoubleQuote = false
            var inSingleQuote = false
            while (i < line.length) {
                val ch = line[i]
                val next = line.getOrNull(i + 1)

                if (inBlockComment) {
                    if (ch == '*' && next == '/') {
                        inBlockComment = false
                        i += 2
                        continue
                    }
                    i++
                    continue
                }

                if (!inDoubleQuote && !inSingleQuote) {
                    if (ch == '/' && next == '/') break
                    if (ch == '/' && next == '*') {
                        inBlockComment = true
                        i += 2
                        continue
                    }
                    if (ch == '#' && (file.language == "python" || file.language == "bash" || file.language == "yaml")) {
                        break
                    }
                }

                if (ch == '\\' && (inDoubleQuote || inSingleQuote)) {
                    i += 2
                    continue
                }

                if (ch == '"' && !inSingleQuote) inDoubleQuote = !inDoubleQuote
                else if (ch == '\'' && !inDoubleQuote && file.language != "markdown") inSingleQuote = !inSingleQuote
                else if (!inDoubleQuote && !inSingleQuote) {
                    when (ch) {
                        '{' -> curlyBalance++
                        '}' -> {
                            curlyBalance--
                            if (curlyBalance < 0 && firstCurlyMismatch < 0) firstCurlyMismatch = lineNum
                        }
                        '(' -> parenBalance++
                        ')' -> {
                            parenBalance--
                            if (parenBalance < 0 && firstParenMismatch < 0) firstParenMismatch = lineNum
                        }
                        '[' -> bracketBalance++
                        ']' -> {
                            bracketBalance--
                            if (bracketBalance < 0 && firstBracketMismatch < 0) firstBracketMismatch = lineNum
                        }
                    }
                }
                i++
            }
        }

        if (curlyBalance != 0 && file.language !in setOf("markdown", "text", "yaml", "python")) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.ERROR,
                filePath = file.path,
                lineNumber = if (firstCurlyMismatch > 0) firstCurlyMismatch else lines.size,
                message = "Unbalanced curly braces (delta: $curlyBalance).",
                suggestion = "Verify matching '{' and '}' blocks.",
                source = "SyntaxCheck"
            )
        }
        if (parenBalance != 0 && file.language !in setOf("markdown", "text")) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.ERROR,
                filePath = file.path,
                lineNumber = if (firstParenMismatch > 0) firstParenMismatch else lines.size,
                message = "Unbalanced parentheses (delta: $parenBalance).",
                suggestion = "Verify matching '(' and ')' expressions.",
                source = "SyntaxCheck"
            )
        }
        if (bracketBalance != 0 && file.language !in setOf("markdown", "text")) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.ERROR,
                filePath = file.path,
                lineNumber = if (firstBracketMismatch > 0) firstBracketMismatch else lines.size,
                message = "Unbalanced square brackets (delta: $bracketBalance).",
                suggestion = "Verify matching '[' and ']' indexing or arrays.",
                source = "SyntaxCheck"
            )
        }
        if (inBlockComment) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.WARNING,
                filePath = file.path,
                lineNumber = lines.size,
                message = "Unclosed block comment '/*' detected.",
                suggestion = "Close the comment block with '*/'.",
                source = "SyntaxCheck"
            )
        }
        if (lines.size > 400) {
            issues += DebugIssue(
                id = UUID.randomUUID().toString(),
                severity = IssueSeverity.INFO,
                filePath = file.path,
                lineNumber = 1,
                message = "Large source file (${lines.size} lines).",
                suggestion = "Consider modularizing into smaller focused files for maintainability.",
                source = "StaticAnalyzer"
            )
        }

        return issues
    }
}
