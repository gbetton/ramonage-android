package com.gbetton.ramonage.testing

import androidx.car.app.model.Action
import androidx.car.app.model.OnClickDelegate
import androidx.car.app.model.Row
import io.mockk.mockk

/** Taps the button, as the car does. */
fun Action.tap() = onClickDelegate!!.tap()

/** Taps the line, as the car does. */
fun Row.tap() = onClickDelegate!!.tap()

private fun OnClickDelegate.tap() = sendClick(mockk(relaxed = true))
