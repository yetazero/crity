package com.yetazero.crity.settings

class Choice<T>(val id: String, val label: String, val value: T)

class Choices<T>(private val fallback: String) {
    @Volatile
    private var known: Map<String, Choice<T>> = emptyMap()

    val ids: List<String> get() = known.keys.toList()

    val all: Collection<Choice<T>> get() = known.values

    @Synchronized
    fun add(id: String, label: String, value: T) {
        require(id.matches(ID)) { "a Crity choice id is 1 to 64 letters, digits, '_', '.', ':' or '-': $id" }
        known = LinkedHashMap(known).also { it[id] = Choice(id, label, value) }
    }

    fun find(id: String): Choice<T>? = known[id]

    operator fun get(id: String): Choice<T> = known[id] ?: known.getValue(fallback)

    private companion object {
        val ID = Regex("[A-Za-z0-9_.:-]{1,64}")
    }
}
