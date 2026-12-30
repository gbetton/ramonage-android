package com.gbetton.ramonage.feature.settings

import com.gbetton.ramonage.feature.phone.RequestKind

/**
 * The notifications of the new requests, as set in Android.
 *
 * @param enabled the kinds of requests that are notified.
 * @param onOpen opens the settings of Android for a kind.
 */
class NotificationsChoice(val enabled: Set<RequestKind>, val onOpen: (RequestKind) -> Unit)
