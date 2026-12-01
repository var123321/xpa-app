package apex.browser.download

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import timber.log.Timber
import java.io.File

/**
 * Helpers shared by the download sheets and the settings fragment.
 *
 * `DownloadManager.remove()` deletes the downloaded file as well as its database row.
 * Users expect "Remove from list" to keep the file, so the callers use
 * [removeFromListOnly] instead. It also provides a single way to ask whether a
 * download's local file still exists: since Android 10 `COLUMN_LOCAL_URI` may be a
 * `content://` MediaStore URI, where `File(uri.path)` is meaningless.
 */
object DownloadUtils {

    /**
     * True when the download's local file still exists.
     *
     * Handles both legacy `file://` paths and the `content://` MediaStore URIs
     * DownloadManager stores on modern Android.
     */
    fun exists(context: Context, localUri: String?): Boolean {
        if (localUri.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(localUri)
            when (uri.scheme?.lowercase()) {
                "file" -> uri.path?.let { File(it).exists() } == true
                "content" -> context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }

    /** The file name of a download, falling back to the DownloadManager title. */
    fun displayName(context: Context, localUri: String?, fallback: String): String {
        if (localUri.isNullOrBlank()) return fallback
        return try {
            val uri = Uri.parse(localUri)
            when (uri.scheme?.lowercase()) {
                "file" -> File(uri.path ?: "").name.ifBlank { fallback }
                "content" -> context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0)?.takeIf { it.isNotBlank() } ?: fallback
                    } else fallback
                } ?: fallback
                else -> fallback
            }
        } catch (e: Exception) {
            fallback
        }
    }

    /**
     * Remove a DownloadManager entry while keeping the downloaded file.
     *
     * For `file://` downloads the file is renamed out of the way while the entry is
     * removed, then renamed back (DownloadManager then cannot find it to delete).
     * For `content://` downloads the bytes are copied into a new MediaStore entry
     * first, because DownloadManager owns that row and removing it deletes the file.
     *
     * @return true when the entry was removed (or there was no file to keep).
     */
    fun removeFromListOnly(context: Context, downloadManager: DownloadManager, downloadId: Long): Boolean {
        val query = DownloadManager.Query().setFilterById(downloadId)
        var localUri: String? = null
        var mimeType: String? = null
        var title = "download"
        try {
            downloadManager.query(query).use { cursor ->
                if (!cursor.moveToFirst()) return false
                localUri = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                mimeType = cursor.getString(cursor.getColumnIndexOrThrow("media_type"))
                title = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: title
            }
        } catch (e: Exception) {
            Timber.e(e, "Could not query download $downloadId")
            return false
        }

        if (localUri.isNullOrBlank()) {
            downloadManager.remove(downloadId)
            return true
        }

        val uri = Uri.parse(localUri)
        return when (uri.scheme?.lowercase()) {
            "file" -> removeFileDownload(context, downloadManager, downloadId, uri)
            "content" -> removeContentDownload(context, downloadManager, downloadId, uri, mimeType ?: "application/octet-stream", title)
            else -> {
                // Unknown scheme: removing the entry cannot delete anything we can address.
                downloadManager.remove(downloadId)
                true
            }
        }
    }

    private fun removeFileDownload(
        context: Context,
        downloadManager: DownloadManager,
        downloadId: Long,
        uri: Uri
    ): Boolean {
        val original = File(uri.path ?: return false)
        if (!original.exists()) {
            downloadManager.remove(downloadId)
            return true
        }
        val temp = File(original.parentFile, "tmp_${System.currentTimeMillis()}_${original.name}")
        if (original.renameTo(temp)) {
            try {
                downloadManager.remove(downloadId)
            } finally {
                if (!temp.renameTo(original)) {
                    Timber.e("Could not restore download file: %s", temp.absolutePath)
                    return false
                }
            }
            return true
        }

        // No write permission on the directory: copy the bytes to the cache and add
        // them back through the MediaStore before DownloadManager removes its file.
        Timber.d("Rename failed for %s, copying before removal", original.absolutePath)
        return try {
            val cache = File.createTempFile("download_", ".tmp", context.cacheDir)
            original.inputStream().use { input -> cache.outputStream().use { input.copyTo(it) } }
            val restored = restoreToMediaStore(context, cache, original.name, "application/octet-stream")
            cache.delete()
            if (restored) downloadManager.remove(downloadId)
            restored
        } catch (e: Exception) {
            Timber.e(e, "Could not preserve download file %s", original.absolutePath)
            false
        }
    }

    private fun removeContentDownload(
        context: Context,
        downloadManager: DownloadManager,
        downloadId: Long,
        uri: Uri,
        mimeType: String,
        title: String
    ): Boolean {
        val name = displayName(context, uri.toString(), title)
        val cache = try {
            File.createTempFile("download_", ".tmp", context.cacheDir).also { file ->
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { input.copyTo(it) }
                } ?: run {
                    file.delete()
                    return false
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Could not read download $downloadId before removing it")
            return false
        }

        // Create the replacement entry before removing the original, so a failure
        // anywhere above leaves the download row (and its file) untouched.
        val restored = restoreToMediaStore(context, cache, name, mimeType)
        cache.delete()
        if (!restored) return false
        downloadManager.remove(downloadId)
        return true
    }

    /** Insert [bytes] as a Downloads collection item (MediaStore, API 29+). */
    private fun restoreToMediaStore(context: Context, bytes: File, name: String, mimeType: String): Boolean {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val target = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return false
            resolver.openOutputStream(target)?.use { output ->
                bytes.inputStream().use { it.copyTo(output) }
            } ?: run {
                resolver.delete(target, null, null)
                return false
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(target, values, null, null)
            true
        } catch (e: Exception) {
            Timber.e(e, "Could not restore a preserved download to MediaStore")
            false
        }
    }

}
