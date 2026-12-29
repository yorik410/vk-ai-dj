package ru.vkai.dj.domain

import kotlin.math.abs

data class PlaylistRequest(
    val mood: Mood,
    val targetEnergy: Int,
    val length: Int
)

object PlaylistBuilder {
    fun parse(text: String): PlaylistRequest {
        val q = text.lowercase()
        val mood = when {
            listOf("энерг", "бодр", "разгон", "весел", "upbeat", "energy", "workout").any(q::contains) -> Mood.ENERGETIC
            listOf("темн", "мрач", "dark", "ноч").any(q::contains) -> Mood.DARK
            listOf("груст", "меланх", "sad", "melanch").any(q::contains) -> Mood.MELANCHOLIC
            listOf("спокой", "тих", "расслаб", "calm", "chill").any(q::contains) -> Mood.CALM
            else -> Mood.NEUTRAL
        }
        val energy = when (mood) {
            Mood.CALM -> 3
            Mood.ENERGETIC -> 9
            Mood.DARK -> 6
            Mood.MELANCHOLIC -> 4
            Mood.NEUTRAL -> 5
        }
        val length = Regex("(\\d+)\\s*(трек|пес|song|track)?")
            .find(q)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 40) ?: 12
        return PlaylistRequest(mood, energy, length)
    }

    fun build(catalog: List<Track>, request: PlaylistRequest): List<Track> {
        val ranked = catalog.distinctBy { it.id }.sortedBy { track ->
            abs(track.energy - request.targetEnergy) * 2 +
                if (request.mood != Mood.NEUTRAL && request.mood !in track.moods) 3 else 0
        }
        val result = mutableListOf<Track>()
        for (track in ranked) {
            if (result.size >= request.length) break
            if (result.lastOrNull()?.artist == track.artist &&
                ranked.any { it.artist != track.artist && it !in result }) continue
            result += track
        }
        if (result.size < request.length) {
            ranked.filterNot { it in result }
                .take(request.length - result.size)
                .forEach(result::add)
        }
        return result
    }
}
