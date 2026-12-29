package app.tvo.tv
import app.tvo.tv.data.*
import org.junit.Assert.*
import org.junit.Test
class StartedTest {
  private val d = 40 * 60000L
  private fun p(v: String, m: String, t: String, pos: Long, dur: Long, at: Long, s: Int? = null, e: Int? = null, n: String = m) = Progress(v, m, t, n, null, null, s, e, null, pos, dur, at)
  private fun v(m: String, s: Int, e: Int, r: String? = "2020-01-01") = Video("$m:$s:$e", "Ep $e", s, e, r, null, null)
  private val eps = listOf(v("a",1,1), v("a",1,2), v("a",1,3), v("a",2,1,"2099-01-01"), v("a",0,1))
  @Test fun film() {
    assertEquals(1, Started.list(listOf(p("m","m","movie",50,100,1))).size)
    assertEquals(0, Started.list(listOf(p("m","m","movie",90,100,1))).size)
    assertEquals(0, Started.list(listOf(p("m","m","movie",5000,d,1))).size)
  }
  @Test fun serie() {
    val fini = p("a:1:1","a","series",d*95/100,d,1,1,1)
    assertEquals(0, Started.list(listOf(fini)).size)
    val n = p("a:1:2","a","series",0,0,2,1,2)
    assertEquals("S1 : É2 · Épisode suivant", Started.label(Started.list(listOf(fini,n)).single()))
    assertEquals(1, Started.list(listOf(fini, n.copy(position=5000,duration=d))).size)
    assertEquals("retiré", 0, Started.list(listOf(fini, n.copy(duration=1))).size)
    assertEquals("S1 : É2 · reste 20 min", Started.label(p("a:1:2","a","series",d/2,d,2,1,2)))
  }
  @Test fun suivant() {
    fun f(s: Int, e: Int, at: Long) = p("a:$s:$e","a","series",d,d,at,s,e)
    val t = "2026-12-29"
    assertEquals("a:1:2", Started.nextEpisode(eps, f(1,1,1), listOf(f(1,1,1)), t)?.id)
    assertEquals("a:1:3", Started.nextEpisode(eps, f(1,1,5), listOf(f(1,1,5), f(1,2,2)), t)?.id)
    assertNull("pas encore sorti", Started.nextEpisode(eps, f(1,3,1), listOf(f(1,3,1)), t))
    assertEquals("a:2:1", Started.nextEpisode(eps, f(1,3,1), listOf(f(1,3,1)), "2099-01-02")?.id)
    assertEquals("a:1:2", Started.nextEpisode(eps, f(0,1,9), listOf(f(0,1,9), f(1,1,1)), t)?.id)
  }
  @Test fun maListe() {
    val st = listOf(p("m","m","movie",50,100,9), p("tt5","tt5","movie",50,100,8,n="Dune"))
    val lib = listOf(LibraryItem("tmdb:movie:1","movie","Dune",addedAt=3), LibraryItem("z","movie","Z",addedAt=2))
    assertEquals(listOf("m","tmdb:movie:1","z"), Started.myList(lib, st).map { it.id })
    assertEquals("tt5", Started.of(lib[0], st)?.metaId)
  }
  @Test fun ancienRetrait() {
    val a = p("a:1:1","a","series",d,d,5,1,1); val b = p("a:1:2","a","series",d,d,5,1,2)
    assertTrue(Started.removedBefore(a, listOf(a,b), 10)); assertTrue(Started.removedBefore(a, listOf(a), 10))
    assertFalse(Started.removedBefore(a, listOf(a), 5)); assertFalse(Started.removedBefore(a, listOf(a, b.copy(updatedAt=3)), 10))
    assertFalse(Started.removedBefore(a.copy(position=d-1), listOf(a), 10))
  }
}
