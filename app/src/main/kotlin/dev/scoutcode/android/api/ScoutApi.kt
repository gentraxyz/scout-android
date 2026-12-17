package dev.scoutcode.android.api

import dev.scoutcode.android.BuildConfig
import dev.scoutcode.android.auth.Account
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** `status` is the HTTP status, or 0 when the server couldn't be reached. */
class ApiException(message: String, val status: Int) : Exception(message)

data class Model(val id: String, val name: String, val free: Boolean)

/** One line of a chat as the API takes it: `role` is "user" or "assistant". */
data class ApiMessage(val role: String, val content: String)

/** ScoutCode's API (scoutcode.dev/v1), the way the desktop app uses it with a browser sign-in. */
object ScoutApi {
    const val SITE = "https://scoutcode.dev"
    private const val BASE = "$SITE/v1"

    /**
     * Chats stream through a relay first, because the site's host lets only a few requests through at once. When the
     * relay can't take one, the same request goes to the site (gui/src/relay.rs in the desktop app).
     */
    private const val RELAY = "https://epsilon.scoutcode.dev/relay/v1"
    private const val RELAY_DOWN_MS = 120_000L

    @Volatile
    private var relayDownUntil = 0L

    private val version = "android-${BuildConfig.VERSION_NAME}"

    private fun open(url: String, token: String?): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 300_000
        c.setRequestProperty("User-Agent", "scout-android/${BuildConfig.VERSION_NAME}")
        c.setRequestProperty("Accept", "application/json, text/event-stream")
        // The site turns away streamed chats from Scout apps that don't say their version (src/lib/desktop-update.ts).
        c.setRequestProperty("x-scout-desktop-version", version)
        if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
        return c
    }

    private fun HttpURLConnection.post(body: ByteArray, type: String) {
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Content-Type", type)
        setFixedLengthStreamingMode(body.size)
        outputStream.use { it.write(body) }
    }

    private fun HttpURLConnection.text(): String =
        (if (responseCode < 400) inputStream else errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()

    /** What went wrong, from an error answer: `{error: {message}}`, `{error, error_description}` or plain text. */
    private fun failure(c: HttpURLConnection): ApiException {
        val status = c.responseCode
        val body = c.text()
        val json = runCatching { JSONObject(body) }.getOrNull()
        val message = json?.optJSONObject("error")?.optString("message")?.takeIf { it.isNotEmpty() }
            ?: json?.optString("error_description")?.takeIf { it.isNotEmpty() }
            ?: json?.opt("error")?.takeIf { it is String }?.toString()
            ?: "ScoutCode answered HTTP $status."
        // ScoutCode wants the account to prove it's human: the link to do that comes in this header.
        val check = c.getHeaderField("x-scoutcode-challenge")?.takeIf { status == 403 && it.startsWith("$SITE/verify?c=") }
        return ApiException(if (check != null) "$message\n$check" else message, status)
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: IOException) {
            throw ApiException(e.message ?: "Can't reach ScoutCode.", 0)
        }
    }

    /** Trades the code the browser came back with for a sign-in token. */
    suspend fun exchange(code: String, verifier: String, clientId: String, redirect: String): Account = io {
        val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
        val form = "grant_type=authorization_code&client_id=${enc(clientId)}&code=${enc(code)}&code_verifier=${enc(verifier)}&redirect_uri=${enc(redirect)}"
        val c = open("$BASE/oauth/token", null)
        try {
            c.post(form.toByteArray(), "application/x-www-form-urlencoded")
            if (c.responseCode >= 400) throw failure(c)
            val json = JSONObject(c.text())
            Account(json.getString("access_token"), json.optString("username"))
        } finally {
            c.disconnect()
        }
    }

    /** The models this sign-in can use, without the server's "auto" router. */
    suspend fun models(token: String): List<Model> = io {
        val c = open("$BASE/models", token)
        try {
            if (c.responseCode >= 400) throw failure(c)
            val data = JSONObject(c.text()).optJSONArray("data") ?: JSONArray()
            (0 until data.length()).mapNotNull { i ->
                val m = data.optJSONObject(i) ?: return@mapNotNull null
                val id = m.optString("id")
                if (id.isEmpty() || id == "auto" || !m.optBoolean("available", true)) return@mapNotNull null
                val free = id.endsWith(":free") || m.optString("cost").equals("free", ignoreCase = true)
                Model(id, m.optString("name").ifEmpty { id }, free)
            }
        } finally {
            c.disconnect()
        }
    }

    /** Whether a relay's answer means "send it to the site instead": only answers from before anything was charged. */
    private fun refused(c: HttpURLConnection): Boolean {
        if (c.getHeaderField("x-scout-relay-fallback") != null) return true
        val status = c.responseCode
        return c.getHeaderField("x-scout-relay") == null && (status in intArrayOf(404, 405, 502, 503, 504) || status in 520..530)
    }

    /** Sends the chat to the relay, or to the site when the relay can't take it. The answer's status isn't checked yet. */
    private fun send(token: String, payload: ByteArray): HttpURLConnection {
        if (System.currentTimeMillis() >= relayDownUntil) {
            val c = open("$RELAY/chat/completions", token)
            try {
                c.post(payload, "application/json")
                if (!refused(c)) return c
            } catch (_: IOException) {
            }
            c.disconnect()
            relayDownUntil = System.currentTimeMillis() + RELAY_DOWN_MS
        }
        return open("$BASE/chat/completions", token).also { it.post(payload, "application/json") }
    }

    /** Streams one answer's text as it arrives. Cancelling the collector closes the connection. */
    fun chat(token: String, model: String, messages: List<ApiMessage>): Flow<String> = flow {
        val body = JSONObject()
            .put("model", model)
            .put("stream", true)
            .put("stream_options", JSONObject().put("include_usage", true))
            .put("messages", JSONArray(messages.map { JSONObject().put("role", it.role).put("content", it.content) }))
        val payload = body.toString().toByteArray()
        coroutineScope {
            var conn: HttpURLConnection? = null
            // A blocked read doesn't notice a cancel, so this closes the connection under it.
            val closer = launch {
                try {
                    awaitCancellation()
                } finally {
                    conn?.disconnect()
                }
            }
            try {
                val c = send(token, payload).also { conn = it }
                if (c.responseCode >= 400) throw failure(c)
                if (c.contentType?.contains("event-stream") != true) {
                    // Some upstreams ignore stream: true and answer in one piece.
                    val text = JSONObject(c.text()).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
                    if (text.isNotEmpty()) emit(text)
                } else {
                    c.inputStream.bufferedReader().use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            currentCoroutineContext().ensureActive()
                            val chunk = Sse.data(line)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: continue
                            chunk.optJSONObject("error")?.let { e ->
                                throw ApiException(e.optString("message").ifEmpty { "Stream error" }, e.optInt("code", 500))
                            }
                            val delta = chunk.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta") ?: continue
                            // A null content comes out of optString as the word "null".
                            if (!delta.isNull("content")) delta.optString("content").takeIf { it.isNotEmpty() }?.let { emit(it) }
                        }
                    }
                }
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive()
                throw ApiException(e.message ?: "The connection to ScoutCode was lost.", 0)
            } finally {
                closer.cancel()
            }
        }
    }.flowOn(Dispatchers.IO)
}
