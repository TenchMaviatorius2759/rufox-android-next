package org.rufox.next.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.RufoxBookmark

class RufoxBookmarkHtmlCodecTest {
    @Test
    fun roundTripNestedNetscapeHtmlPreservesHierarchyAndStripsUnsafeUrls() {
        val folders = listOf(
            BookmarkFolder("f1", "Работа", parentId = null),
            BookmarkFolder("f2", "Проекты", parentId = "f1"),
            BookmarkFolder("f3", "Rufox", parentId = "f2"),
            BookmarkFolder("f4", "Личное", parentId = null),
            BookmarkFolder("f5", "Проекты", parentId = "f4")
        )
        val bookmarks = listOf(
            RufoxBookmark("b1", "4PDA", "https://4pda.to/", folderId = null, createdAt = 1_700_000_000_000L),
            RufoxBookmark("b2", "GitHub & Code", "https://github.com/org/repo", folderId = "f3", createdAt = 1_700_000_000_000L),
            RufoxBookmark("b3", "Личный проект", "https://example.org/personal", folderId = "f5", createdAt = 1_700_000_000_000L)
        )
        val html = RufoxBookmarkHtmlCodec.exportToHtml(folders, bookmarks)
        assertTrue(html.contains("NETSCAPE-Bookmark-file-1"))
        assertTrue(html.contains("GitHub &amp; Code"))

        val withEvil = html + "\n<DT><A HREF=\"javascript:alert(1)\">Evil</A>\n"
        val imported = RufoxBookmarkHtmlCodec.importFromHtml(withEvil)
        assertEquals(5, imported.folders.size)
        assertEquals(3, imported.bookmarks.size)

        val work = imported.folders.first { it.name == "Работа" }
        assertNull(work.parentId)
        val workProjects = imported.folders.first { it.name == "Проекты" && it.parentId == work.id }
        val rufox = imported.folders.first { it.name == "Rufox" && it.parentId == workProjects.id }
        val personal = imported.folders.first { it.name == "Личное" }
        val personalProjects = imported.folders.first { it.name == "Проекты" && it.parentId == personal.id }

        val gh = imported.bookmarks.first { it.url == "https://github.com/org/repo" }
        assertEquals(rufox.id, gh.folderId)
        assertEquals("GitHub & Code", gh.title)

        val persBm = imported.bookmarks.first { it.url == "https://example.org/personal" }
        assertEquals(personalProjects.id, persBm.folderId)
    }

    @Test
    fun importsCompactSingleLineChromeBookmarksWithNestedFolders() {
        val chromeHtml = "<!DOCTYPE NETSCAPE-Bookmark-file-1><DL><p>" +
            "<DT><H3 PERSONAL_TOOLBAR_FOLDER=\"true\">Панель закладок</H3><DL><p>" +
            "<DT><H3>Вайбкодинг</H3><DL><p><DT><H3>ИИ</H3><DL><p>" +
            "<DT><A HREF=\"https://claude.ai/\">Claude</A>" +
            "<DT><A HREF=\"https://github.com/\">GitHub</A>" +
            "</DL><p></DL><p>" +
            "<DT><A HREF=\"https://ya.ru/\">Яндекс</A></DL><p></DL><p>"
        val imported = RufoxBookmarkHtmlCodec.importFromHtml(chromeHtml)
        assertEquals(2, imported.folders.size)
        val vibe = imported.folders.firstOrNull { it.name == "Вайбкодинг" }
        assertNotNull(vibe)
        assertNull(vibe?.parentId)
        val ai = imported.folders.firstOrNull { it.name == "ИИ" }
        assertNotNull(ai)
        assertEquals(vibe?.id, ai?.parentId)

        val claude = imported.bookmarks.first { it.url == "https://claude.ai/" }
        assertEquals(ai?.id, claude.folderId)
        val yandex = imported.bookmarks.first { it.url == "https://ya.ru/" }
        assertNull(yandex.folderId)
    }

    @Test
    fun mergeImportedTreePreservesNestedParentIdsWithoutDuplicates() {
        val existingFolders = listOf(BookmarkFolder("e1", "Работа", parentId = null))
        val existingBookmarks = listOf(RufoxBookmark("eb1", "Old", "https://old.example/", folderId = "e1"))
        val importedFolders = listOf(
            BookmarkFolder("i1", "Работа", parentId = null),
            BookmarkFolder("i2", "Архив", parentId = "i1")
        )
        val importedBookmarks = listOf(
            RufoxBookmark("ib1", "Old dup", "https://old.example/", folderId = "i1"),
            RufoxBookmark("ib2", "New nested", "https://archive.example/", folderId = "i2")
        )

        val merged = RufoxBookmarkHtmlCodec.mergeImportedTree(
            existingFolders = existingFolders,
            existingBookmarks = existingBookmarks,
            importedFolders = importedFolders,
            importedBookmarks = importedBookmarks
        )
        assertEquals(1, merged.addedFolders)
        assertEquals(1, merged.addedBookmarks)
        assertEquals(2, merged.folders.size)
        val archive = merged.folders.first { it.name == "Архив" }
        assertEquals("e1", archive.parentId)
        val nestedBm = merged.bookmarks.first { it.url == "https://archive.example/" }
        assertEquals(archive.id, nestedBm.folderId)
    }

    @Test
    fun roundTripPreservesMixedFolderAndBookmarkPositions() {
        val folders = listOf(
            BookmarkFolder("f1", "Первая папка", parentId = null, position = 1, createdAt = 1_700_000_000_000L)
        )
        val bookmarks = listOf(
            RufoxBookmark("b1", "Верхняя", "https://top.example/", folderId = null, position = 0, createdAt = 1_700_000_000_000L),
            RufoxBookmark("b2", "Нижняя", "https://bottom.example/", folderId = null, position = 2, createdAt = 1_700_000_000_000L)
        )
        val html = RufoxBookmarkHtmlCodec.exportToHtml(folders, bookmarks)
        val imported = RufoxBookmarkHtmlCodec.importFromHtml(html)
        val top = imported.bookmarks.first { it.url == "https://top.example/" }
        val midFolder = imported.folders.first { it.name == "Первая папка" }
        val bottom = imported.bookmarks.first { it.url == "https://bottom.example/" }
        assertEquals(0, top.position)
        assertEquals(1, midFolder.position)
        assertEquals(2, bottom.position)
    }

    @Test
    fun stressTestDeep12LevelNestedFoldersAnd200Bookmarks() {
        val folders = buildList<BookmarkFolder> {
            var parent: String? = null
            for (depth in 1..12) {
                val id = "d$depth"
                add(BookmarkFolder(id, "Level $depth", parentId = parent, position = depth))
                parent = id
            }
        }
        val bookmarks = (1..200).map { i ->
            RufoxBookmark(
                id = "b$i",
                title = "Bookmark $i",
                url = "https://deep$i.example/article",
                folderId = "d${((i - 1) % 12) + 1}",
                position = i
            )
        }
        val html = RufoxBookmarkHtmlCodec.exportToHtml(folders, bookmarks)
        val parsed = RufoxBookmarkHtmlCodec.importFromHtml(html)
        assertEquals(12, parsed.folders.size)
        assertEquals(200, parsed.bookmarks.size)
        val leafFolder = parsed.folders.first { it.name == "Level 12" }
        var chain = 1
        var cur = leafFolder
        while (cur.parentId != null && chain < 20) {
            cur = parsed.folders.first { it.id == cur.parentId }
            chain += 1
        }
        assertEquals(12, chain)
    }
}
