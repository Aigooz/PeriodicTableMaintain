package io.github.periodictable.maintain.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.periodictable.maintain.data.Element
import io.github.periodictable.maintain.data.ElementCategory

@Composable
fun PeriodicTableScreen(
    elements: List<Element>,
    query: String,
    selectedCategory: ElementCategory?,
    favorites: Set<Int>,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (ElementCategory?) -> Unit,
    onElementClick: (Element) -> Unit,
    onToggleFavorite: (Element) -> Unit,
    dataWarning: String? = null,
    preferGrid: Boolean = true,
    onViewModeChange: (Boolean) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    gridScrollState: ScrollState = rememberScrollState(),
) {
    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp < 600
    val fontScale = LocalDensity.current.fontScale
    val largeText = usesLargeTextLayout(fontScale)
    val focusManager = LocalFocusManager.current
    var fitTable by rememberSaveable { mutableStateOf(true) }
    val cellWidth = when {
        fontScale > 1.5f -> 60.dp
        fontScale > 1.15f -> 56.dp
        else -> 54.dp
    }
    val cellHeight = when {
        fontScale > 1.5f -> 96.dp
        fontScale > 1.15f -> 72.dp
        else -> 54.dp
    }
    val showGrid = query.isBlank() && selectedCategory == null &&
        (!compact || preferGrid)
    val darkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val canSwitchView = compact && query.isBlank() && selectedCategory == null
    val headerColor = if (darkSurface) Color(0xFF103330) else Color(0xFF073F3B)
    val headerContentColor = Color(0xFFF5FFFC)
    val categoryTint = if (darkSurface) 0.28f else 0.24f
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "元素周期表",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = headerContentColor,
                            maxLines = 1,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFC857)),
                            )
                            Text(
                                text = "1–118 · 离线数据",
                                style = MaterialTheme.typography.labelMedium,
                                color = headerContentColor.copy(alpha = 0.72f),
                            )
                        }
                    }
                    if (canSwitchView) {
                        if (showGrid && !largeText) {
                            IconButton(
                                onClick = { fitTable = !fitTable },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(headerContentColor.copy(alpha = 0.10f)),
                            ) {
                                Icon(
                                    Icons.Default.ZoomOutMap,
                                    contentDescription = if (fitTable) {
                                        "放大周期表"
                                    } else {
                                        "全览周期表"
                                    },
                                    tint = headerContentColor,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        IconButton(
                            onClick = { onViewModeChange(!preferGrid) },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(headerContentColor.copy(alpha = 0.10f)),
                        ) {
                            Icon(
                                imageVector = if (preferGrid) {
                                    Icons.Default.ViewAgenda
                                } else {
                                    Icons.Default.GridView
                                },
                                contentDescription = if (preferGrid) "切换到列表" else "切换到周期表",
                                tint = headerContentColor,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    placeholder = {
                        Text(
                            "搜索名称、符号或序号",
                            color = headerContentColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = headerContentColor.copy(alpha = 0.78f),
                        )
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "清除搜索",
                                    modifier = Modifier.size(18.dp),
                                    tint = headerContentColor.copy(alpha = 0.78f),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() },
                    ),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = headerContentColor,
                        unfocusedTextColor = headerContentColor,
                        cursorColor = Color(0xFFFFC857),
                        focusedContainerColor = headerContentColor.copy(alpha = 0.12f),
                        unfocusedContainerColor = headerContentColor.copy(alpha = 0.10f),
                        focusedBorderColor = headerContentColor.copy(alpha = 0.82f),
                        unfocusedBorderColor = headerContentColor.copy(alpha = 0.34f),
                        focusedPlaceholderColor = headerContentColor.copy(alpha = 0.64f),
                        unfocusedPlaceholderColor = headerContentColor.copy(alpha = 0.64f),
                    ),
                )
            }
        }
        item(key = "categories") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                        .padding(top = 5.dp, bottom = 1.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange(null) },
                        label = {
                            Text(
                                "全部",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.heightIn(min = 30.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
                items(ElementCategory.entries.filter { it != ElementCategory.UNKNOWN }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onCategoryChange(category) },
                        label = {
                            Text(
                                category.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier.heightIn(min = 32.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = category.color.copy(alpha = categoryTint),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(category.color),
                            )
                        },
                    )
                }
            }
        }
        if (dataWarning != null) {
            item(key = "data-warning") {
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        dataWarning,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        item(key = "result-spacing") {
            Spacer(Modifier.height(4.dp))
        }
        when {
            elements.isEmpty() -> item(key = "empty") {
                EmptyState(
                    query = query,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            }

            showGrid && elements.size == 118 -> item(key = "periodic-grid") {
                PeriodicGrid(
                    elements = elements,
                    favorites = favorites,
                    cellWidth = cellWidth,
                    cellHeight = cellHeight,
                    fitToWidth = fitTable && !largeText,
                    darkSurface = darkSurface,
                    scrollState = gridScrollState,
                    onElementClick = onElementClick,
                    onFavorite = onToggleFavorite,
                )
            }

            else -> items(elements, key = { it.atomicNumber }) { element ->
                ElementCard(
                    element = element,
                    favorite = element.atomicNumber in favorites,
                    darkSurface = darkSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp),
                    onClick = { onElementClick(element) },
                    onFavorite = { onToggleFavorite(element) },
                )
            }
        }
    }
}

@Composable
private fun ListSymbolBadge(symbol: String, color: Color, darkSurface: Boolean) {
    val fontScale = LocalDensity.current.fontScale
    val badgeSize = (44f * maxOf(1f, fontScale.coerceAtMost(2f))).dp
    Box(
        modifier = Modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (darkSurface) 0.20f else 0.12f))
            .border(
                1.dp,
                color.copy(alpha = if (darkSurface) 0.86f else 0.72f),
                RoundedCornerShape(6.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
@Composable
private fun EmptyState(query: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.heightIn(min = 180.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("没有匹配元素", style = MaterialTheme.typography.titleMedium)
            Text(
                if (query.isBlank()) "请选择其他分类" else "请尝试更短的名称、符号或原子序数",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PeriodicGrid(
    elements: List<Element>,
    favorites: Set<Int>,
    cellWidth: androidx.compose.ui.unit.Dp,
    cellHeight: androidx.compose.ui.unit.Dp,
    fitToWidth: Boolean,
    darkSurface: Boolean,
    scrollState: ScrollState,
    onElementClick: (Element) -> Unit,
    onFavorite: (Element) -> Unit,
) {
    val gap = if (fitToWidth) 1.dp else 3.dp
    val gridRows = remember(elements) { elements.groupBy { it.gridRow } }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val sidePadding = if (fitToWidth) 2.dp else 12.dp
        val rowLabelWidth = if (fitToWidth) 12.dp else 22.dp
        val fittedCellWidth = (
            (availableWidth - sidePadding * 2 - rowLabelWidth - gap * 17) / 18
            ).coerceAtLeast(12.dp)
        val effectiveCellWidth = if (fitToWidth) fittedCellWidth else cellWidth
        val effectiveCellHeight = if (fitToWidth) 30.dp else cellHeight
        val tableWidth = sidePadding * 2 + rowLabelWidth +
            effectiveCellWidth * 18 + gap * 17
        val dense = isDenseTableLayout(
            fontScale = LocalDensity.current.fontScale,
            usesFitToWidth = fitToWidth,
        )
        Box(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .width(if (fitToWidth) availableWidth else tableWidth)
                    .then(
                        if (fitToWidth) {
                            Modifier
                        } else {
                            Modifier.horizontalScroll(scrollState)
                        },
                    )
                    .padding(horizontal = sidePadding)
                    .padding(bottom = if (fitToWidth) 0.dp else 10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    Spacer(Modifier.width(rowLabelWidth))
                    for (column in 1..18) {
                        Text(
                            text = column.toString(),
                            modifier = Modifier.width(effectiveCellWidth),
                            style = if (dense) {
                                MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 7.sp,
                                    lineHeight = 8.sp,
                                )
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                for (row in 1..9) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = row.toString(),
                            modifier = Modifier
                                .width(rowLabelWidth)
                                .height(effectiveCellHeight),
                            style = if (dense) {
                                MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp)
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            for (column in 1..18) {
                                val element = gridRows[row]?.firstOrNull { it.gridColumn == column }
                                if (element == null) {
                                    Spacer(
                                        Modifier.size(
                                            width = effectiveCellWidth,
                                            height = effectiveCellHeight,
                                        ),
                                    )
                                } else {
                                    ElementCell(
                                        element = element,
                                        favorite = element.atomicNumber in favorites,
                                        cellWidth = effectiveCellWidth,
                                        cellHeight = effectiveCellHeight,
                                        dense = dense,
                                        darkSurface = darkSurface,
                                        onClick = { onElementClick(element) },
                                        onFavorite = { onFavorite(element) },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(if (fitToWidth) 2.dp else 3.dp))
                }
                Text(
                    "第 8 行：57–71 镧系 · 第 9 行：89–103 锕系",
                    style = if (dense) {
                        MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp)
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = rowLabelWidth, top = 6.dp),
                )
            }
            if (!fitToWidth) {
                HorizontalScrollIndicator(
                    scrollState = scrollState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ElementCell(
    element: Element,
    favorite: Boolean,
    cellWidth: androidx.compose.ui.unit.Dp,
    cellHeight: androidx.compose.ui.unit.Dp,
    dense: Boolean,
    darkSurface: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    val compactAtLargeText = LocalDensity.current.fontScale > 1.5f
    val accent = if (element.category == ElementCategory.UNKNOWN) {
        MaterialTheme.colorScheme.outline
    } else {
        element.category.color
    }
    val container = if (darkSurface) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        accent.copy(alpha = 0.075f)
    }
    Box(
        modifier = Modifier
            .size(width = cellWidth, height = cellHeight)
            .clip(RoundedCornerShape(if (dense) 3.dp else 6.dp))
            .background(container)
            .border(
                if (dense) 0.5.dp else 1.dp,
                accent.copy(alpha = if (darkSurface) 0.68f else 0.42f),
                RoundedCornerShape(if (dense) 3.dp else 6.dp),
            )
            .combinedClickable(
                onClickLabel = "打开${element.nameZh}详情",
                onLongClickLabel = if (favorite) "取消收藏${element.nameZh}" else "收藏${element.nameZh}",
                onClick = onClick,
                onLongClick = onFavorite,
            )
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "${element.atomicNumber}，${element.nameZh}，${element.symbol}"
                stateDescription = if (favorite) "已收藏" else "未收藏"
                customActions = listOf(
                    CustomAccessibilityAction(
                        label = if (favorite) {
                            "取消收藏${element.nameZh}"
                        } else {
                            "收藏${element.nameZh}"
                        },
                    ) {
                        onFavorite()
                        true
                    },
                )
            }
            .padding(if (dense) 1.dp else 3.dp),
    ) {
        Text(
            text = element.atomicNumber.toString(),
            style = if (dense) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 6.sp, lineHeight = 6.sp)
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopStart),
            maxLines = 1,
        )
        // Favoriting is a long-press or a TalkBack custom action on the cell.
        // Show a marker only when it communicates an active favorite.
        if (favorite && !dense) {
            Icon(
                Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(12.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
        Text(
            text = element.symbol,
            style = if (dense) {
                MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                )
            } else {
                MaterialTheme.typography.titleSmall
            },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (dense) 0.dp else (-1).dp),
            maxLines = 1,
        )
        if (!dense && !compactAtLargeText) {
            Text(
                text = element.nameZh,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 3.dp),
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (dense) 2.dp else 3.dp)
                .background(accent),
        )
    }
}

internal fun isDenseTableLayout(fontScale: Float, usesFitToWidth: Boolean): Boolean =
    usesFitToWidth && fontScale <= 1.3f

@Composable
private fun ElementCard(
    element: Element,
    favorite: Boolean,
    darkSurface: Boolean,
    modifier: Modifier = Modifier,
    onClick: (Element) -> Unit,
    onFavorite: () -> Unit,
) {
    Card(
        modifier = modifier.clickable { onClick(element) },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ListSymbolBadge(
                symbol = element.symbol,
                color = element.category.color,
                darkSurface = darkSurface,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("${element.atomicNumber} · ${element.nameZh}", fontWeight = FontWeight.SemiBold)
                Text(
                    "${element.nameEn} · ${element.atomicMassDisplay}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (favorite) {
                        "取消收藏 ${element.nameZh}"
                    } else {
                        "收藏 ${element.nameZh}"
                    },
                    tint = if (favorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun HorizontalScrollIndicator(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val maxValue = scrollState.maxValue
    val progress = if (maxValue > 0) {
        (scrollState.value.toFloat() / maxValue).coerceIn(0f, 1f)
    } else {
        0f
    }
    BoxWithConstraints(
        modifier = modifier
            .width(86.dp)
            .height(4.dp),
    ) {
        val thumbWidth = 26.dp
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        )
        Box(
            Modifier
                .width(thumbWidth)
                .height(4.dp)
                .offset(x = (maxWidth - thumbWidth) * progress)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)),
        )
    }
}

