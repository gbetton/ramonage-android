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
import androidx.car.app.model.MessageTemplate
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.IconCompat
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberLight

/** The orange of the app, darker on a light screen; the car replaces one too close to its background. */
internal val CAR_EMBER: CarColor = CarColor.createCustom(Ember.toArgb(), EmberLight.toArgb())

/** [text] in the orange of the app. */
internal fun inEmber(text: String): CharSequence = SpannableString(text).apply {
    setSpan(ForegroundCarColorSpan.create(CAR_EMBER), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
}

/** The icon [id] in the orange of the app. */
internal fun CarContext.emberIcon(@DrawableRes id: Int): CarIcon =
    CarIcon.Builder(IconCompat.createWithResource(this, id)).setTint(CAR_EMBER).build()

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

/** Asks to sign in, which is done on the phone. */
internal fun CarContext.signInTemplate(onRetry: () -> Unit): MessageTemplate = messageTemplate(
    Header.Builder().setStartHeaderAction(Action.APP_ICON).setTitle(getString(R.string.app_name)).build(),
    getString(R.string.car_sign_in),
    onRetry,
)
