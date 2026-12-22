package app.tvo.tv.data

/** Cache en mémoire limité : au-delà de [max] éléments, le moins récemment utilisé est retiré. Utilisable depuis plusieurs fils. */
class BoundedCache<K : Any, V : Any>(private val max: Int) {
    private val map = LinkedHashMap<K, V>(16, 0.75f, true)
    @Synchronized operator fun get(key: K): V? = map[key]
    @Synchronized operator fun set(key: K, value: V) {
        map[key] = value
        val it = map.entries.iterator()
        while (map.size > max && it.hasNext()) { it.next(); it.remove() }
    }
    @Synchronized fun clear() { map.clear() }
}
