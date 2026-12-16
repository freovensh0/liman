package dev.freovensh0.liman.platform

import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopFileStoreTest {
    @Test
    fun sanitizeStripsPathSeparatorsAndBlankFallback() {
        assertEquals("not.txt", sanitizeFileName("../secret/not.txt"))
        assertEquals("not.txt", sanitizeFileName("..\\secret\\not.txt"))
        assertEquals("dosya", sanitizeFileName("   "))
        assertEquals("dosya", sanitizeFileName(".."))
        assertEquals("a.txt", sanitizeFileName("dir/a.txt"))
    }

    @Test
    fun uniqueFileNameAddsCounterForCollisions() {
        val dir = File(System.getProperty("java.io.tmpdir"), "liman-test-${System.nanoTime()}")
        assertTrue(dir.mkdirs())
        try {
            File(dir, "rapor.txt").writeText("x")
            assertEquals("rapor (1).txt", uniqueFileName(dir, "rapor.txt"))
            File(dir, "rapor (1).txt").writeText("y")
            assertEquals("rapor (2).txt", uniqueFileName(dir, "rapor.txt"))
            assertEquals("yeni.txt", uniqueFileName(dir, "yeni.txt"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun createIncomingStreamsContentAndReturnsDisplayName() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "liman-store-${System.nanoTime()}")
        try {
            val store = DesktopFileStore(dir)
            val writer = store.createIncoming("../rapor.txt")
            writer.write("merhaba ".encodeToByteArray())
            writer.write("dunya".encodeToByteArray())
            val first = writer.close()
            assertEquals("rapor.txt", first)
            assertEquals("merhaba dunya", File(dir, first).readText())

            val secondWriter = store.createIncoming("rapor.txt")
            secondWriter.write(byteArrayOf(1, 2, 3))
            val second = secondWriter.close()
            assertEquals("rapor (1).txt", second)
            assertContentEquals(byteArrayOf(1, 2, 3), File(dir, second).readBytes())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun blankNameFallbackCreatesDosya() = runTest {
        val dir = File(System.getProperty("java.io.tmpdir"), "liman-blank-${System.nanoTime()}")
        try {
            val store = DesktopFileStore(dir)
            val writer = store.createIncoming("   ")
            writer.write("x".encodeToByteArray())
            val name = writer.close()
            assertEquals("dosya", name)
            assertTrue(File(dir, name).exists())
            assertFalse(File(dir, " ").exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
