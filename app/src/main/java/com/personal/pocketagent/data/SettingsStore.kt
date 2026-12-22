package com.personal.pocketagent.data

import android.content.Context

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("pocket_agent_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        openCodeUrl = prefs.getString("opencode_url", "http://127.0.0.1:4096") ?: "http://127.0.0.1:4096",
        openCodeToken = prefs.getString("opencode_token", "") ?: "",
        antigravityUrl = prefs.getString("antigravity_url", "http://127.0.0.1:1235") ?: "http://127.0.0.1:1235",
        antigravityWebUrl = prefs.getString("antigravity_web_url", "https://antigravity.google.com") ?: "https://antigravity.google.com",
        workspaceDirUri = prefs.getString("workspace_dir_uri", "") ?: "",
        workspaceDirName = prefs.getString("workspace_dir_name", "") ?: "",
        darkTheme = prefs.getBoolean("dark_theme", true)
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString("opencode_url", settings.openCodeUrl.trim().trimEnd('/'))
            .putString("opencode_token", settings.openCodeToken.trim())
            .putString("antigravity_url", settings.antigravityUrl.trim().trimEnd('/'))
            .putString("antigravity_web_url", settings.antigravityWebUrl.trim())
            .putString("workspace_dir_uri", settings.workspaceDirUri)
            .putString("workspace_dir_name", settings.workspaceDirName)
            .putBoolean("dark_theme", settings.darkTheme)
            .apply()
    }
}
