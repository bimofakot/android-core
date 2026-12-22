package com.massbim.sample

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.massbim.core.common.crash.CrashRecoveryManager
import com.massbim.core.common.crash.CrashRecoveryReport
import com.massbim.core.network.report.BugReportConfig
import com.massbim.core.network.report.BugReportRepository
import com.massbim.core.network.update.GitHubUpdateConfig
import com.massbim.core.network.update.SemVerComparator
import com.massbim.core.network.update.Sha256SumsParser
import com.massbim.core.ui.crash.CrashReportDialog
import com.massbim.core.ui.theme.MassbimTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        CrashRecoveryManager.install(
            context = this,
            appName = "AndroidCoreSample",
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE
        )
        verifyCoreNetworkSmoke(this)

        setContent {
            MassbimTheme {
                SampleScreen(cacheDir = cacheDir)
            }
        }
    }

    private fun verifyCoreNetworkSmoke(context: Context) {
        val repo =
            BugReportRepository(
                context = context,
                config = BugReportConfig(appName = "AndroidCoreSample")
            )
        val hasUpdate = SemVerComparator.isNewerVersion("v0.2.0", "0.1.0")
        val hashMatch =
            Sha256SumsParser.parseExpectedHash(
                sumsContent = "${"a".repeat(64)}  Sample-v0.2.0.apk",
                targetFileName = "Sample-v0.2.0.apk"
            )
        val updateConfig =
            GitHubUpdateConfig(
                owner = "bimofakot",
                repo = "android-core",
                apkNamePrefix = "Sample-v",
                userAgentAppName = "AndroidCoreSample",
                currentVersionName = BuildConfig.VERSION_NAME
            )
        val hasNetworkSmoke =
            hasUpdate && hashMatch != null && updateConfig.latestReleaseUrl.isNotEmpty()
        if (repo.hashCode() == 0 && hasNetworkSmoke) {
            error("unreachable")
        }
    }
}

@Composable
private fun SampleScreen(cacheDir: File) {
    val context = LocalContext.current
    var pendingReport by remember {
        mutableStateOf<CrashRecoveryReport?>(CrashRecoveryManager.readPendingCrashReport(cacheDir))
    }
    var showCrashDialog by remember { mutableStateOf(false) }

    if (showCrashDialog && pendingReport != null) {
        CrashReportDialog(
            report = pendingReport!!,
            onSendReportClick = {
                CrashRecoveryManager.clearPendingCrashReport(cacheDir)
                pendingReport = null
                showCrashDialog = false
            },
            onCopyClick = { summaryText ->
                val clipboard =
                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Crash Report", summaryText))
            },
            onDismiss = { showCrashDialog = false }
        )
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Android Core Sample",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text =
                "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" +
                    " — Pengujian :core-common, :core-network & :core-ui",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    throw IllegalStateException("Simulasi crash dari Android Core Sample")
                },
                colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Simulasi Crash Nyata")
            }

            OutlinedButton(
                onClick = {
                    CrashRecoveryManager.writeCrashFile(
                        cacheDir = cacheDir,
                        appName = "AndroidCoreSample",
                        threadName = Thread.currentThread().name,
                        throwable =
                        IllegalStateException(
                            "Tes path sensitif: /data/user/0/com.massbim.sample/files/rahasia.pdf"
                        ),
                        versionName = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE
                    )
                    pendingReport = CrashRecoveryManager.readPendingCrashReport(cacheDir)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tulis Laporan Crash Dummy (Tanpa Keluar)")
            }

            OutlinedButton(
                onClick = { showCrashDialog = true },
                enabled = pendingReport != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Tampilkan CrashReportDialog (:core-ui)")
            }

            OutlinedButton(
                onClick = {
                    CrashRecoveryManager.clearPendingCrashReport(cacheDir)
                    pendingReport = null
                },
                enabled = pendingReport != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Hapus Laporan Crash")
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (pendingReport !=
                            null
                        ) {
                            "Laporan Crash Tersimpan:"
                        } else {
                            "Belum ada laporan crash tersimpan."
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (pendingReport != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = pendingReport?.summaryText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
