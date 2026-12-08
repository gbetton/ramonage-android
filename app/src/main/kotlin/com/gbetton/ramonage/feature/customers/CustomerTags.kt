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
import com.gbetton.ramonage.core.ui.theme.EmberDeep
import com.gbetton.ramonage.core.ui.theme.EmberLight
import com.gbetton.ramonage.core.ui.theme.SootBorder
import com.gbetton.ramonage.core.ui.theme.Stone200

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

/** The insert types in orange, then the heating systems in grey, as on the web. */
@Composable
fun ApplianceTags(inserts: List<InsertType>, heatingSystems: List<HeatingSystemType>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        inserts.forEach { Tag(stringResource(it.label()), EmberDeep, EmberLight) }
        heatingSystems.forEach { Tag(stringResource(it.label()), SootBorder, Stone200) }
    }
}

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
