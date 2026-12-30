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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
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
            var token by remember { mutableStateOf(tokenStore.read().orEmpty()) }
            var accountName by remember { mutableStateOf("") }
            var ownerId by remember { mutableLongStateOf(0L) }
            var library by remember { mutableStateOf(emptyList<Track>()) }
            var playlist by remember { mutableStateOf(emptyList<Track>()) }
            var prompt by remember { mutableStateOf("Спокойная музыка для ночной поездки") }
            var playlistTitle by remember { mutableStateOf("VK AI DJ — временная подборка") }
            var created by remember { mutableStateOf<VkPlaylist?>(null) }
            var status by remember { mutableStateOf("Подключи совместимый токен сессии VK Музыки.") }
            var busy by remember { mutableStateOf(false) }

            fun runIo(block: suspend () -> Unit) {
                if (busy) return
                lifecycleScope.launch {
                    busy = true
                    try { block() } catch (e: Exception) {
                        status = e.message ?: "Неизвестная ошибка"
                    } finally { busy = false }
                }
            }

            MaterialTheme {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text("VK AI DJ", style = MaterialTheme.typography.headlineLarge)
                    Text("Генерация очереди из твоей медиатеки VK")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it; created = null },
                        label = { Text("Токен сессии VK Music") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy && token.isNotBlank(), onClick = {
                            runIo {
                                withContext(Dispatchers.IO) {
                                    val api = VkMusicApi(this@MainActivity, token.trim())
                                    val account = api.currentAccount()
                                    val tracks = api.loadLibrary(account.id)
                                    tokenStore.save(token.trim())
                                    withContext(Dispatchers.Main) {
                                        ownerId = account.id
                                        accountName = account.name
                                        library = tracks
                                        playlist = emptyList()
                                        created = null
                                        status = "Подключено: ${account.name}. Загружено треков: ${tracks.size}."
                                    }
                                }
                            }
                        }) { Text("Подключить") }
                        OutlinedButton(enabled = !busy, onClick = {
                            tokenStore.clear()
                            token = ""
                            accountName = ""
                            ownerId = 0L
                            library = emptyList()
                            playlist = emptyList()
                            created = null
                            status = "Токен удалён с устройства."
                        }) { Text("Отключить") }
                    }
                    if (accountName.isNotBlank()) {
                        Text("Аккаунт: $accountName · $ownerId", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(8.dp))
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
                            runIo {
                                val selected = PlaylistBuilder.build(library, PlaylistBuilder.parse(prompt))
                                if (selected.isEmpty()) error("Не удалось подобрать треки из медиатеки.")
                                playlist = selected
                                created = null
                                status = "Подобрано ${selected.size} треков. Создаю плейлист в VK…"

                                val api = VkMusicApi(this@MainActivity, token.trim())
                                val previous = tokenStore.readTemporaryPlaylist()
                                val result = withContext(Dispatchers.IO) {
                                    api.createPlaylist(ownerId, playlistTitle, selected)
                                }
                                // Save the new playlist before attempting cleanup of the previous one.
                                tokenStore.saveTemporaryPlaylist(result.ownerId, result.id)
                                var cleanupWarning: String? = null
                                if (previous != null && (previous.ownerId != result.ownerId || previous.playlistId != result.id)) {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            api.deletePlaylist(previous.ownerId, previous.playlistId)
                                        }
                                    } catch (e: Exception) {
                                        cleanupWarning = " Старый временный плейлист удалить не удалось: ${e.message}"
                                    }
                                }
                                created = result
                                try {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.url)))
                                    status = "Готово: создано ${selected.size} треков. Открываю VK Music.${cleanupWarning.orEmpty()} Если воспроизведение не началось автоматически, нажми Play."
                                } catch (e: Exception) {
                                    status = "Плейлист создан, но VK Music не открылся: ${e.message}.${cleanupWarning.orEmpty()}"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (busy) "Создаю и открываю…" else "Сгенерировать и запустить") }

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
                        Text("После подключения здесь появится подборка из реальных треков.")
                        Spacer(Modifier.weight(1f))
                    }
                    created?.let { result ->
                        TextButton(onClick = {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.url)))
                        }, modifier = Modifier.fillMaxWidth()) { Text("Открыть текущий плейлист ещё раз") }
                    }
                    HorizontalDivider()
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Каждая генерация создаёт отдельный плейлист VK AI DJ. Предыдущий временный плейлист удаляется после успешного создания нового. Автостарт зависит от поддержки deep link со стороны VK Music.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
