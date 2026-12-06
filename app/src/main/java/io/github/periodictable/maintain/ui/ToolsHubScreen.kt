package io.github.periodictable.maintain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal enum class ToolsHubSection(val title: String) {
    FREQUENT("常用"),
    CHEMISTRY("化学工具"),
    APPLICATION("应用"),
}

internal enum class ToolsHubDestination(
    val section: ToolsHubSection,
    val title: String,
    val accessibilityLabel: String,
) {
    SAVED(
        section = ToolsHubSection.FREQUENT,
        title = "收藏与笔记",
        accessibilityLabel = "打开收藏与笔记",
    ),
    CHEMISTRY(
        section = ToolsHubSection.FREQUENT,
        title = "化学物质与化学式",
        accessibilityLabel = "打开化学物质与化学式",
    ),
    CALCULATOR(
        section = ToolsHubSection.FREQUENT,
        title = "摩尔计算",
        accessibilityLabel = "打开摩尔计算",
    ),
    ISOTOPES(
        section = ToolsHubSection.CHEMISTRY,
        title = "同位素搜索",
        accessibilityLabel = "打开同位素搜索",
    ),
    REFERENCE_TABLES(
        section = ToolsHubSection.CHEMISTRY,
        title = "实用图表",
        accessibilityLabel = "打开实用参考表",
    ),
    REACTIONS(
        section = ToolsHubSection.CHEMISTRY,
        title = "反应与术语",
        accessibilityLabel = "打开反应与术语",
    ),
    SETTINGS(
        section = ToolsHubSection.APPLICATION,
        title = "设置",
        accessibilityLabel = "打开应用设置",
    ),
    ABOUT_PRIVACY(
        section = ToolsHubSection.APPLICATION,
        title = "关于与隐私",
        accessibilityLabel = "打开关于与隐私",
    ),
}

internal data class ToolsHubGroup(
    val section: ToolsHubSection,
    val destinations: List<ToolsHubDestination>,
) {
    val title: String
        get() = section.title
}

internal fun buildToolsHubGroups(): List<ToolsHubGroup> =
    ToolsHubSection.entries.mapNotNull { section ->
        val destinations = ToolsHubDestination.entries.filter { it.section == section }
        destinations.takeIf { it.isNotEmpty() }?.let { ToolsHubGroup(section, it) }
    }

internal fun toolsHubDestinations(groups: List<ToolsHubGroup>): List<ToolsHubDestination> =
    groups.flatMap { it.destinations }

internal fun toolsHubStatusText(groups: List<ToolsHubGroup>): String =
    "${toolsHubDestinations(groups).size} 个入口 · ${groups.size} 组"

internal fun toolsHubDestinationScreen(destination: ToolsHubDestination): AppScreen =
    when (destination) {
        ToolsHubDestination.SAVED -> AppScreen.SAVED
        ToolsHubDestination.CHEMISTRY -> AppScreen.CHEMISTRY
        ToolsHubDestination.CALCULATOR -> AppScreen.CALCULATOR
        ToolsHubDestination.ISOTOPES -> AppScreen.ISOTOPES
        ToolsHubDestination.REFERENCE_TABLES -> AppScreen.REFERENCE_TABLES
        ToolsHubDestination.REACTIONS -> AppScreen.REACTIONS
        ToolsHubDestination.SETTINGS -> AppScreen.SETTINGS
        ToolsHubDestination.ABOUT_PRIVACY -> AppScreen.ABOUT
    }

internal fun toolsHubColumnCount(
    availableWidthDp: Float,
    fontScale: Float = 1f,
): Int {
    val safeScale = fontScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    val effectiveWidth = availableWidthDp.coerceAtLeast(0f) / safeScale
    return when {
        effectiveWidth < 340f -> 1
        effectiveWidth < 600f -> 2
        effectiveWidth < 860f -> 3
        else -> 4
    }
}

