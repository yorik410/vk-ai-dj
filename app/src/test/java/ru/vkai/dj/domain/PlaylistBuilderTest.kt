package ru.vkai.dj.domain

import org.junit.Assert.*
import org.junit.Test
import ru.vkai.dj.data.DemoCatalog

class PlaylistBuilderTest {
    @Test fun parsesCalm() {
        assertEquals(Mood.CALM, PlaylistBuilder.parse("спокойная музыка").mood)
    }
    @Test fun parsesEnergy() {
        assertEquals(Mood.ENERGETIC, PlaylistBuilder.parse("энергичная музыка").mood)
    }
    @Test fun noDuplicateIds() {
        val p = PlaylistBuilder.build(DemoCatalog.tracks, PlaylistRequest(Mood.NEUTRAL, 5, 12))
        assertEquals(p.size, p.map { it.id }.toSet().size)
    }
    @Test fun requestedLength() {
        assertEquals(8, PlaylistBuilder.build(DemoCatalog.tracks, PlaylistRequest(Mood.NEUTRAL, 5, 8)).size)
    }
    @Test fun emptyCatalog() {
        assertTrue(PlaylistBuilder.build(emptyList(), PlaylistRequest(Mood.CALM, 3, 10)).isEmpty())
    }
    @Test fun tracksAreSortedForCalm() {
        val p = PlaylistBuilder.build(DemoCatalog.tracks, PlaylistRequest(Mood.CALM, 2, 5))
        assertTrue(p.first().energy <= 4)
    }
}
