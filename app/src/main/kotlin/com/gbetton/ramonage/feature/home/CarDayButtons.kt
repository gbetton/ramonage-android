package com.gbetton.ramonage.feature.home

import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Header
import androidx.car.app.model.OnClickListener
import androidx.car.app.model.ParkedOnlyOnClickListener
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.car.CAR_PRIMARY
import com.gbetton.ramonage.core.car.icon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The title and the buttons of [DayCarScreen]; those of the days call [onShow] with the day to show. */
internal class CarDayButtons(private val carContext: CarContext, private val onShow: (LocalDate) -> Unit) {
    /** The day [date] between the previous and next ones; [rest] when its first lines are not listed. */
    fun header(date: LocalDate, today: LocalDate, rest: Boolean): Header = Header
        .Builder()
        .setStartHeaderAction(if (rest) Action.BACK else Action.APP_ICON)
        .setTitle(title(date, today))
        .addEndHeaderAction(turn(R.drawable.ic_chevron_left) { onShow(date.minusDays(1)) })
        .addEndHeaderAction(turn(R.drawable.ic_chevron_right) { onShow(date.plusDays(1)) })
        .build()

    private fun turn(icon: Int, onClick: () -> Unit) =
        Action.Builder().setIcon(carContext.icon(icon)).setOnClickListener(onClick).build()

    /**
     * *Journée*, which opens the route of the day on the phone, so only when parked, when [onRoute] is given, and
     * *Clients*. A narrow car has no room for a third one.
     */
    fun strip(onRoute: (() -> Unit)?, onCustomers: () -> Unit): ActionStrip {
        val route =
            onRoute?.let {
                lasting()
                    .setFlags(Action.FLAG_PRIMARY)
                    .setBackgroundColor(CAR_PRIMARY)
                    .setTitle(text(R.string.car_day_route))
                    .setIcon(carContext.icon(R.drawable.ic_navigation))
                    .setOnClickListener(ParkedOnlyOnClickListener.create(it))
            }
        val customers =
            lasting()
                .setTitle(text(R.string.car_customers))
                .setIcon(carContext.icon(R.drawable.ic_customers))
                .setOnClickListener(onCustomers)
        val strip = ActionStrip.Builder()
        listOfNotNull(route, customers).forEach { strip.addAction(it.build()) }
        return strip.build()
    }

    /**
     * Back to today, when [onToday] is given, the position, asked only when parked while it is not [allowed], and the
     * button to move the map.
     */
    fun mapStrip(onToday: (() -> Unit)?, allowed: Boolean, onPosition: () -> Unit): ActionStrip {
        val strip = ActionStrip.Builder()
        onToday?.let {
            strip.addAction(lasting().setIcon(carContext.icon(R.drawable.ic_calendar)).setOnClickListener(it).build())
        }
        val listener = if (allowed) OnClickListener(onPosition) else ParkedOnlyOnClickListener.create(onPosition)
        val position = lasting().setIcon(carContext.icon(R.drawable.ic_locate)).setOnClickListener(listener)
        // Without the last one, the car gives no gesture to the map.
        return strip.addAction(position.build()).addAction(Action.PAN).build()
    }

    /** A button that stays, while the car hides the others after a while. */
    private fun lasting() = Action.Builder().setFlags(Action.FLAG_IS_PERSISTENT)

    /** "Aujourd'hui", "Mer. 23 déc.": the car cuts anything longer, beside the two buttons. */
    private fun title(date: LocalDate, today: LocalDate): String = when (date) {
        today -> text(R.string.appointments_today)
        today.plusDays(1) -> text(R.string.appointments_tomorrow)
        today.minusDays(1) -> text(R.string.appointments_yesterday)
        else -> date.format(WEEKDAY).replaceFirstChar { it.uppercase(Locale.FRENCH) }
    }

    private fun text(id: Int): String = carContext.getString(id)

    private companion object {
        val WEEKDAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
    }
}
