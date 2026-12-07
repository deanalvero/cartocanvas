package io.github.deanalvero.cartocanvas.tiles.ktor

internal class Recency<K> {
    private val order = LinkedHashMap<K, Unit>()

    val size: Int get() = order.size

    fun touch(key: K) {
        order.remove(key)
        order[key] = Unit
    }

    fun evict(limit: Int, isProtected: (K) -> Boolean): List<K> {
        val dropped = ArrayList<K>()
        val oldestFirst = order.keys.iterator()
        while (order.size > limit && oldestFirst.hasNext()) {
            val candidate = oldestFirst.next()
            if (isProtected(candidate)) continue
            oldestFirst.remove()
            dropped += candidate
        }
        return dropped
    }
}
