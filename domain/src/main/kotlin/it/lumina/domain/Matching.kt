package it.lumina.domain

import kotlin.random.Random

/** Display order is independent of the saved answer order. Keep the existing
 * format (partner text per original term) for drafts, attempts and reviews. */
class Matching(private val options: List<Option>, seed: Int) {
    private val random = Random(seed)
    val left = options.indices.shuffled(random)
    val right = options.indices.shuffled(random).let {
        if (it.size > 1 && it == left) it.drop(1) + it.first() else it
    }

    fun links(response: List<String>): Map<Int, Int> {
        val available = mutableMapOf<String, ArrayDeque<Int>>()
        options.forEachIndexed { index, option ->
            available.getOrPut(option.match) { ArrayDeque() }.addLast(index)
        }
        return buildMap {
            options.indices.forEach { index ->
                val value = response.getOrNull(index)
                if (!value.isNullOrBlank()) available[value]?.removeFirstOrNull()?.let { put(index, it) }
            }
        }
    }

    /** A tile has just one connection. Relinking frees both previous endpoints. */
    fun connect(links: Map<Int, Int>, term: Int, partner: Int?): List<String> {
        require(term in options.indices && (partner == null || partner in options.indices))
        return List(options.size) { index ->
            val to = if (index == term) partner else links[index]?.takeUnless { it == partner }
            to?.let { options[it].match }.orEmpty()
        }
    }
}
