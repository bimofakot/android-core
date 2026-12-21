package com.massbim.core.update

import android.content.Context
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class ApkInstallerTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    @Test
    fun `createUnknownSourcesSettingsIntent mengarah ke pengaturan package aplikasi`() {
        val intent = ApkInstaller.createUnknownSourcesSettingsIntent(context)

        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.action)
        assertEquals("package:${context.packageName}", intent.dataString)
    }

    @Test
    fun `installApk mengembalikan PermissionRequired saat izin belum diberikan`() {
        Shadows.shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        val apkFile = tempFolder.newFile("app-update.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val result = ApkInstaller.installApk(context, apkFile)

        assertEquals(InstallSessionStartResult.PermissionRequired, result)
    }

    @Test
    fun `installApk mengembalikan Failed saat file APK tidak ada`() {
        Shadows.shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val missingFile = File(tempFolder.root, "tidak-ada.apk")

        val result = ApkInstaller.installApk(context, missingFile)

        assertTrue(result is InstallSessionStartResult.Failed)
    }

    @Test
    fun `installApk mengembalikan Started saat izin diberikan dan file valid`() {
        Shadows.shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val apkFile = tempFolder.newFile("valid-update.apk").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val result = ApkInstaller.installApk(context, apkFile)

        assertTrue(result is InstallSessionStartResult.Started)
    }
}
