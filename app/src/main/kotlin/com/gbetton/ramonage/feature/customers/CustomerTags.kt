package com.gbetton.ramonage.feature.customers

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.api.model.HeatingSystemType
import com.gbetton.ramonage.api.model.InsertType
import com.gbetton.ramonage.api.model.ServiceKind
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

@StringRes
fun InsertType.label(): Int = when (this) {
    InsertType.WOOD -> R.string.insert_wood
    InsertType.GAS -> R.string.insert_gas
    InsertType.OIL -> R.string.insert_oil
}

@StringRes
fun HeatingSystemType.label(): Int = when (this) {
    HeatingSystemType.WOOD_STOVE -> R.string.heating_wood_stove
    HeatingSystemType.INSERT -> R.string.heating_insert
    HeatingSystemType.OPEN_FIREPLACE -> R.string.heating_open_fireplace
    HeatingSystemType.OIL_STOVE -> R.string.heating_oil_stove
    HeatingSystemType.OIL_BOILER -> R.string.heating_oil_boiler
    HeatingSystemType.RANGE_COOKER -> R.string.heating_range_cooker
    HeatingSystemType.CESA -> R.string.heating_cesa
}

@StringRes
fun ServiceKind.label(): Int = when (this) {
    ServiceKind.CHIMNEY_SWEEPING -> R.string.service_chimney_sweeping
    ServiceKind.ROOF_CLEANING -> R.string.service_roof_cleaning
}

/** The insert types in orange, then the heating systems in grey, as on the web. */
@Composable
fun ApplianceTags(inserts: List<InsertType>, heatingSystems: List<HeatingSystemType>, modifier: Modifier = Modifier) {
    TagRow(modifier) {
        inserts.forEach {
            AccentTag(stringResource(it.label()))
        }
        heatingSystems.forEach {
            Tag(stringResource(it.label()), RamonageTheme.colors.neutralBackground, RamonageTheme.colors.strong)
        }
    }
}

/** What a customer asks for. */
@Composable
fun ServiceTags(services: List<ServiceKind>) = TagRow { services.forEach { AccentTag(stringResource(it.label())) } }

/** Tags side by side, on as many lines as they need. */
@Composable
private fun TagRow(modifier: Modifier = Modifier, tags: @Composable () -> Unit) = FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    tags()
}

/** A tag in orange: an insert type, or a service. */
@Composable
private fun AccentTag(text: String) = Tag(text, RamonageTheme.colors.accentBackground, RamonageTheme.colors.accentText)

@Composable
private fun Tag(text: String, background: Color, color: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = background) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@StringRes
fun CustomerField.label(): Int = when (this) {
    CustomerField.FIRST_NAME -> R.string.customer_form_first_name
    CustomerField.LAST_NAME -> R.string.customer_form_last_name
    CustomerField.PHONE -> R.string.customer_form_phone
    CustomerField.EMAIL -> R.string.customer_form_email
    CustomerField.ADDRESS -> R.string.customer_form_address
    CustomerField.NOTES -> R.string.customer_notes
}

@StringRes
fun FieldError.message(): Int = when (this) {
    FieldError.LAST_NAME_MISSING -> R.string.customer_form_error_last_name_missing
    FieldError.PHONE_MISSING -> R.string.customer_form_error_phone_missing
    FieldError.PHONE_INVALID -> R.string.customer_form_error_phone_invalid
    FieldError.EMAIL_INVALID -> R.string.customer_form_error_email_invalid
    FieldError.EMAIL_USED -> R.string.customer_form_error_email_used
    FieldError.ADDRESS_MISSING -> R.string.customer_form_error_address_missing
}
