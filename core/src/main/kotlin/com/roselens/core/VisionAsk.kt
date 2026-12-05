package com.roselens.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Where to send vision requests. Any OpenAI-compatible chat-completions endpoint works:
 * OpenAI itself, or a router such as NYTE TrustedRouter (no prompt logging).
 */
data class AiConfig(
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val model: String = "gpt-4.1-mini",
) {
    val enabled: Boolean get() = apiKey.isNotBlank()
}

/** What a tap asks: the colour at the spot, or what the object there is. */
enum class AskKind(val label: String) {
    COLOR("Color"),
    OBJECT("Object"),
}

/**
 * What the model says about the tapped spot. [answer] is always present. Colour asks
 * fill [color] and [family]; object asks fill [detail] (readable text, purpose).
 */
data class AskResult(
    val color: String?,
    val family: String?,
    val obj: String?,
    val answer: String,
    val detail: String? = null,
)

class AskException(message: String) : Exception(message)

/** Sends a POST with a JSON body and returns (status, body). Swappable for tests. */
fun interface HttpTransport {
    fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String>
}

/** Blocking HTTP via HttpURLConnection, which exists on both the JVM and Android. */
class UrlTransport(private val timeoutMillis: Int = 20_000) : HttpTransport {
    override fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMillis
            conn.readTimeout = timeoutMillis
            conn.doOutput = true
            headers.forEach(conn::setRequestProperty)
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            return code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Asks a vision-language model to name the colour and object the user tapped. The image
 * is a crop of the *unfiltered* camera frame with the tapped spot inside a black and
 * white ring, so the model sees true colours whatever view the user has on screen.
 */
class VisionAsk(private val config: AiConfig, private val transport: HttpTransport = UrlTransport()) {

    fun describeTap(jpeg: ByteArray, sampled: Rgb, kind: AskKind = AskKind.COLOR): AskResult {
        if (!config.enabled) throw AskException("No API key")
        val (code, body) = transport.post(
            config.baseUrl.trimEnd('/') + "/chat/completions",
            mapOf("Authorization" to "Bearer ${config.apiKey}", "Content-Type" to "application/json"),
            requestBody(jpeg, sampled, kind),
        )
        if (code !in 200..299) throw AskException(errorMessage(code, body))
        return parseResponse(body)
    }

    fun requestBody(jpeg: ByteArray, sampled: Rgb, kind: AskKind = AskKind.COLOR): String {
        val dataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg)
        val user = JSONArray()
            .put(JSONObject().put("type", "text").put("text", userPrompt(sampled, kind)))
            .put(
                JSONObject().put("type", "image_url")
                    // Object asks may need to read small text, so they get the full image.
                    .put("image_url", JSONObject().put("url", dataUrl).put("detail", if (kind == AskKind.OBJECT) "high" else "low")),
            )
        return JSONObject()
            .put("model", config.model)
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", systemPrompt(kind)))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
            .toString()
    }

    companion object {
        val SYSTEM_PROMPT = """
            You help people with color vision deficiency name colors in their phone camera view.
            The user tapped one spot. In the image it is the center of a thin black-and-white ring;
            the ring is a marker, not part of the scene. Name the color of the surface inside the
            ring as a person with typical color vision would, correcting for lighting and white
            balance, and name the object it belongs to.
            Reply with JSON only: {"color": common color name of 1-3 words,
            "family": one of red, orange, yellow, green, blue, purple, pink, brown, gray, black, white,
            "object": short noun phrase, "answer": one sentence under 20 words naming the color and
            the object, for example "Dusty rose: the cover of the paperback."}
            Never mention the ring or the marker in the answer.
        """.trimIndent()

        val OBJECT_PROMPT = """
            You help people with low or blurry vision (for example myopia or presbyopia) identify
            things in their phone camera view. The user tapped one spot. In the image it is the
            center of a thin black-and-white ring; the ring is a marker, not part of the scene.
            Name the object inside the ring as specifically as you can (brand, kind, or what it
            shows), and give the single most useful detail: short readable text on it, or what it
            is for. Do not guess text you cannot read.
            Reply with JSON only: {"object": short noun phrase, "detail": under 15 words or empty,
            "answer": one sentence under 20 words, for example "A can of black beans, low sodium."}
            Never mention the ring or the marker in the answer.
        """.trimIndent()

        fun systemPrompt(kind: AskKind) = if (kind == AskKind.OBJECT) OBJECT_PROMPT else SYSTEM_PROMPT

        fun userPrompt(sampled: Rgb, kind: AskKind = AskKind.COLOR): String {
            if (kind == AskKind.OBJECT) return "What is the object inside the ring?"
            val near = ColorNames.nearest(sampled)
            return "The camera's average pixel color inside the ring is ${ColorNames.hex(sampled)} " +
                "(nearest basic name: ${near.name}). Treat it as evidence; lighting may shift it."
        }

        /** Reads the model's JSON; if it sent prose instead, the prose becomes the answer. */
        fun parseResponse(body: String): AskResult {
            val content = try {
                JSONObject(body).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content", "")
            } catch (e: Exception) {
                throw AskException("Unexpected response from the model")
            }.trim()
            if (content.isEmpty()) throw AskException("The model returned no answer")

            val start = content.indexOf('{')
            val end = content.lastIndexOf('}')
            val json = if (start >= 0 && end > start) {
                runCatching { JSONObject(content.substring(start, end + 1)) }.getOrNull()
            } else {
                null
            } ?: return AskResult(null, null, null, content)

            fun field(k: String) = json.optString(k, "").trim().takeIf { it.isNotEmpty() }
            val color = field("color")
            val obj = field("object")
            val answer = field("answer")
                ?: listOfNotNull(color, obj).joinToString(": ").ifEmpty { content }
            return AskResult(color, field("family"), obj, answer, field("detail"))
        }

        fun errorMessage(code: Int, body: String): String {
            val detail = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull()
            return when (code) {
                401, 403 -> "The AI service rejected the API key"
                429 -> "The AI service is busy or out of credit"
                else -> "AI request failed ($code)" + (detail?.let { ": ${it.take(120)}" } ?: "")
            }
        }
    }
}
