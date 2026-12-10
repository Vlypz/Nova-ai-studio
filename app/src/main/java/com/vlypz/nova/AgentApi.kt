package com.vlypz.nova

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object AgentApi {
    suspend fun capabilities(baseUrl: String, token: String): String =
        request(baseUrl, token, "/v1/capabilities", "GET", null)

    suspend fun launchApp(baseUrl: String, token: String, app: String): String =
        request(baseUrl, token, "/v1/apps/launch", "POST", JSONObject().put("app", app))

    suspend fun unityEditors(baseUrl: String, token: String): String =
        request(baseUrl, token, "/v1/unity/editors", "GET", null)

    suspend fun unityMcpConnect(baseUrl: String, token: String): String =
        request(baseUrl, token, "/v1/unity/mcp/connect", "POST", JSONObject())

    suspend fun unityMcpTools(baseUrl: String, token: String): String =
        request(baseUrl, token, "/v1/unity/mcp/tools", "GET", null)

    suspend fun unityMcpDisconnect(baseUrl: String, token: String): String =
        request(baseUrl, token, "/v1/unity/mcp/disconnect", "POST", JSONObject())

    suspend fun unityMcpCall(baseUrl: String, token: String, toolName: String, arguments: JSONObject): String =
        request(
            baseUrl, token, "/v1/unity/mcp/call", "POST",
            JSONObject().put("name", toolName).put("arguments", arguments).put("confirm_execution", true)
        )

    private suspend fun request(
        baseUrl: String, token: String, path: String, method: String, body: JSONObject?
    ): String = withContext(Dispatchers.IO) {
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "Alamat agent harus diawali http:// atau https://"
        }
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5000
            readTimeout = 10000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = runCatching { JSONObject(response).optString("error") }.getOrDefault(response)
                error("Agent HTTP " + code + ": " + detail)
            }
            response
        } finally {
            connection.disconnect()
        }
    }
}
