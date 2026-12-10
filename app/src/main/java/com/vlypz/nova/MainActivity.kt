package com.vlypz.nova

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject
import kotlinx.coroutines.launch

private val NovaBg = Color(0xFF080B13)
private val NovaPanel = Color(0xFF121827)
private val NovaAccent = Color(0xFF8B7CFF)
private val NovaMint = Color(0xFF64E6C2)
private val NovaMuted = Color(0xFF9AA5BA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovaTheme { NovaApp() } }
    }
}

@Composable
private fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NovaAccent,
            secondary = NovaMint,
            background = NovaBg,
            surface = NovaPanel,
            onPrimary = Color.White,
            onBackground = Color(0xFFF5F6FA),
            onSurface = Color(0xFFF5F6FA)
        ),
        content = content
    )
}

private enum class NovaTab(val title: String) {
    HOME("Home"), AGENT("Agent"), CONNECTORS("Connectors"), SETTINGS("Settings")
}

private data class ChatLine(val fromUser: Boolean, val text: String)

@Composable
private fun NovaApp() {
    val context = LocalContext.current
    val prefs = remember { NovaPreferences(context) }
    var selectedTab by remember { mutableStateOf(NovaTab.HOME) }
    val chat = remember {
        mutableStateListOf(
            ChatLine(false, "Halo! Aku NOVA. Aku bisa membuka aplikasi di HP, terhubung ke Windows agent, dan memakai model AI yang kamu konfigurasi.")
        )
    }
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Siap digunakan") }
    val scope = rememberCoroutineScope()

    fun submitPrompt() {
        val text = prompt.trim()
        if (text.isEmpty() || busy) return
        chat.add(ChatLine(true, text))
        prompt = ""
        busy = true
        scope.launch {
            val localResult = DeviceActions.execute(context, text)
            val answer = if (localResult != null) {
                localResult
            } else if (text.lowercase().startsWith("pc ")) {
                val remoteCommand = text.drop(3).trim()
                try {
                    when {
                        remoteCommand.equals("unity mcp connect", ignoreCase = true) ->
                            AgentApi.unityMcpConnect(prefs.agentUrl, prefs.agentToken)
                        remoteCommand.equals("unity mcp tools", ignoreCase = true) ->
                            AgentApi.unityMcpTools(prefs.agentUrl, prefs.agentToken)
                        remoteCommand.equals("unity mcp disconnect", ignoreCase = true) ->
                            AgentApi.unityMcpDisconnect(prefs.agentUrl, prefs.agentToken)
                        remoteCommand.startsWith("unity mcp call ", ignoreCase = true) -> {
                            val parts = remoteCommand.substringAfter("unity mcp call ").trim().split(" ", limit = 2)
                            require(parts.isNotEmpty() && parts[0].isNotBlank()) { "Nama tool MCP wajib diisi." }
                            val args = if (parts.size > 1) JSONObject(parts[1]) else JSONObject()
                            AgentApi.unityMcpCall(prefs.agentUrl, prefs.agentToken, parts[0], args)
                        }
                        remoteCommand.equals("unity status", ignoreCase = true) ->
                            AgentApi.unityEditors(prefs.agentUrl, prefs.agentToken)
                        remoteCommand.startsWith("buka ", ignoreCase = true) ->
                            AgentApi.launchApp(
                                prefs.agentUrl,
                                prefs.agentToken,
                                remoteCommand.substringAfter("buka ").trim().lowercase()
                            )
                        else ->
                            "Perintah PC: pc buka chrome, pc buka blender, pc buka code, pc unity status, pc unity mcp connect, pc unity mcp tools, pc unity mcp call NAMA_TOOL {"arg":"value"}, atau pc unity mcp disconnect. Perintah mcp call menjalankan tool yang kamu sebutkan secara eksplisit."
                    }
                } catch (e: Exception) {
                    "Koneksi PC gagal: " + (e.message ?: "periksa alamat agent, token, dan jaringan.")
                }
            } else if (prefs.modelUrl.isNotBlank() && prefs.modelName.isNotBlank()) {
                try {
                    ModelClient.chat(prefs.modelUrl, prefs.modelName, prefs.modelApiKey, text)
                } catch (e: Exception) {
                    "Model tidak dapat dihubungi: " + (e.message ?: "periksa konfigurasi model.")
                }
            } else {
                "Perintah lokal belum dikenali. Coba “buka Chrome”, “buka Gmail”, atau “buka https://alamat”. Untuk chat AI, atur endpoint dan nama model di Settings. Untuk kendali PC, pasangkan Windows agent."
            }
            chat.add(ChatLine(false, answer))
            status = "Tugas selesai"
            busy = false
        }
    }

    Scaffold(
        containerColor = NovaBg,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF101522), tonalElevation = 0.dp) {
                NovaTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        NovaTab.HOME -> Icons.Filled.Home
                        NovaTab.AGENT -> Icons.Filled.Chat
                        NovaTab.CONNECTORS -> Icons.Filled.Extension
                        NovaTab.SETTINGS -> Icons.Filled.Settings
                    }
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { androidx.compose.material3.Icon(icon, contentDescription = tab.title) },
                        label = { Text(tab.title, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "nova-tab",
            modifier = Modifier.fillMaxSize().padding(padding)
        ) { tab ->
            when (tab) {
                NovaTab.HOME -> HomeScreen(
                    status = status,
                    onAgent = { selectedTab = NovaTab.AGENT },
                    onConnectors = { selectedTab = NovaTab.CONNECTORS },
                    onSettings = { selectedTab = NovaTab.SETTINGS }
                )
                NovaTab.AGENT -> AgentScreen(
                    chat = chat,
                    prompt = prompt,
                    onPromptChange = { prompt = it },
                    onSend = { submitPrompt() },
                    busy = busy
                )
                NovaTab.CONNECTORS -> ConnectorsScreen()
                NovaTab.SETTINGS -> SettingsScreen(prefs) { message -> status = message }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    status: String,
    onAgent: () -> Unit,
    onConnectors: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF181C35), NovaBg, NovaBg))
        ).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).background(
                    Brush.linearGradient(listOf(NovaAccent, Color(0xFF4CCDB4))),
                    RoundedCornerShape(14.dp)
                ),
                contentAlignment = Alignment.Center
            ) { Text("N", fontWeight = FontWeight.Black, color = Color.White, fontSize = 23.sp) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("NOVA", fontWeight = FontWeight.Black, fontSize = 23.sp, letterSpacing = 2.sp)
                Text("AI STUDIO", color = NovaMuted, fontSize = 10.sp, letterSpacing = 2.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("●", color = NovaMint)
            Spacer(Modifier.width(5.dp))
            Text(status, color = NovaMuted, fontSize = 11.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("What are we building?", fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Satu workspace untuk game, aplikasi, coding, dan otomasi perangkat.", color = NovaMuted)
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = NovaPanel),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("NOVA AGENT", color = NovaMint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Dari ide menjadi project yang bisa dijalankan.", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("Chat dengan model pilihanmu atau jalankan perintah perangkat yang tersedia.", color = NovaMuted)
                Button(onClick = onAgent, modifier = Modifier.fillMaxWidth()) {
                    Text("Buka AI Agent")
                }
            }
        }

        Text("WORKSPACES", color = NovaMuted, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureCard("Game Studio", "Unity · Blender · Godot", "🎮", Modifier.weight(1f))
            FeatureCard("App Studio", "Clone · Convert · Port", "🧩", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureCard("Device Control", "Android · Windows", "⌘", Modifier.weight(1f))
            FeatureCard("Connectors", "Tools & integrations", "🔌", Modifier.weight(1f), onConnectors)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onSettings, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Configure model and paired PC", color = NovaAccent)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    emoji: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = NovaPanel)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(emoji, fontSize = 22.sp)
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NovaMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AgentScreen(
    chat: List<ChatLine>,
    prompt: String,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    busy: Boolean
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("AI Agent", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Ketik tugas atau perintah perangkat.", color = NovaMuted)
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chat) { line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    Box(
                        Modifier.fillMaxWidth(0.88f)
                            .background(
                                if (line.fromUser) Color(0xFF302B55) else NovaPanel,
                                RoundedCornerShape(18.dp)
                            )
                            .padding(14.dp)
                    ) {
                        Text(line.text, color = Color(0xFFF3F4FA))
                    }
                }
            }
            if (busy) item { Text("NOVA sedang bekerja…", color = NovaMint) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ketik perintah...") },
                shape = RoundedCornerShape(18.dp),
                maxLines = 4
            )
            Button(onClick = onSend, enabled = !busy && prompt.isNotBlank()) {
                Text("Kirim")
            }
        }
        Spacer(Modifier.height(5.dp))
        Text("Contoh: buka Chrome · pc buka blender · pc unity status", color = NovaMuted, fontSize = 10.sp)
    }
}

@Composable
private fun ConnectorsScreen() {
    val connectors = listOf(
        Triple("Unity MCP", "PC · Unity Editor + MCP server", "Desktop"),
        Triple("Blender", "PC · 3D modeling and Python API", "Desktop"),
        Triple("Unreal Engine", "PC · Engine installation required", "Desktop"),
        Triple("Godot", "PC · Editor integration", "Desktop"),
        Triple("Three.js", "Web · project dependency, not a system app", "Web"),
        Triple("Chrome", "Android intent / Windows app launch", "Both"),
        Triple("Gmail", "Android mail intent / OAuth integration", "Both"),
        Triple("GitHub", "Repository API and Git", "Both"),
        Triple("Android SDK", "Detected build host or paired PC", "Remote"),
        Triple("Ollama", "Local model endpoint", "Local"),
        Triple("VS Code", "PC application", "Desktop"),
        Triple("FFmpeg", "PC media toolchain", "Desktop"),
        Triple("ADB / Gradle", "Android build and device tools", "Desktop")
    )
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("Connector Hub", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Katalog awal. Status pemasangan diverifikasi oleh perangkat/agent.", color = NovaMuted)
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(connectors) { (name, detail, target) ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = NovaPanel),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text(detail, color = NovaMuted, fontSize = 11.sp)
                        }
                        Text(target, color = NovaMint, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(prefs: NovaPreferences, onStatus: (String) -> Unit) {
    var agentUrl by remember { mutableStateOf(prefs.agentUrl) }
    var agentToken by remember { mutableStateOf(prefs.agentToken) }
    var modelUrl by remember { mutableStateOf(prefs.modelUrl) }
    var modelName by remember { mutableStateOf(prefs.modelName) }
    var modelKey by remember { mutableStateOf(prefs.modelApiKey) }
    var testResult by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("Settings", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Local-first model dan koneksi desktop.", color = NovaMuted)
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("MODEL PROVIDER", color = NovaMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Gunakan endpoint OpenAI-compatible. Untuk penggunaan lokal, arahkan ke server model di PC/LAN.", color = NovaMuted, fontSize = 12.sp)
            }
            item {
                OutlinedTextField(
                    value = modelUrl, onValueChange = { modelUrl = it },
                    label = { Text("Base URL (contoh http://192.168.1.5:11434/v1)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
            item {
                OutlinedTextField(
                    value = modelName, onValueChange = { modelName = it },
                    label = { Text("Model name") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
            item {
                OutlinedTextField(
                    value = modelKey, onValueChange = { modelKey = it },
                    label = { Text("API key (opsional untuk model lokal)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }
            item {
                Text("WINDOWS COMPANION", color = NovaMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("Jalankan Windows agent dengan --lan pada jaringan Wi-Fi tepercaya.", color = NovaMuted, fontSize = 12.sp)
            }
            item {
                OutlinedTextField(
                    value = agentUrl, onValueChange = { agentUrl = it },
                    label = { Text("Agent URL (http://IP-PC:8765)") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
            }
            item {
                OutlinedTextField(
                    value = agentToken, onValueChange = { agentToken = it },
                    label = { Text("Pairing token") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }
            item {
                Button(
                    onClick = {
                        prefs.modelUrl = modelUrl
                        prefs.modelName = modelName
                        prefs.modelApiKey = modelKey
                        prefs.agentUrl = agentUrl
                        prefs.agentToken = agentToken
                        onStatus("Pengaturan tersimpan")
                        testResult = "Pengaturan tersimpan di perangkat."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Simpan pengaturan") }
            }
            item {
                Button(
                    onClick = {
                        prefs.agentUrl = agentUrl
                        prefs.agentToken = agentToken
                        testing = true
                        testResult = ""
                        scope.launch {
                            testResult = try {
                                AgentApi.capabilities(agentUrl, agentToken)
                                "Terhubung ke NOVA Windows Agent."
                            } catch (e: Exception) {
                                "Gagal terhubung: " + (e.message ?: "periksa pengaturan.")
                            }
                            testing = false
                        }
                    },
                    enabled = !testing && agentUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (testing) "Memeriksa..." else "Tes koneksi PC") }
            }
            if (testResult.isNotBlank()) item {
                Text(testResult, color = NovaMint, fontSize = 12.sp)
            }
            item {
                Text(
                    "HTTP pada jaringan lokal hanya untuk jaringan tepercaya. Jangan membuka port agent ke internet publik. Unity Editor dan Blender berjalan di PC, bukan secara native di Android.",
                    color = NovaMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}
