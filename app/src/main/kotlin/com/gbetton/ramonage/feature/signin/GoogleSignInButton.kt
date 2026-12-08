package com.gbetton.ramonage.feature.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.GoogleButtonBackground
import com.gbetton.ramonage.core.ui.theme.GoogleButtonBorder
import com.gbetton.ramonage.core.ui.theme.GoogleButtonText

/** The light "Sign in with Google" button of Google's branding guidelines: the "G", Roboto Medium 14 sp. */
@Composable
internal fun GoogleSignInButton(onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GoogleButtonBorder),
        colors =
        ButtonDefaults.outlinedButtonColors(
            containerColor = GoogleButtonBackground,
            contentColor = GoogleButtonText,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_google),
            // Decorative: the label says "Google".
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = stringResource(R.string.sign_in_google),
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
}
