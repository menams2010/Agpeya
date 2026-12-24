package com.mina.agpeya

internal data class DaySchedule(
    val keys: List<String>,
    val times: Map<String, String>,
    val currentKey: String,
    val nextKey: String,
    val minutesUntilNext: Int,
    val passedKeys: Set<String>,
    /** The keys by time from the start of the day; differs from [keys] when the user has moved an hour. */
    val timeline: List<String> = keys,
) {
    val currentIndex: Int get() = keys.indexOf(currentKey).coerceAtLeast(0)
    /** The hour [steps] after the current one by time (negative: before it), going round the day. */
    fun keyFromCurrent(steps: Int): String = timeline[(timeline.indexOf(currentKey) + steps).mod(timeline.size)]
    val completedCount: Int get() = passedKeys.size + 1
}

internal fun parseMinutes(time: String): Int? {
    val parts = time.split(':')
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour * 60 + minute
}

/**
 * The prayer day starts at the first prayer (Prime), not at midnight, so midnight watches belong to
 * the end of the day. The current prayer is the latest one at or after the day start and before now.
 */
internal fun daySchedule(prayers: List<Pair<String, String>>, nowMinutes: Int): DaySchedule {
    require(prayers.isNotEmpty()) { "No prayers to schedule" }
    val dayMinutes = 24 * 60
    val dayStart = parseMinutes(prayers.first().second) ?: 0
    fun sinceStart(minutes: Int) = ((minutes - dayStart) % dayMinutes + dayMinutes) % dayMinutes
    val timed = prayers.mapIndexed { index, (key, time) ->
        Triple(key, sinceStart(parseMinutes(time) ?: 0), index)
    }.sortedWith(compareBy({ it.second }, { it.third }))
    val now = sinceStart(nowMinutes)
    val current = timed.lastOrNull { it.second <= now } ?: timed.first()
    val next = timed.firstOrNull { it.second > now } ?: timed.first()
    val untilNext = (next.second - now).let { if (it <= 0) it + dayMinutes else it }
    return DaySchedule(
        keys = prayers.map { it.first },
        times = prayers.toMap(),
        currentKey = current.first,
        nextKey = next.first,
        minutesUntilNext = untilNext,
        passedKeys = timed.takeWhile { it !== current }.map { it.first }.toSet(),
        timeline = timed.map { it.first },
    )
}
