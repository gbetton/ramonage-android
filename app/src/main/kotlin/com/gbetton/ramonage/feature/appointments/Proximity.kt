package com.gbetton.ramonage.feature.appointments

/**
 * How a morning or an afternoon shows in the calendar of the form, as in ramonage-web. Until the roads are known:
 * [FREE], [BUSY] with appointments but still some free time, or [FULL] without any. Then: [NEAR] with a free slot near
 * another appointment, [FAR] with free slots but none near, or [FULL].
 */
enum class PeriodState { FREE, BUSY, FULL, NEAR, FAR }

/** How the morning and the afternoon of a day show in the calendar of the form. */
data class DayState(val morning: PeriodState, val afternoon: PeriodState) {
    /** No free time left in the day. */
    val full: Boolean
        get() = morning == PeriodState.FULL && afternoon == PeriodState.FULL

    /** A free slot of the day is near another appointment. */
    val near: Boolean
        get() = morning == PeriodState.NEAR || afternoon == PeriodState.NEAR
}

/** Whether the half-day has any near start, only far ones, or none. */
private fun FreePeriod.proximity(near: (String) -> Boolean): PeriodState = when {
    starts.isEmpty() -> PeriodState.FULL
    starts.any { isNear(it, near) } -> PeriodState.NEAR
    else -> PeriodState.FAR
}

/**
 * Whether [free], in this half-day, is near another appointment: the previous or the next one of the half-day is near.
 * In a morning or an afternoon without any appointment, every free slot is near, the whole half-day being free for the
 * visit.
 */
fun FreePeriod.isNear(free: FreeStart, isNear: (String) -> Boolean): Boolean =
    state == PeriodState.FREE || free.beside.any(isNear)

/** The starts of the free slots near another appointment. */
fun nearSlots(day: FreeDay, isNear: (String) -> Boolean): Set<Int> =
    day.periods.flatMap { period -> period.starts.filter { period.isNear(it, isNear) }.map { it.start } }.toSet()

/** The appointments just before and just after [start] in its morning or afternoon: those that make its slot near. */
fun DaySchedule.neighbors(start: Int): Pair<Appointment?, Appointment?> {
    val period = listOf(hours.morning, hours.afternoon).find { start in it } ?: return null to null
    val booked = appointments.filter { it.start < period.end && it.end > period.start }
    return booked.lastOrNull { it.start < start } to booked.firstOrNull { it.start >= start }
}

/**
 * The appointments with a free slot just before or after them, during an absence or not: the form shows the road from
 * them to the customer chosen. The break is not free.
 */
fun besideFreeSlots(segments: List<DaySegment>): List<Appointment> = segments.filterIndexed { index, _ ->
    segments.getOrNull(index - 1) is DaySegment.Free || segments.getOrNull(index + 1) is DaySegment.Free
}.filterIsInstance<DaySegment.Booked>().map { it.appointment }

/**
 * The customers whose road can change which free slots of the day are near. The roads to the others need not be asked,
 * as on the web.
 */
fun customersBesideFreeSlots(day: FreeDay): List<String> = day.starts.flatMap { it.beside }.distinct()

/** For the morning and the afternoon: whether one of their free slots is near another appointment. */
fun periodsProximity(day: FreeDay, isNear: (String) -> Boolean): DayState =
    DayState(day.morning.proximity(isNear), day.afternoon.proximity(isNear))

/**
 * Whether the appointments of a customer are near the customer [customerId]: their own, or within [maximum], in
 * kilometers or minutes as [travel] says; a road not known is not near.
 */
fun isNear(customerId: String, roads: Map<String, Road>, travel: Travel, maximum: Int): (String) -> Boolean = { other ->
    val road = roads[other]
    when {
        other == customerId -> true
        road == null -> false
        travel == Travel.DISTANCE -> road.meters <= maximum * METERS_PER_KILOMETER
        else -> road.seconds <= maximum * SECONDS_PER_MINUTE
    }
}

private const val METERS_PER_KILOMETER = 1000
private const val SECONDS_PER_MINUTE = 60
