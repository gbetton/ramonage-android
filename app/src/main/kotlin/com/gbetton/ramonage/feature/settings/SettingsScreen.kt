package com.gbetton.ramonage.feature.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.AlertCard
import com.gbetton.ramonage.core.ui.theme.AppTheme
import com.gbetton.ramonage.core.ui.theme.RamonageTheme
import com.gbetton.ramonage.feature.phone.RequestKind
import com.gbetton.ramonage.feature.signin.SignedInAdmin
import com.gbetton.ramonage.feature.update.UpdateProblem
import com.gbetton.ramonage.feature.update.UpdateUiState

/**
 * The settings, as Android settings rows: the account and the app version, the notifications, the theme, then the
 * sign-out apart.
 *
 * @param update the version of the app, and the newer one that [onUpdate] installs if any.
 */
@Composable
fun SettingsContent(
    admin: SignedInAdmin,
    update: UpdateUiState,
    choices: SettingsChoices,
    onUpdate: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(
        modifier =
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 4.dp).semantics { heading() },
        )
        GroupTitle(R.string.settings_account_and_app)
        Group {
            Setting(R.drawable.ic_account, admin.name ?: admin.email, admin.email.takeIf { admin.name != null })
            HorizontalDivider(modifier = Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outline)
            VersionSetting(update, onUpdate)
        }
        update.problem?.let { problem ->
            AlertCard(
                title = stringResource(R.string.update_failed_title),
                text =
                stringResource(
                    when (problem) {
                        UpdateProblem.DOWNLOAD -> R.string.update_failed_download
                        UpdateProblem.INSTALL -> R.string.update_failed_install
                    },
                ),
            )
        }
        GroupTitle(R.string.settings_notifications)
        NotificationSettings(choices.notifications)
        GroupTitle(R.string.settings_appearance)
        Group { DarkThemeSetting(choices.theme) }
        SignOut(onSignOut)
    }
}

@Composable
private fun GroupTitle(@StringRes title: Int) {
    Text(
        text = stringResource(title).uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = RamonageTheme.colors.muted,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
    )
}

/** The dark theme, on or off: the whole row is the switch. */
@Composable
private fun DarkThemeSetting(choice: ThemeChoice) {
    val dark = choice.theme == AppTheme.DARK
    Row(
        modifier =
        Modifier.toggleable(value = dark, role = Role.Switch) { on ->
            choice.onChoose(if (on) AppTheme.DARK else AppTheme.LIGHT)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Setting(R.drawable.ic_moon, stringResource(R.string.settings_dark_theme), value = null, Modifier.weight(1f))
        Switch(
            checked = dark,
            onCheckedChange = null,
            modifier = Modifier.padding(end = 16.dp),
            colors =
            SwitchDefaults.colors(
                uncheckedThumbColor = RamonageTheme.colors.muted,
                uncheckedTrackColor = RamonageTheme.colors.neutralBackground,
                uncheckedBorderColor = RamonageTheme.colors.muted,
            ),
        )
    }
}

@Composable
private fun SignOut(onSignOut: () -> Unit) {
    Group(Modifier.padding(top = 12.dp)) {
        Row(
            modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onSignOut)
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sign_out),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.sign_out),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** The version installed, with the newer one and the button that installs it, or the progress of its download. */
@Composable
private fun VersionSetting(update: UpdateUiState, onUpdate: () -> Unit) {
    val title = stringResource(R.string.settings_version)
    val progress = update.progress
    when {
        progress != null ->
            Setting(R.drawable.ic_info, title, stringResource(R.string.update_progress, progress)) {
                LinearProgressIndicator(
                    progress = { progress / PERCENT },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    trackColor = MaterialTheme.colorScheme.outline,
                )
            }

        update.available != null ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Setting(R.drawable.ic_info, title, update.installed, Modifier.weight(1f)) {
                    Value(stringResource(R.string.update_available, update.available.version))
                }
                OutlinedButton(
                    onClick = onUpdate,
                    modifier = Modifier.padding(end = 16.dp),
                    border = BorderStroke(1.dp, RamonageTheme.colors.accent),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RamonageTheme.colors.accentText),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    Text(text = stringResource(R.string.update_start), style = MaterialTheme.typography.labelLarge)
                }
            }

        else -> Setting(R.drawable.ic_info, title, update.installed)
    }
}

@Composable
internal fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(content = content)
    }
}

@Composable
internal fun Setting(
    @DrawableRes icon: Int,
    title: String,
    value: String?,
    modifier: Modifier = Modifier,
    more: @Composable ColumnScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Decorative: the title says what the row is.
        Icon(painter = painterResource(icon), contentDescription = null, tint = RamonageTheme.colors.secondary)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            value?.let { Value(it) }
            more()
        }
    }
}

@Composable
private fun Value(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = RamonageTheme.colors.secondary)
}

private const val PERCENT = 100f

@Preview
@Composable
private fun SettingsPreview() {
    RamonageTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsContent(
                admin = SignedInAdmin("admin@example.com", "Alex Bernard"),
                update = UpdateUiState("0.1.0"),
                choices =
                SettingsChoices(
                    ThemeChoice(AppTheme.DARK) {},
                    NotificationsChoice(setOf(RequestKind.APPOINTMENT)) {},
                ),
                onUpdate = {},
                onSignOut = {},
            )
        }
    }
}
