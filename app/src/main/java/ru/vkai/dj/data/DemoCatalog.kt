package ru.vkai.dj.data

import ru.vkai.dj.domain.Mood
import ru.vkai.dj.domain.Track

object DemoCatalog {
    val tracks = listOf(
        Track("1", "Night Drive", "Glass Avenue", 3, setOf(Mood.DARK, Mood.CALM)),
        Track("2", "Afterglow", "Mira", 5, setOf(Mood.MELANCHOLIC)),
        Track("3", "Static Hearts", "Neon Youth", 8, setOf(Mood.ENERGETIC)),
        Track("4", "Blue Hour", "Kairo", 2, setOf(Mood.CALM, Mood.MELANCHOLIC)),
        Track("5", "Runaway Signal", "The Satellites", 9, setOf(Mood.ENERGETIC)),
        Track("6", "Empty Platform", "Northbound", 4, setOf(Mood.DARK)),
        Track("7", "Paper Moon", "Aster", 3, setOf(Mood.MELANCHOLIC)),
        Track("8", "No Sleep", "Vanta", 10, setOf(Mood.ENERGETIC, Mood.DARK)),
        Track("9", "Soft Focus", "Lune", 2, setOf(Mood.CALM)),
        Track("10", "Red Lines", "Low Season", 7, setOf(Mood.DARK)),
        Track("11", "Somewhere Else", "Mira", 5, setOf(Mood.NEUTRAL)),
        Track("12", "Daybreak", "Kairo", 6, setOf(Mood.NEUTRAL)),
        Track("13", "Cold City", "Glass Avenue", 4, setOf(Mood.DARK, Mood.MELANCHOLIC)),
        Track("14", "Fast Lane", "Neon Youth", 9, setOf(Mood.ENERGETIC)),
        Track("15", "Still Water", "Aster", 1, setOf(Mood.CALM)),
        Track("16", "New Shapes", "The Satellites", 7, setOf(Mood.NEUTRAL))
    )
}
