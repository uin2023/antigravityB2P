package com.bridge2phone.app.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bridge2phone.app.core.design.AnthropicPalette
import com.bridge2phone.app.core.design.AnthropicShapes
import com.bridge2phone.app.core.design.LocalAnthropicColors
import com.bridge2phone.app.core.design.MotionTokens
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.bridge2phone.app.core.network.ChatMessageDto
import com.bridge2phone.app.core.network.ContentBlockDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMessageItem(
    message: ChatMessageDto,
    showModelLabel: Boolean = true,
) {
    val colors = LocalAnthropicColors.current
    var openArtifact by remember { mutableStateOf<ContentBlockDto?>(null) }

    if (message.role == "user") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .background(colors.surfaceSubtle)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                val text = message.blocks.firstOrNull { it.kind == "markdown" }?.text.orEmpty()
                SelectionContainer {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showModelLabel && !message.modelId.isNullOrBlank()) {
            Text(
                text = message.modelId,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
        }

        message.blocks.forEach { block ->
            when (block.kind) {
                "thinking" -> ThinkingBlockCard(block)
                "tool_call" -> ToolCallBlockCard(block)
                "artifact" -> ArtifactBlockCard(block) { openArtifact = block }
                "markdown" -> RichMarkdownText(block.text.orEmpty())
            }
        }
    }

    openArtifact?.let { artifact ->
        ModalBottomSheet(
            onDismissRequest = { openArtifact = null },
            containerColor = colors.background,
            shape = AnthropicShapes.Sheet,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = artifact.title ?: "Artifact",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                if (!artifact.path.isNullOrBlank()) {
                    Text(
                        text = artifact.path,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
                RichMarkdownText(artifact.content ?: artifact.summary ?: "")
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ThinkingBlockCard(block: ContentBlockDto) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(MotionTokens.snappySpring())
            .clip(AnthropicShapes.Card)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, AnthropicShapes.Card)
            .clickable {
                haptics.softExpand()
                expanded = !expanded
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (block.isStreaming == true) "正在思考…" else "思考过程",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                )
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            SelectionContainer {
                Text(
                    text = block.text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolCallBlockCard(block: ContentBlockDto) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    var expanded by remember { mutableStateOf(false) }

    val statusIcon = when (block.status) {
        "error" -> Icons.Rounded.ErrorOutline
        "done" -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.Build
    }
    val statusColor = when (block.status) {
        "error" -> colors.danger
        "done" -> colors.success
        else -> colors.accent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(MotionTokens.snappySpring())
            .clip(AnthropicShapes.Card)
            .background(colors.card)
            .border(1.dp, colors.border, AnthropicShapes.Card)
            .clickable {
                haptics.softExpand()
                expanded = !expanded
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = block.toolName ?: "tool",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
            )
            if (!block.argsSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                val cleanSummary = block.argsSummary
                    .replace("\\\"", "\"")
                    .replace("\"", "")
                Text(
                    text = cleanSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!block.argsJson.isNullOrBlank()) {
                    CodeBlockCard(language = "args", code = block.argsJson)
                }
                if (!block.output.isNullOrBlank()) {
                    CodeBlockCard(language = "output", code = block.output)
                }
            }
        }
    }
}

@Composable
private fun ArtifactBlockCard(block: ContentBlockDto, onClick: () -> Unit) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AnthropicShapes.Card)
            .background(colors.accentSoft)
            .border(1.dp, colors.accent.copy(alpha = 0.4f), AnthropicShapes.Card)
            .clickable {
                haptics.confirm()
                onClick()
            }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.accent)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = block.title ?: "Artifact",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            if (!block.path.isNullOrBlank()) {
                Text(
                    text = block.path,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private sealed interface MdSegment {
    data class Paragraph(val text: String) : MdSegment
    data class Heading(val level: Int, val text: String) : MdSegment
    data class Code(val language: String, val code: String) : MdSegment
    data class Blockquote(val text: String) : MdSegment
    data class BulletList(val items: List<String>) : MdSegment
    data object Divider : MdSegment
    data class MathBlock(val tex: String) : MdSegment
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdSegment
}

private fun parseMarkdownSegments(markdown: String): List<MdSegment> {
    val lines = markdown.replace("\r\n", "\n").split("\n")
    val segments = mutableListOf<MdSegment>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // Fenced code block
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val buf = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                if (buf.isNotEmpty()) buf.append('\n')
                buf.append(lines[i])
                i++
            }
            i++ // skip closing ```
            segments.add(MdSegment.Code(lang, buf.toString()))
            continue
        }

        // Display math block $$...$$
        if (trimmed.startsWith("$$")) {
            val buf = StringBuilder(trimmed.removePrefix("$$"))
            if (trimmed.endsWith("$$") && trimmed.length > 4) {
                segments.add(MdSegment.MathBlock(trimmed.removeSurrounding("$$").trim()))
                i++
                continue
            }
            i++
            while (i < lines.size && !lines[i].trim().endsWith("$$")) {
                buf.append('\n').append(lines[i])
                i++
            }
            if (i < lines.size) {
                buf.append('\n').append(lines[i].trim().removeSuffix("$$"))
                i++
            }
            segments.add(MdSegment.MathBlock(buf.toString().trim()))
            continue
        }

        // Horizontal rule
        if (trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            segments.add(MdSegment.Divider)
            i++
            continue
        }

        // Heading
        val headingMatch = Regex("^(#{1,4})\\s+(.+)$").matchEntire(trimmed)
        if (headingMatch != null) {
            segments.add(MdSegment.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }

        // Unordered bullet list
        if (trimmed.matches(Regex("^[-*]\\s+.+$"))) {
            val bulletItems = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().matches(Regex("^[-*]\\s+.+$"))) {
                bulletItems.add(lines[i].trim().replaceFirst(Regex("^[-*]\\s+"), ""))
                i++
            }
            segments.add(MdSegment.BulletList(bulletItems))
            continue
        }

        // GFM Table
        if (trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().matches(Regex("^\\|?[\\s:\\-|]+\\|?$"))) {
            val headers = trimmed.trim('|').split('|').map { it.trim() }
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows.add(lines[i].trim().trim('|').split('|').map { it.trim() })
                i++
            }
            segments.add(MdSegment.Table(headers, rows))
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            val buf = StringBuilder()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                if (buf.isNotEmpty()) buf.append('\n')
                buf.append(lines[i].trim().removePrefix(">").trimStart())
                i++
            }
            segments.add(MdSegment.Blockquote(buf.toString()))
            continue
        }

        // Paragraph / list block
        val para = StringBuilder()
        while (i < lines.size) {
            val cur = lines[i].trim()
            if (
                cur.isEmpty() ||
                cur.startsWith("```") ||
                cur.startsWith("$$") ||
                cur.startsWith("#") ||
                cur.startsWith(">") ||
                cur.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$")) ||
                cur.matches(Regex("^[-*]\\s+.+$"))
            ) {
                break
            }
            if (para.isNotEmpty()) para.append('\n')
            para.append(lines[i])
            i++
        }
        segments.add(MdSegment.Paragraph(para.toString()))
    }
    return segments
}

