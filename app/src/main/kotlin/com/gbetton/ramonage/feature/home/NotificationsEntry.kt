package com.gbetton.ramonage.feature.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.gbetton.ramonage.feature.phone.RequestNotifications

/** Asks once, after the first sign-in, for the permission to show the notifications, which Android 13 requires. */
@Composable
internal fun AskToNotify() {
    // Nothing to do with the answer: Android shows the notifications or not.
    val question = rememberLauncherForActivityResult(RequestPermission()) {}
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && RequestNotifications(context).toAsk()) {
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
