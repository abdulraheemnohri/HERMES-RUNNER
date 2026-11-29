package com.abdulraheem.hermesrunner

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.abdulraheem.hermesrunner.agent.AgentTask
import com.abdulraheem.hermesrunner.agent.TaskRepository
import com.abdulraheem.hermesrunner.agent.TaskStatus
import com.abdulraheem.hermesrunner.agent.ConversationRepository
import com.abdulraheem.hermesrunner.workspace.WorkspaceFiles
import com.abdulraheem.hermesrunner.agent.CapabilityRegistry
import com.abdulraheem.hermesrunner.agent.HermesAgentController
import com.abdulraheem.hermesrunner.runtime.*
import kotlinx.coroutines.Dispatchers
import com.abdulraheem.hermesrunner.workspace.WorkspaceManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val runtime = remember(context) { HermesRuntime(context) }
    var report by remember(context) { mutableStateOf(RuntimeDiagnostics(context).inspect()) }
    val capabilities = remember { CapabilityRegistry().all() }
    val workspaceManager = remember(context) { WorkspaceManager(context.filesDir) }
    val workspacePrefs = remember(context) { context.getSharedPreferences("workspace-selection", 0) }
    var workspaces by remember { mutableStateOf(workspaceManager.list()) }
    var activeWorkspaceId by remember { mutableStateOf(workspacePrefs.getString("active", null)) }
    var newWorkspaceName by remember { mutableStateOf("") }
    var workspaceMessage by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val agentController = remember(runtime) {
        HermesAgentController(HermesLauncher(runtime), RuntimeProcessSupervisor())
    }
    val taskRepository = remember(context) { TaskRepository(java.io.File(context.filesDir, "task-journal.properties")) }
    var tasks by remember { mutableStateOf(taskRepository.load()) }
    val conversationRepository = remember(context) { ConversationRepository(java.io.File(context.filesDir, "conversation.properties")) }
    val conversation = remember { mutableStateListOf<String>().apply { addAll(conversationRepository.load()) } }
    var workspaceFilePath by remember { mutableStateOf("") }
    var workspaceFileContent by remember { mutableStateOf("") }
    var workspaceFileMessage by remember { mutableStateOf("") }
    var workspaceFiles by remember { mutableStateOf(emptyList<WorkspaceFiles.Entry>()) }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri != null) runCatching { val text=context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: error("Cannot read selected document"); activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).write(workspaceFilePath.ifBlank { "imported.txt" }, text) } }; workspaceFileContent=text; workspaceFileMessage="Imported text document" }.onFailure { workspaceFileMessage=it.message ?: "Import failed" }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if(uri != null) runCatching { val text=activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).read(workspaceFilePath) } } ?: error("No selected workspace"); context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(text) } ?: error("Cannot write destination"); workspaceFileMessage="Exported text document" }.onFailure { workspaceFileMessage=it.message ?: "Export failed" }
    }
    var prompt by remember { mutableStateOf("") }
    var agentRunning by remember { mutableStateOf(false) }
    DisposableEffect(agentController) {
        onDispose { agentController.close() }
    }
    var installing by remember { mutableStateOf(false) }
    var installMessage by remember { mutableStateOf("No verified Android runtime is installed.") }
    val configured = BuildConfig.RUNTIME_MANIFEST_URL.isNotBlank() &&
        BuildConfig.RUNTIME_SIGNATURE_URL.isNotBlank() &&
        BuildConfig.RUNTIME_PUBLIC_KEY_PEM.isNotBlank()

    LaunchedEffect(configured) {
        if (configured && (!runtime.isInstalled() || runtime.locateHermesCli() == null)) {
            installing = true
            installMessage = "First launch: preparing the signed Android runtime…"
            val outcome = withContext(Dispatchers.IO) { installConfiguredRuntime(runtime) }
            installMessage = when (outcome) {
                is RuntimeInstallCoordinator.Result.Installed ->
                    "Installed version " + outcome.version + " • upstream " + outcome.upstreamCommit
                is RuntimeInstallCoordinator.Result.Blocked ->
                    "Installation blocked: " + outcome.reason
            }
            report = RuntimeDiagnostics(context).inspect()
            installing = false
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("HERMES-RUNNER") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Embedded Agent Environment", style = MaterialTheme.typography.headlineSmall)
            Text("Native Android host for the original NousResearch Hermes Agent.")
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("First-launch runtime installer", style = MaterialTheme.typography.titleMedium)
                    Text(installMessage)
                    if (installing) CircularProgressIndicator()
                    Button(enabled = configured && !installing, onClick = {
                        installing = true
                        installMessage = "Downloading and verifying the signed Android runtime…"
                        scope.launch {
                            val outcome = withContext(Dispatchers.IO) { installConfiguredRuntime(runtime) }
                            installMessage = when (outcome) {
                                is RuntimeInstallCoordinator.Result.Installed ->
                                    "Installed version " + outcome.version + " • upstream " + outcome.upstreamCommit
                                is RuntimeInstallCoordinator.Result.Blocked ->
                                    "Installation blocked: " + outcome.reason
                            }
                            report = RuntimeDiagnostics(context).inspect()
                            installing = false
                        }
                    }) { Text(if (runtime.isInstalled()) "Update runtime" else "Install runtime") }
                    if (!configured) {
                        Text(
                            "Installer disabled: this build has no production manifest URL, signature URL, or trusted public key. No placeholder runtime will be downloaded.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Workspaces", style = MaterialTheme.typography.titleMedium)
                    Text("Projects are stored inside the app-private sandbox.")
                    OutlinedTextField(value = newWorkspaceName, onValueChange = { newWorkspaceName = it },
                        label = { Text("New workspace name") }, modifier = Modifier.fillMaxWidth())
                    Button(enabled = newWorkspaceName.isNotBlank(), onClick = {
                        runCatching { workspaceManager.create(newWorkspaceName) }
                            .onSuccess { created ->
                                workspaces = workspaceManager.list()
                                activeWorkspaceId = created.id
                                workspacePrefs.edit().putString("active", created.id).apply()
                                newWorkspaceName = ""
                                workspaceMessage = "Created and selected: " + created.name
                            }.onFailure { workspaceMessage = it.message ?: "Creation failed" }
                    }) { Text("Create workspace") }
                    workspaces.forEach { workspace ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(workspace.name)
                                Text(workspace.id.take(8), style = MaterialTheme.typography.labelSmall)
                            }
                            Button(onClick = {
                                activeWorkspaceId = workspace.id
                                workspacePrefs.edit().putString("active", workspace.id).apply()
                                workspaceMessage = "Selected: " + workspace.name
                            }) { Text(if (activeWorkspaceId == workspace.id) "Active" else "Select") }
                        }
                    }
                    if (workspaceMessage.isNotBlank()) Text(workspaceMessage)
                    Text("Selection persists across app restarts. Chat execution is not yet redirected into this workspace.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Task history", style = MaterialTheme.typography.titleMedium)
                    if (tasks.isEmpty()) Text("No saved tasks yet.", style = MaterialTheme.typography.bodySmall)
                    tasks.take(12).forEach { task ->
                        Text(task.command.take(120), style = MaterialTheme.typography.bodyMedium)
                        Text(task.status.name + (task.exitCode?.let { " • exit $it" } ?: ""), style = MaterialTheme.typography.labelSmall)
                        if (task.output.isNotBlank()) Text(task.output.takeLast(500), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                    OutlinedButton(onClick = { tasks = emptyList(); taskRepository.save(tasks) }, enabled = tasks.isNotEmpty()) { Text("Clear history") }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Workspace file manager", style = MaterialTheme.typography.titleMedium)
                    Text("Text files • confined to selected app-private workspace")
                    Button(enabled = activeWorkspaceId != null, onClick = {
                        workspaceFiles = activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).list() } }.orEmpty()
                    }) { Text("Refresh") }
                    workspaceFiles.forEach { entry ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.name + if(entry.directory) "/" else " • " + entry.size, Modifier.weight(1f))
                            if(!entry.directory) TextButton(onClick = {
                                runCatching { activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).read(entry.name) } } ?: "" }
                                    .onSuccess { workspaceFilePath=entry.name; workspaceFileContent=it; workspaceFileMessage="Opened" }
                                    .onFailure { workspaceFileMessage=it.message ?: "Open failed" }
                            }) { Text("Open") }
                        }
                    }
                    OutlinedTextField(value=workspaceFilePath,onValueChange={workspaceFilePath=it},label={Text("Relative path")},modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(value=workspaceFileContent,onValueChange={workspaceFileContent=it},label={Text("File content")},modifier=Modifier.fillMaxWidth(),minLines=4)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {\n                        OutlinedButton(onClick = { importPicker.launch(arrayOf("text/*")) }) { Text("Import text") }\n                        OutlinedButton(enabled = workspaceFilePath.isNotBlank(), onClick = { exportPicker.launch(workspaceFilePath.substringAfterLast("/")) }) { Text("Export text") }\n                    }\n                    Button(enabled=activeWorkspaceId!=null&&workspaceFilePath.isNotBlank(),onClick={
                        runCatching { activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).write(workspaceFilePath,workspaceFileContent) } } }
                            .onSuccess { workspaceFileMessage="Saved"; workspaceFiles=activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).list() } }.orEmpty() }
                            .onFailure { workspaceFileMessage=it.message ?: "Save failed" }
                    }) { Text("Save file") }
                    OutlinedButton(enabled=activeWorkspaceId!=null&&workspaceFilePath.isNotBlank(),onClick={
                        runCatching { activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).delete(workspaceFilePath) } } }
                            .onSuccess { workspaceFileMessage="Deleted";workspaceFileContent="";workspaceFiles=activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).list() } }.orEmpty() }
                            .onFailure { workspaceFileMessage=it.message ?: "Delete failed" }
                    }) { Text("Delete file") }
                    if(workspaceFileMessage.isNotBlank()) Text(workspaceFileMessage)
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Agent capabilities", style = MaterialTheme.typography.titleMedium)
                    capabilities.forEach { capability ->
                        Text(capability.title, style = MaterialTheme.typography.bodyMedium)
                        Text(capability.state.name + " — " + capability.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hermes Agent chat", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (report.runtimeInstalled && report.hermesExecutablePresent)
                            "Hermes CLI file detected. Android linker/runtime compatibility is still subject to device validation."
                        else "Chat is locked until the signed runtime and Hermes CLI are installed.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (conversation.isEmpty()) {
                        Text("Agent output will appear here.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = 280.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            conversation.takeLast(100).forEach { line ->
                                Text(line, fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !agentRunning,
                        label = { Text("Message Hermes") },
                        placeholder = { Text("Ask the original Hermes Agent…") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = report.runtimeInstalled && report.hermesExecutablePresent &&
                                !agentRunning && prompt.isNotBlank(),
                            onClick = {
                                val message = prompt.trim()
                                prompt = ""
                                conversation.add("> " + message)\n                                conversationRepository.save(conversation.toList())
                                agentRunning = true
                                try {
                                    val workspace = activeWorkspaceId?.let { workspaceManager.resolve(it)?.directory }
                                val task = AgentTask(command = message, status = TaskStatus.RUNNING)
                                tasks = (listOf(task) + tasks).take(500)
                                taskRepository.save(tasks)
                                agentController.send(
                                        prompt = message,
                                        workspace = workspace,
                                        onOutput = { line ->
                                            scope.launch {
                                                conversation.add(line)
                                                tasks = tasks.map { if (it.id == task.id) it.copy(output = (it.output + line + "\\n").takeLast(32_000)) else it }
                                                taskRepository.save(tasks)
                                            }
                                        },
                                        onFinished = { result ->
                                            scope.launch {
                                                conversation.add("[exit " + result.exitCode + "]")\n                                                conversationRepository.save(conversation.toList())
                                                tasks = tasks.map { if (it.id == task.id) it.copy(status = if (result.exitCode == 0) TaskStatus.SUCCEEDED else TaskStatus.FAILED, exitCode = result.exitCode, output = result.output.takeLast(32_000)) else it }
                                                taskRepository.save(tasks)
                                                agentRunning = false
                                            }
                                        }
                                    )
                                } catch (error: Exception) {
                                    tasks = tasks.map { if (it.status == TaskStatus.RUNNING && it.command == message) it.copy(status = TaskStatus.FAILED) else it }
                                    taskRepository.save(tasks)
                                    conversation.add("[launch blocked] " +
                                        (error.message ?: error.javaClass.simpleName))
                                    agentRunning = false
                                }
                            }
                        ) { Text("Send") }
                        if (agentRunning) {
                            OutlinedButton(onClick = {
                                agentController.cancel()
                                conversation.add("[stop requested]")\n                                conversationRepository.save(conversation.toList())
                                agentRunning = false
                            }) { Text("Stop") }
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Execution status", style = MaterialTheme.typography.titleMedium)
                    StatusLine("Python", if (report.pythonExecutablePresent) "Detected" else "Not installed")
                    StatusLine("Hermes CLI", if (report.hermesExecutablePresent) "Detected" else "Not integrated")
                    Text("A signed archive must still pass ELF linker, native dependency, Python import and real Hermes CLI tests on physical ARM64 hardware.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Development build • real agent execution not yet verified",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text(value)
    }
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) "%.2f GB".format(gb) else "%.0f MB".format(bytes / (1024.0 * 1024.0))
}


private fun installConfiguredRuntime(runtime: HermesRuntime): RuntimeInstallCoordinator.Result {
    val coordinator = RuntimeInstallCoordinator(
        SignedRuntimeManifestClient(
            RuntimeManifestVerifier(BuildConfig.RUNTIME_PUBLIC_KEY_PEM)
        ),
        RuntimeDistributionInstaller(
            RuntimePayloadInstaller(runtime.root),
            android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        )
    )
    return coordinator.install(
        BuildConfig.RUNTIME_MANIFEST_URL,
        BuildConfig.RUNTIME_SIGNATURE_URL
    )
}