@Composable
fun ToolsHubScreen(
    onOpenSaved: () -> Unit,
    onOpenChemistry: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenIsotopes: () -> Unit,
    onOpenReferenceTables: () -> Unit,
    onOpenReactions: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAboutPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember { buildToolsHubGroups() }
    val statusText = remember(groups) { toolsHubStatusText(groups) }
    val fontScale = LocalDensity.current.fontScale
    val onOpenDestination: (ToolsHubDestination) -> Unit = { destination ->
        when (toolsHubDestinationScreen(destination)) {
            AppScreen.SAVED -> onOpenSaved()
            AppScreen.CHEMISTRY -> onOpenChemistry()
            AppScreen.CALCULATOR -> onOpenCalculator()
            AppScreen.ISOTOPES -> onOpenIsotopes()
            AppScreen.REFERENCE_TABLES -> onOpenReferenceTables()
            AppScreen.REACTIONS -> onOpenReactions()
            AppScreen.SETTINGS -> onOpenSettings()
            AppScreen.ABOUT -> onOpenAboutPrivacy()
            else -> Unit
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val contentWidth = maxWidth.coerceAtMost(960.dp)
        val columnCount = toolsHubColumnCount(maxWidth.value, fontScale)
        Column(modifier = Modifier.fillMaxSize()) {
            ToolsHubHeader(
                statusText = statusText,
                contentWidth = contentWidth,
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    modifier = Modifier
                        .width(contentWidth)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = AppVisualTokens.PageGutter,
                        top = 10.dp,
                        end = AppVisualTokens.PageGutter,
                        bottom = 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEachIndexed { groupIndex, group ->
                        item(
                            key = "group-${group.section.name}",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            ToolsHubGroupHeader(
                                group = group,
                                topPadding = if (groupIndex == 0) 2.dp else 12.dp,
                            )
                        }
                        items(
                            items = group.destinations,
                            key = { it.name },
                        ) { destination ->
                            ToolsHubActionTile(
                                destination = destination,
                                section = group.section,
                                onClick = { onOpenDestination(destination) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsHubHeader(
    statusText: String,
    contentWidth: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .width(contentWidth)
                .heightIn(min = AppVisualTokens.HeaderHeight)
                .padding(horizontal = AppVisualTokens.PageGutter, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "更多工具",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ToolsHubGroupHeader(
    group: ToolsHubGroup,
    topPadding: androidx.compose.ui.unit.Dp,
) {
    val accent = toolsHubSectionColor(group.section)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Text(
            text = group.title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = group.destinations.size.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToolsHubActionTile(
    destination: ToolsHubDestination,
    section: ToolsHubSection,
    onClick: () -> Unit,
) {
    val accent = toolsHubSectionColor(section)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = destination.accessibilityLabel
            },
        shape = RoundedCornerShape(AppVisualTokens.PanelRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f),
        ),
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = toolsHubIcon(destination),
                    contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = accent,
                )
            }
            Text(
                text = destination.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun toolsHubSectionColor(section: ToolsHubSection): Color =
    when (section) {
        ToolsHubSection.FREQUENT -> MaterialTheme.colorScheme.primary
        ToolsHubSection.CHEMISTRY -> MaterialTheme.colorScheme.secondary
        ToolsHubSection.APPLICATION -> MaterialTheme.colorScheme.tertiary
    }

private fun toolsHubIcon(destination: ToolsHubDestination): ImageVector =
    when (destination) {
        ToolsHubDestination.SAVED -> Icons.Outlined.Bookmark
        ToolsHubDestination.CHEMISTRY -> Icons.Outlined.Science
        ToolsHubDestination.CALCULATOR -> Icons.Outlined.Calculate
        ToolsHubDestination.ISOTOPES -> Icons.Outlined.Biotech
        ToolsHubDestination.REFERENCE_TABLES -> Icons.Outlined.TableChart
        ToolsHubDestination.REACTIONS -> Icons.AutoMirrored.Filled.MenuBook
        ToolsHubDestination.SETTINGS -> Icons.Outlined.Settings
        ToolsHubDestination.ABOUT_PRIVACY -> Icons.Outlined.PrivacyTip
    }
