package com.gbetton.ramonage.feature.appointments

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Whether the appointment starts from [now] on, the time in France. */
internal fun DatedAppointment.isUpcoming(now: LocalDateTime): Boolean =
    !date.atStartOfDay().plusMinutes(appointment.start.toLong()).isBefore(now)

/** "jeu. 17 déc. · 09:00 – 10:00": when an appointment of the history is, then [upcoming], null for a past one. */
internal fun historyText(dated: DatedAppointment, upcoming: String?): String = listOfNotNull(
    historyDayText(dated.date),
    "${timeText(dated.appointment.start)} – ${timeText(dated.appointment.end)}",
    upcoming,
).joinToString(" · ")

/** "jeu. 17 déc.": the day of an appointment of the history, its year being above it. */
internal fun historyDayText(date: LocalDate): String = date.format(HISTORY_DAY)

private val HISTORY_DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
