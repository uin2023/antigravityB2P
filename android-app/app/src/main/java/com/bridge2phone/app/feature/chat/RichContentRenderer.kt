package com.bridge2phone.app.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.rotate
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
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.EditorialClayPalette
import com.bridge2phone.app.core.design.EditorialMotion
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.bridge2phone.app.core.network.ChatMessageDto
import com.bridge2phone.app.core.network.ContentBlockDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMessageItem(
    message: ChatMessageDto,
    showModelLabel: Boolean = true,
) {
    val p = LocalEditorialClay.current
    var openArtifact by remember { mutableStateOf<ContentBlockDto?>(null) }

    if (message.role == "user") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(EditorialShapes.UserBubble)
                    .background(p.surface)
                    .padding(horizontal = 15.dp, vertical = 11.dp),
            ) {
                val text = message.blocks.firstOrNull { it.kind == "markdown" }?.text.orEmpty()
                SelectionContainer {
                    Text(
                        text = text,
                        style = EditorialTextStyles.Prose,
                        color = p.text,
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showModelLabel && !message.modelId.isNullOrBlank()) {
            Text(
                text = message.modelId,
                style = EditorialTextStyles.MonoMeta.copy(fontSize = 11.sp),
                color = p.muted,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        message.blocks.forEach { block ->
            when (block.kind) {
                "thinking" -> ThinkingBlockRow(block)
                "tool_call" -> ToolCallBlockRow(block)
                "artifact" -> ArtifactBlockCard(block) { openArtifact = block }
                "markdown" -> Box(modifier = Modifier.padding(vertical = 2.dp)) {
                    RichMarkdownText(block.text.orEmpty())
                }
            }
        }
    }

    openArtifact?.let { artifact ->
        ModalBottomSheet(
            onDismissRequest = { openArtifact = null },
            containerColor = p.bg,
            shape = EditorialShapes.DockCard,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = artifact.title ?: "Artifact",
                    style = EditorialTextStyles.SubHeroSerif,
                    color = p.text,
                )
                if (!artifact.path.isNullOrBlank()) {
                    Text(
                        text = artifact.path,
                        style = EditorialTextStyles.MonoMeta,
                        color = p.muted,
                    )
                }
                RichMarkdownText(artifact.content ?: artifact.summary ?: "")
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ThinkingBlockRow(block: ContentBlockDto) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    var expanded by remember { mutableStateOf(false) }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = EditorialMotion.settle(),
        label = "thinkingChevron",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(EditorialMotion.settle())
            .clip(EditorialShapes.ToolRow)
            .background(p.surface)
            .clickable {
                haptics.softExpand()
                expanded = !expanded
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClayIcon(
                    id = R.drawable.ic_sparkles,
                    contentDescription = null,
                    tint = if (block.isStreaming == true) p.clay else p.muted,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (block.isStreaming == true) "正在思考…" else "思考过程",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = p.textSoft,
                )
            }
            ClayIcon(
                id = R.drawable.ic_chevron_down,
                contentDescription = null,
                tint = p.faint,
                modifier = Modifier
                    .size(15.dp)
                    .rotate(chevronRot),
            )
        }
        AnimatedVisibility(visible = expanded) {
            SelectionContainer {
                Text(
                    text = block.text.orEmpty(),
                    style = EditorialTextStyles.SecondaryBody,
                    color = p.muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolCallBlockRow(block: ContentBlockDto) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    var expanded by remember { mutableStateOf(false) }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = EditorialMotion.settle(),
        label = "toolChevron",
    )

    val statusIcon = when (block.status) {
        "error" -> R.drawable.ic_alert_circle
        "done" -> R.drawable.ic_check
        else -> R.drawable.ic_terminal
    }
    val statusColor = when (block.status) {
        "error" -> p.red
        "done" -> p.green
        else -> p.clay
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(EditorialMotion.settle())
            .clip(EditorialShapes.ToolRow)
            .background(p.surface)
            .clickable {
                haptics.softExpand()
                expanded = !expanded
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClayIcon(
                id = statusIcon,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = block.toolName ?: "tool",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = p.textSoft,
            )
            if (!block.argsSummary.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                val cleanSummary = block.argsSummary
                    .replace("\\\"", "\"")
                    .replace("\"", "")
                Text(
                    text = cleanSummary,
                    style = EditorialTextStyles.ToolSummary,
                    color = p.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            ClayIcon(
                id = R.drawable.ic_chevron_down,
                contentDescription = null,
                tint = p.faint,
                modifier = Modifier
                    .size(15.dp)
                    .rotate(chevronRot),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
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
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(EditorialShapes.Card)
            .background(p.surface)
            .border(1.dp, p.border, EditorialShapes.Card)
            .clickable {
                haptics.confirm()
                onClick()
            }
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClayIcon(
            id = R.drawable.ic_file_text,
            contentDescription = null,
            tint = p.clay,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = block.title ?: "Artifact",
                style = MaterialTheme.typography.titleMedium,
                color = p.text,
            )
            if (!block.path.isNullOrBlank()) {
                Text(
                    text = block.path,
                    style = EditorialTextStyles.MonoMeta,
                    color = p.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ClayIcon(
            id = R.drawable.ic_chevron_right,
            contentDescription = null,
            tint = p.faint,
            modifier = Modifier.size(16.dp),
        )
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

        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val buf = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                if (buf.isNotEmpty()) buf.append('\n')
                buf.append(lines[i])
                i++
            }
            i++
            segments.add(MdSegment.Code(lang, buf.toString()))
            continue
        }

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

        if (trimmed.matches(Regex("^(-{3,}|\\*{3,}|_{3,})$"))) {
            segments.add(MdSegment.Divider)
            i++
            continue
        }

        val headingMatch = Regex("^(#{1,4})\\s+(.+)$").matchEntire(trimmed)
        if (headingMatch != null) {
            segments.add(MdSegment.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
            i++
            continue
        }

        if (trimmed.matches(Regex("^[-*]\\s+.+$"))) {
            val bulletItems = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().matches(Regex("^[-*]\\s+.+$"))) {
                bulletItems.add(lines[i].trim().replaceFirst(Regex("^[-*]\\s+"), ""))
                i++
            }
            segments.add(MdSegment.BulletList(bulletItems))
            continue
        }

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
    val p = LocalEditorialClay.current
    val proseColor = if (p.isDark) p.text.copy(alpha = 0.92f) else p.text
    val segments = remember(markdown) { parseMarkdownSegments(markdown) }

    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            segments.forEach { seg ->
                when (seg) {
                    is MdSegment.Heading -> {
                        val style = when (seg.level) {
                            1 -> EditorialTextStyles.HeroSerif.copy(fontSize = 25.sp, lineHeight = 31.sp)
                            2 -> EditorialTextStyles.SubHeroSerif.copy(fontSize = 20.sp, lineHeight = 26.sp)
                            else -> MaterialTheme.typography.titleMedium
                        }
                        Text(
                            text = renderInlineMarkdown(seg.text, p),
                            style = style,
                            color = p.text,
                        )
                    }
                    is MdSegment.Code -> CodeBlockCard(seg.language, seg.code)
                    is MdSegment.MathBlock -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(EditorialShapes.Code)
                                .background(p.codeBg)
                                .border(1.dp, p.border, EditorialShapes.Code)
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Text(
                                text = seg.tex,
                                style = EditorialTextStyles.CodeBlock,
                                color = p.text,
                            )
                        }
                    }
                    is MdSegment.Divider -> {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            thickness = 1.dp,
                            color = p.divider,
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
                                        style = EditorialTextStyles.Prose.copy(fontWeight = FontWeight.SemiBold),
                                        color = p.clay,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                    Text(
                                        text = renderInlineMarkdown(itemText, p),
                                        style = EditorialTextStyles.Prose,
                                        color = proseColor,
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
                                .clip(EditorialShapes.Code)
                                .background(p.surface)
                                .padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(20.dp)
                                    .background(p.clay, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = renderInlineMarkdown(seg.text, p),
                                style = EditorialTextStyles.SecondaryBody,
                                color = p.textSoft,
                            )
                        }
                    }
                    is MdSegment.Table -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                seg.headers.forEach { header ->
                                    Text(
                                        text = header.uppercase(),
                                        style = EditorialTextStyles.SectionEyebrow.copy(fontSize = 11.sp),
                                        color = p.muted,
                                        modifier = Modifier.width(120.dp),
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 1.dp, color = p.borderStrong)
                            seg.rows.forEach { row ->
                                Row(
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    row.forEach { cell ->
                                        val isNumeric = cell.trim().matches(Regex("^[+-]?[\\d,.]+%?\$"))
                                        Text(
                                            text = renderInlineMarkdown(cell, p),
                                            style = if (isNumeric) {
                                                EditorialTextStyles.MonoMeta.copy(fontSize = 13.sp)
                                            } else {
                                                EditorialTextStyles.SecondaryBody
                                            },
                                            color = proseColor,
                                            modifier = Modifier.width(120.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = p.divider)
                            }
                        }
                    }
                    is MdSegment.Paragraph -> {
                        Text(
                            text = renderInlineMarkdown(seg.text, p),
                            style = EditorialTextStyles.Prose,
                            color = proseColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(language: String, code: String) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(EditorialShapes.Code)
            .background(p.codeBg)
            .border(1.dp, p.border, EditorialShapes.Code),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(p.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                style = EditorialTextStyles.SectionEyebrow.copy(fontSize = 10.5.sp),
                color = p.muted,
            )
            Row(
                modifier = Modifier
                    .clip(EditorialShapes.Code)
                    .clickable {
                        haptics.confirm()
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClayIcon(
                    id = if (copied) R.drawable.ic_check else R.drawable.ic_copy,
                    contentDescription = "复制",
                    tint = if (copied) p.green else p.muted,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (copied) "已复制" else "复制",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (copied) p.green else p.muted,
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.divider)
        if (language.equals("diff", ignoreCase = true)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
            ) {
                code.split("\n").forEach { line ->
                    val (bg, fg) = when {
                        line.startsWith("+") && !line.startsWith("+++") -> p.addBg to p.addText
                        line.startsWith("-") && !line.startsWith("---") -> p.delBg to p.delText
                        line.startsWith("@@") -> p.hunkBg to p.muted
                        else -> p.codeBg to p.textSoft
                    }
                    Text(
                        text = line,
                        style = EditorialTextStyles.DiffLine,
                        color = fg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .padding(horizontal = 12.dp, vertical = 1.dp),
                    )
                }
            }
        } else {
            Text(
                text = code,
                style = EditorialTextStyles.CodeBlock,
                color = p.text,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            )
        }
    }
}

private fun renderInlineMarkdown(text: String, p: EditorialClayPalette): AnnotatedString {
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
                            color = p.clay,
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
                            background = p.codeBg,
                            color = p.clayPill,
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
                            color = p.clayPill,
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
