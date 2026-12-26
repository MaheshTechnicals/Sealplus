package com.junkfood.seal.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

private val Bold = Regex("""\*\*(.+?)\*\*""")
private val Link = Regex("""\[([^]]+)]\([^)]+\)""")
private val ListMark = Regex("""^\s*[*-]\s+""")
private val Title = Regex("##? .*")

/** Without the marks and the small picture before it. */
private fun String.headingText() = trimStart { !it.isLetterOrDigit() }.trim()

/**
 * The text of a release on GitHub, without its Markdown marks. The name of the release is left out,
 * because the dialog has it as its title, and so is all that is only about the files: which one to
 * take on the website, and how they were built.
 *
 * @param strong for headings and names, so that they stand out from the rest
 */
fun releaseNotes(markdown: String, strong: Color = Color.Unspecified): AnnotatedString {
    val lines =
        markdown
            .lines()
            .takeWhile { !(it.startsWith("#") && it.headingText() == "Installation") }
            .map { it.trimEnd().replace(Link, "$1") }
            .filter { it.isNotBlank() && !it.startsWith("---") }
            .let { if (Title.matches(it.firstOrNull().orEmpty())) it.drop(1) else it }
    val bold = SpanStyle(fontWeight = FontWeight.SemiBold, color = strong)
    return buildAnnotatedString {
        lines.forEachIndexed { index, line ->
            if (line.startsWith("#")) {
                // The space above it.
                if (index > 0) withStyle(ParagraphStyle(lineHeight = 10.sp)) { append(" ") }
                withStyle(ParagraphStyle(lineHeight = 26.sp)) {
                    withStyle(bold) { append(line.headingText()) }
                }
            } else {
                val isListItem = ListMark.containsMatchIn(line)
                val indent = if (isListItem) TextIndent(restLine = 12.sp) else TextIndent.None
                withStyle(ParagraphStyle(lineHeight = 20.sp, textIndent = indent)) {
                    if (isListItem) append("•  ")
                    val text = line.replace(ListMark, "")
                    var end = 0
                    Bold.findAll(text).forEach {
                        append(text.substring(end, it.range.first))
                        withStyle(bold) { append(it.groupValues[1]) }
                        end = it.range.last + 1
                    }
                    append(text.substring(end))
                }
            }
        }
    }
}
