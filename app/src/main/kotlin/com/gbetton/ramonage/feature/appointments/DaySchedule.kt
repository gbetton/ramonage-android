package com.gbetton.ramonage.feature.appointments

import com.gbetton.ramonage.api.model.ServiceKind
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * An appointment of the day, with what the agenda shows of its customer and what its actions need.
 *
 * @param start and [end] in minutes of the day, in France; [end] is at most midnight, for an appointment that ends
 *   the next day.
 * @param services what it is for, at least one service, in the order of [ServiceKind].
 * @param notes null when there are none.
 */
data class Appointment(
    val id: String,
    val start: Int,
    val end: Int,
    val customer: AppointmentCustomer,
    val services: List<ServiceKind>,
    val notes: String? = null,
)

/** An appointment and the day it is on, in France: for a list of appointments of several days. */
data class DatedAppointment(val date: LocalDate, val appointment: Appointment)

/** When the appointment [id] starts: its day and its start in minutes, in France. */
data class AppointmentStart(val id: String, val date: LocalDate, val start: Int)

/** The next appointment of a customer and its last one, null when there is none. */
data class AppointmentDates(val next: AppointmentStart?, val last: AppointmentStart?)

/** The customer of an appointment; [phone] is empty when the customer has none. */
data class AppointmentCustomer(
    val id: String,
    val firstName: String?,
    val lastName: String,
    val phone: String,
    val address: String,
) {
    /** The town of the address, or the whole address when it has none. */
    val town: String
        get() = townOf(address)
}

/** A time when nobody is available: the whole day when [start] and [end] are null, in minutes of the day. */
data class Absence(val start: Int?, val end: Int?, val text: String?) {
    val wholeDay: Boolean
        get() = start == null || end == null

    fun covers(minutes: Int): Boolean = start == null || end == null || minutes in Period(start, end)
}

/** A period of the day, from [start] included to [end] excluded, in minutes of the day. */
data class Period(val start: Int, val end: Int) {
    operator fun contains(minutes: Int): Boolean = minutes >= start && minutes < end
}

/** The working hours of every day: the time between the two periods is the break. */
data class WorkingHours(val morning: Period, val afternoon: Period) {
    fun isWorking(minutes: Int): Boolean = minutes in morning || minutes in afternoon

    fun isBreak(minutes: Int): Boolean = minutes >= morning.end && minutes < afternoon.start
}

/** A day of the agenda: its appointments, sorted by start, its absences, and the working hours. */
data class DaySchedule(val hours: WorkingHours, val appointments: List<Appointment>, val absences: List<Absence>)

/** Several days of the agenda: the appointments, sorted by start, and the absences of each day; the working hours. */
data class PeriodSchedule(
    val hours: WorkingHours,
    val appointments: Map<LocalDate, List<Appointment>>,
    val absences: Map<LocalDate, List<Absence>>,
) {
    /** The day [date], without the appointment [exceptId] if given: the one being changed does not take its slot. */
    fun day(date: LocalDate, exceptId: String? = null) = DaySchedule(
        hours = hours,
        appointments = appointments[date].orEmpty().filter { it.id != exceptId },
        absences = absences[date].orEmpty(),
    )
}

/**
 * A day of the form: its [schedule], without the appointment changed, and its [free] time, as the back end works it
 * out.
 */
data class FormDay(val schedule: DaySchedule, val free: FreeDay) {
    /**
     * The day cut as the agenda, but with the free half hours of the back end: those during an absence are among them,
     * since an appointment can still be booked then; the form shows the absences on them.
     */
    val segments: List<DaySegment> by lazy {
        val starts = free.starts.map { it.start }.toSet()
        schedule.copy(absences = emptyList()).cut { now, end ->
            if (now in starts) DaySegment.Free(now, end) else DaySegment.Outside(now, end)
        }
    }
}

/** A part of the day, in minutes of the day, as the agenda shows it. */
sealed interface DaySegment {
    val start: Int
    val end: Int

    /** A half hour of the working hours without any appointment or absence. */
    data class Free(override val start: Int, override val end: Int) : DaySegment

    data class Booked(val appointment: Appointment) : DaySegment {
        override val start: Int
            get() = appointment.start
        override val end: Int
            get() = appointment.end
    }

    /** Working time taken by [absence], without any appointment. */
    data class Absent(override val start: Int, override val end: Int, val absence: Absence) : DaySegment

    /** The break between the morning and the afternoon. */
    data class Break(override val start: Int, override val end: Int) : DaySegment

    /** A time outside the working hours, shown for an appointment that starts or ends there. */
    data class Outside(override val start: Int, override val end: Int) : DaySegment
}

/** The time zone of the back end's dates and times, and of the agenda's days. */
val FRANCE: ZoneId = ZoneId.of("Europe/Paris")

/** Today, in France. */
fun today(): LocalDate = LocalDate.now(FRANCE)

