package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL

object ExternalServices {

    val isSupabaseConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    val isGeminiConfigured: Boolean
        get() = BuildConfig.GEMINI_API_KEY.isNotBlank()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun generateSongwritingIdea(
        mode: String,
        title: String,
        lyrics: String,
        targetSection: String,
        actionType: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Gemini API key is not configured. Add GEMINI_API_KEY in the Secrets panel.")
            )
        }

        val actionDesc = if (actionType == "rephrase") {
            "REPHRASE/ALTERNATIVES for the existing section"
        } else {
            "GENERATE NEW CONTENT"
        }
        val prompt = """
            Act as an expert songwriter.
            Current Mode: $mode
            Song Title: $title
            Current Lyrics: $lyrics
            Target Section: ${targetSection.ifBlank { "General/New Section" }}
            Action Type: $actionDesc
            User Request/Style: $userPrompt
            Return ONLY the requested content (lyrics) without any conversational filler or preambles.
        """.trimIndent()

        runCatching {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("Content-Type", "application/json")
            }
            val body = buildJsonObject {
                put("contents", buildJsonArray {
                    add(buildJsonObject {
                        put("role", "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", prompt) })
                        })
                    })
                })
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("AI request failed ($code).")
            }
            val root = json.parseToJsonElement(responseText).jsonObject
            val candidateText = root["candidates"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("content")?.jsonObject
                ?.get("parts")?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content
                ?: ""
            com.example.domain.SongNormalization.cleanAIOutput(candidateText)
        }
    }
}
