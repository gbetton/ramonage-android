package com.gbetton.ramonage.feature.appointments

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.gbetton.ramonage.R
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val FRENCH = Locale.FRENCH

/** "jeudi 10 décembre 2026": a day of the calendar, read out in full. */
fun longDateText(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", FRENCH))

/** "lundi 14 décembre": the day of an appointment, in a sentence. */
fun dayText(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", FRENCH))

/** "Lundi 14 décembre": the title of the day's slots. */
fun dayTitleText(date: LocalDate): String = dayText(date).replaceFirstChar { it.uppercase(FRENCH) }

/** "Décembre 2026": the month of the calendar. */
fun monthText(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", FRENCH)).replaceFirstChar { it.uppercase(FRENCH) }

/** "45 min", "1 h", "1 h 05": how long an appointment lasts, or a driving time. */
@Composable
fun durationText(totalMinutes: Int): String = LocalResources.current.durationText(totalMinutes)

/** The same out of Compose, for the car. */
fun Resources.durationText(totalMinutes: Int): String {
    val hours = totalMinutes / MINUTES_PER_HOUR
    val minutes = totalMinutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> getString(R.string.duration_minutes, minutes)
        minutes == 0 -> getString(R.string.duration_hours, hours)
        else -> getString(R.string.duration_hours_minutes, hours, minutes)
    }
}

/** The road to a customer, as the planning settings show it: "4,2 km", or "12 min" as a driving time. */
@Composable
fun roadText(road: Road, travel: Travel): String = LocalResources.current.roadText(road, travel)

/** The same out of Compose, for the car. */
fun Resources.roadText(road: Road, travel: Travel): String = when (travel) {
    Travel.TIME -> durationText(maxOf(1, (road.seconds / SECONDS_PER_MINUTE.toFloat()).roundToInt()))
    Travel.DISTANCE -> distanceText(road.meters)
}

/** "800 m" under a kilometer, by hundreds of meters; "9,4 km" under 10 km; "12 km" beyond. */
@Composable
fun distanceText(meters: Int): String = LocalResources.current.distanceText(meters)

private fun Resources.distanceText(meters: Int): String {
    if (meters < ROUNDED_TO_KILOMETER) {
        val hundreds = (meters / HUNDRED.toFloat()).roundToInt() * HUNDRED
        return getString(R.string.distance_meters, maxOf(HUNDRED, hundreds))
    }
    val kilometers = meters / METERS_PER_KILOMETER.toDouble()
    val text =
        if (kilometers < ONE_DECIMAL_BELOW) {
            NumberFormat.getNumberInstance(Locale.FRANCE).apply { maximumFractionDigits = 1 }.format(kilometers)
        } else {
            kilometers.roundToInt().toString()
        }
    return getString(R.string.distance_kilometers, text)
}

private const val SECONDS_PER_MINUTE = 60
private const val METERS_PER_KILOMETER = 1000
private const val ROUNDED_TO_KILOMETER = 950
private const val HUNDRED = 100
private const val ONE_DECIMAL_BELOW = 10
