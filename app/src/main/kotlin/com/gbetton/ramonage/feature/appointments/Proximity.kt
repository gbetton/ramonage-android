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

/**
 * The day as the form shows it: as the agenda cuts it, but with the absences counted as free time, since an
 * appointment can still be booked then; the form shows them on its free slots.
 */
fun DaySchedule.slots(): List<DaySegment> = copy(absences = emptyList()).segments()

private val WorkingHours.periods: List<Period>
    get() = listOf(morning, afternoon)

private fun List<DaySegment>.inPeriod(period: Period) = filter { it.start < period.end && it.end > period.start }

/**
 * How free the morning and the afternoon of the day are, in slots of 30 minutes, before the roads are known.
 */
fun DaySchedule.availability(): DayState {
    val (morning, afternoon) = hours.periods.map { period ->
        val slots = (period.start until period.end step SLOT_MINUTES).toList()
        val taken = slots.count { start ->
            val end = minOf(start + SLOT_MINUTES, period.end)
            appointments.any { it.start < end && it.end > start }
        }
        when (taken) {
            0 -> PeriodState.FREE
            slots.size -> PeriodState.FULL
            else -> PeriodState.BUSY
        }
    }
    return DayState(morning, afternoon)
}

/**
 * The starts of the free slots near another appointment: those whose previous or next appointment in the same morning
 * or afternoon is near. In a morning or an afternoon without any appointment, every free slot is near, the whole
 * half-day being free for the visit; in another, a free slot without any appointment before or after it is not.
 */
fun nearSlots(segments: List<DaySegment>, hours: WorkingHours, isNear: (String) -> Boolean): Set<Int> {
    val near = mutableSetOf<Int>()
    for (period in hours.periods) {
        val inPeriod = segments.inPeriod(period)
        val booked = inPeriod.filterIsInstance<DaySegment.Booked>()
        inPeriod.forEachIndexed { index, segment ->
            if (segment !is DaySegment.Free) return@forEachIndexed
            val neighbors =
                listOfNotNull(
                    inPeriod.subList(0, index).lastOrNull { it is DaySegment.Booked },
                    inPeriod.subList(index + 1, inPeriod.size).firstOrNull { it is DaySegment.Booked },
                )
            val isNearOne = neighbors.any { isNear((it as DaySegment.Booked).appointment.customer.id) }
            if (booked.isEmpty() || isNearOne) near += segment.start
        }
    }
    return near
}

/** The appointments just before and just after [start] in its morning or afternoon: those that make its slot near. */
fun neighbors(segments: List<DaySegment>, hours: WorkingHours, start: Int): Pair<Appointment?, Appointment?> {
    val period = hours.periods.find { start in it } ?: return null to null
    val booked = segments.inPeriod(period).filterIsInstance<DaySegment.Booked>().map { it.appointment }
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
 * The customers whose road can change which free slots are near: those of the appointments just before or after
 * a free slot of their morning or afternoon. The roads to the others need not be asked, as on the web.
 */
fun customersBesideFreeSlots(segments: List<DaySegment>, hours: WorkingHours): List<String> =
    hours.periods.flatMap { period -> besideFreeSlots(segments.inPeriod(period)).map { it.customer.id } }

/** For the morning and the afternoon: whether one of their free slots is near another appointment. */
fun periodsProximity(segments: List<DaySegment>, hours: WorkingHours, isNear: (String) -> Boolean): DayState {
    val near = nearSlots(segments, hours, isNear)
    val (morning, afternoon) = hours.periods.map { period ->
        val free = segments.filter { it is DaySegment.Free && it.start in period }
        when {
            free.isEmpty() -> PeriodState.FULL
            free.any { it.start in near } -> PeriodState.NEAR
            else -> PeriodState.FAR
        }
    }
    return DayState(morning, afternoon)
}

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
