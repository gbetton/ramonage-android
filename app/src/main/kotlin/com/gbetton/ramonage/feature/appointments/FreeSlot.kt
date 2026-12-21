package com.gbetton.ramonage.feature.appointments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gbetton.ramonage.R
import com.gbetton.ramonage.core.ui.theme.Ember
import com.gbetton.ramonage.core.ui.theme.EmberBright
import com.gbetton.ramonage.core.ui.theme.RamonageTheme

/**
 * A free half hour, in a dashed green frame. In the agenda, tapping it adds an appointment there. In the form, tapping
 * it sets the start: it is pale orange when not near another appointment, and orange when chosen.
 */
@Composable
internal fun FreeSlot(slot: DaySegment.Free, actions: DayGridActions) {
    val start = slot.start
    val picking = actions.picking
    val chosen = picking?.chosen == start
    val far = picking?.near?.let { start !in it } == true
    val (background, frame, content) = freeSlotColors(chosen, far)
    Box(
        modifier =
        Modifier.fillMaxSize()
            .clip(BLOCK_SHAPE)
            .background(background)
            .drawBehind {
                drawRoundRect(
                    color = frame,
                    cornerRadius = CornerRadius(BLOCK_RADIUS.toPx()),
                    style = Stroke(
                        width = (if (chosen) 2.dp else 1.dp).toPx(),
                        pathEffect = if (chosen) null else PathEffect.dashPathEffect(floatArrayOf(DASH, DASH)),
                    ),
                )
            }
            .then(picking?.let { Modifier.pickable(start, it, near = !far) } ?: Modifier.addable(slot, actions.onAdd))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text =
            if (picking == null) {
                stringResource(R.string.appointments_free, timeText(start))
            } else {
                stringResource(R.string.appointments_free_short)
            },
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** The background, the frame and the text of a free half hour. */
@Composable
private fun freeSlotColors(chosen: Boolean, far: Boolean): Triple<Color, Color, Color> = when {
    chosen -> Triple(
        Ember.copy(alpha = CHOSEN_ALPHA),
        RamonageTheme.colors.accent,
        MaterialTheme.colorScheme.onSurface,
    )

    far -> Triple(
        EmberBright.copy(alpha = FAR_ALPHA),
        RamonageTheme.colors.accentBorder,
        RamonageTheme.colors.accentText,
    )

    else -> Triple(
        RamonageTheme.colors.freeBackground,
        RamonageTheme.colors.freeBorder,
        RamonageTheme.colors.freeText,
    )
}

/** Adds an appointment on [slot] through [onAdd], if given, when tapped. */
@Composable
private fun Modifier.addable(slot: DaySegment.Free, onAdd: ((DaySegment.Free) -> Unit)?): Modifier {
    if (onAdd == null) return this
    return clickable(onClickLabel = stringResource(R.string.appointment_new)) { onAdd(slot) }
}

/** Sets the start at [start] when tapped, read out as such, and whether it is near another appointment. */
@Composable
internal fun Modifier.pickable(start: Int, picking: SlotPicking, near: Boolean, absence: String? = null): Modifier {
    val time = timeText(start)
    val description =
        when {
            absence != null -> stringResource(R.string.day_slots_pick_absent, time, absence)
            near && picking.near != null -> stringResource(R.string.day_slots_pick_near, time)
            else -> stringResource(R.string.day_slots_pick, time)
        }
    return clickable { picking.onPick(start) }
        .clearAndSetSemantics {
            testTag = "slot-$time"
            contentDescription = description
            selected = picking.chosen == start
            onClick { picking.onPick(start).let { true } }
        }
}

private const val DASH = 10f
private const val CHOSEN_ALPHA = 0.3f
private const val FAR_ALPHA = 0.1f
