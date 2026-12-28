package app.tvo.tv.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class TitleMatchTest {
    private fun c(id: Int, t: String, d: String, pop: Int, orig: String = t) =
        Json.parseToJsonElement("""{"id":$id,"title":"$t","original_title":"$orig","release_date":"$d","popularity":$pop,"poster_path":"/p"}""") as JsonObject
    private fun r(l: List<JsonObject>, t: String, y: Int?, recent: Boolean = false) = TitleMatch.pick(l, t, y, false, recent, true, 2026)

    @Test fun sameAsMobile() {
        assertEquals("Dune" to 2021, TitleMatch.clean("Dune (2021) VF", null))
        assertEquals("Mission : Impossible" to null, TitleMatch.clean("Mission : Impossible - VOSTFR", null))
        assertEquals("Lupin" to null, TitleMatch.clean("Lupin - Saison 3", null))
        assertEquals("Blade Runner 2049" to null, TitleMatch.clean("Blade Runner 2049", null))
        assertEquals("Gladiator II" to null, TitleMatch.clean("Gladiator II [HD] TrueFrench", null))
        assertEquals("2", r(listOf(c(1, "Dune", "1984-01-01", 20), c(2, "Dune", "2021-01-01", 90)), "Dune", 2021))
        assertEquals("2", r(listOf(c(1, "Nosferatu", "1922-01-01", 30), c(2, "Nosferatu", "2025-01-01", 20)), "Nosferatu", null, true))
        assertEquals(null, r(listOf(c(1, "Home", "2009-01-01", 20), c(2, "Home", "2015-01-01", 25)), "Home", null))
        assertEquals(null, r(listOf(c(1, "Avatar : de feu et de cendres", "2025-01-01", 90)), "Avatar", 2025))
        assertEquals("1", r(listOf(c(1, "Le Parrain", "1972-01-01", 90, "The Godfather")), "The Godfather", 1972))
        assertEquals("1", r(listOf(c(1, "Amélie", "2001-01-01", 9)), "amelie", null))
        assertEquals(null, r(listOf(c(1, "Autre chose", "2025-01-01", 99)), "Introuvable", 2025))
    }
}