const val SLOT_MINUTES = 30
const val DAY_MINUTES = 24 * 60

/**
 * The day, from the start of the morning to the end of the afternoon, widened to show every appointment, as the agenda
 * of ramonage-web cuts it: each appointment as one segment, each free half hour of the working hours, and the times
 * outside them. A half hour taken by an absence is not free: the absence shows instead, one segment for each run.
 * The appointments never overlap: the back end refuses one that would overlap another (409 Conflict).
 */
fun DaySchedule.segments(): List<DaySegment> = cut(::freeOrAbsent)

/** The day cut in segments, the working time without an appointment, from a time to another, as [working] gives it. */
private fun DaySchedule.cut(working: (Int, Int) -> DaySegment): List<DaySegment> {
    val first = minOf(hours.morning.start, appointments.minOfOrNull { it.start } ?: Int.MAX_VALUE)
    val last = maxOf(hours.afternoon.end, appointments.maxOfOrNull { it.end } ?: 0)
    val segments = mutableListOf<DaySegment>()
    var minutes = first
    while (minutes < last) {
        val now = minutes
        val appointment = appointments.find { it.start <= now && it.end > now }
        val end = nextBoundaryAfter(now)
        val segment =
            when {
                appointment != null -> DaySegment.Booked(appointment)
                hours.isWorking(now) -> working(now, end)
                hours.isBreak(now) -> DaySegment.Break(now, end)
                else -> DaySegment.Outside(now, end)
            }
        segments.addMerged(segment)
        minutes = segment.end
    }
    return segments
}

/**
 * The day in as few lines as possible, for the car: a run of free time makes one segment, and the time outside the
 * working hours is left out. An absence of the whole day makes one segment, with the appointments there may still be.
 */
fun DaySchedule.periods(): List<DaySegment> {
    val segments = segments()
    val away = absences.find { it.wholeDay }
    if (away != null) {
        val day = DaySegment.Absent(hours.morning.start, hours.afternoon.end, away)
        return listOf(day) + segments.filterIsInstance<DaySegment.Booked>()
    }
    val periods = mutableListOf<DaySegment>()
    segments.filterNot { it is DaySegment.Outside }.forEach { segment ->
        val previous = periods.lastOrNull()
        if (previous is DaySegment.Free && segment is DaySegment.Free && previous.end == segment.start) {
            periods[periods.lastIndex] = previous.copy(end = segment.end)
        } else {
            periods.add(segment)
        }
    }
    return periods
}

/** The time from [now] to [end], free or taken by an absence. */
private fun DaySchedule.freeOrAbsent(now: Int, end: Int): DaySegment {
    val absence = absences.find { it.covers(now) }
    return if (absence != null) DaySegment.Absent(now, end, absence) else DaySegment.Free(now, end)
}

/**
 * Where the time from [now] without an appointment ends: half an hour later, or sooner at the start of the next
 * appointment, or where the working hours or an absence start or end, so that no segment covers another.
 */
private fun DaySchedule.nextBoundaryAfter(now: Int): Int {
    val boundaries =
        appointments.map { it.start } +
            listOf(hours.morning.start, hours.morning.end, hours.afternoon.start, hours.afternoon.end) +
            absences.flatMap { listOfNotNull(it.start, it.end) }
    return minOf(now + SLOT_MINUTES, boundaries.filter { it > now }.minOrNull() ?: DAY_MINUTES)
}

/** Adds [segment], making one segment of a run of the same absence, break or outside time. */
private fun MutableList<DaySegment>.addMerged(segment: DaySegment) {
    val previous = lastOrNull()
    val merged =
        when {
            previous is DaySegment.Absent && segment is DaySegment.Absent && previous.absence == segment.absence ->
                previous.copy(end = segment.end)

            previous is DaySegment.Break && segment is DaySegment.Break -> previous.copy(end = segment.end)

            previous is DaySegment.Outside && segment is DaySegment.Outside -> previous.copy(end = segment.end)

            else -> null
        }
    if (merged != null) set(lastIndex, merged) else add(segment)
}

/** "Annecy" from "12 Rue des Lilas 74000 Annecy": what follows the postal code, else the whole address. */
fun townOf(address: String): String = TOWN.find(address.trim())?.groupValues?.get(1) ?: address.trim()

private val TOWN = Regex("""\b\d{5}\s+(.+)$""")

/** "09:30" from minutes of the day. */
fun timeText(minutes: Int): String = "%02d:%02d".format(
    Locale.ROOT,
    minutes / MINUTES_PER_HOUR,
    minutes % MINUTES_PER_HOUR,
)

/** Minutes of the day from a time "09:30". */
fun minutesOf(time: String): Int = LocalTime.parse(time).let { it.hour * MINUTES_PER_HOUR + it.minute }

internal const val MINUTES_PER_HOUR = 60
