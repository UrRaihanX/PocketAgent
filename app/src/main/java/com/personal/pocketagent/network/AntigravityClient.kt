package com.personal.pocketagent.network

import com.personal.pocketagent.data.ServerHealth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AntigravityClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun checkHealth(baseUrl: String): ServerHealth = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val probes = listOf("/health", "/api/health", "/")
        for (path in probes) {
            try {
                val req = Request.Builder().url("$cleanBase$path").get().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code in 200..404) {
                        return@withContext ServerHealth(
                            online = true,
                            detail = "Hub reachable ($cleanBase · HTTP ${resp.code})"
                        )
                    }
                }
            } catch (_: Exception) {
                // Next probe
            }
        }
        ServerHealth(
            online = false,
            detail = "Offline · Run `agy --hub` in Termux or use Antigravity Web tab"
        )
    }

    suspend fun sendPrompt(baseUrl: String, prompt: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trimEnd('/')
        val payload = buildJsonObject {
            put("prompt", JsonPrimitive(prompt))
            put("message", JsonPrimitive(prompt))
        }.toString()

        val paths = listOf("/api/chat", "/api/prompt", "/chat")
        var lastError = "Could not reach local agy --hub at $cleanBase"

        for (path in paths) {
            try {
                val req = Request.Builder()
                    .url("$cleanBase$path")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        return@withContext Result.success(parseReply(body))
                    } else {
                        lastError = "HTTP ${resp.code}: ${body.take(200)}"
                    }
                }
            } catch (e: Exception) {
                lastError = e.message ?: "Connection failed"
            }
        }
        Result.failure(
            IllegalStateException(
                "$lastError\n\nTip: Make sure `agy --hub` is running in Termux, or switch to the 'Antigravity Web' tab for Google's official Remote Agents."
            )
        )
    }

    private fun parseReply(rawBody: String): String {
        if (rawBody.isBlank()) return "(Empty response)"
        return try {
            val obj = json.parseToJsonElement(rawBody) as? JsonObject ?: return rawBody.take(4000)
            obj["reply"]?.jsonPrimitive?.contentOrNull
                ?: obj["response"]?.jsonPrimitive?.contentOrNull
                ?: obj["text"]?.jsonPrimitive?.contentOrNull
                ?: obj["output"]?.jsonPrimitive?.contentOrNull
                ?: rawBody.take(4000)
        } catch (_: Exception) {
            rawBody.take(4000)
        }
    }
}
