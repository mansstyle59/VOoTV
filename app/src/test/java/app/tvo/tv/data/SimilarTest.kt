package app.tvo.tv.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SimilarTest {
    private fun o(s: String) = Json.parseToJsonElement(s) as JsonObject
    private fun c(id: Int, g: String, votes: Int = 500) = o("""{"id":$id,"genre_ids":[$g],"poster_path":"/p","original_language":"en","release_date":"2015-01-01","vote_count":$votes}""")
    private fun origin(id: Int, g: List<Int>) = o("""{"id":$id,"genres":[${g.joinToString { """{"id":$it}""" }}],"original_language":"en","release_date":"1995-01-01"}""")
    private fun ids(l: List<JsonObject>) = l.joinToString(",") { it["id"].toString() }

    @Test fun sameAsMobile() {
        val toy = origin(1, listOf(16, 12, 10751, 35))
        val heat = origin(2, listOf(28, 80, 18, 53))
        assertEquals("13,10", ids(Similar.rank(toy, listOf(c(10, "16,10751,35"), c(11, "16,35"), c(12, "12,10751"), c(13, "16,10751,12")), listOf(c(14, "16,10751", 3)), true)))
        assertEquals("20,24,25", ids(Similar.rank(heat, listOf(c(20, "80,53,18"), c(21, "35"), c(22, "16,28"), c(23, "18"), c(24, "28,80"), c(1000, "80,27,53")), listOf(c(25, "28,80,53"), c(26, "18,10749")), false)))
        assertEquals("", ids(Similar.rank(heat, listOf(c(20, "80,53,18")), emptyList(), true)))
    }
}
