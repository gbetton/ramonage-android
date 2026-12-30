package com.gbetton.ramonage.feature.phone

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.gbetton.ramonage.R

/**
 * What the back end tells the phone about: a new request, of one of these kinds.
 *
 * @param value how the messages of the back end name it; also the ID of its channel, which must not change.
 * @param label the requests of this kind, in the settings of the app and in those of Android.
 * @param description what its notifications say, in the settings of Android.
 * @param title its notification.
 */
enum class RequestKind(
    val value: String,
    @StringRes val label: Int,
    @StringRes val description: Int,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
) {
    APPOINTMENT(
        "appointment-request",
        R.string.notifications_appointment_requests,
        R.string.notifications_appointment_requests_description,
        R.string.notification_appointment_request,
        R.drawable.ic_calendar_clock,
    ),
    CALLBACK(
        "callback-request",
        R.string.notifications_callback_requests,
        R.string.notifications_callback_requests_description,
        R.string.notification_callback_request,
        R.drawable.ic_phone_incoming,
    ),
    ;

    companion object {
        /** The kind that a message names; null for one that this version of the app does not know. */
        fun of(value: String?): RequestKind? = entries.find { it.value == value }
    }
}
