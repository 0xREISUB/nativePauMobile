package com.kampus.pau.data

import android.util.Log
import com.kampus.pau.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(message: String, val code: String? = null) : Exception(message)

/**
 * mobil.pau.edu.tr JSON API'si. Sitenin kendi istemcisiyle aynı istekleri atar:
 * POST /api?apitype=base, gövde {type, authKey?, ...parametreler}.
 */
object PauApi {
    private const val ENDPOINT = "https://mobil.pau.edu.tr/api?apitype=base"
    private const val ORIGIN = "https://mobil.pau.edu.tr"
    private const val TAG = "PauApi"

    suspend fun call(
        type: String,
        params: Map<String, Any?> = emptyMap(),
        authKey: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().put("type", type)
        if (authKey != null) body.put("authKey", authKey)
        for ((k, v) in params) body.put(k, v ?: JSONObject.NULL)

        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Origin", ORIGIN)
            setRequestProperty("x-device-token", "")
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (BuildConfig.LOG_API && !type.contains("Login")) {
                val safe = text.replace(Regex("\"authKey\"\\s*:\\s*\"[^\"]*\""), "\"authKey\":\"***\"")
                Log.d(TAG, "$type -> $code ${safe.take(3000)}")
            }

            when {
                code == 429 -> throw ApiException("Çok fazla istek gönderildi, biraz bekle.", "429")
                code !in 200..299 -> {
                    val msg = runCatching {
                        val j = JSONObject(text)
                        j.optJSONObject("responseStatus")?.optString("message")?.takeIf { it.isNotBlank() }
                            ?: j.optString("message").takeIf { it.isNotBlank() }
                            ?: j.optString("error").takeIf { it.isNotBlank() }
                    }.getOrNull()
                    throw ApiException(msg ?: "Sunucu hatası ($code)", code.toString())
                }
                else -> JSONObject(text)
            }
        } finally {
            conn.disconnect()
        }
    }
}

val JSONObject.errorCode: String get() = optJSONObject("responseStatus")?.optString("errorCode").orEmpty()
val JSONObject.message: String get() = optJSONObject("responseStatus")?.optString("message").orEmpty()
val JSONObject.ok: Boolean get() = errorCode == "00"
