package com.massbim.sample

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.massbim.core.common.crash.CrashRecoveryManager

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        CrashRecoveryManager.install(
            context = this,
            appName = "AndroidCoreSample",
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
        )

        setContent {
            MaterialTheme {
                SampleScreen(cacheDir = cacheDir)
            }
        }
    }
}

@Composable
private fun SampleScreen(cacheDir: java.io.File) {
    var reportText by remember {
        mutableStateOf(CrashRecoveryManager.readPendingCrashReport(cacheDir)?.summaryText)
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Android Core Sample",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) — Pengujian :core-common",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    throw RuntimeException("Simulasi crash dari Android Core Sample")
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Simulasi Crash Nyata")
            }

            OutlinedButton(
                onClick = {
                    CrashRecoveryManager.writeCrashFile(
                        cacheDir = cacheDir,
                        appName = "AndroidCoreSample",
                        threadName = Thread.currentThread().name,
                        throwable = IllegalStateException(
                            "Tes path sensitif: /data/user/0/com.massbim.sample/files/rahasia.pdf",
                        ),
                        versionName = BuildConfig.VERSION_NAME,
                        versionCode = BuildConfig.VERSION_CODE,
                    )
                    reportText = CrashRecoveryManager.readPendingCrashReport(cacheDir)?.summaryText
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Tulis Laporan Crash Dummy (Tanpa Keluar)")
            }

            OutlinedButton(
                onClick = {
                    CrashRecoveryManager.clearPendingCrashReport(cacheDir)
                    reportText = null
                },
                enabled = reportText != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Hapus Laporan Crash")
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (reportText != null) "Laporan Crash Tersimpan:" else "Belum ada laporan crash tersimpan.",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (reportText != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = reportText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}
