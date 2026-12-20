package com.gbetton.ramonage.core.car

import android.text.SpannableString
import android.text.Spanned
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ForegroundCarColorSpan
import androidx.car.app.model.Header
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.IconCompat
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.AlertOnDark
import com.gbetton.ramonage.core.ui.theme.AlertOnDarkBorder
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.Lime300
import com.gbetton.ramonage.core.ui.theme.Lime700

/** The orange of the app, darker on a light screen; the car replaces one too close to its background. */
internal val CAR_EMBER: CarColor = CarColor.createCustom(Ember.toArgb(), EmberLight.toArgb())

/** The background of the main button of a screen. */
internal val CAR_PRIMARY: CarColor = CarColor.createCustom(EmberBright.toArgb(), EmberBright.toArgb())

/** The green of the free time. */
internal val CAR_FREE: CarColor = CarColor.createCustom(Lime700.toArgb(), Lime300.toArgb())

/** The red of the absences. */
internal val CAR_ABSENT: CarColor = CarColor.createCustom(AlertOnDarkBorder.toArgb(), AlertOnDark.toArgb())

/** [text] in [color]. */
internal fun inColor(text: String, color: CarColor): CharSequence = SpannableString(text).apply {
    setSpan(ForegroundCarColorSpan.create(color), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
}

/** [text] in the orange of the app. */
internal fun inEmber(text: String): CharSequence = inColor(text, CAR_EMBER)

/** The icon [id] in [color]. */
internal fun CarContext.icon(@DrawableRes id: Int, color: CarColor = CarColor.DEFAULT): CarIcon =
    CarIcon.Builder(IconCompat.createWithResource(this, id)).setTint(color).build()

/** The icon [id] in the orange of the app. */
internal fun CarContext.emberIcon(@DrawableRes id: Int): CarIcon = icon(id, CAR_EMBER)

/** *Réessayer*. */
internal fun CarContext.retryAction(onRetry: () -> Unit): Action =
    Action.Builder().setTitle(getString(R.string.retry)).setOnClickListener(onRetry).build()

/** A screen which only says [text], under [header], with *Réessayer* when [onRetry] is given. */
internal fun CarContext.messageTemplate(header: Header, text: String, onRetry: (() -> Unit)? = null): MessageTemplate =
    MessageTemplate
        .Builder(text)
        .setHeader(header)
        .apply { onRetry?.let { addAction(retryAction(it)) } }
        .build()

/** Waits under [header], as [quiet] does, then saying that the server wakes up when it is [waking]. */
internal fun CarContext.waitingTemplate(
    header: Header,
    waking: Boolean,
    quiet: () -> Template = { ListTemplate.Builder().setHeader(header).setLoading(true).build() },
): Template = if (waking) {
    MessageTemplate.Builder(getString(R.string.server_waking)).setHeader(header).setLoading(true).build()
} else {
    quiet()
}

/** Asks to sign in, which is done on the phone. */
internal fun CarContext.signInTemplate(onRetry: () -> Unit): MessageTemplate = messageTemplate(
    Header.Builder().setStartHeaderAction(Action.APP_ICON).setTitle(getString(R.string.app_name)).build(),
    getString(R.string.car_sign_in),
    onRetry,
)
