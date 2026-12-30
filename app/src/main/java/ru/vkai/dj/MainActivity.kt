package ru.vkai.dj

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.vk.id.AccessToken
import com.vk.id.VKID
import com.vk.id.VKIDAuthFail
import com.vk.id.auth.VKIDAuthCallback
import com.vk.id.logout.VKIDLogoutCallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.vkai.dj.data.TokenStore
import ru.vkai.dj.data.VkMusicApi
import ru.vkai.dj.data.VkPlaylist
import ru.vkai.dj.domain.PlaylistBuilder
import ru.vkai.dj.domain.Track

class MainActivity : ComponentActivity() {
    private val tokenStore by lazy { TokenStore(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var accessToken by remember { mutableStateOf(VKID.instance.accessToken?.token.orEmpty()) }
            var accountName by remember { mutableStateOf("") }
            var ownerId by remember { mutableLongStateOf(0L) }
            var library by remember { mutableStateOf(emptyList<Track>()) }
            var playlist by remember { mutableStateOf(emptyList<Track>()) }
            var prompt by remember { mutableStateOf("Спокойная музыка для ночной поездки") }
            var playlistTitle by remember { mutableStateOf("VK AI DJ — временная подборка") }
            var created by remember { mutableStateOf<VkPlaylist?>(null) }
            var status by remember {
                mutableStateOf(
                    if (accessToken.isBlank()) "Войди через VK ID, чтобы подключить медиатеку."
                    else "Сессия VK ID найдена. Нажми «Загрузить медиатеку»."
                )
            }
            var busy by remember { mutableStateOf(false) }

            fun loadAccountAndLibrary(tokenValue: String) {
                lifecycleScope.launch {
                    busy = true
                    status = "Проверяю доступ к VK Музыке и загружаю медиатеку…"
                    try {
                        val (account, tracks) = withContext(Dispatchers.IO) {
                            val api = VkMusicApi(this@MainActivity, tokenValue)
                            val account = api.currentAccount()
                            account to api.loadLibrary(account.id)
                        }
                        tokenStore.save(tokenValue)
                        accessToken = tokenValue
                        ownerId = account.id
                        accountName = account.name
                        library = tracks
                        playlist = emptyList()
                        created = null
                        status = "Подключено: ${account.name}. Загружено треков: ${tracks.size}."
                    } catch (e: Exception) {
                        status = "Вход через VK ID выполнен, но доступ к медиатеке не подтвердился: ${e.message}"
                    } finally {
                        busy = false
                    }
                }
            }

            MaterialTheme {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text("VK AI DJ", style = MaterialTheme.typography.headlineLarge)
                    Text("Генерация очереди из твоей медиатеки VK")
                    Spacer(Modifier.height(12.dp))

                    if (accessToken.isBlank()) {
                        Button(
                            enabled = !busy,
                            onClick = {
                                VKID.instance.authorize(
                                    this@MainActivity,
                                    object : VKIDAuthCallback {
                                        override fun onAuth(accessTokenResult: AccessToken) {
                                            loadAccountAndLibrary(accessTokenResult.token)
                                        }

                                        override fun onFail(fail: VKIDAuthFail) {
                                            status = "Не удалось войти через VK ID: ${fail.description}"
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Войти через VK ID") }
                    } else {
                        Text("Вход выполнен${if (accountName.isNotBlank()) ": $accountName" else ""}")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !busy,
                                onClick = { loadAccountAndLibrary(accessToken) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Загрузить медиатеку") }
                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    VKID.instance.logout(
                                        callback = object : VKIDLogoutCallback {
                                            override fun onSuccess() {
                                                tokenStore.clear()
                                                accessToken = ""
                                                ownerId = 0L
                                                accountName = ""
                                                library = emptyList()
                                                playlist = emptyList()
                                                created = null
                                                status = "Выход выполнен."
                                            }

                                            override fun onFail(fail: com.vk.id.logout.VKIDLogoutFail) {
                                                status = "Не удалось завершить сессию VK ID: ${fail.description}"
                                            }
                                        },
                                        lifecycleOwner = this@MainActivity
                                    )
                                }
                            ) { Text("Выйти") }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    if (ownerId > 0) {
                        Text("Аккаунт: $accountName · $ownerId", style = MaterialTheme.typography.bodyMedium)
                    }
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it; created = null },
                        label = { Text("Какую музыку хочется?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = playlistTitle,
                        onValueChange = { playlistTitle = it },
                        label = { Text("Название временного плейлиста") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = library.isNotEmpty() && !busy && ownerId > 0,
                        onClick = {
                            lifecycleScope.launch {
                                busy = true
                                try {
                                    val selected = PlaylistBuilder.build(library, PlaylistBuilder.parse(prompt))
                                    if (selected.isEmpty()) error("Не удалось подобрать треки из медиатеки.")
                                    playlist = selected
                                    created = null
                                    status = "Подобрано ${selected.size} треков. Создаю плейлист в VK…"

                                    val api = VkMusicApi(this@MainActivity, accessToken)
                                    val previous = tokenStore.readTemporaryPlaylist()
                                    val result = withContext(Dispatchers.IO) {
                                        api.createPlaylist(ownerId, playlistTitle, selected)
                                    }
                                    tokenStore.saveTemporaryPlaylist(result.ownerId, result.id)

                                    var cleanupWarning = ""
                                    if (previous != null &&
                                        (previous.ownerId != result.ownerId || previous.playlistId != result.id)
                                    ) {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                api.deletePlaylist(previous.ownerId, previous.playlistId)
                                            }
                                        } catch (e: Exception) {
                                            cleanupWarning = " Старый временный плейлист не удалён: ${e.message}"
                                        }
                                    }
                                    created = result
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.url)))
                                    status = "Готово: ${selected.size} треков. Плейлист открыт в VK Music. Нажми Play.$cleanupWarning"
                                } catch (e: Exception) {
                                    status = e.message ?: "Не удалось создать плейлист."
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "Обрабатываю…" else "Сгенерировать плейлист") }

                    if (playlist.isNotEmpty()) {
                        Text("Состав подборки: ${playlist.size} треков", style = MaterialTheme.typography.titleMedium)
                        LazyColumn(Modifier.weight(1f, fill = true)) {
                            items(playlist, key = { it.id }) { track ->
                                ListItem(
                                    headlineContent = { Text(track.title) },
                                    supportingContent = { Text("${track.artist} · энергия ${track.energy}") }
                                )
                            }
                        }
                    } else {
                        Text("После входа и загрузки медиатеки здесь появится подборка из реальных треков.")
                        Spacer(Modifier.weight(1f))
                    }
                    created?.let { result ->
                        TextButton(
                            onClick = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.url))) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Открыть текущий плейлист ещё раз") }
                    }
                    HorizontalDivider()
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Каждая генерация создаёт отдельный плейлист VK AI DJ. Предыдущий удаляется по сохранённым owner_id и playlist_id, только после успешного создания нового. Воспроизведение запускается вручную кнопкой Play.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
