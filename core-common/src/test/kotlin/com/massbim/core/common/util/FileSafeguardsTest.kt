package com.massbim.core.common.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileSafeguardsTest {

    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun `ensureDirectoryExists dan safeCreateNewFile bekerja dengan benar`() {
        val dir = File(tempFolder.root, "nested/folder")
        assertTrue(FileSafeguards.ensureDirectoryExists(dir))
        assertTrue(dir.isDirectory)

        val file = File(dir, "test.txt")
        assertTrue(FileSafeguards.safeCreateNewFile(file))
        assertTrue(file.isFile)
    }

    @Test
    fun `safeCopyAndVerify menyalin isi file dengan ukuran eksak`() {
        val source = tempFolder.newFile("source.txt")
        source.writeText("Halo Massbim Core")
        val dest = File(tempFolder.root, "copy/dest.txt")

        assertTrue(FileSafeguards.safeCopyAndVerify(source, dest))
        assertEquals("Halo Massbim Core", dest.readText())
        assertEquals(source.length(), dest.length())
    }

    @Test
    fun `safeMoveFileOrDirectory memindahkan file dan menghapus sumber`() {
        val source = tempFolder.newFile("move_me.txt")
        source.writeText("pindah")
        val dest = File(tempFolder.root, "moved/done.txt")

        assertTrue(FileSafeguards.safeMoveFileOrDirectory(source, dest))
        assertFalse(source.exists())
        assertTrue(dest.exists())
        assertEquals("pindah", dest.readText())
    }

    @Test
    fun `safeDeleteRecursively menghapus folder beserta isinya`() {
        val dir = File(tempFolder.root, "to_delete")
        val child = File(dir, "sub/file.txt")
        assertTrue(FileSafeguards.safeCreateNewFile(child))

        assertTrue(FileSafeguards.safeDeleteRecursively(dir))
        assertFalse(dir.exists())
    }
}
