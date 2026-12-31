package com.mioo.dao.utils

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class OfflineImageStoreIndexTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        OfflineImageStore.clearIndexForTests()
        root = Files.createTempDirectory("offline_img_idx_test").toFile()
    }

    @After
    fun tearDown() {
        OfflineImageStore.clearIndexForTests()
        root.deleteRecursively()
    }

    @Test
    fun warmIndexEnablesFastNegativeLookupAndIgnoresPartFiles() {
        val existing = File(root, "2026-01-01_existing.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        File(root, "2026-01-01_partial.jpg.part").apply { writeBytes(byteArrayOf(4, 5)) }

        OfflineImageStore.warmIndex(root)
        assertTrue(OfflineImageStore.isIndexWarmed(root))

        assertEquals(
            existing.absolutePath,
            OfflineImageStore.resolveLocalFile(root, "https://image.nmb.best/thumb/2026-01-01/existing.jpg")?.absolutePath
        )
        assertNull(
            OfflineImageStore.resolveLocalFile(root, "https://image.nmb.best/thumb/2026-01-01/missing.jpg")
        )

        // File written externally after warmIndex is NOT seen until index updates, proving fast-negative O(1) lookup.
        File(root, "2026-01-01_unindexed.jpg").apply { writeBytes(byteArrayOf(9, 9)) }
        assertNull(
            OfflineImageStore.resolveLocalFile(root, "https://image.nmb.best/image/2026-01-01/unindexed.jpg")
        )
    }

    @Test
    fun ensureDownloadedAndDeletesKeepIndexSynchronized() = runBlocking {
        OfflineImageStore.warmIndex(root)
        val target = File(root, "2026-02-02_added.jpg").apply { writeBytes(byteArrayOf(10, 20, 30)) }
        val url = "https://image.nmb.best/image/2026-02-02/added.jpg"

        val downloaded = OfflineImageStore.ensureDownloaded(root, url)
        assertNotNull(downloaded)
        assertEquals(target.absolutePath, OfflineImageStore.resolveLocalFile(root, url)?.absolutePath)

        OfflineImageStore.deleteFiles(root, listOf(target.name))
        assertFalse(target.exists())
        assertNull(OfflineImageStore.resolveLocalFile(root, url))

        val second = File(root, "2026-02-02_second.jpg").apply { writeBytes(byteArrayOf(7, 8)) }
        val secondUrl = "https://image.nmb.best/thumb/2026-02-02/second.jpg"
        assertNotNull(OfflineImageStore.ensureDownloaded(root, secondUrl))
        assertNotNull(OfflineImageStore.resolveLocalFile(root, secondUrl))

        OfflineImageStore.deleteAll(root)
        assertFalse(second.exists())
        assertNull(OfflineImageStore.resolveLocalFile(root, secondUrl))
    }

    @Test
    fun resolveLocalFilePrunesStaleIndexEntryWhenFileRemovedExternally() {
        val file = File(root, "2026-03-03_stale.jpg").apply { writeBytes(byteArrayOf(1, 2)) }
        val url = "https://image.nmb.best/image/2026-03-03/stale.jpg"
        OfflineImageStore.warmIndex(root)
        assertNotNull(OfflineImageStore.resolveLocalFile(root, url))

        assertTrue(file.delete())
        assertNull(OfflineImageStore.resolveLocalFile(root, url))

        // Even if recreated externally without ensureDownloaded, pruned index returns null without disk hit.
        file.writeBytes(byteArrayOf(1, 2))
        assertNull(OfflineImageStore.resolveLocalFile(root, url))
    }
}
