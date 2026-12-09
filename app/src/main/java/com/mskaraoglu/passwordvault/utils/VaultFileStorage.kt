package com.mskaraoglu.passwordvault.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

data class StoredFileInfo(
    val filePath: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String
)

/**
 * Görselleri, logoları ve dosya eklerini uygulamanın özel (sandbox) dahili depolamasına
 * güvenle kopyalayan yardımcı sınıf.
 */
object VaultFileStorage {

    private const val DIR_LOGOS = "vault_logos"
    private const val DIR_IMAGES = "vault_images"
    private const val DIR_ATTACHMENTS = "vault_attachments"

    fun copyImageToInternalStorage(
        context: Context,
        sourceUri: Uri,
        isLogo: Boolean = false
    ): StoredFileInfo? {
        return copyUriToDir(
            context = context,
            sourceUri = sourceUri,
            dirName = if (isLogo) DIR_LOGOS else DIR_IMAGES,
            defaultExtension = "jpg"
        )
    }

    fun copyAttachmentToInternalStorage(
        context: Context,
        sourceUri: Uri
    ): StoredFileInfo? {
        return copyUriToDir(
            context = context,
            sourceUri = sourceUri,
            dirName = DIR_ATTACHMENTS,
            defaultExtension = "bin"
        )
    }

    /**
     * Kamera çekimi için FileProvider üzerinden geçici hedef URI ve dosya yolu üretir.
     */
    fun createCameraImageFile(context: Context, isLogo: Boolean = false): Pair<File, Uri> {
        val dir = File(context.filesDir, if (isLogo) DIR_LOGOS else DIR_IMAGES).apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun getShareableUri(context: Context, filePath: String): Uri? {
        val file = File(filePath)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun writeBytesToInternalDir(
        context: Context,
        dirName: String,
        originalFileName: String,
        bytes: ByteArray
    ): File {
        val safeName = "${System.currentTimeMillis()}_${originalFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
        val dir = File(context.filesDir, dirName).apply { mkdirs() }
        return File(dir, safeName).apply { writeBytes(bytes) }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        return queryDisplayName(context, uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "vault_sync.pvault.json"
    }

    fun resolveAttachmentType(fileName: String, mimeType: String): String {
        val lowerName = fileName.lowercase()
        val lowerMime = mimeType.lowercase()
        return when {
            lowerName.endsWith(".pdf") || lowerMime.contains("pdf") -> "PDF"
            lowerName.endsWith(".doc") || lowerName.endsWith(".docx") || lowerMime.contains("word") -> "WORD"
            lowerName.endsWith(".xls") || lowerName.endsWith(".xlsx") || lowerMime.contains("excel") || lowerMime.contains("spreadsheet") -> "EXCEL"
            lowerName.endsWith(".txt") || lowerMime.startsWith("text/") -> "TXT"
            else -> "OTHER"
        }
    }

    private fun copyUriToDir(
        context: Context,
        sourceUri: Uri,
        dirName: String,
        defaultExtension: String
    ): StoredFileInfo? {
        return try {
            val resolver = context.contentResolver
            val originalName = queryDisplayName(context, sourceUri)
                ?: "file_${System.currentTimeMillis()}.$defaultExtension"
            val mimeType = resolver.getType(sourceUri) ?: "application/octet-stream"
            val safeFileName = "${System.currentTimeMillis()}_${originalName.replace(Regex("[^A-Za-z0-9._-]"), "_")}"

            val targetDir = File(context.filesDir, dirName).apply { mkdirs() }
            val targetFile = File(targetDir, safeFileName)

            resolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            StoredFileInfo(
                filePath = targetFile.absolutePath,
                fileName = originalName,
                fileSize = targetFile.length(),
                mimeType = mimeType
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (e: Exception) {
            null
        }
    }
}
