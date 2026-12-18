package com.abdulraheem.hermesrunner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.abdulraheem.hermesrunner.agent.*
import com.abdulraheem.hermesrunner.runtime.*
import com.abdulraheem.hermesrunner.workspace.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Ink = Color(0xFF080D16)
private val Panel = Color(0xFF111A29)
private val PanelRaised = Color(0xFF172338)
private val Line = Color(0xFF26354B)
private val Mint = Color(0xFF75F0C0)
private val Blue = Color(0xFF75B8FF)
private val Muted = Color(0xFF91A2B9)
private val Danger = Color(0xFFFF8E9A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 22)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 22)
        setContent { HermesTheme { HermesRunnerApp() } }
    }
}

@Composable
private fun HermesTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Mint,
        onPrimary = Ink,
        secondary = Blue,
        background = Ink,
        surface = Panel,
        surfaceVariant = PanelRaised,
        onBackground = Color(0xFFEAF2FF),
        onSurface = Color(0xFFEAF2FF),
        onSurfaceVariant = Muted,
        outline = Line,
        error = Danger
    )
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}

private enum class Destination(val label: String) {
    HOME("Home"), CHAT("Agent"), WORKSPACE("Files"), SYSTEM("System"), SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HermesRunnerApp() {
    val context = LocalContext.current
    val runtime = remember(context) { HermesRuntime(context) }
    val debianBase = remember(context) { File(context.noBackupFilesDir, "debian") }
    val debianRuntime = remember(context) { ProotDebianRuntime(debianBase, File(debianBase, "proot-bundle/bin/proot"), File(debianBase, "rootfs")) }
    val debianTerminal = remember(debianRuntime) { DebianTerminalController(debianRuntime) }
    val workspaceManager = remember(context) { WorkspaceManager(context.filesDir) }
    val workspacePrefs = remember(context) { context.getSharedPreferences("workspace-selection", 0) }
    val taskRepository = remember(context) { TaskRepository(File(context.filesDir, "task-journal.properties")) }
    val conversationRepository = remember(context) { ConversationRepository(File(context.filesDir, "conversation.properties")) }
    val controller = remember(runtime) { HermesAgentController(HermesLauncher(runtime), RuntimeProcessSupervisor()) }
    val scope = rememberCoroutineScope()

    var destination by remember { mutableStateOf(Destination.HOME) }
    var report by remember(context) { mutableStateOf(RuntimeDiagnostics(context).inspect()) }
    var debianStatus by remember(debianRuntime) { mutableStateOf(debianRuntime.inspect()) }
    val terminalOutput = remember { mutableStateListOf<String>() }
    var terminalInput by remember { mutableStateOf("") }
    var terminalRunning by remember { mutableStateOf(false) }
    var debianInstalling by remember { mutableStateOf(false) }
    var debianInstallMessage by remember { mutableStateOf("No signed Debian release configured") }
    var installing by remember { mutableStateOf(false) }
    var installMessage by remember { mutableStateOf("Runtime is not installed") }
    var workspaces by remember { mutableStateOf(workspaceManager.list()) }
    var activeWorkspaceId by remember { mutableStateOf(workspacePrefs.getString("active", null)) }
    var workspaceName by remember { mutableStateOf("") }
    var filePath by remember { mutableStateOf("") }
    var fileDirectory by remember { mutableStateOf("") }
    var fileContent by remember { mutableStateOf("") }
    var fileMessage by remember { mutableStateOf("") }
    var files by remember { mutableStateOf(emptyList<WorkspaceFiles.Entry>()) }
    var tasks by remember { mutableStateOf(taskRepository.load()) }
    val conversation = remember { mutableStateListOf<String>().apply { addAll(conversationRepository.load()) } }
    LaunchedEffect(activeWorkspaceId, fileDirectory) {
        files = activeWorkspaceId?.let { id ->
            workspaceManager.resolve(id)?.let { WorkspaceFiles(it.directory).list(fileDirectory) }
        }.orEmpty()
    }
    var prompt by remember { mutableStateOf("") }
    var agentRunning by remember { mutableStateOf(false) }

    val configured = BuildConfig.RUNTIME_MANIFEST_URL.isNotBlank() &&
        BuildConfig.RUNTIME_SIGNATURE_URL.isNotBlank() &&
        BuildConfig.RUNTIME_PUBLIC_KEY_PEM.isNotBlank()
    val debianConfigured = BuildConfig.DEBIAN_MANIFEST_URL.isNotBlank() &&
        BuildConfig.DEBIAN_SIGNATURE_URL.isNotBlank() &&
        BuildConfig.DEBIAN_PUBLIC_KEY_PEM.isNotBlank()

    DisposableEffect(controller) { onDispose { controller.close() } }
    DisposableEffect(debianTerminal) { onDispose { debianTerminal.close() } }

    LaunchedEffect(configured) {
        if (configured && (!runtime.isInstalled() || runtime.locateHermesCli() == null)) {
            installing = true
            installMessage = "Preparing verified runtime…"
            val result = withContext(Dispatchers.IO) { installConfiguredRuntime(runtime) }
            installMessage = result.message()
            report = RuntimeDiagnostics(context).inspect()
            installing = false
        }
    }

    fun refreshDiagnostics() { report = RuntimeDiagnostics(context).inspect(); debianStatus = debianRuntime.inspect() }
    fun installDebianRuntime() {
        if (!debianConfigured || debianInstalling) return
        debianInstalling = true
        debianInstallMessage = "Downloading and verifying signed PRoot + Debian ARM64 artifacts…"
        scope.launch {
            debianInstallMessage = withContext(Dispatchers.IO) {
                installConfiguredDebianEnvironment(debianBase)
            }
            debianStatus = debianRuntime.inspect()
            debianInstalling = false
        }
    }

    fun installRuntime() {
        if (!configured || installing) return
        installing = true
        installMessage = "Downloading and verifying signed runtime…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { installConfiguredRuntime(runtime) }
            installMessage = result.message()
            refreshDiagnostics()
            installing = false
        }
    }

