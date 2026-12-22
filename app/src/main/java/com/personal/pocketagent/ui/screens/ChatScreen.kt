package com.personal.pocketagent.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.personal.pocketagent.data.AgentKind
import com.personal.pocketagent.data.ChatMessage
import com.personal.pocketagent.data.MessageRole
import com.personal.pocketagent.ui.MainUiState

@Composable
fun ChatScreen(
    state: MainUiState,
    onSelectAgent: (AgentKind) -> Unit,
    onRefreshHealth: () -> Unit,
    onCreateSession: () -> Unit,
    onSelectSession: (String) -> Unit,
    onSendPrompt: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Agent switcher bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AgentKind.entries.forEach { agent ->
                FilterChip(
                    selected = state.activeAgent == agent,
                    onClick = { onSelectAgent(agent) },
                    label = { Text(agent.label) }
                )
            }
            IconButton(onClick = onRefreshHealth) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh status")
            }
        }

        // If Antigravity Web is selected, render official Google Antigravity Web safely
        if (state.activeAgent == AgentKind.ANTIGRAVITY_WEB) {
            AntigravityWebPane(url = state.settings.antigravityWebUrl)
            return
        }

        // Connection status strip
        val health = if (state.activeAgent == AgentKind.OPENCODE) {
            state.openCodeHealth
        } else {
            state.antigravityHealth
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (health.online) Color(0xFF22C55E) else Color(0xFFEF4444))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = health.detail,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                if (state.activeAgent == AgentKind.OPENCODE) {
                    IconButton(onClick = onCreateSession, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Add, contentDescription = "New session", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // OpenCode session chips
        if (state.activeAgent == AgentKind.OPENCODE && state.sessions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.sessions.take(8).forEach { session ->
                    FilterChip(
                        selected = session.id == state.activeSessionId,
                        onClick = { onSelectSession(session.id) },
                        label = { Text(session.title.take(18)) }
                    )
                }
            }
        }

        // Messages list
        val visibleMessages = state.messages.filter { it.agent == state.activeAgent }
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visibleMessages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "${state.activeAgent.label} Ready",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Your private, zero-telemetry client. Start the local server from the Runner tab, then ask OpenCode or Antigravity to write, inspect, or debug code.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(visibleMessages, key = { it.id }) { msg ->
                MessageBubble(
                    message = msg,
                    onCopy = { clipboard.setText(AnnotatedString(msg.content)) }
                )
            }

            if (state.isSending) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Agent is thinking...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask ${state.activeAgent.label}...") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    onSendPrompt(toSend)
                },
                enabled = inputText.isNotBlank() && !state.isSending
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, onCopy: () -> Unit) {
    val isUser = message.role == MessageRole.USER
    val bgColor = when {
        message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (message.role) {
                        MessageRole.USER -> "You"
                        MessageRole.ASSISTANT -> message.agent.label
                        MessageRole.SYSTEM -> "System"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onCopy, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (message.content.contains("```")) FontFamily.Monospace else FontFamily.Default
                )
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun AntigravityWebPane(url: String) {
    val allowedHosts = remember {
        setOf("antigravity.google.com", "antigravity.google", "accounts.google.com")
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Domain-locked official web view: $url",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val host = request?.url?.host.orEmpty()
                            // Stay strictly inside Google / Antigravity auth & app domains
                            return !(allowedHosts.any { host == it || host.endsWith(".$it") } || host.endsWith(".google.com"))
                        }
                    }
                    loadUrl(url)
                }
            }
        )
    }
}
