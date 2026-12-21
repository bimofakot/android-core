package com.massbim.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class Sha256VerifierTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun `computeSha256 returns expected hash for empty file`() {
        val file = tempFolder.newFile("empty.bin")

        val actual = Sha256Verifier.computeSha256(file)

        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            actual,
        )
    }

    @Test
    fun `computeSha256 returns expected hash for known content`() {
        val file = tempFolder.newFile("hello.txt")
        file.writeText("hello", Charsets.UTF_8)

        val actual = Sha256Verifier.computeSha256(file)

        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            actual,
        )
    }

    @Test
    fun `verify accepts uppercase and surrounding whitespace`() {
        val file = tempFolder.newFile("sample.txt")
        file.writeText("hello", Charsets.UTF_8)

        val result =
            Sha256Verifier.verify(
                file = file,
                expectedSha256Hex = "  2CF24DBA5FB0A30E26E83B2AC5B9E29E1B161E5C1FA7425E73043362938B9824 \n",
            )

        assertTrue(result)
    }

    @Test
    fun `verify returns false for invalid format or mismatched hash`() {
        val file = tempFolder.newFile("sample.txt")
        file.writeText("hello", Charsets.UTF_8)

        assertFalse(Sha256Verifier.verify(file, "not-a-valid-hex"))
        assertFalse(
            Sha256Verifier.verify(
                file,
                "0000000000000000000000000000000000000000000000000000000000000000",
            ),
        )
    }

    @Test(expected = IOException::class)
    fun `computeSha256 throws IOException when file does not exist`() {
        val missing = File(tempFolder.root, "missing.apk")
        Sha256Verifier.computeSha256(missing)
    }
}
