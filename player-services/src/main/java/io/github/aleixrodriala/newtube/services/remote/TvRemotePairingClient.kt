package io.github.aleixrodriala.newtube.services.remote

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * SmartTube / YouTube TV Lounge code pairing client with strict code validation.
 */
class TvRemotePairingClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
) {
    @Throws(IOException::class)
    fun pairWithCode(rawCode: String): PairedTvDevice {
        val code = normalizePairingCode(rawCode)
            ?: throw IOException("Enter a valid 12-digit TV link code")
        val formBody = FormBody.Builder()
            .add("pairing_code", code)
            .build()
        val request = Request.Builder()
            .url(GET_SCREEN_URL)
            .post(formBody)
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("TV pairing failed (HTTP ${response.code})")
            }
            val bodyStr = response.body.string()
            return parsePairedDevice(bodyStr)
        }
    }

    companion object {
        const val GET_SCREEN_URL = "https://www.youtube.com/api/lounge/pairing/get_screen"
        const val GET_LOUNGE_TOKEN_URL = "https://www.youtube.com/api/lounge/pairing/get_lounge_token_batch"

        fun normalizePairingCode(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val digitsOnly = raw.filter { it.isDigit() }
            return if (digitsOnly.length == 12) digitsOnly else null
        }

        fun formatPairingCode(raw: String?): String {
            val digits = normalizePairingCode(raw) ?: return raw.orEmpty()
            return digits.chunked(3).joinToString("-")
        }

        fun parsePairedDevice(json: String): PairedTvDevice {
            val root = JSONObject(json)
            val screen = root.optJSONObject("screen") ?: root
            val screenId = screen.optString("screenId", "")
            val token = screen.optString("loungeToken", "")
            val name = screen.optString("name", "SmartTube TV")
            if (screenId.isEmpty()) {
                throw IOException("Pairing response missing screenId")
            }
            return PairedTvDevice(
                screenId = screenId,
                loungeToken = token,
                deviceName = name,
            )
        }
    }
}
