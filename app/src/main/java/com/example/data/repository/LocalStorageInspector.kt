package com.example.data.repository

import android.content.Context
import com.example.data.local.NexagramDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LocalStorageSnapshot(
    val databaseBytes: Long = 0L,
    val preferencesBytes: Long = 0L,
    val tdLibFilesBytes: Long = 0L,
    val cacheBytes: Long = 0L,
) {
    val totalBytes: Long get() = databaseBytes + preferencesBytes + tdLibFilesBytes + cacheBytes
}

class LocalStorageInspector(private val context: Context) {

    suspend fun inspect(): LocalStorageSnapshot = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(NexagramDatabase.DATABASE_NAME)
        val dbWal = File("${dbFile.path}-wal")
        val dbShm = File("${dbFile.path}-shm")
        val dbBytes = listOf(dbFile, dbWal, dbShm).sumOf { if (it.exists()) it.length() else 0L }

        val datastoreDir = File(context.filesDir, "datastore")
        val prefBytes = directorySize(datastoreDir)

        val tdlibDir = File(context.filesDir, "tdlib")
        val tdlibBytes = directorySize(tdlibDir)

        val cacheBytes = directorySize(context.cacheDir)

        LocalStorageSnapshot(
            databaseBytes = dbBytes,
            preferencesBytes = prefBytes,
            tdLibFilesBytes = tdlibBytes,
            cacheBytes = cacheBytes,
        )
    }

    suspend fun clearCache(): LocalStorageSnapshot = withContext(Dispatchers.IO) {
        context.cacheDir?.listFiles()?.forEach { child ->
            child.deleteRecursively()
        }
        inspect()
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}
