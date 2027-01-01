package io.github.aleixrodriala.newtube.services.remote

import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/**
 * SmartTube / YouTube TV Lounge code pairing client with strict code validation.
 */
class TvRemotePairingClient(
    private val httpClient: ServiceHttpClient = ServiceHttpClient(),
) {
    @Throws(IOException::class)
    fun pairWithCode(rawCode: String): PairedTvDevice {
        val code = normalizePairingCode(rawCode)
            ?: throw IOException("Enter a valid 12-digit TV link code")
        val body = "pairing_code=${URLEncoder.encode(code, "UTF-8")}"
        val response = httpClient.postForm(GET_SCREEN_URL, body)
        if (!response.isSuccessful) {
            throw IOException("TV pairing failed (HTTP ${response.code})")
        }
        return parsePairedDevice(response.body)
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
