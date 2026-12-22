package com.personal.pocketagent.ui

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.pocketagent.bridge.TermuxBridge
import com.personal.pocketagent.bridge.WorkspaceManager
import com.personal.pocketagent.data.AgentKind
import com.personal.pocketagent.data.AgentSession
import com.personal.pocketagent.data.AppSettings
import com.personal.pocketagent.data.ChatMessage
import com.personal.pocketagent.data.MessageRole
import com.personal.pocketagent.data.ServerHealth
import com.personal.pocketagent.data.SettingsStore
import com.personal.pocketagent.data.WorkspaceItem
import com.personal.pocketagent.network.AntigravityClient
import com.personal.pocketagent.network.OpenCodeClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val activeAgent: AgentKind = AgentKind.OPENCODE,
    val openCodeHealth: ServerHealth = ServerHealth(),
    val antigravityHealth: ServerHealth = ServerHealth(),
    val termuxInstalled: Boolean = false,
    val sessions: List<AgentSession> = emptyList(),
    val activeSessionId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val workspaceFiles: List<WorkspaceItem> = emptyList(),
    val selectedFile: WorkspaceItem? = null,
    val editorContent: String = "",
    val statusBanner: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = SettingsStore(application)
    private val openCodeClient = OpenCodeClient()
    private val antigravityClient = AntigravityClient()

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = settingsStore.load(),
            termuxInstalled = TermuxBridge.isTermuxInstalled(application)
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        refreshHealth()
        loadWorkspaceFiles()
    }

    fun selectAgent(agent: AgentKind) {
        _uiState.update { it.copy(activeAgent = agent) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun updateSettings(newSettings: AppSettings) {
        settingsStore.save(newSettings)
        _uiState.update { it.copy(settings = newSettings, statusBanner = "Settings saved") }
        refreshHealth()
    }

    fun refreshHealth() {
        val current = _uiState.value.settings
        _uiState.update {
            it.copy(
                termuxInstalled = TermuxBridge.isTermuxInstalled(getApplication()),
                openCodeHealth = it.openCodeHealth.copy(checking = true),
                antigravityHealth = it.antigravityHealth.copy(checking = true)
            )
        }
        viewModelScope.launch {
            val oc = openCodeClient.checkHealth(current.openCodeUrl, current.openCodeToken)
            val sessions = if (oc.online) {
                openCodeClient.listSessions(current.openCodeUrl, current.openCodeToken)
            } else {
                emptyList()
            }
            _uiState.update {
                it.copy(
                    openCodeHealth = oc,
                    sessions = sessions,
                    activeSessionId = it.activeSessionId ?: sessions.firstOrNull()?.id
                )
            }
        }
        viewModelScope.launch {
            val agy = antigravityClient.checkHealth(current.antigravityUrl)
            _uiState.update { it.copy(antigravityHealth = agy) }
        }
    }

    fun createNewOpenCodeSession() {
        val current = _uiState.value.settings
        viewModelScope.launch {
            val res = openCodeClient.createSession(current.openCodeUrl, current.openCodeToken)
            res.onSuccess { session ->
                _uiState.update {
                    it.copy(
                        sessions = listOf(session) + it.sessions,
                        activeSessionId = session.id,
                        statusBanner = "New OpenCode session created"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.message ?: "Failed to create session") }
            }
        }
    }

    fun selectSession(sessionId: String) {
        _uiState.update { it.copy(activeSessionId = sessionId) }
    }

    fun sendPrompt(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _uiState.value.isSending) return
        val agent = _uiState.value.activeAgent
        val settings = _uiState.value.settings

        val userMsg = ChatMessage(role = MessageRole.USER, content = trimmed, agent = agent)
        _uiState.update { it.copy(messages = it.messages + userMsg, isSending = true) }

        viewModelScope.launch {
            val replyResult: Result<String> = when (agent) {
                AgentKind.OPENCODE -> {
                    var sid = _uiState.value.activeSessionId
                    if (sid == null) {
                        val created = openCodeClient.createSession(settings.openCodeUrl, settings.openCodeToken)
                        sid = created.getOrNull()?.id
                        created.getOrNull()?.let { s ->
                            _uiState.update {
                                it.copy(sessions = listOf(s) + it.sessions, activeSessionId = s.id)
                            }
                        }
                    }
                    if (sid == null) {
                        Result.failure(
                            IllegalStateException("OpenCode server not reachable at ${settings.openCodeUrl}. Start `opencode serve --port 4096` in Termux.")
                        )
                    } else {
                        openCodeClient.sendPrompt(settings.openCodeUrl, settings.openCodeToken, sid, trimmed)
                    }
                }
                AgentKind.ANTIGRAVITY_LOCAL -> {
                    antigravityClient.sendPrompt(settings.antigravityUrl, trimmed)
                }
                AgentKind.ANTIGRAVITY_WEB -> {
                    Result.success("Switch to the Antigravity Web view above to chat directly with Google Antigravity Remote Agents.")
                }
            }

            replyResult.onSuccess { reply ->
                _uiState.update {
                    it.copy(
                        messages = it.messages + ChatMessage(
                            role = MessageRole.ASSISTANT,
                            content = reply,
                            agent = agent
                        ),
                        isSending = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        messages = it.messages + ChatMessage(
                            role = MessageRole.SYSTEM,
                            content = err.message ?: "Request failed",
                            agent = agent,
                            isError = true
                        ),
                        isSending = false
                    )
                }
            }
        }
    }

    fun launchTermuxCommand(command: String, background: Boolean = false) {
        val result = TermuxBridge.runBashCommand(getApplication(), command, background)
        _uiState.update {
            it.copy(statusBanner = result.fold(onSuccess = { msg -> msg }, onFailure = { e -> e.message }))
        }
    }

    fun onWorkspaceFolderPicked(uri: Uri) {
        val app = getApplication<Application>()
        val name = DocumentFile.fromTreeUri(app, uri)?.name ?: uri.lastPathSegment ?: "Workspace"
        val updated = _uiState.value.settings.copy(
            workspaceDirUri = uri.toString(),
            workspaceDirName = name
        )
        settingsStore.save(updated)
        _uiState.update { it.copy(settings = updated, selectedFile = null, editorContent = "") }
        loadWorkspaceFiles()
    }

    fun loadWorkspaceFiles() {
        val uri = _uiState.value.settings.workspaceDirUri
        if (uri.isBlank()) return
        viewModelScope.launch {
            val items = WorkspaceManager.listFiles(getApplication(), uri)
            _uiState.update { it.copy(workspaceFiles = items) }
        }
    }

    fun openWorkspaceFile(item: WorkspaceItem) {
        if (item.isDirectory) {
            _uiState.update { it.copy(statusBanner = "Pick that subfolder directly to open its files.") }
            return
        }
        viewModelScope.launch {
            WorkspaceManager.readTextFile(getApplication(), item.uriString)
                .onSuccess { text ->
                    _uiState.update { it.copy(selectedFile = item, editorContent = text) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBanner = err.message ?: "Failed to read file") }
                }
        }
    }

    fun updateEditorContent(content: String) {
        _uiState.update { it.copy(editorContent = content) }
    }

    fun saveSelectedFile() {
        val file = _uiState.value.selectedFile ?: return
        val content = _uiState.value.editorContent
        viewModelScope.launch {
            WorkspaceManager.writeTextFile(getApplication(), file.uriString, content)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Saved ${file.name}") }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBanner = err.message ?: "Save failed") }
                }
        }
    }

    fun closeSelectedFile() {
        _uiState.update { it.copy(selectedFile = null, editorContent = "") }
    }
}
