package org.rufox.next.core.storage

import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.UUID

data class ImportedBookmarksData(
    val folders: List<BookmarkFolder>,
    val bookmarks: List<RufoxBookmark>
)

object RufoxBookmarkHtmlCodec {
    private val anchorRegex = Regex(
        "<a\\b[^>]*\\bhref\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val folderHeaderRegex = Regex(
        "<h3\\b[^>]*>(.*?)</h3>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val closeDlRegex = Regex("</dl\\s*>", RegexOption.IGNORE_CASE)
    private val tagStripRegex = Regex("<[^>]+>")

    fun exportToHtml(
        folders: List<BookmarkFolder>,
        bookmarks: List<RufoxBookmark>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<TITLE>Закладки Rufox</TITLE>")
        sb.appendLine("<H1>Закладки Rufox</H1>")
        sb.appendLine("<DL><p>")

        val rootBookmarks = bookmarks.filter { it.folderId == null }
        rootBookmarks.forEach { bm ->
            val ts = if (bm.createdAt > 0L) bm.createdAt / 1000L else System.currentTimeMillis() / 1000L
            sb.append("    <DT><A HREF=\"")
            sb.append(escapeHtml(bm.url))
            sb.append("\" ADD_DATE=\"")
            sb.append(ts)
            sb.append("\">")
            sb.append(escapeHtml(bm.title.ifBlank { bm.url }))
            sb.appendLine("</A>")
        }

        folders.forEach { folder ->
            val children = bookmarks.filter { it.folderId == folder.id }
            sb.append("    <DT><H3>")
            sb.append(escapeHtml(folder.name))
            sb.appendLine("</H3>")
            sb.appendLine("    <DL><p>")
            children.forEach { bm ->
                val ts = if (bm.createdAt > 0L) bm.createdAt / 1000L else System.currentTimeMillis() / 1000L
                sb.append("        <DT><A HREF=\"")
                sb.append(escapeHtml(bm.url))
                sb.append("\" ADD_DATE=\"")
                sb.append(ts)
                sb.append("\">")
                sb.append(escapeHtml(bm.title.ifBlank { bm.url }))
                sb.appendLine("</A>")
            }
            sb.appendLine("    </DL><p>")
        }

        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    fun importFromHtml(rawHtml: String): ImportedBookmarksData {
        val foldersByLower = LinkedHashMap<String, BookmarkFolder>()
        val bookmarks = mutableListOf<RufoxBookmark>()
        val seenUrls = mutableSetOf<String>()
        val folderStack = ArrayDeque<String?>()
        var pendingFolderId: String? = null
        val now = System.currentTimeMillis()

        val lines = rawHtml.lines()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val headerMatch = folderHeaderRegex.find(line)
            if (headerMatch != null) {
                val rawName = unescapeHtml(tagStripRegex.replace(headerMatch.groupValues[1], "")).trim()
                val ignoredRoots = setOf("bookmarks", "закладки", "bookmarks bar", "bookmarks menu", "панель закладок", "меню закладок", "закладки rufox")
                if (rawName.isNotEmpty() && rawName.lowercase() !in ignoredRoots) {
                    val key = rawName.lowercase()
                    val folder = foldersByLower.getOrPut(key) {
                        BookmarkFolder(id = UUID.randomUUID().toString(), name = rawName)
                    }
                    pendingFolderId = folder.id
                } else {
                    pendingFolderId = null
                }
            }

            if (line.contains("<dl", ignoreCase = true)) {
                folderStack.addLast(pendingFolderId)
                pendingFolderId = null
            }

            val anchorMatch = anchorRegex.find(line)
            if (anchorMatch != null) {
                val href = unescapeHtml(anchorMatch.groupValues[1]).trim()
                val title = unescapeHtml(tagStripRegex.replace(anchorMatch.groupValues[2], "")).trim()
                if (RufoxUrlResolver.isSafeNavigableUrl(href) && seenUrls.add(href)) {
                    val activeFolderId = folderStack.lastOrNull { it != null }
                    bookmarks.add(
                        RufoxBookmark(
                            id = UUID.randomUUID().toString(),
                            title = title.ifBlank { RufoxUrlResolver.extractHost(href).ifBlank { href } },
                            url = href,
                            folderId = activeFolderId,
                            createdAt = now
                        )
                    )
                }
            }

            if (closeDlRegex.containsMatchIn(line) && folderStack.isNotEmpty()) {
                folderStack.removeLast()
            }
        }

        return ImportedBookmarksData(
            folders = foldersByLower.values.toList(),
            bookmarks = bookmarks
        )
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun unescapeHtml(text: String): String {
        return text
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
    }
}
