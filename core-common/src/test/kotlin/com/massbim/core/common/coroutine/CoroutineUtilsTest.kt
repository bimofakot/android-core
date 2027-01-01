package com.massbim.core.common.coroutine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoroutineUtilsTest {
    @Test
    fun `suspendRunCatching mengembalikan success saat blok berhasil`() = runBlocking {
        val result = suspendRunCatching { 42 }
        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `suspendRunCatching membungkus exception non-cancellation sebagai failure`() = runBlocking {
        val expected = IllegalStateException("gagal")
        val result = suspendRunCatching<Unit> { throw expected }
        assertTrue(result.isFailure)
        assertEquals(expected, result.exceptionOrNull())
    }

    @Test(expected = CancellationException::class)
    fun `suspendRunCatching melempar ulang CancellationException`(): Unit = runBlocking {
        suspendRunCatching<Unit> { throw CancellationException("dibatalkan") }
    }
}
