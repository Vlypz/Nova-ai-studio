package com.vlypz.nova

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ModelClient {
    suspend fun chat(baseUrl: String, model: String, apiKey: String, userText: String): String =
        withContext(Dispatchers.IO) {
            require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
                "Masukkan URL endpoint model yang valid."
            }
            require(model.isNotBlank()) { "Nama model belum diisi." }
            val messages = JSONArray()
                .put(JSONObject().put("role", "system").put(
                    "content",
                    "You are NOVA, a careful software and game development assistant. Be practical and truthful. " +
                        "Never claim to have executed tools unless a tool result confirms it."
                ))
                .put(JSONObject().put("role", "user").put("content", userText))
            val body = JSONObject().put("model", model).put("messages", messages).put("stream", false)
            val connection = (URL(baseUrl.trimEnd('/') + "/chat/completions").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 90000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer " + apiKey)
            }
            try {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val detail = runCatching { JSONObject(raw).optString("error") }.getOrDefault(raw)
                    error("Model HTTP " + code + ": " + detail)
                }
                JSONObject(raw).getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("message").optString("content")
                    .ifBlank { "Model mengembalikan jawaban kosong." }
            } finally {
                connection.disconnect()
            }
        }
}
