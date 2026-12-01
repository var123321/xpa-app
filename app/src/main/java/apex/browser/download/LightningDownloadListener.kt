/*
 * Copyright 2014 A.C.R. Development
 */
package apex.browser.download

import apex.browser.R
import apex.browser.activity.WebBrowserActivity
import apex.browser.database.downloads.DownloadsRepository
import apex.browser.di.HiltEntryPoint
import apex.browser.di.configPrefs
import apex.browser.extensions.KDuration
import apex.browser.extensions.makeSnackbar
import apex.browser.extensions.snackbar
import apex.browser.settings.preferences.UserPreferences
import apex.browser.utils.FileUtils
import apex.browser.view.WebViewEx
import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.app.DownloadManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.format.Formatter
import android.util.Base64
import android.view.Gravity
import android.webkit.DownloadListener
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.text.parseAsHtml
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import apex.browser.extensions.isDarkTheme
import apex.browser.ui.ios.dialog.showIosDownloadAlert
import dagger.hilt.android.EntryPointAccessors
import apex.browser.app
import apex.browser.extensions.launch
import apex.browser.permissions.PermissionsManager
import apex.browser.permissions.PermissionsResultAction
import timber.log.Timber
import java.io.File

//@AndroidEntryPoint
class LightningDownloadListener     //Injector.getInjector(context).inject(this);
    (private val mActivity: Activity,
     private val webViewProvider: () -> WebViewEx? = { null }) : BroadcastReceiver(),
    DownloadListener {

    // Could not get injection working in broadcast receiver
    private val hiltEntryPoint = EntryPointAccessors.fromApplication(app, HiltEntryPoint::class.java)

    val userPreferences: UserPreferences = hiltEntryPoint.userPreferences
    val downloadHandler: apex.browser.download.DownloadHandler = hiltEntryPoint.downloadHandler
    val downloadManager: DownloadManager = hiltEntryPoint.downloadManager
    val downloadsRepository: DownloadsRepository = hiltEntryPoint.downloadsRepository
    val blobDownloadJs: String = hiltEntryPoint.blobDownloadJs.provideJs()

    // From BroadcastReceiver
    // We use this to receive download complete notifications
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == DownloadManager.ACTION_DOWNLOAD_COMPLETE) {
            //Fetching the download id received with the broadcast
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
            //Checking if the received broadcast is for our enqueued download by matching download id
            // TODO: what if we have multiple downloads going on? I doubt our architecture supports that properly for now.
            if (downloadHandler.iDownloadId == id) {

                // Our download is complete check if it was a success
                val q = DownloadManager.Query()
                q.setFilterById(id)
                val c = downloadManager.query(q)
                var contentTitle = ""
                var contentText: String? = ""
                var success = false
                if (c.moveToFirst()) {
                    val status = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS))
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        success = true
                        contentTitle = context.getString(R.string.download_complete)
                        val filePath =
                            c.getString(c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI))
                        contentText =
                            filePath.substring(filePath.lastIndexOf('/') + 1, filePath.length)
                    }
                    // Assume failure
                    //if (status == DownloadManager.STATUS_FAILED) {
                    // That stupidly returns "placeholder" on F(x)tec Pro1
                    //filename = c.getString(c.getColumnIndex(DownloadManager.COLUMN_REASON));
                }
                c.close()

                // Create system notification
                // Passing a null intent in case of failure means nothing happens when user taps our notification
                // User needs to dismiss it using swipe
                var pendingIntent: PendingIntent? = null
                var downloadsIntent: Intent? = null
                if (!success) {
                    contentTitle = context.getString(R.string.download_failed)
                    contentText = downloadHandler.iFilename
                } else {
                    // Create pending intent to open downloads folder when tapping notification
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        PendingIntent.FLAG_IMMUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    downloadsIntent =
                        apex.browser.utils.Utils.getIntentForDownloads(mActivity, userPreferences.downloadDirectory)
                    pendingIntent = PendingIntent.getActivity(mActivity, 0, downloadsIntent, flags)
                }
                val builder =
                    NotificationCompat.Builder(mActivity, (mActivity as WebBrowserActivity).CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_notification_bolt)
                        .setContentTitle(contentTitle) //
                        .setContentText(contentText) //
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT) // Set the intent that will fire when the user taps the notification
                        .setContentIntent(pendingIntent)
                        .setAutoCancel(true)
                        // Unified notification design: the 24dp brand bolt silhouette, mint
                        // accent, BigText for long filenames.
                        .setColor(ContextCompat.getColor(mActivity, R.color.md_theme_dark_primary))
                        .setOnlyAlertOnce(true)
                        .setStyle(NotificationCompat.BigTextStyle()
                            .bigText(contentTitle).bigText("$contentTitle · $contentText"))
                        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                val notificationManager = NotificationManagerCompat.from(mActivity)
                // notificationId is a unique int for each notification that you must define
                notificationManager.notify(0, builder.build())

                //Show a snackbar with a link to open the downloads list
                if (success) {
                    mActivity.makeSnackbar(
                        contentTitle,
                        KDuration,
                        if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
                    ).setAction(
                        R.string.show
                    ) {
                        @Suppress("USELESS_CAST")
                        (mActivity as WebBrowserActivity).openDownloads()
                    }.show()
                } else {
                    mActivity.snackbar(
                        contentTitle,
                        if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
                    )
                }

                // The download finished (either way): retire the address-bar progress pill.
                (mActivity as? WebBrowserActivity)?.hideDownloadProgressForId(id)
            }
        }
    }

    private fun getFileName(id: Long): String {
        val q = DownloadManager.Query()
        q.setFilterById(id)
        val c = downloadManager.query(q)
        var filename = ""
        if (c.moveToFirst()) {
            val status = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS))
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                val filePath = c.getString(c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI))
                filename = filePath.substring(filePath.lastIndexOf('/') + 1, filePath.length)
            } else if (status == DownloadManager.STATUS_FAILED) {
                // That stupidly returns "placeholder" on F(x)tec Pro1
                //filename = c.getString(c.getColumnIndex(DownloadManager.COLUMN_REASON));
                filename = "Failed"
            }
        }
        c.close()
        return filename
    }

    override fun onDownloadStart(
        url: String, userAgent: String,
        contentDisposition: String, mimetype: String, contentLength: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // No permissions needed anymore from Android 13
            doDownloadStart(url, userAgent, contentDisposition, mimetype, contentLength)
        } else {
            PermissionsManager.getInstance().requestPermissionsIfNecessaryForResult(mActivity, arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ),
                object : PermissionsResultAction() {
                    override fun onGranted() {
                        doDownloadStart(url, userAgent, contentDisposition, mimetype, contentLength)
                    }

                    override fun onDenied(permission: String) {
                        //TODO show message
                    }
                })
        }


        // Some download link spawn an empty tab, just close it then
        if (mActivity is WebBrowserActivity) {
            mActivity.closeCurrentTabIfEmpty()
        }
    }

    private fun doDownloadStart(
        url: String, userAgent: String,
        contentDisposition: String, mimetype: String, contentLength: Long
    ) {
        // Get original filename WITHOUT extension changes to check for mismatches
        var originalFileName = apex.browser.utils.guessFileNameWithoutExtensionChange(url, contentDisposition, mimetype, null)

        // For blob: URLs, BlobHook.js may have already captured the real filename
        // from the HTML5 download attribute and sent it to us via the JS bridge.
        if (url.startsWith("blob:")) {
            val webView = webViewProvider()
            if (webView != null) {
                // Consume the entry so the map does not accumulate names nobody will use.
                val capturedName = synchronized(webView.blobFilenames) {
                    webView.blobFilenames.remove(url)
                }
                if (capturedName != null) {
                    originalFileName = capturedName
                    Timber.d("Blob download: using captured filename: %s", capturedName)
                }
                // If the user confirmed this download in the early dialog shown from
                // BlobHook.js (onConfirmDownload), skip the duplicate dialog. That
                // approval describes one resource and one page load: it must still match
                // the name the page gave the blob (when it gave one) and its type, and it
                // expires. The old boolean here was WebView-wide, so any later blob:
                // download on any page spent it silently.
                val consent = webView.consumeBlobDownloadConsent(
                    arrivingFilename = originalFileName,
                    arrivingMimeType = mimetype,
                    strictFilename = capturedName != null,
                )
                if (consent != null) {
                    val name = consent.filename.ifBlank { originalFileName }
                    Timber.d("Blob download pre-approved in the early dialog: %s", name)
                    downloadBlobUrl(url, name, showPending = false)
                    return
                }
            }
        }

        val downloadSize: String = if (contentLength > 0) {
            Formatter.formatFileSize(mActivity, contentLength)
        } else {
            mActivity.getString(R.string.unknown_file_size)
        }

        // Build descriptive message following MD3 guidelines
        // If server sends generic octet-stream, infer MIME type from file extension
        // Notably the case for Apex APK download from slions.net
        val mimeTypeDetectedFromExtension = mimetype == "application/octet-stream" || mimetype.isBlank()
        val fileType = when {
            mimeTypeDetectedFromExtension -> {
                val extension = originalFileName.substringAfterLast('.', "").lowercase()
                if (extension.isNotEmpty()) {
                    val detectedMimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
                    Timber.d("Server sent octet-stream for .$extension file, detected MIME type: $detectedMimeType")
                    detectedMimeType ?: mimetype.ifEmpty { mActivity.getString(R.string.unknown_file_type) }
                } else {
                    mimetype.ifEmpty { mActivity.getString(R.string.unknown_file_type) }
                }
            }
            mimetype.isNotEmpty() -> mimetype
            else -> mActivity.getString(R.string.unknown_file_type)
        }

        Timber.d("Final MIME type for display: $fileType (original server MIME: $mimetype)")

        // Only check for extension mismatch if server provided a real MIME type (not octet-stream)
        // If we detected type from extension, don't offer "Download as" button since we already fixed it
        val (hasMismatch, correctedFilename) = if (!mimeTypeDetectedFromExtension) {
            apex.browser.utils.hasExtensionMismatch(originalFileName, mimetype)
        } else {
            Pair(false, null)
        }

        // Parameters: filename, type, size (size is last)
        val message = mActivity.getString(R.string.dialog_download_message, originalFileName, fileType, downloadSize)

        // iOS-style alert rather than a Material dialog: the whole download flow is presented in
        // the app's iOS design language, from the floating "Save video" capsule to this sheet.
        val correctedExt = if (hasMismatch && correctedFilename != null) {
            correctedFilename.substringAfterLast('.').uppercase()
        } else {
            null
        }

        showIosDownloadAlert(
            activity = mActivity,
            darkTheme = mActivity.isDarkTheme(),
            title = mActivity.getString(R.string.dialog_download_title),
            message = message,
            primaryLabel = mActivity.getString(R.string.action_download),
            onPrimary = {
                if (url.startsWith("blob:")) {
                    downloadBlobUrl(url, originalFileName)
                } else {
                    downloadHandler.onDownloadStart(
                        mActivity,
                        userPreferences,
                        url,
                        userAgent,
                        contentDisposition,
                        mimetype,
                        downloadSize
                    )
                }
            },
            secondaryLabel = correctedExt?.let { mActivity.getString(R.string.download_as_format, it) },
            onSecondary = if (correctedExt != null && correctedFilename != null) {
                {
                    downloadHandler.onDownloadStartWithFilename(
                        mActivity,
                        userPreferences,
                        url,
                        userAgent,
                        contentDisposition,
                        mimetype,
                        downloadSize,
                        correctedFilename
                    )
                }
            } else {
                null
            },
            cancelLabel = mActivity.getString(R.string.action_cancel)
        )
        Timber.d("Downloading: $originalFileName (mimetype: $mimetype, hasMismatch: $hasMismatch, correctedFilename: $correctedFilename)")
    }

    /**
     * Handle a blob: URL download by reading the blob data from the WebView via JavaScript
     * and writing the bytes directly to disk. The Android DownloadManager cannot resolve
     * blob: URLs since they are in-memory object URLs created by the page.
     */
    private fun downloadBlobUrl(blobUrl: String, filename: String, showPending: Boolean = true) {
        val webView = webViewProvider() ?: run {
            Timber.w("Cannot download blob: no WebView available")
            val gravity = if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
            mActivity.snackbar(R.string.cannot_download, gravity)
            return
        }

        if (showPending) {
            val gravity = if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
            mActivity.snackbar(mActivity.getString(R.string.download_pending) + ' ' + filename, gravity)
        }

        webView.onBlobDownload = { dataUrl, jsFilename ->
            // Prefer the filename captured from the HTML5 download attribute by BlobHook.js;
            // fall back to the filename derived from the URL shown in the download dialog.
            val finalFilename = jsFilename.ifBlank { filename }
            Timber.d("Blob download complete, saving as: %s (JS filename: '%s')", finalFilename, jsFilename)
            saveBlobDataUrl(dataUrl, finalFilename)
        }

        // Set the blob URL for the script to read, then evaluate the Mezzanine-managed JS
        val escapedUrl = blobUrl.replace("\\", "\\\\").replace("'", "\\'")
        webView.evaluateJavascript("window._apexBlobUrl = '$escapedUrl';", null)
        webView.evaluateJavascript(blobDownloadJs, null)
    }

    /**
     * Decode a base64 data URL received from [downloadBlobUrl] and write it to the download directory.
     */
    private fun saveBlobDataUrl(dataUrl: String, filename: String) {
        Thread {
            try {
                val base64 = dataUrl.substringAfter(",", "")
                if (base64.isEmpty()) throw IllegalArgumentException("Empty base64 payload in data URL")
                val bytes = Base64.decode(base64, Base64.DEFAULT)

                // Detect MIME type from the data URL header (e.g. "data:model/gltf-binary;base64,...")
                val mimeType = dataUrl.substringAfter("data:", "").substringBefore(";", "application/octet-stream")
                    .ifBlank { "application/octet-stream" }

                // Use MediaStore on Q+ for scoped storage compatibility;
                // fall back to direct file write on older versions.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, filename)
                        put(android.provider.MediaStore.Downloads.MIME_TYPE, mimeType)
                        put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = mActivity.contentResolver
                    val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: throw java.io.IOException("MediaStore insert returned null")
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: throw java.io.IOException("Could not open output stream for $uri")
                    values.clear()
                    values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    val location = FileUtils.addNecessarySlashes(userPreferences.downloadDirectory)
                    val destFile = File(location, filename)
                    destFile.parentFile?.mkdirs()
                    destFile.writeBytes(bytes)
                }

                Handler(Looper.getMainLooper()).post { showBlobDownloadComplete(filename) }
            } catch (e: Exception) {
                Timber.e(e, "Failed to save blob download as %s", filename)
                Handler(Looper.getMainLooper()).post {
                    val gravity = if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
                    mActivity.snackbar(R.string.problem_download, gravity)
                }
            }
        }.start()
    }

    /**
     * Show a system notification and snackbar after a blob download is saved to disk.
     */
    private fun showBlobDownloadComplete(filename: String) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
            PendingIntent.FLAG_IMMUTABLE else PendingIntent.FLAG_UPDATE_CURRENT
        val intent = apex.browser.utils.Utils.getIntentForDownloads(mActivity, userPreferences.downloadDirectory)
        val pending = PendingIntent.getActivity(mActivity, 0, intent, flags)

        val notification = NotificationCompat.Builder(mActivity, (mActivity as WebBrowserActivity).CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bolt)
            .setContentTitle(mActivity.getString(R.string.download_complete))
            .setContentText(filename)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setColor(ContextCompat.getColor(mActivity, R.color.md_theme_dark_primary))
            .setOnlyAlertOnce(true)
            // Long filenames must not truncate — full text on expansion.
            .setStyle(NotificationCompat.BigTextStyle().bigText("${mActivity.getString(R.string.download_complete)} · $filename"))
            // A finished download is a status, not progress — this also keeps it
            // out of the "active transfers" grouping the system shows for PROGRESS.
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        NotificationManagerCompat.from(mActivity).notify(0, notification)

        val gravity = if (mActivity.configPrefs.toolbarsBottom) Gravity.TOP else Gravity.BOTTOM
        mActivity.makeSnackbar(
            mActivity.getString(R.string.download_complete), KDuration, gravity
        ).setAction(R.string.show) {
            // Open the download folder in a file manager since blob downloads
            // are not tracked by the Android system DownloadManager.
            try {
                mActivity.startActivity(intent)
            } catch (e: Exception) {
                Timber.w(e, "Could not open downloads folder")
                (mActivity as? WebBrowserActivity)?.openDownloads()
            }
        }.show()
    }

}
