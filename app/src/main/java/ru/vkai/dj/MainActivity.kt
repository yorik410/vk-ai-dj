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
import ru.vkai.dj.data.VkApiException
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
            var playlistTitle by remember { mutableStateOf("Подборка от VK AI DJ") }
            var created by remember { mutableStateOf<VkPlaylist?>(null) }
            var status by remember { mutableStateOf("Вставь совместимый токен VK Музыки и подключи библиотеку.") }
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
                    Text("Подборка из твоей медиатеки VK")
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
                                    tokenStore.save(token)
                                    val api = VkMusicApi(this@MainActivity, token.trim())
                                    val account = api.currentAccount()
                                    val tracks = api.loadLibrary(account.id)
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
                    Button(
                        enabled = library.isNotEmpty() && !busy,
                        onClick = {
                            playlist = PlaylistBuilder.build(library, PlaylistBuilder.parse(prompt))
                            created = null
                            status = "Подборка составлена из твоей библиотеки."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Собрать плейлист") }

                    if (playlist.isNotEmpty()) {
                        OutlinedTextField(
                            value = playlistTitle,
                            onValueChange = { playlistTitle = it; created = null },
                            label = { Text("Название плейлиста VK") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Треков: ${playlist.size}", style = MaterialTheme.typography.titleMedium)
                        LazyColumn(Modifier.weight(1f, fill = true)) {
                            items(playlist, key = { it.id }) { track ->
                                ListItem(
                                    headlineContent = { Text(track.title) },
                                    supportingContent = { Text("${track.artist} · энергия ${track.energy}") }
                                )
                            }
                        }
                        Button(
                            enabled = !busy && ownerId > 0 && created == null,
                            onClick = {
                                runIo {
                                    val result = withContext(Dispatchers.IO) {
                                        VkMusicApi(this@MainActivity, token.trim())
                                            .createPlaylist(ownerId, playlistTitle, playlist)
                                    }
                                    created = result
                                    status = "Плейлист создан в VK. Открой его кнопкой ниже."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (busy) "Создаю…" else "Создать плейлист в VK") }

                        created?.let { result ->
                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(result.url))
                                    startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Открыть созданный плейлист в VK") }
                        }
                    } else {
                        Text("После подключения здесь появится подборка из реальных треков.")
                        Spacer(Modifier.weight(1f))
                    }
                    if (status.isNotBlank()) {
                        HorizontalDivider()
                        Text(status, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Важно: VK Music API не публичный. Поддерживаются только совместимые токены сессии VK Music; обычный токен публичного VK-приложения может не подойти. Не отправляй токен никому.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
