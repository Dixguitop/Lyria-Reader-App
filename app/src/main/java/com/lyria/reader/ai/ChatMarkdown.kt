package com.lyria.reader.ai

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Markdown mínimo para las respuestas de Lyria: **negrita**, *cursiva*, `código`, títulos (#) y listas (- / * / •).
 * Es tolerante con el streaming: un marcador sin cerrar se queda como texto hasta que llega su cierre.
 */
private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\*([^*\s][^*]*?)\*""")
private val HEADING = Regex("""^\s{0,3}#{1,6}\s+(.*)$""")
private val BULLET = Regex("""^\s*[-*•]\s+(.*)$""")

internal fun renderChatMarkdown(src: String, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    val lines = src.replace("\r\n", "\n").split("\n")
    lines.forEachIndexed { index, line ->
        val heading = HEADING.matchEntire(line)
        val bullet = BULLET.matchEntire(line)
        when {
            heading != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(heading.groupValues[1], codeBackground) }
            bullet != null -> { append("•  "); appendInline(bullet.groupValues[1], codeBackground) }
            else -> appendInline(line, codeBackground)
        }
        if (index != lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendInline(text: String, codeBackground: Color) {
    var last = 0
    for (m in INLINE.findAll(text)) {
        append(text.substring(last, m.range.first))
        val bold = m.groups[1]?.value
        val code = m.groups[2]?.value
        val italic = m.groups[3]?.value
        when {
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            code != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) { append(code) }
            italic != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}
