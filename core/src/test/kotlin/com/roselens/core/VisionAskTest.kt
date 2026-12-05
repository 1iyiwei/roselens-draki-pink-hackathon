package com.roselens.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionAskTest {
    private val pink = Rgb(1.0, 186 / 255.0, 1.0)

    private fun chat(content: String) =
        JSONObject().put(
            "choices",
            org.json.JSONArray().put(JSONObject().put("message", JSONObject().put("content", content))),
        ).toString()

    @Test
    fun `request goes to chat completions with key, model, prompt and image`() {
        var seenUrl = ""
        var seenHeaders = emptyMap<String, String>()
        var seenBody = ""
        val ask = VisionAsk(AiConfig("https://router.example/v1/", "k-123", "some-model")) { url, h, body ->
            seenUrl = url; seenHeaders = h; seenBody = body
            200 to chat("""{"color":"Pink","family":"pink","object":"mug","answer":"Pink: a mug."}""")
        }
        val result = ask.describeTap(byteArrayOf(1, 2, 3), pink)

        assertEquals("https://router.example/v1/chat/completions", seenUrl)
        assertEquals("Bearer k-123", seenHeaders["Authorization"])
        val body = JSONObject(seenBody)
        assertEquals("some-model", body.getString("model"))
        val user = body.getJSONArray("messages").getJSONObject(1).getJSONArray("content")
        assertTrue(user.getJSONObject(0).getString("text").contains("#FFBAFF"))
        assertEquals(
            "data:image/jpeg;base64,AQID",
            user.getJSONObject(1).getJSONObject("image_url").getString("url"),
        )
        assertEquals(AskResult("Pink", "pink", "mug", "Pink: a mug."), result)
    }

    @Test
    fun `no key means no request`() {
        val ask = VisionAsk(AiConfig(apiKey = "")) { _, _, _ -> error("must not be called") }
        assertThrows(AskException::class.java) { ask.describeTap(byteArrayOf(), pink) }
    }

    @Test
    fun `json wrapped in prose or code fences is still read`() {
        val r = VisionAsk.parseResponse(chat("Sure!\n```json\n{\"color\":\"Teal\",\"object\":\"cup\"}\n```"))
        assertEquals("Teal", r.color)
        assertEquals("Teal: cup", r.answer)
    }

    @Test
    fun `plain prose becomes the answer`() {
        val r = VisionAsk.parseResponse(chat("It is a red apple."))
        assertEquals("It is a red apple.", r.answer)
        assertNull(r.color)
    }

    @Test
    fun `errors become readable messages`() {
        val ask = VisionAsk(AiConfig(apiKey = "k")) { _, _, _ -> 401 to """{"error":{"message":"bad key"}}""" }
        val e = assertThrows(AskException::class.java) { ask.describeTap(byteArrayOf(), pink) }
        assertEquals("The AI service rejected the API key", e.message)
        assertEquals(
            "AI request failed (400): image too large",
            VisionAsk.errorMessage(400, """{"error":{"message":"image too large"}}"""),
        )
        assertThrows(AskException::class.java) { VisionAsk.parseResponse("not json") }
    }
}
