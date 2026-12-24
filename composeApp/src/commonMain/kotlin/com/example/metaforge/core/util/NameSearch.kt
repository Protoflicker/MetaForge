package com.example.metaforge.core.util

/** From here on a search is long enough to say who is meant. */
private const val CLEAR = 4

/**
 * Finds things by name, typed in a hurry. The beginning of the name counts most, then the beginning of a
 * later word, the initials, and letters anywhere in it. Names that are one mistake away follow after them,
 * and when nothing fits as typed, more mistakes are forgiven. What fits equally well keeps its order.
 */
fun <T> List<T>.searchByName(query: String, name: (T) -> String): List<T> {
    val typed = query.plain()
    if (typed.isEmpty()) return this
    val fitting = best { fit(typed, words(name(it))) }
    if (fitting.isNotEmpty() && typed.length < CLEAR) return fitting
    val close = best { mistakes(typed.heard(), words(name(it)).map { word -> word.heard() }) }
    return if (fitting.isEmpty()) close else fitting + (close.filter { mistakes(typed.heard(), words(name(it))) == 1 } - fitting.toSet())
}

/** What the enter key takes from a list that [searchByName] found: the only one, or the first after a few letters. */
fun <T> List<T>.meantBy(query: String): T? = if (size == 1 || query.plain().length >= CLEAR) firstOrNull() else null

private fun <T> List<T>.best(rate: (T) -> Int?): List<T> =
    mapNotNull { item -> rate(item)?.let { item to it } }.sortedBy { it.second }.map { it.first }

/** "Yi Sun-shin" is found by "sunshin" and "Chang'e" by "change". */
private fun String.plain() = lowercase().filter { it.isLetterOrDigit() }

/** Pharsa sounds like "farsa". */
private fun String.heard() = replace("ph", "f")

private fun words(name: String): List<String> =
    name.lowercase().replace("'", "").split(' ', '-', '.', '&').map { it.plain() }.filter { it.isNotEmpty() }

/** The name from each of its words on: "yisunshin", "sunshin", "shin". */
private fun List<String>.beginnings() = indices.map { drop(it).joinToString("") }

private fun fit(typed: String, words: List<String>): Int? {
    val beginnings = words.beginnings()
    return when {
        beginnings.isEmpty() -> null
        beginnings.first().startsWith(typed) -> 0
        beginnings.any { it.startsWith(typed) } -> 1
        words.size > 1 && typed.length > 1 && words.joinToString("") { it.take(1) }.startsWith(typed) -> 2
        typed in beginnings.first() -> 3
        else -> null
    }
}

/** How many letters have to change until [typed] begins the name, null when it is too many. */
private fun mistakes(typed: String, words: List<String>): Int? {
    if (typed.length < 3) return null
    val allowed = if (typed.length < 6) 1 else 2
    val fewest = words.beginnings().minOfOrNull { name ->
        (typed.length - allowed..typed.length + allowed).minOf { length -> distance(typed, name.take(length)) }
    } ?: return null
    if (fewest <= allowed) return fewest
    // Vowels left out: "wnwn" for Wanwan.
    val name = words.joinToString("")
    return if (name.first() == typed.first() && name.hasInOrder(typed)) allowed + 1 else null
}

private fun String.hasInOrder(letters: String): Boolean {
    var next = 0
    forEach { if (next < letters.length && it == letters[next]) next++ }
    return next == letters.length
}

/** Letters that are wrong, missing, too many or swapped with their neighbour. */
private fun distance(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) for (j in 0..b.length) d[i][j] = when {
        i == 0 -> j
        j == 0 -> i
        else -> {
            val swap = if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i - 2][j - 2] + 1 else Int.MAX_VALUE
            minOf(minOf(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1, swap)
        }
    }
    return d[a.length][b.length]
}
