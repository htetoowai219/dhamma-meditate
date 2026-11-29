package com.dhammameditate.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dhammameditate.R
import com.dhammameditate.data.local.TrackTagEntity
import com.dhammameditate.data.repository.TrackFilter
import com.dhammameditate.ui.theme.CardSurface
import com.dhammameditate.ui.theme.InkPrimary
import com.dhammameditate.ui.theme.InkSecondary
import com.dhammameditate.ui.theme.LightNeutral
import com.dhammameditate.ui.theme.OutlineNeutral
import com.dhammameditate.ui.theme.PureWhite
import com.dhammameditate.ui.theme.Saffron

@Composable
fun TrackTagFilterRow(
    allTags: List<TrackTagEntity>,
    activeFilter: TrackFilter,
    showUntagged: Boolean,
    onSelectFilter: (TrackFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    if (allTags.isEmpty()) return

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "filter_all") {
            FilterChipItem(
                label = stringResource(R.string.tags_filter_all),
                selected = activeFilter == TrackFilter.All,
                onClick = { onSelectFilter(TrackFilter.All) }
            )
        }
        items(
            items = allTags,
            key = { it.id }
        ) { tag ->
            FilterChipItem(
                label = tag.name,
                selected = activeFilter == TrackFilter.Tag(tag.id),
                onClick = { onSelectFilter(TrackFilter.Tag(tag.id)) }
            )
        }
        if (showUntagged) {
            item(key = "filter_untagged") {
                FilterChipItem(
                    label = stringResource(R.string.tags_filter_untagged),
                    selected = activeFilter == TrackFilter.Untagged,
                    onClick = { onSelectFilter(TrackFilter.Untagged) }
                )
            }
        }
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        color = if (selected) Saffron else CardSurface,
        shape = shape,
        border = BorderStroke(1.dp, if (selected) Saffron else OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PureWhite else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackTagPillRow(
    tags: List<TrackTagEntity>,
    modifier: Modifier = Modifier,
    maxVisible: Int = 3
) {
    if (tags.isEmpty()) return

    val visibleTags = tags.take(maxVisible)
    val overflowCount = (tags.size - maxVisible).coerceAtLeast(0)

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        visibleTags.forEach { tag ->
            TagPillBadge(text = tag.name)
        }
        if (overflowCount > 0) {
            TagPillBadge(text = stringResource(R.string.tags_pill_overflow, overflowCount.toString()))
        }
    }
}

@Composable
private fun TagPillBadge(text: String) {
    Surface(
        color = LightNeutral,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TrackTagToggleChip(
    label: String,
    selected: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        color = if (selected) Saffron else LightNeutral,
        shape = shape,
        border = BorderStroke(1.dp, if (selected) Saffron else OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = onToggle
            )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PureWhite else InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
