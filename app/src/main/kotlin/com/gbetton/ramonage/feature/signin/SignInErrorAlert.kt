package com.gbetton.ramonage.feature.signin

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.network.ApiError
import com.gbetton.ramonage.core.ui.AlertCard

/** Why the sign-in failed, in the alert style of ramonage-web's sign-in screen. */
@Composable
internal fun SignInErrorAlert(error: SignInError) {
    val (title, text) =
        when (error) {
            is SignInError.AccessDenied ->
                stringResource(R.string.sign_in_access_denied_title) to
                    accessDeniedText(error.account)

            SignInError.SessionExpired ->
                stringResource(R.string.session_expired_title) to stringResource(R.string.session_expired_text)

            else -> stringResource(R.string.sign_in_failed_title) to failureText(error)
        }
    AlertCard(title = title, text = text)
}

@Composable
private fun accessDeniedText(account: String?): String = if (account == null) {
    stringResource(R.string.sign_in_access_denied_text)
} else {
    stringResource(R.string.sign_in_access_denied_text_with_account, account)
}

@Composable
private fun failureText(error: SignInError): String = when (error) {
    is SignInError.AccessDenied, SignInError.SessionExpired, SignInError.GoogleFailed ->
        stringResource(R.string.sign_in_failed_google)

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
