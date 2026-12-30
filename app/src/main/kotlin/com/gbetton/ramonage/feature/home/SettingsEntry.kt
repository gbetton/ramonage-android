package com.gbetton.ramonage.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gbetton.ramonage.feature.settings.SettingsChoices
import com.gbetton.ramonage.feature.settings.SettingsContent
import com.gbetton.ramonage.feature.settings.ThemeChoice
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.UpdateViewModel

/** The settings, which look for a newer version of the app each time they show. */
@Composable
internal fun SettingsEntry(admin: SignedInAdmin, theme: ThemeChoice, onSignOut: () -> Unit) {
    val updates: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory)
    val update by updates.uiState.collectAsStateWithLifecycle()
    LifecycleStartEffect(updates) {
        updates.check()
        onStopOrDispose {}
    }
    SettingsContent(
        admin = admin,
        update = update,
        choices = SettingsChoices(theme, rememberNotificationsChoice()),
        onUpdate = updates::update,
        onSignOut = onSignOut,
    )
}
