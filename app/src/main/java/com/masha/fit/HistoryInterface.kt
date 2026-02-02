package com.masha.fit

object HistoryInterface {
    private val stack = LinkedHashSet<String>()

    fun push(url: String) {
        stack.remove(url)
        stack.add(url)
    }

    fun pop(): String? {
        val last = stack.lastOrNull()
        if (last != null) stack.remove(last)
        return last
    }

    fun peek(): String? = stack.lastOrNull()

    fun size(): Int = stack.size
}
