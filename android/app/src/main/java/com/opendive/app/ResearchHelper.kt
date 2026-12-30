package com.opendive.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Free, zero-API-key live research helper for Earth Alexa.
 * Fetches a concise summary from Wikipedia's public REST API, and if no
 * summary is found (or offline), opens Google Search in the browser.
 */
object ResearchHelper {

    fun fetchSummary(query: String): String? {
        return try {
            val encoded = URLEncoder.encode(query.trim().replace(" ", "_"), "UTF-8")
            val url = URL("https://en.wikipedia.org/api/rest_v1/page/summary/$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "EarthAlexa-Android/2.3 (personal assistant)")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val extract = JSONObject(body).optString("extract", "").trim()
            if (extract.isBlank()) null else {
                // Keep spoken summary crisp (first ~2 sentences, max 260 chars).
                val sentences = extract.split(Regex("(?<=[.!?])\\s+"))
                val short = sentences.take(2).joinToString(" ")
                if (short.length > 260) short.take(257) + "…" else short
            }
        } catch (_: Exception) {
            null
        }
    }

    fun openGoogleSearch(context: Context, query: String) {
        val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(query.trim()))
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun researchAsync(context: Context, query: String, onResult: (String) -> Unit) {
        Thread {
            val summary = fetchSummary(query)
            if (summary != null) {
                onResult(summary)
            } else {
                openGoogleSearch(context, query)
                onResult("Opened Google search for $query")
            }
        }.start()
    }
}
