package com.abdulraheem.hermesrunner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.abdulraheem.hermesrunner.agent.CapabilityRegistry
import com.abdulraheem.hermesrunner.runtime.RuntimeDiagnostics

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { RunnerHome() } } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RunnerHome() {
    val context = LocalContext.current
    val report = remember(context) { RuntimeDiagnostics(context).inspect() }
    val capabilities = remember { CapabilityRegistry().all() }

    Scaffold(topBar = { TopAppBar(title = { Text("HERMES-RUNNER") }) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Embedded Agent Environment", style = MaterialTheme.typography.headlineSmall)
            Text("Native Android host for NousResearch Hermes Agent. This development build does not bundle CPython or the Hermes package.",
                style = MaterialTheme.typography.bodyMedium)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Device diagnostics", style = MaterialTheme.typography.titleMedium)
                    StatusLine("Android API", report.sdkInt.toString())
                    StatusLine("Supported ABI", report.supportedAbis.joinToString())
                    StatusLine("Free app storage", formatBytes(report.freeBytes))
                    report.checks.forEach { check ->
                        StatusLine(check.name, if (check.passed) "Ready" else "Missing")
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Agent capabilities", style = MaterialTheme.typography.titleMedium)
                    capabilities.forEach { capability ->
                        Text(capability.title, style = MaterialTheme.typography.bodyMedium)
                        Text("${capability.state.name} — ${capability.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Runtime readiness", style = MaterialTheme.typography.titleMedium)
                    StatusLine("Python", if (report.pythonExecutablePresent) "Detected" else "Not installed")
                    StatusLine("Hermes CLI", if (report.hermesExecutablePresent) "Detected" else "Not integrated")
                    Text("Actual agent launch is disabled until a redistributable Android/Bionic Python runtime and upstream Hermes dependencies pass physical ARM64 device tests.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Development build • Hermes execution not yet verified",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) "%.2f GB".format(gb) else "%.0f MB".format(bytes / (1024.0 * 1024.0))
}
