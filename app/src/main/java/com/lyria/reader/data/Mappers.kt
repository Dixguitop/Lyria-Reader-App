package com.lyria.reader.data

import com.lyria.reader.core.network.ChapterDto
import com.lyria.reader.core.network.LibraryItemDto
import com.lyria.reader.core.network.MangaDto
import com.lyria.reader.domain.Chapter
import com.lyria.reader.domain.LibraryItem
import com.lyria.reader.domain.Work
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.let { if (it is JsonNull) null else it.content }

fun ChapterDto.toChapter(workId: String): Chapter? {
    val number = chapter.text()?.takeIf { it.isNotBlank() } ?: return null
    return Chapter(
        id = id?.takeIf { it.isNotBlank() } ?: "$workId-$number",
        number = number, title = title, lang = lang, group = group, publishAt = publishAt,
    )
}

fun MangaDto.toWork(): Work = Work(
    id = id, slug = slug, title = title.ifBlank { "Sin título" }, synopsis = synopsis,
    status = status, author = author, artist = artist, coverRaw = cover, tags = tags,
    origin = origin, year = year?.toInt(), demographic = demographic, lastChapter = lastChapter.text(),
    chapters = capitulos.mapNotNull { it.toChapter(id) },
)

fun LibraryItemDto.toItem() = LibraryItem(id = id, title = title, coverRaw = cover)