    Scaffold(
        containerColor = Ink,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("HERMES", fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("ANDROID AGENT ENVIRONMENT", fontSize = 9.sp, color = Muted, letterSpacing = 1.4.sp)
                    }
                },
                navigationIcon = {
                    Box(Modifier.padding(start = 14.dp).size(38.dp).background(PanelRaised, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Hub, null, tint = Mint)
                    }
                },
                actions = {
                    StatusPill(if (report.runtimeInstalled && report.hermesExecutablePresent) "AGENT READY" else "SETUP REQUIRED",
                        if (report.runtimeInstalled && report.hermesExecutablePresent) Mint else Blue)
                    Spacer(Modifier.width(12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
            )
        },
        bottomBar = {
            if (LocalConfiguration.current.screenWidthDp < 600) {
                NavigationBar(containerColor = Panel, contentColor = Color.White) {
                    Destination.values().forEach { item ->
                        val icon = when (item) {
                            Destination.HOME -> Icons.Rounded.SpaceDashboard
                            Destination.CHAT -> Icons.Rounded.SmartToy
                            Destination.WORKSPACE -> Icons.Rounded.Folder
                            Destination.SYSTEM -> Icons.Rounded.MonitorHeart
                            Destination.SETTINGS -> Icons.Rounded.Tune
                        }
                        NavigationBarItem(
                            selected = destination == item,
                            onClick = { destination = item },
                            icon = { Icon(icon, item.label) },
                            label = { Text(item.label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Mint, selectedTextColor = Mint,
                                indicatorColor = Color(0xFF203A3B), unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(0.dp))
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxSize()) {
                if (LocalConfiguration.current.screenWidthDp >= 600) {
                    NavigationRail(containerColor = Panel) {
                        Destination.values().forEach { item ->
                            val icon = when (item) {
                                Destination.HOME -> Icons.Rounded.SpaceDashboard
                                Destination.CHAT -> Icons.Rounded.SmartToy
                                Destination.WORKSPACE -> Icons.Rounded.Folder
                                Destination.SYSTEM -> Icons.Rounded.MonitorHeart
                                Destination.SETTINGS -> Icons.Rounded.Tune
                            }
                            NavigationRailItem(
                                selected = destination == item,
                                onClick = { destination = item },
                                icon = { Icon(icon, item.label) },
                                label = { Text(item.label, fontSize = 10.sp) },
                                alwaysShowLabel = false,
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Mint, selectedTextColor = Mint,
                                    indicatorColor = Color(0xFF203A3B),
                                    unselectedIconColor = Muted, unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.fillMaxWidth().widthIn(max = 1000.dp).fillMaxHeight()) {
            when (destination) {
                Destination.HOME -> DashboardScreen(
                    report = report, installing = installing, installMessage = installMessage,
                    configured = configured, onInstall = ::installRuntime,
                    onNavigate = { destination = it }
                )
                Destination.CHAT -> ChatScreen(
                    ready = report.runtimeInstalled && report.hermesExecutablePresent,
                    conversation = conversation, prompt = prompt, onPrompt = { prompt = it },
                    running = agentRunning,
                    onSend = {
                        val message = prompt.trim()
                        if (message.isNotEmpty() && !agentRunning && report.runtimeInstalled && report.hermesExecutablePresent) {
                            prompt = ""
                            conversation.add("> $message")
                            conversationRepository.save(conversation.toList())
                            agentRunning = true
                            val workspace = activeWorkspaceId?.let { workspaceManager.resolve(it)?.directory }
                            val task = AgentTask(command = message, status = TaskStatus.RUNNING)
                            tasks = (listOf(task) + tasks).take(500)
                            taskRepository.save(tasks)
                            try {
                                controller.send(
                                    prompt = message,
                                    workspace = workspace,
                                    onOutput = { line -> scope.launch {
                                        conversation.add(line)
                                        tasks = tasks.map { if (it.id == task.id) it.copy(output = (it.output + line + "\n").takeLast(32_000)) else it }
                                        taskRepository.save(tasks)
                                    } },
                                    onFinished = { result -> scope.launch {
                                        conversation.add("[process exited: ${result.exitCode}]")
                                        conversationRepository.save(conversation.toList())
                                        tasks = tasks.map { if (it.id == task.id) it.copy(
                                            status = if (result.exitCode == 0) TaskStatus.SUCCEEDED else TaskStatus.FAILED,
                                            exitCode = result.exitCode, output = result.output.takeLast(32_000)
                                        ) else it }
                                        taskRepository.save(tasks)
                                        agentRunning = false
                                    } }
                                )
                            } catch (error: Exception) {
                                conversation.add("[launch blocked] ${error.message ?: error.javaClass.simpleName}")
                                conversationRepository.save(conversation.toList())
                                tasks = tasks.map { if (it.id == task.id) it.copy(status = TaskStatus.FAILED) else it }
                                taskRepository.save(tasks)
                                agentRunning = false
                            }
                        }
                    },
                    onStop = {
                        controller.cancel()
                        conversation.add("[stop requested]")
                        conversationRepository.save(conversation.toList())
                        agentRunning = false
                    }
                )
                Destination.WORKSPACE -> WorkspaceScreen(
                    workspaces = workspaces, activeId = activeWorkspaceId, newName = workspaceName,
                    directory = fileDirectory, onDirectory = { path -> fileDirectory = path; filePath = ""; fileContent = "" },
                    onName = { workspaceName = it },
                    onCreate = {
                        runCatching { workspaceManager.create(workspaceName) }
                            .onSuccess { created ->
                                workspaces = workspaceManager.list()
                                activeWorkspaceId = created.id
                                workspacePrefs.edit().putString("active", created.id).apply()
                                workspaceName = ""
                                filePath = ""
                                fileDirectory = ""
                                fileContent = ""
                                files = WorkspaceFiles(created.directory).list()
                                fileMessage = "Created and selected ${created.name}"
                            }.onFailure { fileMessage = it.message ?: "Workspace creation failed" }
                    },
                    onSelect = { id ->
                        activeWorkspaceId = id
                        workspacePrefs.edit().putString("active", id).apply()
                        filePath = ""
                        fileDirectory = ""
                        fileContent = ""
                        files = workspaceManager.resolve(id)?.let { WorkspaceFiles(it.directory).list() }.orEmpty()
                    },
                    files = files, path = filePath, content = fileContent,
                    onPath = { filePath = it }, onContent = { fileContent = it },
                    message = fileMessage,
                    onRefresh = { files = activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).list(fileDirectory) } }.orEmpty() },
                    onOpen = { name ->
                        runCatching { activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).read(name) } } ?: "" }
                            .onSuccess { filePath = name; fileContent = it; fileMessage = "Opened $name" }
                            .onFailure { fileMessage = it.message ?: "Open failed" }
                    },
                    onSave = {
                        runCatching { activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).write(filePath, fileContent) } } ?: error("Select a workspace first") }
                            .onSuccess { fileMessage = "Saved $filePath"; files = activeWorkspaceId?.let { workspaceManager.resolve(it)?.let { ws -> WorkspaceFiles(ws.directory).list(fileDirectory) } }.orEmpty() }
                            .onFailure { fileMessage = it.message ?: "Save failed" }
                    }
                )
                Destination.SYSTEM -> SystemScreen(
                    report = report,
                    tasks = tasks,
                    debianStatus = debianStatus,
                    debianConfigured = debianConfigured,
                    debianInstalling = debianInstalling,
                    debianInstallMessage = debianInstallMessage,
                    onDebianInstall = ::installDebianRuntime,
                    terminalOutput = terminalOutput,
                    terminalInput = terminalInput,
                    terminalRunning = terminalRunning,
                    onTerminalInput = { terminalInput = it },
                    onTerminalStart = {
                        runCatching {
                            terminalOutput.clear()
                            terminalOutput.add("Starting Debian PRoot shell…")
                            debianTerminal.start(
                                onStarted = { scope.launch { terminalRunning = true; terminalOutput.add("[Debian shell ready]") } },
                                onOutput = { line -> scope.launch { terminalOutput.add(line); while (terminalOutput.size > 500) terminalOutput.removeAt(0) } },
                                onExit = { result -> scope.launch {
                                    terminalRunning = false
                                    terminalOutput.add("[process exited: ${result.exitCode}]")
                                } }
                            )
                        }.onFailure { terminalOutput.add("Launch blocked: ${it.message ?: it.javaClass.simpleName}") }
                    },
                    onTerminalSend = {
                        val line = terminalInput
                        if (line.isNotBlank() && terminalRunning) {
                            runCatching { debianTerminal.sendLine(line); terminalInput = "" }
                                .onFailure { terminalOutput.add("Input error: ${it.message}") }
                        }
                    },
                    onTerminalStop = { debianTerminal.stop(); terminalRunning = false; terminalOutput.add("[stop requested]") },
                    onRefresh = ::refreshDiagnostics,
                    onClearTasks = {
                    tasks = emptyList(); taskRepository.save(tasks)
                }
                )
                Destination.SETTINGS -> SettingsScreen(report, configured, installMessage, installing, ::installRuntime)
                    }
                }
            }
        }
    }
}

