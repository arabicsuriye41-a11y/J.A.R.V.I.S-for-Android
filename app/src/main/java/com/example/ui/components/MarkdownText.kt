package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalJarvisColors

private sealed interface MdSegment {
    data class TextBlock(val text: String) : MdSegment
    data class CodeBlock(val language: String, val code: String) : MdSegment
}

@Composable
fun MarkdownText(
    markdown: String,
    textColor: Color = LocalJarvisColors.current.textPrimary,
    onCodeCopied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val segments = remember(markdown) { parseMarkdownSegments(markdown) }
    val colors = LocalJarvisColors.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MdSegment.CodeBlock -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF030A14))
                            .border(
                                1.dp,
                                colors.accent.copy(alpha = 0.28f),
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF091629))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = segment.language.ifBlank { "kod" }.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(segment.code))
                                    onCodeCopied()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Kodu kopyala",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = segment.code,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFFD6F4FF),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }

                is MdSegment.TextBlock -> {
                    val lines = segment.text.lines()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lines.forEach { line ->
                            val trimmed = line.trimStart()
                            when {
                                trimmed.startsWith("### ") -> {
                                    Text(
                                        text = buildInlineStyled(trimmed.removePrefix("### "), colors.accent, textColor),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accentGlow
                                    )
                                }
                                trimmed.startsWith("## ") -> {
                                    Text(
                                        text = buildInlineStyled(trimmed.removePrefix("## "), colors.accent, textColor),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.accentGlow
                                    )
                                }
                                trimmed.startsWith("# ") -> {
                                    Text(
                                        text = buildInlineStyled(trimmed.removePrefix("# "), colors.accent, textColor),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.accentGlow
                                    )
                                }
                                trimmed.startsWith("> ") -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.accent.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = buildInlineStyled(trimmed.removePrefix("> "), colors.accent, textColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                                    Row(modifier = Modifier.padding(start = 4.dp)) {
                                        Text(
                                            text = "•  ",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.accent
                                        )
                                        Text(
                                            text = buildInlineStyled(trimmed.drop(2), colors.accent, textColor),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = textColor
                                        )
                                    }
                                }
                                trimmed.isEmpty() -> {
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                                else -> {
                                    Text(
                                        text = buildInlineStyled(line, colors.accent, textColor),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = textColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseMarkdownSegments(input: String): List<MdSegment> {
    val result = mutableListOf<MdSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)[\\r\\n]+([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(input)) {
        if (match.range.first > lastIndex) {
            val before = input.substring(lastIndex, match.range.first).trim()
            if (before.isNotEmpty()) result.add(MdSegment.TextBlock(before))
        }
        val lang = match.groupValues[1]
        val code = match.groupValues[2].trimEnd()
        result.add(MdSegment.CodeBlock(lang, code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < input.length) {
        val tail = input.substring(lastIndex).trim()
        if (tail.isNotEmpty()) result.add(MdSegment.TextBlock(tail))
    }
    if (result.isEmpty() && input.isNotBlank()) {
        result.add(MdSegment.TextBlock(input))
    }
    return result
}

private fun buildInlineStyled(
    text: String,
    accent: Color,
    defaultColor: Color
): AnnotatedString = buildAnnotatedString {
    val pattern = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`|\\*[^*]+\\*)")
    var cursor = 0
    for (match in pattern.findAll(text)) {
        if (match.range.first > cursor) {
            withStyle(SpanStyle(color = defaultColor)) {
                append(text.substring(cursor, match.range.first))
            }
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(token.removeSurrounding("**"))
                }
            }
            token.startsWith("`") && token.endsWith("`") -> {
                withStyle(
                    SpanStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = accent,
                        background = Color(0xFF0A1D36)
                    )
                ) {
                    append(" ${token.removeSurrounding("`")} ")
                }
            }
            token.startsWith("*") && token.endsWith("*") -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = defaultColor.copy(alpha = 0.9f))) {
                    append(token.removeSurrounding("*"))
                }
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        withStyle(SpanStyle(color = defaultColor)) {
            append(text.substring(cursor))
        }
    }
}
