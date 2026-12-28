package com.mioo.dao.ui.components

private val tag = Regex("<[^>]*>")
private val whitespace = Regex("\\s+")
private val entities = listOf(
    "&nbsp;" to " ", "&gt;" to ">", "&lt;" to "<",
    "&amp;" to "&", "&quot;" to "\"", "&#39;" to "'"
)

/** Only the visible floor chip needs its HTML converted to a preview. */
internal fun plainTextSnippet(html: String): String {
    if (html.isBlank()) return ""
    var text = html.replace(tag, " ")
    for ((entity, ch) in entities) text = text.replace(entity, ch)
    return text.replace(whitespace, " ").trim().take(48)
}
