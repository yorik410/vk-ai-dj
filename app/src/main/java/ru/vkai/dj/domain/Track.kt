package ru.vkai.dj.domain

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val energy: Int,
    val moods: Set<Mood>
) {
    init { require(energy in 1..10) }
}

enum class Mood { CALM, ENERGETIC, DARK, MELANCHOLIC, NEUTRAL }
