package com.example.qrscanner.ui.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

/** Note line types for the simple markup: "# ", "- ", "[ ] ", "[x] ". */
object Markup {
    const val HEADING = "# "
    const val BULLET = "- "
    const val TODO = "[ ] "
    const val DONE = "[x] "
    val PREFIXES = listOf(HEADING, BULLET, TODO, DONE)

    fun strip(line: String): String = PREFIXES.firstOrNull { line.startsWith(it) }?.let { line.removePrefix(it) } ?: line

    /** Plain preview text for cards. */
    fun preview(body: String): String =
        body.lines().filter { it.isNotBlank() }.joinToString("  ") { line ->
            when {
                line.startsWith(TODO) -> "☐ " + strip(line)
                line.startsWith(DONE) -> "☑ " + strip(line)
                else -> strip(line)
            }
        }

    /** Ticks or unticks the checklist item on line [index]. */
    fun toggleCheck(body: String, index: Int): String = body.lines().mapIndexed { i, line ->
        when {
            i != index -> line
            line.startsWith(TODO) -> DONE + line.removePrefix(TODO)
            line.startsWith(DONE) -> TODO + line.removePrefix(DONE)
            else -> line
        }
    }.joinToString("\n")
}

/** Renders note markup as headings, bullets and tappable tick boxes. */
@Composable
fun NoteBody(body: String, onToggle: ((Int) -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        body.lines().forEachIndexed { i, line ->
            when {
                line.isBlank() -> Spacer(Modifier.height(8.dp))
                line.startsWith(Markup.HEADING) -> Text(
                    line.removePrefix(Markup.HEADING), style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
                line.startsWith(Markup.BULLET) -> Row {
                    Text("•", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(20.dp).padding(start = 6.dp))
                    Text(line.removePrefix(Markup.BULLET), style = MaterialTheme.typography.bodyLarge)
                }
                line.startsWith(Markup.TODO) || line.startsWith(Markup.DONE) -> {
                    val done = line.startsWith(Markup.DONE)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = done,
                            onCheckedChange = onToggle?.let { { _: Boolean -> it(i) } },
                            enabled = onToggle != null
                        )
                        Text(
                            Markup.strip(line), style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (done) TextDecoration.LineThrough else null,
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified
                        )
                    }
                }
                else -> Text(line, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Plain text with words the reader was unsure about highlighted. */
@Composable
fun highlightUncertain(text: String, words: Set<String>): AnnotatedString {
    val bg = MaterialTheme.colorScheme.tertiaryContainer
    val fg = MaterialTheme.colorScheme.onTertiaryContainer
    if (words.isEmpty()) return AnnotatedString(text)
    val pattern = Regex(words.joinToString("|") { Regex.escape(it) })
    return buildAnnotatedString {
        var last = 0
        pattern.findAll(text).forEach { m ->
            append(text.substring(last, m.range.first))
            pushStyle(SpanStyle(background = bg, color = fg, fontWeight = FontWeight.SemiBold))
            append(m.value)
            pop()
            last = m.range.last + 1
        }
        append(text.substring(last))
    }
}
