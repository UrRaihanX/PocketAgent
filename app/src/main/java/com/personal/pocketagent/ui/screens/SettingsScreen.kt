package com.personal.pocketagent.ui.screens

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.personal.pocketagent.data.AppSettings

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onSave: (AppSettings) -> Unit
) {
    var openCodeUrl by remember(settings) { mutableStateOf(settings.openCodeUrl) }
    var openCodeToken by remember(settings) { mutableStateOf(settings.openCodeToken) }
    var antigravityUrl by remember(settings) { mutableStateOf(settings.antigravityUrl) }
    var darkTheme by remember(settings) { mutableStateOf(settings.darkTheme) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings & Security", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = openCodeUrl,
            onValueChange = { openCodeUrl = it },
            label = { Text("OpenCode Server URL") },
            supportingText = { Text("Default: http://127.0.0.1:4096") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = openCodeToken,
            onValueChange = { openCodeToken = it },
            label = { Text("OpenCode Bearer Token (optional)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = antigravityUrl,
            onValueChange = { antigravityUrl = it },
            label = { Text("Antigravity Local Hub URL") },
            supportingText = { Text("Default: http://127.0.0.1:1235 (agy --hub)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dark Theme", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = darkTheme, onCheckedChange = { darkTheme = it })
        }

        Button(
            onClick = {
                onSave(
                    settings.copy(
                        openCodeUrl = openCodeUrl,
                        openCodeToken = openCodeToken,
                        antigravityUrl = antigravityUrl,
                        darkTheme = darkTheme
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Settings")
        }

        Spacer(Modifier.height(6.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Security & Privacy Guarantee", fontWeight = FontWeight.Bold)
                Text(
                    text = "• Zero analytics, zero crash trackers, zero ads.\n" +
                        "• Zero bundled binary blobs or closed-source SDKs.\n" +
                        "• Cleartext HTTP is blocked globally except 127.0.0.1 / localhost.\n" +
                        "• Uses Android SAF for folders — no All Files Access permission.\n" +
                        "• Built 100% from your own GitHub repository via GitHub Actions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
