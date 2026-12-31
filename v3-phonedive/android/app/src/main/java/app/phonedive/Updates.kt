package app.phonedive

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray

/**
 * Checks pushpaready86-lgtm/robi-android for newer Earth Alexa APKs and posts a system
 * notification on every installed phone when a new version is published.
 */
object Updates {
    const val REPO_API_RELEASES = "https://api.github.com/repos/pushpaready86-lgtm/robi-android/contents/releases"
    const val CHECK_EVERY_MS = 12 * 60 * 60_000L
    private const val CHANNEL_ID = "earthalexa_updates"
    private const val NOTIF_ID = 9042

    /** Legacy constant kept for compatibility; prefer [apkUrlFor]. */
    const val APK_URL = "https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v3.9.0.apk"

    fun apkUrlFor(version: String): String =
        "https://github.com/pushpaready86-lgtm/robi-android/raw/main/releases/EarthAlexa-v$version.apk"

    /** Returns the newest Earth Alexa version found in releases/, e.g. "3.9.0", or null. */
    suspend fun latest(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(REPO_API_RELEASES)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "EarthAlexa-Android")
                .get()
                .build()
            Http.auth.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val arr = JSONArray(res.body.string())
                val verRe = Regex("""EarthAlexa-v(\d+(?:\.\d+)*)\.apk""", RegexOption.IGNORE_CASE)
                var best: String? = null
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                    val v = verRe.find(name)?.groupValues?.get(1) ?: continue
                    if (best == null || isNewer(v, best)) best = v
                }
                best
            }
        }.getOrNull()
    }

    /** Kept for UpdatesTest compatibility. */
    fun versionIn(location: String?): String? =
        location?.let { Regex("/releases/tag/v(\\d+(?:\\.\\d+)*)$").find(it)?.groupValues?.get(1) }

    fun isNewer(latest: String?, current: String): Boolean {
        val a = latest?.split('.')?.map { it.toIntOrNull() ?: return false } ?: return false
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff > 0
        }
        return false
    }

    /** Throttled check that posts a clickable system notification when a newer APK is live on GitHub. */
    suspend fun checkAndNotify(ctx: Context, prefs: Prefs, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - prefs.updateCheckedAt < CHECK_EVERY_MS) return
        prefs.updateCheckedAt = now
        val found = latest() ?: return
        prefs.latestVersion = found
        if (!isNewer(found, BuildConfig.VERSION_NAME)) return
        if (!force && prefs.laterVersion == found) return
        postUpdateNotification(ctx, found)
    }

    private fun postUpdateNotification(ctx: Context, version: String) {
        runCatching {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Earth Alexa Updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Notifies when a new Earth Alexa APK update is available"
                    }
                )
            }
            val downloadIntent = Intent(Intent.ACTION_VIEW, Uri.parse(apkUrlFor(version))).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pi = PendingIntent.getActivity(
                ctx, NOTIF_ID, downloadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Earth Alexa v$version Update Ready!")
                .setContentText("Tap to download the latest APK update.")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }
}
