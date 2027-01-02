package org.rufox.next.core.storage

import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.UUID

data class ImportedBookmarksData(
    val folders: List<BookmarkFolder>,
    val bookmarks: List<RufoxBookmark>
)

data class MergedBookmarksResult(
    val folders: List<BookmarkFolder>,
    val bookmarks: List<RufoxBookmark>,
    val addedFolders: Int,
    val addedBookmarks: Int
)

private sealed interface ExportNode {
    val position: Int
    val isFolder: Boolean
    val createdAt: Long

    data class FolderNode(val folder: BookmarkFolder) : ExportNode {
        override val position: Int get() = folder.position
        override val isFolder: Boolean get() = true
        override val createdAt: Long get() = folder.createdAt
    }

    data class BookmarkNode(val bookmark: RufoxBookmark) : ExportNode {
        override val position: Int get() = bookmark.position
        override val isFolder: Boolean get() = false
        override val createdAt: Long get() = bookmark.createdAt
    }
}

object RufoxBookmarkHtmlCodec {
    private const val MAX_IMPORT_CHARS = 10 * 1024 * 1024
    private const val MAX_IMPORT_BOOKMARKS = 25_000
    private val tokenRegex = Regex(
        "(<h3\\b[^>]*>.*?</h3>)|(<dl\\b[^>]*>)|(</dl\\s*>)|(<a\\b[^>]*>.*?</a>)|(<dt\\b[^>]*>)",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val headerInnerRegex = Regex(
        "<h3\\b([^>]*)>(.*?)</h3>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val anchorInnerRegex = Regex(
        "<a\\b([^>]*)>(.*?)</a>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val hrefAttrRegex = Regex(
        "\\bhref\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))",
        RegexOption.IGNORE_CASE
    )
    private val addDateAttrRegex = Regex(
        "\\badd_date\\s*=\\s*[\"']?(\\d+)[\"']?",
        RegexOption.IGNORE_CASE
    )
    private val toolbarAttrRegex = Regex(
        "\\bpersonal_toolbar_folder\\s*=\\s*[\"']?true[\"']?",
        RegexOption.IGNORE_CASE
    )
    private val tagStripRegex = Regex("<[^>]+>")
    private val whitespaceRegex = Regex("\\s+")

    private val rootWrapperNames = setOf(
        "bookmarks",
        "закладки",
        "bookmarks bar",
        "bookmarks toolbar",
        "bookmarks menu",
        "other bookmarks",
        "mobile bookmarks",
        "unsorted bookmarks",
        "панель закладок",
        "меню закладок",
        "другие закладки",
        "мобильные закладки",
        "несортированные закладки",
        "закладки rufox"
    )

    fun exportToHtml(
        folders: List<BookmarkFolder>,
        bookmarks: List<RufoxBookmark>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        sb.appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        sb.appendLine("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'self'; script-src 'none'; object-src 'none'\">")
        sb.appendLine("<TITLE>Закладки Rufox</TITLE>")
        sb.appendLine("<H1>Закладки Rufox</H1>")
        sb.appendLine("<DL><p>")

        val folderIds = folders.map { it.id }.toSet()
        val visited = mutableSetOf<String>()

        fun appendBookmark(bm: RufoxBookmark, indent: String) {
            val ts = if (bm.createdAt > 0L) bm.createdAt / 1000L else System.currentTimeMillis() / 1000L
            sb.append(indent)
            sb.append("<DT><A HREF=\"")
            sb.append(escapeHtml(bm.url))
            sb.append("\" ADD_DATE=\"")
            sb.append(ts)
            sb.append("\">")
            sb.append(escapeHtml(bm.title.ifBlank { bm.url }))
            sb.appendLine("</A>")
        }

        fun appendLevel(parentId: String?, depth: Int) {
            val indent = "    ".repeat(depth)
            val levelFolders = if (parentId == null) {
                folders.filter { it.parentId == null || it.parentId !in folderIds }
            } else {
                folders.filter { it.parentId == parentId }
            }
            val levelBookmarks = if (parentId == null) {
                bookmarks.filter { it.folderId == null || it.folderId !in folderIds }
            } else {
                bookmarks.filter { it.folderId == parentId }
            }

            val mixed = buildList<ExportNode> {
                levelFolders.forEach { add(ExportNode.FolderNode(it)) }
                levelBookmarks.forEach { add(ExportNode.BookmarkNode(it)) }
            }.sortedWith(
                compareBy<ExportNode> { it.position }
                    .thenByDescending { it.isFolder }
                    .thenBy { it.createdAt }
            )

            mixed.forEach { node ->
                when (node) {
                    is ExportNode.BookmarkNode -> appendBookmark(node.bookmark, indent)
                    is ExportNode.FolderNode -> {
                        val folder = node.folder
                        if (!visited.add(folder.id)) return@forEach
                        val ts = if (folder.createdAt > 0L) folder.createdAt / 1000L else System.currentTimeMillis() / 1000L
                        sb.append(indent)
                        sb.append("<DT><H3 ADD_DATE=\"")
                        sb.append(ts)
                        sb.append("\">")
                        sb.append(escapeHtml(folder.name))
                        sb.appendLine("</H3>")
                        sb.append(indent)
                        sb.appendLine("<DL><p>")
                        appendLevel(folder.id, depth + 1)
                        sb.append(indent)
                        sb.appendLine("</DL><p>")
                    }
                }
            }
        }

        appendLevel(null, 1)
        folders.filterNot { it.id in visited }.forEach { orphan ->
            if (visited.add(orphan.id)) {
                sb.append("    <DT><H3>")
                sb.append(escapeHtml(orphan.name))
                sb.appendLine("</H3>")
                sb.appendLine("    <DL><p>")
                appendLevel(orphan.id, 2)
                sb.appendLine("    </DL><p>")
            }
        }

        sb.appendLine("</DL><p>")
        return sb.toString()
    }

    fun importFromHtml(rawHtml: String): ImportedBookmarksData {
        require(rawHtml.length <= MAX_IMPORT_CHARS) { "Файл закладок превышает лимит 10 МБ" }
        val foldersByKey = LinkedHashMap<Pair<String?, String>, BookmarkFolder>()
        val bookmarks = mutableListOf<RufoxBookmark>()
        val seenByFolderUrl = mutableSetOf<Pair<String?, String>>()
        val nextPosByParent = mutableMapOf<String?, Int>()
        val folderStack = ArrayDeque<String?>()
        var pendingFolderId: String? = null
        var hasPendingFolder = false
        val now = System.currentTimeMillis()

        fun allocatePosition(parentId: String?): Int {
            val pos = nextPosByParent[parentId] ?: 0
            nextPosByParent[parentId] = pos + 1
            return pos
        }

        for (match in tokenRegex.findAll(rawHtml)) {
            if (bookmarks.size >= MAX_IMPORT_BOOKMARKS) break
            val h3Group = match.groups[1]?.value
            val dlOpenGroup = match.groups[2]?.value
            val dlCloseGroup = match.groups[3]?.value
            val anchorGroup = match.groups[4]?.value
            val dtGroup = match.groups[5]?.value

            when {
                h3Group != null -> {
                    val hm = headerInnerRegex.find(h3Group)
                    val attrs = hm?.groupValues?.getOrNull(1).orEmpty()
                    val rawTitle = hm?.groupValues?.getOrNull(2).orEmpty()
                    val cleanName = whitespaceRegex.replace(unescapeHtml(tagStripRegex.replace(rawTitle, "")), " ").trim()
                    val currentParentId = folderStack.lastOrNull()
                    val isRootWrapper = currentParentId == null && (
                        toolbarAttrRegex.containsMatchIn(attrs) ||
                            cleanName.lowercase() in rootWrapperNames
                        )
                    if (cleanName.isNotEmpty() && !isRootWrapper) {
                        val key = currentParentId to cleanName.lowercase()
                        val folder = foldersByKey.getOrPut(key) {
                            val parsedDate = addDateAttrRegex.find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull()
                            val createdAt = when {
                                parsedDate == null || parsedDate <= 0L -> now
                                parsedDate > 100_000_000_000L -> parsedDate
                                else -> parsedDate * 1000L
                            }
                            BookmarkFolder(
                                id = UUID.randomUUID().toString(),
                                name = cleanName,
                                parentId = currentParentId,
                                position = allocatePosition(currentParentId),
                                createdAt = createdAt
                            )
                        }
                        pendingFolderId = folder.id
                        hasPendingFolder = true
                    } else {
                        pendingFolderId = currentParentId
                        hasPendingFolder = true
                    }
                }

                dlOpenGroup != null -> {
                    if (hasPendingFolder) {
                        folderStack.addLast(pendingFolderId)
                        pendingFolderId = null
                        hasPendingFolder = false
                    } else {
                        folderStack.addLast(folderStack.lastOrNull())
                    }
                }

                dlCloseGroup != null -> {
                    pendingFolderId = null
                    hasPendingFolder = false
                    if (folderStack.isNotEmpty()) {
                        folderStack.removeLast()
                    }
                }

                anchorGroup != null -> {
                    pendingFolderId = null
                    hasPendingFolder = false
                    val am = anchorInnerRegex.find(anchorGroup)
                    val attrs = am?.groupValues?.getOrNull(1).orEmpty()
                    val innerText = am?.groupValues?.getOrNull(2).orEmpty()
                    val hrefMatch = hrefAttrRegex.find(attrs)
                    val rawHref = hrefMatch?.let { m ->
                        m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
                    }.orEmpty()
                    val href = unescapeHtml(rawHref).trim()
                    val title = whitespaceRegex.replace(unescapeHtml(tagStripRegex.replace(innerText, "")), " ").trim()
                    val activeFolderId = folderStack.lastOrNull()
                    if (RufoxUrlResolver.isSafeNavigableUrl(href) && seenByFolderUrl.add(activeFolderId to href)) {
                        val parsedDate = addDateAttrRegex.find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull()
                        val createdAt = when {
                            parsedDate == null || parsedDate <= 0L -> now
                            parsedDate > 100_000_000_000L -> parsedDate
                            else -> parsedDate * 1000L
                        }
                        bookmarks.add(
                            RufoxBookmark(
                                id = UUID.randomUUID().toString(),
                                title = title.ifBlank { RufoxUrlResolver.extractHost(href).ifBlank { href } },
                                url = href,
                                folderId = activeFolderId,
                                position = allocatePosition(activeFolderId),
                                createdAt = createdAt
                            )
                        )
                    }
                }

                dtGroup != null -> {
                    if (hasPendingFolder) {
                        pendingFolderId = null
                        hasPendingFolder = false
                    }
                }
            }
        }

        return ImportedBookmarksData(
            folders = foldersByKey.values.toList(),
            bookmarks = bookmarks
        )
    }

    fun mergeImportedTree(
        existingFolders: List<BookmarkFolder>,
        existingBookmarks: List<RufoxBookmark>,
        importedFolders: List<BookmarkFolder>,
        importedBookmarks: List<RufoxBookmark>
    ): MergedBookmarksResult {
        val resultFolders = existingFolders.toMutableList()
        val folderKeyToId = LinkedHashMap<Pair<String?, String>, String>()
        val nextPosByParent = mutableMapOf<String?, Int>()

        existingFolders.forEach { f ->
            folderKeyToId[f.parentId to f.name.lowercase()] = f.id
            val curNext = nextPosByParent[f.parentId] ?: 0
            nextPosByParent[f.parentId] = maxOf(curNext, f.position + 1)
        }
        existingBookmarks.forEach { bm ->
            val curNext = nextPosByParent[bm.folderId] ?: 0
            nextPosByParent[bm.folderId] = maxOf(curNext, bm.position + 1)
        }

        fun nextPosition(parentId: String?): Int {
            val pos = nextPosByParent[parentId] ?: 0
            nextPosByParent[parentId] = pos + 1
            return pos
        }

        val idMap = LinkedHashMap<String, String>()
        val remaining = importedFolders.sortedBy { it.position }.toMutableList()
        var addedFolders = 0

        while (remaining.isNotEmpty()) {
            val iter = remaining.iterator()
            var progressed = false
            while (iter.hasNext()) {
                val f = iter.next()
                val rawParent = f.parentId
                val parentResolved = rawParent == null || rawParent in idMap || existingFolders.any { it.id == rawParent }
                if (!parentResolved) continue
                val mappedParent = rawParent?.let { idMap[it] ?: it }
                val key = mappedParent to f.name.lowercase()
                val existingId = folderKeyToId[key]
                if (existingId != null) {
                    idMap[f.id] = existingId
                } else {
                    val newFolder = f.copy(
                        parentId = mappedParent,
                        position = nextPosition(mappedParent),
                        createdAt = if (f.createdAt > 0L) f.createdAt else System.currentTimeMillis()
                    )
                    resultFolders.add(newFolder)
                    folderKeyToId[key] = newFolder.id
                    idMap[f.id] = newFolder.id
                    addedFolders += 1
                }
                iter.remove()
                progressed = true
            }
            if (!progressed) {
                remaining.forEach { orphan ->
                    val key = (null as String?) to orphan.name.lowercase()
                    val existingId = folderKeyToId[key]
                    if (existingId != null) {
                        idMap[orphan.id] = existingId
                    } else {
                        val newFolder = orphan.copy(
                            parentId = null,
                            position = nextPosition(null),
                            createdAt = if (orphan.createdAt > 0L) orphan.createdAt else System.currentTimeMillis()
                        )
                        resultFolders.add(newFolder)
                        folderKeyToId[key] = newFolder.id
                        idMap[orphan.id] = newFolder.id
                        addedFolders += 1
                    }
                }
                remaining.clear()
            }
        }

        val validFolderIds = resultFolders.map { it.id }.toSet()
        val seenBookmarks = existingBookmarks.map { it.folderId to it.url }.toMutableSet()
        val resultBookmarks = existingBookmarks.toMutableList()
        var addedBookmarks = 0

        importedBookmarks.sortedBy { it.position }.forEach { bm ->
            if (!RufoxUrlResolver.isSafeNavigableUrl(bm.url)) return@forEach
            val mappedFolder = bm.folderId?.let { idMap[it] ?: it }?.takeIf { it in validFolderIds }
            if (seenBookmarks.add(mappedFolder to bm.url)) {
                resultBookmarks.add(
                    bm.copy(
                        folderId = mappedFolder,
                        position = nextPosition(mappedFolder)
                    )
                )
                addedBookmarks += 1
            }
        }

        return MergedBookmarksResult(
            folders = resultFolders,
            bookmarks = resultBookmarks,
            addedFolders = addedFolders,
            addedBookmarks = addedBookmarks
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
