package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.SortDirection
import com.ei.ownplayer.ui.components.BlackSidePanel
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlackMuted

/**
 * Compact top-right sort picker matching the folder View & Sort popup.
 * Tapping an unselected field selects it with its default direction; tapping the selected field or Order button
 * toggles ascending/descending.
 */
@Composable
fun <F> SortSheet(
    fields: List<F>,
    selected: F,
    direction: SortDirection,
    label: @Composable (F) -> String,
    icon: (F) -> ImageVector,
    onSelect: (field: F, direction: SortDirection) -> Unit,
    defaultDirection: (F) -> SortDirection,
    onDismiss: () -> Unit,
) {
    BlackSidePanel(
        title = stringResource(R.string.sort_title),
        onDismiss = onDismiss,
        alignment = Alignment.TopEnd,
        topPadding = 52.dp,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                PopupSectionColumn(
                    title = stringResource(R.string.sort_title),
                    modifier = Modifier.weight(2f),
                ) {
                    fields.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth()) {
                            pair.forEach { field ->
                                val isSelected = field == selected
                                PopupOptionItem(
                                    selected = isSelected,
                                    label = label(field),
                                    icon = icon(field),
                                    onClick = {
                                        val next = if (isSelected) direction.toggled() else defaultDirection(field)
                                        onSelect(field, next)
                                    },
                                )
                            }
                        }
                    }
                }
                PopupColumnDivider()
                PopupSectionColumn(
                    title = stringResource(R.string.sort_order),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                ) {
                    val isAsc = direction == SortDirection.ASC
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PopupOptionItem(
                            selected = true,
                            label = stringResource(if (isAsc) R.string.sort_ascending else R.string.sort_descending),
                            icon = if (isAsc) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelect(selected, direction.toggled()) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PopupSectionColumn(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
        )
        content()
    }
}

@Composable
internal fun PopupColumnDivider() {
    VerticalDivider(
        modifier = Modifier.fillMaxHeight().padding(vertical = 4.dp),
        thickness = 1.dp,
        color = Divider,
    )
}

@Composable
internal fun RowScope.PopupOptionItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) = PopupOptionItem(
    selected = selected,
    label = label,
    icon = icon,
    modifier = Modifier.weight(1f),
    onClick = onClick,
)

@Composable
internal fun PopupOptionItem(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = if (selected) Accent else OnBlackMuted
    Column(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