@Composable
fun RichMarkdownText(markdown: String) {
    val colors = LocalAnthropicColors.current
    val segments = remember(markdown) { parseMarkdownSegments(markdown) }

    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            segments.forEach { seg ->
                when (seg) {
                    is MdSegment.Heading -> {
                        val style = when (seg.level) {
                            1 -> MaterialTheme.typography.headlineMedium
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        }
                        Text(
                            text = renderInlineMarkdown(seg.text, colors),
                            style = style,
                            color = colors.textPrimary,
                        )
                    }
                    is MdSegment.Code -> CodeBlockCard(seg.language, seg.code)
                    is MdSegment.MathBlock -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnthropicShapes.Dropdown)
                                .background(colors.codeBackground)
                                .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Text(
                                text = seg.tex,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                color = colors.textPrimary,
                            )
                        }
                    }
                    is MdSegment.Divider -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .height(1.dp)
                                .background(colors.border),
                        )
                    }
                    is MdSegment.BulletList -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            seg.items.forEach { itemText ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                        color = colors.accent,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                    Text(
                                        text = renderInlineMarkdown(itemText, colors),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                    is MdSegment.Blockquote -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnthropicShapes.Dropdown)
                                .background(colors.surfaceSubtle)
                                .padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(20.dp)
                                    .background(colors.accent, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = renderInlineMarkdown(seg.text, colors),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    is MdSegment.Table -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnthropicShapes.Dropdown)
                                .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(colors.surfaceSubtle)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                seg.headers.forEach { header ->
                                    Text(
                                        text = header,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary,
                                        modifier = Modifier.width(120.dp),
                                    )
                                }
                            }
                            seg.rows.forEach { row ->
                                Row(
                                    modifier = Modifier
                                        .background(colors.card)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    row.forEach { cell ->
                                        Text(
                                            text = renderInlineMarkdown(cell, colors),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary,
                                            modifier = Modifier.width(120.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is MdSegment.Paragraph -> {
                        Text(
                            text = renderInlineMarkdown(seg.text, colors),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AnthropicShapes.Dropdown)
            .background(colors.codeBackground)
            .border(1.dp, colors.border, AnthropicShapes.Dropdown),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceSubtle)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language.ifBlank { "code" },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )
            Row(
                modifier = Modifier
                    .clip(AnthropicShapes.Dropdown)
                    .clickable {
                        haptics.confirm()
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = "复制",
                    tint = if (copied) colors.success else colors.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (copied) "已复制" else "复制",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (copied) colors.success else colors.textSecondary,
                )
            }
        }
        Text(
            text = code,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = colors.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        )
    }
}

private fun renderInlineMarkdown(text: String, colors: AnthropicPalette): AnnotatedString {
    val tokenRegex = Regex("(\\[[^\\]]+\\]\\([^)]+\\)|`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*]+\\*|\\$[^$]+\\$)")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(text)) {
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("[") && token.contains("](") -> {
                    val label = token.substringAfter("[").substringBefore("](")
                    withStyle(
                        SpanStyle(
                            color = colors.accent,
                            fontWeight = FontWeight.Medium,
                        ),
                    ) {
                        append(label)
                    }
                }
                token.startsWith("`") -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp,
                            background = colors.codeBackground,
                            color = colors.accent,
                        ),
                    ) {
                        append(token.removeSurrounding("`"))
                    }
                }
                token.startsWith("**") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(token.removeSurrounding("**"))
                    }
                }
                token.startsWith("*") -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(token.removeSurrounding("*"))
                    }
                }
                token.startsWith("$") -> {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = colors.accent,
                        ),
                    ) {
                        append(token.removeSurrounding("$"))
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}
