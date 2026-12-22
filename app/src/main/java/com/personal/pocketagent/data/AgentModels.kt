package com.personal.pocketagent.data

import java.util.UUID

enum class AgentKind(val label: String, val subtitle: String) {
    OPENCODE("OpenCode", "Local opencode serve"),
    ANTIGRAVITY_LOCAL("Antigravity CLI", "Local agy --hub"),
    ANTIGRAVITY_WEB("Antigravity Web", "Official Remote Agents")
}

enum class MessageRole {
    USER, ASSISTANT, SYSTEM
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole,
    val content: String,
    val agent: AgentKind,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

data class AgentSession(
    val id: String,
    val title: String
)

data class ServerHealth(
    val online: Boolean = false,
    val detail: String = "Not checked",
    val checking: Boolean = false
)

data class WorkspaceItem(
    val name: String,
    val uriString: String,
    val isDirectory: Boolean,
    val sizeBytes: Long
)

data class AppSettings(
    val openCodeUrl: String = "http://127.0.0.1:4096",
    val openCodeToken: String = "",
    val antigravityUrl: String = "http://127.0.0.1:1235",
    val antigravityWebUrl: String = "https://antigravity.google.com",
    val workspaceDirUri: String = "",
    val workspaceDirName: String = "",
    val darkTheme: Boolean = true
)
