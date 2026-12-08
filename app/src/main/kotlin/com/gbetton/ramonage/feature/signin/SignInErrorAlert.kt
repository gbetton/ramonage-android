package com.gbetton.ramonage.feature.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.theme.AlertOnDark
import com.gbetton.ramonage.core.ui.theme.AlertOnDarkBackground
import com.gbetton.ramonage.core.ui.theme.AlertOnDarkBorder
import com.gbetton.ramonage.core.ui.theme.AlertOnDarkTitle

/** Why the sign-in failed, in the alert style of ramonage-web's sign-in screen. */
@Composable
internal fun SignInErrorAlert(error: SignInError) {
    val (title, text) =
        when (error) {
            is SignInError.AccessDenied ->
                stringResource(R.string.sign_in_access_denied_title) to
                    accessDeniedText(error.account)

            else -> stringResource(R.string.sign_in_failed_title) to failureText(error)
        }
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(10.dp),
        color = AlertOnDarkBackground,
        border = BorderStroke(1.dp, AlertOnDarkBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = AlertOnDarkTitle)
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = AlertOnDark)
        }
    }
}

@Composable
private fun accessDeniedText(account: String?): String = if (account == null) {
    stringResource(R.string.sign_in_access_denied_text)
} else {
    stringResource(R.string.sign_in_access_denied_text_with_account, account)
}

@Composable
private fun failureText(error: SignInError): String = when (error) {
    is SignInError.AccessDenied, SignInError.GoogleFailed -> stringResource(R.string.sign_in_failed_google)

    SignInError.NoGoogleAccount -> stringResource(R.string.sign_in_failed_no_account)

    SignInError.NotConfigured -> stringResource(R.string.sign_in_failed_not_configured)

    is SignInError.Server ->
        when (val apiError = error.error) {
            ApiError.Network -> stringResource(R.string.sign_in_failed_network)

            ApiError.InvalidResponse -> stringResource(R.string.sign_in_failed_invalid_response)

            is ApiError.Http ->
                if (apiError.code == SERVICE_UNAVAILABLE) {
                    stringResource(R.string.sign_in_failed_google_unavailable)
                } else {
                    stringResource(R.string.sign_in_failed_http, apiError.code)
                }
        }
}

private const val SERVICE_UNAVAILABLE = 503
