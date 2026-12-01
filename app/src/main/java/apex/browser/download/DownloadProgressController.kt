package apex.browser.download

import android.app.DownloadManager
import android.app.PendingIntent
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import apex.browser.R
import timber.log.Timber

/**
 * Owns the "download in progress" pill in the address bar and its matching
 * ongoing notification.
 *
 * Extracted from `WebBrowserActivity` (which used to keep five fields and six
 * methods for it) so the activity only has to forward two events:
 *
 *  * [show] when `DownloadHandler` enqueues a download,
 *  * [hide] when a completion/failure broadcast arrives.
 *
 * `DownloadManager` has no progress callback, so a 400 ms ticker polls the
 * status. Everything the controller needs from the activity is injected as a
 * lambda, so it has no dependency on the activity type and can be unit tested
 * or reused from another host.
 *
 * @param context used for `getString`, the notification manager and the tint.
 * @param channelId the notification channel the activity creates in `onCreate`.
 * @param pill supplies the pill view, or `null` while the tool bar binding is
 *   not inflated yet. Queried on every use so late inflation is handled.
 * @param onPillClick invoked when the user taps the pill (opens downloads).
 * @param onLabelChanged called with the truncated filename, so the host can
 *   mirror it into the Compose tool bar.
 * @param onProgressChanged called with 0..1 while bytes flow, and with 0f when
 *   the download settles, so the host can drive a progress ring.
 * @param downloadsIntent supplies the intent the notification opens.
 */
class DownloadProgressController(
    private val context: Context,
    private val channelId: () -> String,
    private val pill: () -> TextView?,
    private val onPillClick: () -> Unit,
    private val onLabelChanged: (String) -> Unit,
    private val onProgressChanged: (Float) -> Unit,
    private val downloadsIntent: () -> android.content.Intent
) {

    private val downloadManager =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private val handler = Handler(Looper.getMainLooper())

    /** Download id currently shown in the pill, -1 when hidden. */
    private var id: Long = -1

    /** Short label shown when the total size is unknown. */
    private var label: String = ""

    private var ticker: Runnable? = null

    /** Last percent we posted to the notification; -1 when nothing posted (throttle). */
    private var notifiedPercent: Int = -1

    /**
     * Start showing download progress for [downloadId] in the address bar.
     * Called from [DownloadHandler] once a download is enqueued.
     */
    fun show(downloadId: Long, filename: String) {
        if (downloadId <= 0) {
            return
        }
        id = downloadId
        // Keep the pill small: truncate long names.
        label = if (filename.length > 14) filename.take(11) + "…" else filename
        pill()?.let { view ->
            view.text = label
            view.visibility = View.VISIBLE
            view.setOnClickListener { onPillClick() }
        }
        onLabelChanged(label)
        // Dynamic notification: same id the completion/failed notification uses, so the
        // progress panel is replaced in place when the download settles.
        notifiedPercent = -1
        postNotification(indeterminate = true, percent = 0)
        startTicker()
    }

    /**
     * Retire the pill when the download identified by [downloadId] finished
     * (success or failure). No-op for any other id so unrelated completions do
     * not hide a live one.
     */
    fun hide(downloadId: Long) {
        if (downloadId != id) {
            return
        }
        stopTicker()
        id = -1
        pill()?.visibility = View.GONE
        onProgressChanged(0f)
        // Completion (or failure) broadcasts post the final notification with the same id,
        // replacing this ongoing progress one in place. Just reset our throttle.
        notifiedPercent = -1
    }

    /** Cancel the ticker and drop the view reference. Call from `onDestroy`. */
    fun release() {
        stopTicker()
        id = -1
    }

    private fun startTicker() {
        if (ticker != null) {
            return
        }
        val runnable = object : Runnable {
            override fun run() {
                val current = id
                if (current < 0) {
                    ticker = null
                    return
                }
                update(current)
                if (id == current) {
                    handler.postDelayed(this, TICK_MS)
                } else {
                    ticker = null
                }
            }
        }
        ticker = runnable
        handler.postDelayed(runnable, TICK_MS)
    }

    private fun stopTicker() {
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
    }

    /**
     * Poll DownloadManager for our download's status and reflect it in BOTH the
     * notification and the pill: a percentage when the total size is known, the
     * filename otherwise. Hides the pill when the download completes, fails or is
     * no longer tracked.
     */
    private fun update(downloadId: Long) {
        val view = pill()
        val query = DownloadManager.Query().setFilterById(downloadId)
        try {
            downloadManager.query(query).use { cursor ->
                if (!cursor.moveToFirst()) {
                    hide(downloadId)
                    return
                }
                when (cursor.getInt(cursor.getColumnIndex(DownloadManager.COLUMN_STATUS))) {
                    DownloadManager.STATUS_SUCCESSFUL, DownloadManager.STATUS_FAILED ->
                        hide(downloadId)

                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_PAUSED -> {
                        view?.text = label
                        // Waiting on connectivity/storage: keep the notification indeterminate.
                        postNotification(indeterminate = true, percent = 0)
                    }

                    DownloadManager.STATUS_RUNNING -> {
                        val total = cursor.getLong(
                            cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        )
                        val done = cursor.getLong(
                            cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        )
                        if (total > 0) {
                            val percent = (done * 100 / total).toInt()
                            view?.text = "$percent%"
                            postNotification(indeterminate = false, percent = percent)
                            onProgressChanged(done.toFloat() / total.toFloat())
                        } else {
                            // Unknown total size: indeterminate phase until the server reports it.
                            view?.text = label
                            postNotification(indeterminate = true, percent = 0)
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            // The id can vanish mid-query (download removed from the system list).
            Timber.w(ex, "Download progress query")
            hide(downloadId)
        }
    }

    /**
     * Update the in-place download progress notification. Ongoing, silent (no
     * re-alert on update), mint accent, progress category. Indeterminate while the
     * total size is unknown or the transfer is waiting, a determinate bar once
     * bytes flow. The throttle keeps us from reposting an identical state every
     * 400 ms tick.
     */
    private fun postNotification(indeterminate: Boolean, percent: Int) {
        if (!indeterminate && percent == notifiedPercent) {
            return
        }
        notifiedPercent = if (indeterminate) -1 else percent
        val contentText = if (indeterminate) label else "$percent%"
        val pendingIntent = try {
            PendingIntent.getActivity(
                context,
                0,
                downloadsIntent(),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        } catch (ex: Exception) {
            Timber.w(ex, "Download progress notification intent")
            null
        }
        val notification = NotificationCompat.Builder(context, channelId())
            // The 24dp brand bolt silhouette — not the 108dp adaptive launcher
            // vector, which renders as a hairline dot in the status bar.
            .setSmallIcon(R.drawable.ic_notification_bolt)
            .setContentTitle(context.getString(R.string.download_pending))
            .setContentText(contentText)
            .setProgress(100, percent, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            // Unified notification design: launcher monochrome + hatch mint accent.
            .setColor(ContextCompat.getColor(context, R.color.md_theme_dark_primary))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setAutoCancel(false)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(0, notification)
        } catch (ex: SecurityException) {
            // Notification permission revoked mid-download: the pill keeps working.
            Timber.w(ex, "Download progress notification")
        }
    }

    private companion object {
        /** Poll period for DownloadManager status, in milliseconds. */
        const val TICK_MS = 400L
    }
}
