package com.gbetton.ramonage.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R

// The fonts of ramonage-web, bundled like there (no request to Google Fonts): variable fonts, one file each,
// reduced to the Latin characters.
private fun variable(resource: Int, weight: FontWeight) =
    Font(resource, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

/** Titles. */
val SpaceGrotesk = FontFamily(variable(R.font.space_grotesk, FontWeight.Bold))

/** Text. */
val Inter =
    FontFamily(
        variable(R.font.inter, FontWeight.Normal),
        variable(R.font.inter, FontWeight.Medium),
        variable(R.font.inter, FontWeight.SemiBold),
        variable(R.font.inter, FontWeight.Bold),
    )

private val default = Typography()

val RamonageTypography =
    Typography(
        headlineMedium = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 28.sp),
        // The title of a screen.
        headlineSmall = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
        titleLarge = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        // The title of a card.
        titleSmall = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        bodyLarge = default.bodyLarge.copy(fontFamily = Inter, fontSize = 15.sp, lineHeight = 23.sp),
        bodyMedium = default.bodyMedium.copy(fontFamily = Inter),
        bodySmall = default.bodySmall.copy(fontFamily = Inter, fontSize = 13.sp),
        labelLarge = default.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
        labelSmall =
        default.labelSmall.copy(
            fontFamily = Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.3.sp,
        ),
    )
