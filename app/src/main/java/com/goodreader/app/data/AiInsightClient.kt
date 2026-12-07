package com.goodreader.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

data class AiInsightSource(
    val title: String,
    val url: String,
)

data class AiInsightResponse(
    val answer: String,
    val sources: List<AiInsightSource>,
)

object AiInsightClient {
    suspend fun ask(
        endpoint: String,
        selectedText: String,
        bookTitle: String,
        nearbyContext: String,
    ): AiInsightResponse = withContext(Dispatchers.IO) {
        val base = endpoint.trim().trimEnd('/')
        val parsed = runCatching { URI(base) }.getOrNull()
            ?: throw IOException("The AI service URL is invalid.")
        require(parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()) {
            "The AI service must use a valid HTTPS address."
        }
        require(selectedText.isNotBlank()) { "Select a word or passage first." }

        val connection = (URI("$base/ask").toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-store")
        }

        try {
            val requestBody = JSONObject()
                .put("selectedText", selectedText.take(700))
                .put("bookTitle", bookTitle.take(180))
                .put("nearbyContext", nearbyContext.take(1600))
                .toString()
                .toByteArray(StandardCharsets.UTF_8)

            connection.outputStream.use { it.write(requestBody) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = runCatching { JSONObject(responseText) }.getOrElse {
                throw IOException("The AI service returned an unreadable response.")
            }

            if (status !in 200..299) {
                val message = response.optString("error").ifBlank {
                    when (status) {
                        429 -> "Too many requests. Please try again in a minute."
                        503 -> "The AI service is not configured yet."
                        else -> "GoodReader Insight could not complete this request (HTTP $status)."
                    }
                }
                throw IOException(message)
            }

            val answer = response.optString("answer").trim()
            if (answer.isBlank()) throw IOException("No explanation came back. Please try again.")

            val sourcesJson = response.optJSONArray("sources") ?: JSONArray()
            val sources = buildList {
                for (index in 0 until sourcesJson.length()) {
                    val item = sourcesJson.optJSONObject(index) ?: continue
                    val title = item.optString("title").trim().ifBlank { item.optString("url") }
                    val url = item.optString("url").trim()
                    if (title.isNotBlank() && url.startsWith("https://")) {
                        add(AiInsightSource(title.take(120), url))
                    }
                }
            }
            AiInsightResponse(answer = answer, sources = sources)
        } finally {
            connection.disconnect()
        }
    }
}
