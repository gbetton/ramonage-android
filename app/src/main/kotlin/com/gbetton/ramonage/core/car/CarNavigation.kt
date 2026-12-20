package com.gbetton.ramonage.core.car

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.core.net.toUri

/** The navigation app of the car, with directions to [address]: it takes one destination at a time. */
internal fun navigateIntent(address: String) =
    Intent(CarContext.ACTION_NAVIGATE, "geo:0,0?q=${Uri.encode(address)}".toUri())
