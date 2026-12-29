package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberSignal
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TealSyntax
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VioletSyntax

private val keywordRegex = Regex(
    """\b(fun|val|var|class|object|interface|enum|sealed|data|return|if|else|when|for|while|do|try|catch|finally|import|package|suspend|private|public|protected|override|abstract|open|async|await|def|const|let|function|export|from|type|struct|impl|pub|fn|using|namespace|void|int|float|double|bool|boolean|string|String|Int|Float|Double|Boolean|null|true|false|this|super|new|return|class|extends|implements|throw|throws)\b"""
)
private val annotationRegex = Regex("""@[A-Za-z_][A-Za-z0-9_]*""")
private val stringRegex = Regex(""""(\\.|[^"\\])*""" + "|" + """'(\\.|[^'\\])*'""")
private val numberRegex = Regex("""\b\d+(\.\d+)?\b""")
private val lineCommentRegex = Regex("""(//|#).*$""", RegexOption.MULTILINE)
private val typeRegex = Regex("""\b[A-Z][A-Za-z0-9_]*\b""")

fun highlightCodeSyntax(raw: String): AnnotatedString = buildAnnotatedString {
    append(raw)

    // Apply lowest-priority tokens first, highest-priority last
    typeRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = TealSyntax), match.range.first, match.range.last + 1)
    }
    numberRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = AmberSignal), match.range.first, match.range.last + 1)
    }
    keywordRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = VioletSyntax), match.range.first, match.range.last + 1)
    }
    annotationRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = ElectricIndigo), match.range.first, match.range.last + 1)
    }
    stringRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = EmeraldPulse), match.range.first, match.range.last + 1)
    }
    lineCommentRegex.findAll(raw).forEach { match ->
        addStyle(SpanStyle(color = TextMuted), match.range.first, match.range.last + 1)
    }
}

private class SyntaxHighlightTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(highlightCodeSyntax(text.text), OffsetMapping.Identity)
}

@Composable
fun SyntaxHighlightedCodeEditor(
    code: String,
    language: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 13,
    showLineNumbers: Boolean = true
) {
    val transformation = remember(language) { SyntaxHighlightTransformation() }
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    val lineCount = remember(code) { code.count { it == '\n' } + 1 }
    val computedLineHeight = remember(fontSizeSp) { (fontSizeSp + 7).sp }

    val quickSymbols = remember {
        listOf("  " to "TAB", "{" to "{", "}" to "}", "(" to "(", ")" to ")", "[" to "[", "]" to "]", "=" to "=", "->" to "->", ";" to ";", ":" to ":")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Editor content area with optional line numbers gutter
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(vScroll)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                if (showLineNumbers) {
                    Column(
                        modifier = Modifier
                            .background(CarbonSurface)
                            .border(width = 0.5.dp, color = HairlineBorder)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (line in 1..lineCount) {
                            Text(
                                text = line.toString(),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = (fontSizeSp - 1).coerceAtLeast(9).sp,
                                    lineHeight = computedLineHeight,
                                    color = TextMuted,
                                    textAlign = TextAlign.End
                                )
                            )
                        }
                    }
                }

                // Editable syntax-highlighted text buffer
                BasicTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("code_editor_input"),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = computedLineHeight,
                        color = TextPrimary
                    ),
                    cursorBrush = SolidColor(CyberCyan),
                    visualTransformation = transformation,
                    decorationBox = { innerTextField ->
                        if (code.isEmpty()) {
                            Text(
                                text = "// Start typing $language code or apply snippets from AI Chat...",
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = computedLineHeight,
                                    color = TextMuted
                                )
                            )
                        }
                        innerTextField()
                    }
                )
            }
        }

        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)

        // Developer quick-symbol strip with accessible 48dp touch height
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CarbonSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickSymbols.forEach { (insert, label) ->
                Surface(
                    onClick = { onCodeChange(code + insert) },
                    shape = RoundedCornerShape(8.dp),
                    color = SlateElevated,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CyberCyan
                            )
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
        }
    }
}
