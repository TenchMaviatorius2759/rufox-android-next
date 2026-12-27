package org.rufox.next.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.RufoxBookmark

class RufoxBookmarkHtmlCodecTest {
    @Test
    fun roundTripNetscapeHtmlPreservesFoldersAndStripsUnsafeUrls() {
        val folders = listOf(BookmarkFolder("f1", "Разработка"))
        val bookmarks = listOf(
            RufoxBookmark("b1", "4PDA", "https://4pda.to/", folderId = null, createdAt = 1_700_000_000_000L),
            RufoxBookmark("b2", "GitHub & Code", "https://github.com/org/repo", folderId = "f1", createdAt = 1_700_000_000_000L)
        )
        val html = RufoxBookmarkHtmlCodec.exportToHtml(folders, bookmarks)
        assertTrue(html.contains("NETSCAPE-Bookmark-file-1"))
        assertTrue(html.contains("GitHub &amp; Code"))

        val withEvil = html + "\n<DT><A HREF=\"javascript:alert(1)\">Evil</A>\n"
        val imported = RufoxBookmarkHtmlCodec.importFromHtml(withEvil)
        assertEquals(1, imported.folders.size)
        assertEquals("Разработка", imported.folders[0].name)
        assertEquals(2, imported.bookmarks.size)
        val rootItem = imported.bookmarks.first { it.url == "https://4pda.to/" }
        val folderItem = imported.bookmarks.first { it.url == "https://github.com/org/repo" }
        assertEquals(null, rootItem.folderId)
        assertEquals(imported.folders[0].id, folderItem.folderId)
        assertEquals("GitHub & Code", folderItem.title)
    }
}
