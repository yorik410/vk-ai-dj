package ru.vkai.dj.data

import android.os.Build
import android.provider.Settings
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import ru.vkai.dj.domain.Track
import ru.vkai.dj.domain.Mood

data class VkAccount(val id: Long, val name: String)
data class VkPlaylist(val ownerId: Long, val id: Long, val title: String, val url: String)

class VkApiException(message: String) : Exception(message)

class VkMusicApi(private val context: Context, private val token: String) {
    companion object {
        private const val API = "https://api.vk.ru/method/"
        private const val MUSIC_VERSION = "8.154"
    }

    private val deviceId: String
        get() = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            .orEmpty().ifBlank { "android-device" } + ":android"

    private fun call(method: String, params: Map<String, String>, version: String = MUSIC_VERSION): JSONObject {
        val values = linkedMapOf(
            "access_token" to token,
            "v" to version,
            "lang" to "ru",
            "device_id" to deviceId
        ).apply { putAll(params) }
        val body = values.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }
        val connection = (URL(API + method).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-VK-Android-Client", "new")
            setRequestProperty("Referer", "https://id.vk.ru")
            setRequestProperty("Origin", "https://id.vk.ru")
            setRequestProperty(
                "User-Agent",
                "VKAndroidApp/8.154 (Android ${Build.VERSION.RELEASE}; SDK ${Build.VERSION.SDK_INT}; " +
                    "${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}; ${Build.MANUFACTURER} ${Build.MODEL}; ru; 1080x2400)"
            )
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = JSONObject(text)
            val error = json.optJSONObject("error")
            if (error != null) {
                val code = error.optInt("error_code", -1)
                val message = error.optString("error_msg", "VK API error")
                throw VkApiException("VK API $code: $message")
            }
            if (!json.has("response")) throw VkApiException("VK вернул неожиданный ответ.")
            return json.getJSONObjectOrArrayWrapper("response")
        } catch (e: VkApiException) {
            throw e
        } catch (e: Exception) {
            throw VkApiException("Не удалось связаться с VK: ${e.message ?: "ошибка сети"}")
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.getJSONObjectOrArrayWrapper(key: String): JSONObject {
        val value = opt(key)
        return when (value) {
            is JSONObject -> value
            is JSONArray -> JSONObject().put("_array", value)
            is Number -> JSONObject().put("_number", value)
            else -> JSONObject()
        }
    }

    fun currentAccount(): VkAccount {
        val response = call("users.get", mapOf("fields" to "first_name,last_name"))
        val users = response.optJSONArray("_array") ?: throw VkApiException("VK не вернул профиль пользователя.")
        val user = users.optJSONObject(0) ?: throw VkApiException("Не удалось прочитать профиль VK.")
        val id = user.optLong("id")
        if (id <= 0) throw VkApiException("VK вернул некорректный ID пользователя.")
        return VkAccount(id, listOf(user.optString("first_name"), user.optString("last_name")).filter { it.isNotBlank() }.joinToString(" "))
    }

    fun loadLibrary(ownerId: Long, maxTracks: Int = 1000): List<Track> {
        val result = mutableListOf<Track>()
        var offset = 0
        while (result.size < maxTracks) {
            val page = call("audio.get", mapOf("count" to "200", "offset" to offset.toString(), "extended" to "1"))
            val items = page.optJSONArray("items") ?: break
            if (items.length() == 0) break
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val id = item.optLong("id")
                val trackOwner = item.optLong("owner_id")
                val title = item.optString("title").trim()
                val artist = item.optString("artist").trim()
                if (id <= 0 || trackOwner == 0L || title.isBlank()) continue
                val text = "${title} ${artist}".lowercase()
                val moods = buildSet {
                    if (listOf("calm", "chill", "ambient", "тихо", "спокой", "акуст").any(text::contains)) add(Mood.CALM)
                    if (listOf("dark", "night", "драйв", "metal", "hard", "энерг", "punk", "rock").any(text::contains)) add(Mood.ENERGETIC)
                    if (listOf("dark", "дожд", "ноч", "shadow", "тень").any(text::contains)) add(Mood.DARK)
                    if (listOf("sad", "груст", "alone", "lonely", "melanch", "тоска").any(text::contains)) add(Mood.MELANCHOLIC)
                    if (isEmpty()) add(Mood.NEUTRAL)
                }
                val energy = when {
                    Mood.CALM in moods -> 2
                    Mood.MELANCHOLIC in moods -> 4
                    Mood.ENERGETIC in moods -> 9
                    Mood.DARK in moods -> 6
                    else -> 5
                }
                result += Track(
                    id = "${trackOwner}_${id}",
                    title = title,
                    artist = artist.ifBlank { "Неизвестный исполнитель" },
                    energy = energy,
                    moods = moods,
                    ownerId = trackOwner,
                    audioId = id,
                    accessKey = item.optString("access_key").takeIf { it.isNotBlank() && it != "null" }
                )
                if (result.size >= maxTracks) break
            }
            offset += items.length()
            if (items.length() < 200) break
        }
        return result
    }

    /** Create a real playlist and fill it using VK Music's private mobile API. */
    fun createPlaylist(ownerId: Long, title: String, tracks: List<Track>): VkPlaylist {
        if (tracks.isEmpty()) throw VkApiException("Нельзя создать пустой плейлист.")
        val response = call(
            "audio.createPlaylist",
            mapOf(
                "owner_id" to ownerId.toString(),
                "title" to title.take(100),
                "description" to "Временная подборка, созданная VK AI DJ"
            )
        )
        val playlistObject = response.optJSONObject("playlist") ?: response
        val playlistId = playlistObject.optLong("id").takeIf { it > 0 }
            ?: playlistObject.optLong("playlist_id").takeIf { it > 0 }
            ?: throw VkApiException("VK создал ответ без ID плейлиста.")
        val playlistOwner = playlistObject.optLong("owner_id").takeIf { it != 0L } ?: ownerId
        val result = VkPlaylist(
            ownerId = playlistOwner,
            id = playlistId,
            title = playlistObject.optString("title").takeIf { it.isNotBlank() && it != "null" } ?: title,
            url = "https://vk.com/music/playlist/${playlistOwner}_${playlistId}"
        )
        try {
            tracks.chunked(50).forEach { chunk ->
                val ids = chunk.joinToString(",") { track ->
                    "${track.ownerId}_${track.audioId}" + (track.accessKey?.let { "_$it" } ?: "")
                }
                call(
                    "audio.addToPlaylist",
                    mapOf("owner_id" to result.ownerId.toString(), "playlist_id" to result.id.toString(), "audio_ids" to ids)
                )
            }
        } catch (e: Exception) {
            runCatching { deletePlaylist(result.ownerId, result.id) }
            throw VkApiException("Плейлист создан, но VK не принял добавление треков. Временный плейлист удалён. Причина: ${e.message}")
        }
        return result
    }

    fun deletePlaylist(ownerId: Long, playlistId: Long) {
        if (ownerId <= 0 || playlistId <= 0) return
        call("audio.deletePlaylist", mapOf("owner_id" to ownerId.toString(), "playlist_id" to playlistId.toString()))
    }
}
