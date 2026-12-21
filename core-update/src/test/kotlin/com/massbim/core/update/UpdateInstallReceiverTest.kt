package com.massbim.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class UpdateInstallReceiverTest {
    private lateinit var context: Context
    private lateinit var receiver: UpdateInstallReceiver

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        receiver = UpdateInstallReceiver()
    }

    @Test
    fun `onReceive memancarkan PendingUserAction saat EXTRA_INTENT tersedia`() =
        runBlocking {
            val confirmIntent = Intent(Intent.ACTION_VIEW)
            val broadcastIntent =
                Intent(ApkInstaller.ACTION_INSTALL_RESULT).apply {
                    putExtra(PackageInstaller.EXTRA_SESSION_ID, 42)
                    putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION)
                    putExtra(Intent.EXTRA_INTENT, confirmIntent)
                }

            val deferred =
                async(start = CoroutineStart.UNDISPATCHED) {
                    ApkInstaller.installResults.first()
                }
            receiver.onReceive(context, broadcastIntent)
            val result = withTimeout(1_000L) { deferred.await() }
            assertTrue(result is UpdateInstallResult.PendingUserAction)
            val pending = result as UpdateInstallResult.PendingUserAction
            assertEquals(42, pending.sessionId)
            assertEquals(Intent.ACTION_VIEW, pending.confirmIntent.action)
        }

    @Test
    fun `onReceive memancarkan Failure saat STATUS_PENDING_USER_ACTION tanpa EXTRA_INTENT`() =
        runBlocking {
            val broadcastIntent =
                Intent(ApkInstaller.ACTION_INSTALL_RESULT).apply {
                    putExtra(PackageInstaller.EXTRA_SESSION_ID, 43)
                    putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION)
                }

            val deferred =
                async(start = CoroutineStart.UNDISPATCHED) {
                    ApkInstaller.installResults.first()
                }
            receiver.onReceive(context, broadcastIntent)
            val result = withTimeout(1_000L) { deferred.await() }
            assertTrue(result is UpdateInstallResult.Failure)
            val failure = result as UpdateInstallResult.Failure
            assertEquals(43, failure.sessionId)
            assertEquals(PackageInstaller.STATUS_PENDING_USER_ACTION, failure.status)
        }

    @Test
    fun `onReceive memancarkan Success saat STATUS_SUCCESS`() =
        runBlocking {
            val broadcastIntent =
                Intent(ApkInstaller.ACTION_INSTALL_RESULT).apply {
                    putExtra(PackageInstaller.EXTRA_SESSION_ID, 77)
                    putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_SUCCESS)
                }

            val deferred =
                async(start = CoroutineStart.UNDISPATCHED) {
                    ApkInstaller.installResults.first()
                }
            receiver.onReceive(context, broadcastIntent)
            val result = withTimeout(1_000L) { deferred.await() }
            assertEquals(UpdateInstallResult.Success(sessionId = 77), result)
        }

    @Test
    fun `onReceive memancarkan Failure saat STATUS_FAILURE_ABORTED dengan pesan`() =
        runBlocking {
            val broadcastIntent =
                Intent(ApkInstaller.ACTION_INSTALL_RESULT).apply {
                    putExtra(PackageInstaller.EXTRA_SESSION_ID, 99)
                    putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE_ABORTED)
                    putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, "Dibatalkan pengguna")
                }

            val deferred =
                async(start = CoroutineStart.UNDISPATCHED) {
                    ApkInstaller.installResults.first()
                }
            receiver.onReceive(context, broadcastIntent)
            val result = withTimeout(1_000L) { deferred.await() }
            assertEquals(
                UpdateInstallResult.Failure(
                    sessionId = 99,
                    status = PackageInstaller.STATUS_FAILURE_ABORTED,
                    message = "Dibatalkan pengguna",
                ),
                result,
            )
        }

    @Test
    fun `onReceive mengabaikan intent null dan action asing`() =
        runBlocking {
            val foreignIntent = Intent("com.example.FOREIGN_ACTION")

            val deferred = async { withTimeoutOrNull(150L) { ApkInstaller.installResults.first() } }
            receiver.onReceive(context, null)
            receiver.onReceive(context, foreignIntent)

            assertNull(deferred.await())
        }
}
