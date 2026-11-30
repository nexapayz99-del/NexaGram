package com.example.data.media

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StagedMediaFile(
    val localPath: String,
    val displayName: String,
    val sizeBytes: Long,
)

data class LocalMediaRecord(
    val path: String,
    val name: String,
    val category: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
)

/**
 * Zero-permission media staging helper using ContentResolver streams from
 * Android Photo Picker (PickVisualMedia) and Storage Access Framework (OpenDocument).
 */
object MediaHelper {

    suspend fun stageUriToCache(
        context: Context,
        uri: Uri,
        prefix: String,
    ): StagedMediaFile? = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = queryDisplayName(context, uri) ?: "${prefix}_${System.currentTimeMillis()}"
            val sanitizedName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val stagingDir = File(context.cacheDir, "outgoing_media").apply { mkdirs() }
            val outFile = File(stagingDir, "${System.currentTimeMillis()}_$sanitizedName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            StagedMediaFile(
                localPath = outFile.absolutePath,
                displayName = displayName,
                sizeBytes = outFile.length(),
            )
        }.getOrNull()
    }

    suspend fun scanPermittedLocalMedia(context: Context): List<LocalMediaRecord> = withContext(Dispatchers.IO) {
        val tdlibBase = File(context.filesDir, "tdlib")
        if (!tdlibBase.exists()) return@withContext emptyList()
        val allowedFolders = setOf("photos", "videos", "documents", "voice", "music", "animations")
        tdlibBase.walkTopDown()
            .filter { file ->
                file.isFile &&
                    file.length() > 0L &&
                    file.parentFile?.name?.lowercase() in allowedFolders
            }
            .map { file ->
                val folder = file.parentFile?.name?.lowercase().orEmpty()
                val category = when (folder) {
                    "photos" -> "Photos"
                    "videos", "animations" -> "Videos"
                    "voice", "music" -> "Audio"
                    else -> "Documents"
                }
                LocalMediaRecord(
                    path = file.absolutePath,
                    name = file.name,
                    category = category,
                    sizeBytes = file.length(),
                    lastModifiedMillis = file.lastModified(),
                )
            }
            .sortedByDescending { it.lastModifiedMillis }
            .toList()
    }

    suspend fun deleteLocalMediaFile(context: Context, path: String): Boolean = withContext(Dispatchers.IO) {
        val baseDir = File(context.filesDir, "tdlib")
        val target = File(path)
        val canonicalBase = baseDir.canonicalPath + File.separator
        if (!target.canonicalPath.startsWith(canonicalBase)) return@withContext false
        target.exists() && target.delete()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMillis: Long = 0L

    fun startRecording(): Boolean {
        stopAndDiscard()
        return runCatching {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            startedAtMillis = System.currentTimeMillis()
            true
        }.getOrElse {
            stopAndDiscard()
            false
        }
    }

    fun stopAndFinalize(): Pair<String, Int>? {
        val mr = recorder ?: return null
        val file = outputFile
        val durationSec = ((System.currentTimeMillis() - startedAtMillis) / 1000L).toInt().coerceAtLeast(1)
        recorder = null
        outputFile = null
        return runCatching {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 0L) {
                file.absolutePath to durationSec
            } else {
                null
            }
        }.getOrElse {
            runCatching { mr.release() }
            file?.delete()
            null
        }
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        file?.delete()
    }
}
