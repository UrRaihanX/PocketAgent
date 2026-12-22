package com.personal.pocketagent.bridge

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.personal.pocketagent.data.WorkspaceItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WorkspaceManager {
    suspend fun listFiles(context: Context, treeUriString: String): List<WorkspaceItem> =
        withContext(Dispatchers.IO) {
            if (treeUriString.isBlank()) return@withContext emptyList()
            val treeUri = Uri.parse(treeUriString)
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            root.listFiles()
                .mapNotNull { doc ->
                    val name = doc.name ?: return@mapNotNull null
                    WorkspaceItem(
                        name = name,
                        uriString = doc.uri.toString(),
                        isDirectory = doc.isDirectory,
                        sizeBytes = doc.length()
                    )
                }
                .sortedWith(compareByDescending<WorkspaceItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }

    suspend fun readTextFile(context: Context, fileUriString: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(fileUriString)
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: ""
                Result.success(text)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun writeTextFile(context: Context, fileUriString: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(fileUriString)
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
                    ?: return@withContext Result.failure(IllegalStateException("Cannot open file for writing"))
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