private fun RuntimeInstallCoordinator.Result.message(): String = when (this) {
    is RuntimeInstallCoordinator.Result.Installed -> "Installed ${version} • upstream ${upstreamCommit}"
    is RuntimeInstallCoordinator.Result.Blocked -> "Installation blocked: ${reason}"
}

@Composable
private fun DashboardScreen(
    report: RuntimeDiagnosticsReport,
    installing: Boolean,
    installMessage: String,
    configured: Boolean,
    onInstall: () -> Unit,
    onNavigate: (Destination) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CONTROL CENTER", color = Mint, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Text("Your agent workspace.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("A private Android host for Hermes Agent.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.size(58.dp).background(Color(0xFF183B3B), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Mint, modifier = Modifier.size(30.dp))
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("HERMES CORE", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                        Text(if (report.runtimeInstalled && report.hermesExecutablePresent) "Runtime detected" else "Runtime not provisioned",
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(if (report.runtimeInstalled && report.hermesExecutablePresent) "ONLINE" else "LOCKED",
                        if (report.runtimeInstalled && report.hermesExecutablePresent) Mint else Blue)
                }
                Text(installMessage, color = Muted, style = MaterialTheme.typography.bodySmall)
                if (installing) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint, trackColor = PanelRaised)
                Button(onClick = onInstall, enabled = configured && !installing, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink),
                    shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Download, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (report.runtimeInstalled) "UPDATE RUNTIME" else "INSTALL VERIFIED RUNTIME", fontWeight = FontWeight.Bold)
                }
                if (!configured) Text("Installer is safely locked: this build has no signed production manifest and trusted public key.",
                    color = Color(0xFFFFC477), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("LIVE DEVICE", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("ANDROID", "API ${report.sdkInt}", Icons.Rounded.PhoneAndroid, Modifier.weight(1f))
            MetricCard("ARCHITECTURE", report.supportedAbis.firstOrNull() ?: "Unknown", Icons.Rounded.Memory, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("FREE STORAGE", formatBytes(report.freeBytes), Icons.Rounded.Storage, Modifier.weight(1f))
            MetricCard("HERMES CLI", if (report.hermesExecutablePresent) "DETECTED" else "MISSING", Icons.Rounded.Terminal, Modifier.weight(1f))
        }
        Text("QUICK ACCESS", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        QuickAction("Talk to Hermes", "Start an agent conversation", Icons.Rounded.Forum) { onNavigate(Destination.CHAT) }
        QuickAction("Workspace files", "Browse your private project files", Icons.Rounded.FolderOpen) { onNavigate(Destination.WORKSPACE) }
        QuickAction("System diagnostics", "Runtime checks and task history", Icons.Rounded.MonitorHeart) { onNavigate(Destination.SYSTEM) }
        Text("RUNTIME REALITY CHECK", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Android/Bionic runtime track", fontWeight = FontWeight.SemiBold)
                Text("This repository currently targets a signed Android-compatible runtime bundle. Debian + PRoot integration is under validation and requires verified ARM64 runtime artifacts before it can be launched.",
                    color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChatScreen(
    ready: Boolean, conversation: List<String>, prompt: String, onPrompt: (String) -> Unit,
    running: Boolean, onSend: () -> Unit, onStop: () -> Unit
) {
    val visibleConversation = conversation.takeLast(150)
    val listState = rememberLazyListState()
    LaunchedEffect(visibleConversation.size, visibleConversation.lastOrNull()) {
        if (visibleConversation.isNotEmpty()) listState.animateScrollToItem(visibleConversation.lastIndex)
    }
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("AGENT CONSOLE", color = Mint, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
            Text("Conversation", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(if (ready) "Hermes CLI detected. Device execution still requires runtime validation." else "Chat is locked until a verified runtime and Hermes CLI are installed.",
                color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Surface(Modifier.weight(1f).fillMaxWidth(), color = Panel, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            if (conversation.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.SmartToy, null, tint = Mint, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Ready when you are", fontWeight = FontWeight.SemiBold)
                    Text("Your Hermes conversation will appear here.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(visibleConversation) { line ->
                        val userLine = line.startsWith("> ")
                        Surface(color = if (userLine) Color(0xFF193A38) else PanelRaised,
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(line, Modifier.padding(11.dp), color = if (userLine) Mint else Color(0xFFD8E3F2),
                                fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        OutlinedTextField(value = prompt, onValueChange = onPrompt, modifier = Modifier.fillMaxWidth(),
            enabled = ready && !running, placeholder = { Text("Message Hermes…") }, maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (ready && !running && prompt.isNotBlank()) onSend() }),
            shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Mint, unfocusedBorderColor = Line, focusedTextColor = Color.White,
                unfocusedTextColor = Color.White, focusedContainerColor = Panel, unfocusedContainerColor = Panel
            ))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onSend, enabled = ready && !running && prompt.isNotBlank(), modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                Icon(Icons.Rounded.Send, null); Spacer(Modifier.width(8.dp)); Text("SEND MESSAGE")
            }
            if (running) OutlinedButton(onClick = onStop, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Stop, null); Text("STOP")
            }
        }
    }
}

@Composable
private fun WorkspaceScreen(
    workspaces: List<WorkspaceManager.Workspace>, activeId: String?, newName: String, onName: (String) -> Unit,
    onCreate: () -> Unit, onSelect: (String) -> Unit, directory: String, onDirectory: (String) -> Unit,
    files: List<WorkspaceFiles.Entry>,
    path: String, content: String, onPath: (String) -> Unit, onContent: (String) -> Unit,
    message: String, onRefresh: () -> Unit, onOpen: (String) -> Unit, onSave: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("WORKSPACE", color = Mint, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
        Text("Your project space", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = newName, onValueChange = onName, modifier = Modifier.fillMaxWidth(),
                    label = { Text("New workspace name") }, singleLine = true)
                Button(onClick = onCreate, enabled = newName.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Text("CREATE WORKSPACE") }
                workspaces.forEach { workspace ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(workspace.name, fontWeight = FontWeight.SemiBold)
                            Text(workspace.id.take(10), color = Muted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { onSelect(workspace.id) }) {
                            Text(if (activeId == workspace.id) "ACTIVE" else "SELECT",
                                color = if (activeId == workspace.id) Mint else Blue)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FILES", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                Text("/" + directory, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
            TextButton(onClick = { onDirectory(directory.substringBeforeLast('/', "")) }, enabled = activeId != null && directory.isNotBlank()) {
                Icon(Icons.Rounded.ArrowUpward, null); Text("UP")
            }
            TextButton(onClick = onRefresh, enabled = activeId != null) { Icon(Icons.Rounded.Refresh, null); Text("REFRESH") }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (files.isEmpty()) Text(
                    if (activeId == null) "Create or select a workspace to browse files."
                    else "This folder is empty. Enter a relative file path below to create a file.",
                    color = Muted, style = MaterialTheme.typography.bodySmall
                )
                files.forEach { entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (entry.directory) Icons.Rounded.Folder else Icons.Rounded.Description, null, tint = Blue)
                        Text(entry.name + if (entry.directory) "/" else "", Modifier.weight(1f).padding(start = 8.dp),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        TextButton(onClick = {
                            val relative = listOf(directory, entry.name).filter { it.isNotBlank() }.joinToString("/")
                            if (entry.directory) onDirectory(relative) else onOpen(relative)
                        }) { Text(if (entry.directory) "OPEN" else "EDIT") }
                    }
                }
            }
        }
        OutlinedTextField(value = path, onValueChange = onPath, modifier = Modifier.fillMaxWidth(), label = { Text("Relative file path") })
        OutlinedTextField(value = content, onValueChange = onContent, modifier = Modifier.fillMaxWidth(), label = { Text("Text content") }, minLines = 5)
        Button(onClick = onSave, enabled = activeId != null && path.isNotBlank(), modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) { Icon(Icons.Rounded.Save, null); Text("SAVE FILE") }
        if (message.isNotBlank()) Text(message, color = Mint, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SystemScreen(
    report: RuntimeDiagnosticsReport,
    tasks: List<AgentTask>,
    debianStatus: ProotDebianRuntime.Status,
    debianConfigured: Boolean,
    debianInstalling: Boolean,
    debianInstallMessage: String,
    onDebianInstall: () -> Unit,
    terminalOutput: List<String>,
    terminalInput: String,
    terminalRunning: Boolean,
    onTerminalInput: (String) -> Unit,
    onTerminalStart: () -> Unit,
    onTerminalSend: () -> Unit,
    onTerminalStop: () -> Unit,
    onRefresh: () -> Unit,
    onClearTasks: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("SYSTEM HEALTH", color = Mint, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
        Text("Diagnostics", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Device and runtime checks", Modifier.weight(1f), color = Muted, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, null); Text("REFRESH") }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DiagnosticRow("Android API", report.sdkInt.toString(), true)
                DiagnosticRow("Supported ABI", report.supportedAbis.joinToString().ifBlank { "Unknown" }, report.supportedAbis.isNotEmpty())
                DiagnosticRow("Free app storage", formatBytes(report.freeBytes), report.freeBytes > 0)
                DiagnosticRow("Runtime installed", if (report.runtimeInstalled) "Yes" else "No", report.runtimeInstalled)
                DiagnosticRow("Python executable", if (report.pythonExecutablePresent) "Detected" else "Missing", report.pythonExecutablePresent)
                DiagnosticRow("Hermes CLI", if (report.hermesExecutablePresent) "Detected" else "Missing", report.hermesExecutablePresent)
                report.checks.forEach { DiagnosticRow(it.name, if (it.passed) "Ready" else "Missing", it.passed) }
            }
        }

        Text("DEBIAN / PROOT", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Debian ARM64 userspace", fontWeight = FontWeight.Bold)
                        Text(debianStatus.detail, color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill(if (debianStatus.ready) "READY" else "LOCKED", if (debianStatus.ready) Mint else Blue)
                }
                DiagnosticRow("PRoot executable", if (debianStatus.prootAvailable) "Detected" else "Missing", debianStatus.prootAvailable)
                DiagnosticRow("Root filesystem", if (debianStatus.rootfsAvailable) "Detected" else "Missing", debianStatus.rootfsAvailable)
                DiagnosticRow("Debian release", if (debianStatus.debianReleaseAvailable) "Verified" else "Missing", debianStatus.debianReleaseAvailable)
                DiagnosticRow("Private home", if (debianStatus.homeWritable) "Writable" else "Unavailable", debianStatus.homeWritable)
                Text(debianInstallMessage, color = Muted, style = MaterialTheme.typography.bodySmall)
                if (debianInstalling) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Mint, trackColor = PanelRaised)
                Button(
                    onClick = onDebianInstall,
                    enabled = debianConfigured && !debianInstalling,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)
                ) { Text(if (debianStatus.ready) "REINSTALL DEBIAN ENVIRONMENT" else "INSTALL DEBIAN + PROOT") }
                if (!debianConfigured) Text("Provisioning is locked until a signed Debian manifest, detached signature and trusted public key are configured in the build.",
                    color = Color(0xFFFFC477), style = MaterialTheme.typography.bodySmall)
                Text("The terminal is enabled only after a verified ARM64 PRoot executable and Debian rootfs are installed. PRoot emulates root inside the guest; it does not grant Android root access.",
                    color = Muted, style = MaterialTheme.typography.bodySmall)
            }
        }

        Text("INTERACTIVE TERMINAL", color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        Surface(color = Color(0xFF070B12), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("debian@hermes:~", Modifier.weight(1f), color = Mint, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    TextButton(
                        onClick = { clipboardManager.setText(AnnotatedString(terminalOutput.joinToString("\n"))) },
                        enabled = terminalOutput.isNotEmpty()
                    ) { Icon(Icons.Rounded.CopyAll, contentDescription = "Copy terminal output"); Text("COPY") }
                    StatusPill(if (terminalRunning) "RUNNING" else "STOPPED", if (terminalRunning) Mint else Muted)
                }
                Column(
                    Modifier.fillMaxWidth().height(220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (terminalOutput.isEmpty()) {
                        Text("Terminal output will appear here.", color = Muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    } else {
                        terminalOutput.takeLast(150).forEach { line ->
                            Text(line, color = Color(0xFFD7E2F0), fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = terminalInput,
                        onValueChange = onTerminalInput,
                        modifier = Modifier.weight(1f),
                        enabled = terminalRunning,
                        singleLine = true,
                        placeholder = { Text("Enter Debian command") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Mint,
                            unfocusedBorderColor = Line,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    IconButton(onClick = onTerminalSend, enabled = terminalRunning && terminalInput.isNotBlank()) {
                        Icon(Icons.Rounded.Send, "Send command", tint = Mint)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onTerminalStart,
                        enabled = debianStatus.ready && !terminalRunning,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)
                    ) { Text("START SHELL") }
                    OutlinedButton(
                        onClick = onTerminalStop,
                        enabled = terminalRunning,
                        modifier = Modifier.weight(1f)
                    ) { Text("STOP") }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TASK HISTORY", Modifier.weight(1f), color = Muted, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onClearTasks, enabled = tasks.isNotEmpty()) { Text("CLEAR") }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (tasks.isEmpty()) Text("No saved tasks yet.", color = Muted, style = MaterialTheme.typography.bodySmall)
                tasks.take(20).forEach { task ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(task.command, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        Text(task.status.name + (task.exitCode?.let { " • exit $it" } ?: ""), color = Muted, fontSize = 10.sp)
                        if (task.output.isNotBlank()) Text(task.output.takeLast(240), color = Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    HorizontalDivider(color = Line)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(report: RuntimeDiagnosticsReport, configured: Boolean, message: String, installing: Boolean, onInstall: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("PREFERENCES", color = Mint, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Runtime provisioning", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(message, color = Muted, style = MaterialTheme.typography.bodySmall)
                Button(onClick = onInstall, enabled = configured && !installing, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text(if (report.runtimeInstalled) "UPDATE RUNTIME" else "INSTALL RUNTIME")
                }
                if (!configured) Text("Disabled until a signed manifest URL, signature URL and trusted public key are configured.",
                    color = Color(0xFFFFC477), style = MaterialTheme.typography.bodySmall)
            }
        }
        SettingsRow(Icons.Rounded.Security, "Security", "App-private storage • Keystore-backed secret vault")
        SettingsRow(Icons.Rounded.Storage, "Data", "Workspaces, conversations and task history stay in app storage")
        SettingsRow(Icons.Rounded.Code, "Runtime target", "ARM64 Android/Bionic bundle")
        SettingsRow(Icons.Rounded.Terminal, "Debian + PRoot", "Under validation • requires verified ARM64 artifacts")
        SettingsRow(Icons.Rounded.Info, "Build", "HERMES-RUNNER • development channel")
    }
}

@Composable
private fun MetricCard(title: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Surface(modifier, color = Panel, shape = RoundedCornerShape(17.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(icon, null, tint = Mint, modifier = Modifier.size(19.dp))
            Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickAction(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Panel, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(PanelRaised, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Mint)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Muted)
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.13f), shape = RoundedCornerShape(50), border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f))) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String, ready: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(if (ready) Mint else Danger, CircleShape))
        Text(label, Modifier.weight(1f).padding(start = 10.dp), color = Muted, fontSize = 12.sp)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Surface(color = Panel, shape = RoundedCornerShape(15.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Mint)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1) "%.2f GB".format(gb) else "%.0f MB".format(bytes / (1024.0 * 1024.0))
}

private fun installConfiguredDebianEnvironment(appData: File): String = runCatching {
    val provisioner = DebianEnvironmentProvisioner(
        SignedDebianEnvironmentManifestClient(
            DebianEnvironmentManifestVerifier(BuildConfig.DEBIAN_PUBLIC_KEY_PEM)
        ),
        appData,
        android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    )
    val result = provisioner.install(BuildConfig.DEBIAN_MANIFEST_URL, BuildConfig.DEBIAN_SIGNATURE_URL)
    "Installed Debian ${result.version} • ${formatBytes(result.rootfsExpandedBytes)} expanded"
}.getOrElse { error ->
    "Installation blocked: ${error.message ?: error.javaClass.simpleName}"
}

private fun installConfiguredRuntime(runtime: HermesRuntime): RuntimeInstallCoordinator.Result {
    val coordinator = RuntimeInstallCoordinator(
        SignedRuntimeManifestClient(RuntimeManifestVerifier(BuildConfig.RUNTIME_PUBLIC_KEY_PEM)),
        RuntimeDistributionInstaller(
            RuntimePayloadInstaller(runtime.root),
            android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        )
    )
    return coordinator.install(BuildConfig.RUNTIME_MANIFEST_URL, BuildConfig.RUNTIME_SIGNATURE_URL)
}
