package com.gbetton.ramonage.feature.update

/** A version of the app, "0.1.0" or "0.1.0.57" for the test app, compared number by number. */
data class AppVersion(private val numbers: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int = (0 until maxOf(numbers.size, other.numbers.size))
        .map { number(it).compareTo(other.number(it)) }
        .firstOrNull { it != 0 } ?: 0

    private fun number(index: Int) = numbers.getOrElse(index) { 0 }

    override fun toString(): String = numbers.joinToString(".")

    companion object {
        /** The version written in [text], null when it is not one. */
        fun parse(text: String): AppVersion? {
            val numbers = text.split('.').map { it.toIntOrNull()?.takeIf { number -> number >= 0 } ?: return null }
            return AppVersion(numbers)
        }
    }
}
