package com.samiiino.gallery.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.samiiino.gallery.preferences.AppChoice
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.CheckPosition
import com.samiiino.gallery.preferences.DateAlignment
import com.samiiino.gallery.preferences.DayHeaderSize
import com.samiiino.gallery.preferences.DayRadius
import com.samiiino.gallery.preferences.GridSpacing
import com.samiiino.gallery.preferences.SelectionStyle
import com.samiiino.gallery.preferences.TabShape
import com.samiiino.gallery.preferences.TileCorners
import com.samiiino.gallery.design.R as DesignR

private inline fun <reified T : Enum<T>> SettingsPageState.chosen(choice: AppChoice): T =
    (choices[choice] ?: choice.default) as T

private fun SettingsPageState.on(toggle: AppToggle): Boolean = toggles[toggle] ?: toggle.default

/** A small mock of the timeline and tab bar drawn with the current settings. */
@Composable
internal fun LookPreview(state: SettingsPageState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val gap = state.chosen<GridSpacing>(AppChoice.GRID_SPACING).dp.dp
    val tileShape = RoundedCornerShape(state.chosen<TileCorners>(AppChoice.TILE_CORNERS).dp.dp)
    val selection = state.chosen<SelectionStyle>(AppChoice.SELECTION_STYLE)
    val check = state.chosen<CheckPosition>(AppChoice.CHECK_POSITION)
    val blockRadius = if (state.on(AppToggle.DAY_GROUP_CORNERS)) state.chosen<DayRadius>(AppChoice.DAY_GROUP_RADIUS).dp.dp else 0.dp
    val headerStyle = when (state.chosen<DayHeaderSize>(AppChoice.DAY_HEADER_SIZE)) {
        DayHeaderSize.SMALL -> MaterialTheme.typography.titleSmall
        DayHeaderSize.NORMAL -> MaterialTheme.typography.titleMedium
        DayHeaderSize.LARGE -> MaterialTheme.typography.headlineSmall
    }
    val description = stringResource(R.string.settings_preview_description)
    Column(
        modifier.widthIn(max = 420.dp).fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.surfaceContainer)
            .padding(12.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.settings_preview_date),
            style = headerStyle,
            textAlign = if (state.chosen<DateAlignment>(AppChoice.DATE_ALIGNMENT) == DateAlignment.CENTER) TextAlign.Center
                else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(Modifier.clip(RoundedCornerShape(blockRadius)), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(2) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(5) { column ->
                        val index = row * 5 + column
                        val selected = index == 1
                        val art = Brush.linearGradient(when (index % 3) {
                            0 -> listOf(colors.primary, colors.tertiaryContainer)
                            1 -> listOf(colors.tertiary, colors.secondaryContainer)
                            else -> listOf(colors.secondary, colors.primaryContainer)
                        })
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(tileShape)
                            .background(if (selected && selection == SelectionStyle.SHRINK) colors.primaryContainer
                                else colors.surfaceContainerHighest)) {
                            Box(Modifier.fillMaxSize()
                                .padding(if (selected && selection == SelectionStyle.SHRINK) 6.dp else 0.dp)
                                .clip(if (selected) RoundedCornerShape(10.dp) else tileShape)
                                .background(art))
                            if (selected && selection == SelectionStyle.TINT) {
                                Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = 0.4f)))
                            }
                            if (selected && selection == SelectionStyle.OUTLINE) {
                                Box(Modifier.fillMaxSize().border(3.dp, colors.primary, tileShape))
                            }
                            if (state.on(AppToggle.TILE_BORDER)) {
                                Box(Modifier.fillMaxSize().border(1.dp, colors.outline, tileShape))
                            }
                            if (state.on(AppToggle.FILE_NAMES)) {
                                Text("IMG_$index", style = MaterialTheme.typography.labelSmall, color = colors.inverseOnSurface,
                                    maxLines = 1, overflow = TextOverflow.Clip,
                                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                        .background(colors.inverseSurface.copy(alpha = 0.7f)).padding(horizontal = 3.dp))
                            }
                            if (index == 7 && state.on(AppToggle.MEDIA_BADGES)) {
                                Text("0:12", style = MaterialTheme.typography.labelSmall, color = colors.inverseOnSurface,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp)
                                        .background(colors.inverseSurface.copy(alpha = 0.8f), CircleShape)
                                        .padding(horizontal = 4.dp))
                            }
                            if (selected) {
                                Box(Modifier.align(if (check == CheckPosition.TOP_START) Alignment.TopStart else Alignment.TopEnd)
                                    .padding(3.dp).size(18.dp).background(colors.primary, CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Check, null, Modifier.size(12.dp), tint = colors.onPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
        val tabShape = RoundedCornerShape(percent = state.chosen<TabShape>(AppChoice.TAB_SHAPE).percent)
        Row(
            Modifier.fillMaxWidth().clip(tabShape).background(colors.surfaceContainerHighest).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(DesignR.string.design_nav_timeline, DesignR.string.design_nav_albums, DesignR.string.design_nav_folders)
                .forEachIndexed { index, label ->
                    Column(
                        Modifier.weight(1f).clip(tabShape)
                            .background(if (index == 0) colors.primary else colors.surfaceContainerHighest)
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val tint = if (index == 0) colors.onPrimary else colors.onSurfaceVariant
                        Box(Modifier.size(12.dp).background(tint, RoundedCornerShape(3.dp)))
                        if (state.on(AppToggle.NAV_LABELS)) {
                            Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                        }
                    }
                }
        }
    }
}
