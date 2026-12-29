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
import ru.vkai.dj.data.DemoCatalog
import ru.vkai.dj.domain.PlaylistBuilder
import ru.vkai.dj.domain.Track

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var prompt by remember { mutableStateOf("Спокойная музыка для ночной поездки") }
            var playlist by remember { mutableStateOf(emptyList<Track>()) }
            MaterialTheme {
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Text("VK AI DJ", style = MaterialTheme.typography.headlineLarge)
                    Text("Опиши настроение — подберём последовательность треков из каталога.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Какую музыку хочется?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            playlist = PlaylistBuilder.build(
                                DemoCatalog.tracks,
                                PlaylistBuilder.parse(prompt)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Собрать плейлист") }

                    if (playlist.isNotEmpty()) {
                        Text("Подборка · ${playlist.size} треков", style = MaterialTheme.typography.titleLarge)
                        LazyColumn(Modifier.weight(1f)) {
                            items(playlist) { track ->
                                ListItem(
                                    headlineContent = { Text(track.title) },
                                    supportingContent = { Text("${track.artist} · энергия ${track.energy}") }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val intent = packageManager.getLaunchIntentForPackage("com.vk.music")
                                if (intent != null) startActivity(intent)
                                else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://vk.com/music")))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Открыть VK Музыку") }
                    } else {
                        Spacer(Modifier.height(12.dp))
                        Text("Демо-режим: пока используются тестовые треки. Подключение библиотеки VK и передача очереди — следующий этап.")
                    }
                }
            }
        }
    }
}
