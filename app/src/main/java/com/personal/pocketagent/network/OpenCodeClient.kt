package com.personal.pocketagent.network

import com.personal.pocketagent.data.AgentSession
import com.personal.pocketagent.data.ServerHealth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class OpenCodeClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun Request.Builder.withAuth(token: String): Request.Builder {
        if (token.isNotBlank()) {
            header("Authorization", "Bearer $token")
        }
        return this
    }

    suspend fun checkHealth(baseUrl: String, token: String): ServerHealth = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val probes = listOf("/api/info", "/global/health", "/session")
        for (path in probes) {
            try {
                val req = Request.Builder()
                    .url("$cleanBase$path")
                    .withAuth(token)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        return@withContext ServerHealth(
                            online = true,
                            detail = "Connected ($path · HTTP ${resp.code})"
                        )
                    }
                }
            } catch (_: Exception) {
                // Try next probe
            }
        }
        ServerHealth(
            online = false,
            detail = "Offline · Start `opencode serve --port 4096` in Termux"
        )
    }

    suspend fun listSessions(baseUrl: String, token: String): List<AgentSession> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val paths = listOf("/api/session", "/session")
        for (path in paths) {
            try {
                val req = Request.Builder()
                    .url("$cleanBase$path")
                    .withAuth(token)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val parsed = json.parseToJsonElement(body)
                    val array: JsonArray? = when (parsed) {
                        is JsonArray -> parsed
                        is JsonObject -> parsed["items"]?.jsonArray ?: parsed["sessions"]?.jsonArray
                        else -> null
                    }
                    if (array != null) {
                        return@withContext array.mapNotNull { item ->
                            val obj = item as? JsonObject ?: return@mapNotNull null
                            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            val title = obj["title"]?.jsonPrimitive?.contentOrNull
                                ?.takeIf { it.isNotBlank() }
                                ?: "Session ${id.take(8)}"
                            AgentSession(id = id, title = title)
                        }
                    }
                }
            } catch (_: Exception) {
                // Try fallback path
            }
        }
        emptyList()
    }

    suspend fun createSession(baseUrl: String, token: String, title: String = "Mobile Session"): Result<AgentSession> =
        withContext(Dispatchers.IO) {
            val cleanBase = baseUrl.trimEnd('/')
            val payload = buildJsonObject { put("title", JsonPrimitive(title)) }.toString()
            val paths = listOf("/api/session", "/session")
            var lastError = "Unable to reach OpenCode server"

            for (path in paths) {
                try {
                    val req = Request.Builder()
                        .url("$cleanBase$path")
                        .withAuth(token)
                        .post(payload.toRequestBody(jsonMediaType))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful && body.isNotBlank()) {
                            val obj = json.parseToJsonElement(body).jsonObject
                            val id = obj["id"]?.jsonPrimitive?.contentOrNull
                                ?: obj["session"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                            if (id != null) {
                                val resolvedTitle = obj["title"]?.jsonPrimitive?.contentOrNull ?: title
                                return@withContext Result.success(AgentSession(id = id, title = resolvedTitle))
                            }
                        } else {
                            lastError = "HTTP ${resp.code}: ${body.take(180)}"
                        }
                    }
                } catch (e: Exception) {
                    lastError = e.message ?: "Connection failed"
                }
            }
            Result.failure(IllegalStateException(lastError))
        }

    suspend fun sendPrompt(
        baseUrl: String,
        token: String,
        sessionId: String,
        prompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val payload = buildJsonObject {
            put(
                "parts",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("type", JsonPrimitive("text"))
                            put("text", JsonPrimitive(prompt))
                        }
                    )
                }
            )
        }.toString()

        val paths = listOf(
            "/api/session/$sessionId/message",
            "/session/$sessionId/message"
        )
        var lastError = "No response from OpenCode server"

        for (path in paths) {
            try {
                val req = Request.Builder()
                    .url("$cleanBase$path")
                    .withAuth(token)
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        return@withContext Result.success(extractTextReply(body))
                    } else {
                        lastError = "HTTP ${resp.code}: ${body.take(220)}"
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Network error"
            }
        }
        Result.failure(IllegalStateException(lastError))
    }

    private fun extractTextReply(rawBody: String): String {
        if (rawBody.isBlank()) return "(Empty response)"
        return try {
            val root = json.parseToJsonElement(rawBody)
            val collected = mutableListOf<String>()
            collectTextParts(root, collected)
            if (collected.isNotEmpty()) collected.joinToString("\n\n") else rawBody.take(4000)
        } catch (_: Exception) {
            rawBody.take(4000)
        }
    }

    private fun collectTextParts(element: JsonElement, out: MutableList<String>) {
        when (element) {
            is JsonObject -> {
                val type = element["type"]?.jsonPrimitive?.contentOrNull
                val text = element["text"]?.jsonPrimitive?.contentOrNull
                if ((type == "text" || type == null) && !text.isNullOrBlank()) {
                    out.add(text)
                }
                element["parts"]?.let { collectTextParts(it, out) }
                element["content"]?.let {
                    if (it is JsonPrimitive && !it.contentOrNull.isNullOrBlank()) {
                        out.add(it.contentOrNull!!)
                    } else {
                        collectTextParts(it, out)
                    }
                }
                element["message"]?.let { collectTextParts(it, out) }
            }
            is JsonArray -> element.forEach { collectTextParts(it, out) }
            else -> Unit
        }
    }
}
