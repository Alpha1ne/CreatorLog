package com.creatorlog.app.util

import android.content.Context
import androidx.core.util.AtomicFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AutomaticBackupEngine {

    val AUTO_BACKUP_REGEX = Regex("""^creatorlog_auto_backup_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}(?:_\d{3})?(?:_\d+)?\.json$""")
    private const val MAX_RETENTION_COUNT = 7

    private data class ParsedAutoBackupFile(
        val file: File,
        val baseTimestamp: String,
        val millis: Int,
        val counter: Int
    ) : Comparable<ParsedAutoBackupFile> {
        override fun compareTo(other: ParsedAutoBackupFile): Int {
            val timeCmp = other.baseTimestamp.compareTo(this.baseTimestamp)
            if (timeCmp != 0) return timeCmp

            val millisCmp = other.millis.compareTo(this.millis)
            if (millisCmp != 0) return millisCmp

            return other.counter.compareTo(this.counter)
        }
    }

    private fun parseAutoBackupFile(file: File): ParsedAutoBackupFile? {
        if (!file.isFile) return null
        if (!AUTO_BACKUP_REGEX.matches(file.name)) return null

        val nameWithoutExt = file.name.removeSuffix(".json")
        val prefix = "creatorlog_auto_backup_"
        if (!nameWithoutExt.startsWith(prefix)) return null
        val rest = nameWithoutExt.removePrefix(prefix)
        val parts = rest.split("_")

        if (parts.size < 2) return null
        val baseTimestamp = "${parts[0]}_${parts[1]}"
        val millis = if (parts.size >= 3) parts[2].toIntOrNull() ?: 0 else 0
        val counter = if (parts.size >= 4) parts[3].toIntOrNull() ?: 0 else 0

        return ParsedAutoBackupFile(file, baseTimestamp, millis, counter)
    }

    fun getBackupDirectory(context: Context): File {
        val dir = File(context.filesDir, "automatic_backups")
        if (dir.exists() && !dir.isDirectory) {
            throw IOException("Automatic backup path exists as a regular file: ${dir.absolutePath}")
        }
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Failed to create automatic backup directory: ${dir.absolutePath}")
        }
        return dir
    }

    suspend fun performAutomaticBackup(context: Context): File = withContext(Dispatchers.IO) {
        val jsonString = JsonBackupSerializer.generateBackupJson(context)
        val backupDir = getBackupDirectory(context)
        val date = Date()
        val baseTimestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(date)
        var candidateName = "creatorlog_auto_backup_$baseTimestamp.json"
        var targetFile = File(backupDir, candidateName)

        if (targetFile.exists()) {
            val millis = SimpleDateFormat("SSS", Locale.US).format(date)
            candidateName = "creatorlog_auto_backup_${baseTimestamp}_$millis.json"
            targetFile = File(backupDir, candidateName)

            var counter = 1
            while (targetFile.exists() && counter < 1000) {
                candidateName = "creatorlog_auto_backup_${baseTimestamp}_${millis}_$counter.json"
                targetFile = File(backupDir, candidateName)
                counter++
            }

            if (targetFile.exists()) {
                throw IOException("Unable to generate unique filename for automatic backup: ${targetFile.name}")
            }
        }

        val atomicFile = AtomicFile(targetFile)
        var stream: FileOutputStream? = null
        try {
            stream = atomicFile.startWrite()
            stream.write(jsonString.toByteArray(Charsets.UTF_8))
            stream.flush()
            atomicFile.finishWrite(stream)
        } catch (e: CancellationException) {
            if (stream != null) {
                try {
                    atomicFile.failWrite(stream)
                } catch (cleanupError: Exception) {
                    android.util.Log.w("AutomaticBackupEngine", "Failed to failWrite on cancellation", cleanupError)
                }
            }
            throw e
        } catch (e: Exception) {
            if (stream != null) {
                try {
                    atomicFile.failWrite(stream)
                } catch (cleanupError: Exception) {
                    android.util.Log.w("AutomaticBackupEngine", "Failed to failWrite on exception", cleanupError)
                }
            }
            throw e
        }

        // Post-success retention cleanup (failures in retention cleanup do not invalidate a written backup)
        try {
            cleanupOldBackups(backupDir)
        } catch (e: Exception) {
            android.util.Log.w("AutomaticBackupEngine", "Failed retention cleanup", e)
        }

        targetFile
    }

    fun cleanupOldBackups(backupDir: File) {
        val files = backupDir.listFiles() ?: return
        val matchingFiles = files
            .mapNotNull { parseAutoBackupFile(it) }
            .sorted()
            .map { it.file }

        if (matchingFiles.size > MAX_RETENTION_COUNT) {
            for (i in MAX_RETENTION_COUNT until matchingFiles.size) {
                val obsoleteFile = matchingFiles[i]
                try {
                    val deleted = obsoleteFile.delete()
                    if (!deleted) {
                        android.util.Log.w("AutomaticBackupEngine", "File.delete() returned false for obsolete backup: ${obsoleteFile.name}")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("AutomaticBackupEngine", "Failed to delete obsolete backup: ${obsoleteFile.name}", e)
                }
            }
        }
    }

    fun getAutomaticBackupFiles(context: Context): List<File> {
        val backupDir = getBackupDirectory(context)
        val files = backupDir.listFiles() ?: return emptyList()
        return files
            .mapNotNull { parseAutoBackupFile(it) }
            .sorted()
            .map { it.file }
    }
}
