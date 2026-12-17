package com.omarchy.launcher.ui.walker

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.data.AppInfo
import com.omarchy.launcher.data.WalkerResult
import com.omarchy.launcher.data.rememberWebAppIcon
import com.omarchy.launcher.theme.LocalOmarchyColors

private enum class WalkerFilterTab(val label: String) {
    RECENT("RECENT"),
    TOP_USED("TOP USED"),
    ALL("ALL"),
    WEB("WEB"),
}

/**
 * Sleek floating Walker Universal Search Palette (matches Omarchy's Quickshell / Walker look).
 * Includes Quick Access (frequent/recent apps) + minimal filter tabs (`ALL`, `RECENT`, `TOP USED`, `WEB`)
 * when browsing, and instant fuzzy search the moment you type.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalkerOverlay(
    query: String,
    results: List<WalkerResult>,
    recentApps: List<AppInfo> = emptyList(),
    appLaunchCounts: Map<String, Int> = emptyMap(),
    appLastUsed: Map<String, Long> = emptyMap(),
    splitTargetWorkspace: Int? = null,
    canSplit: Boolean = false,
    onQueryChange: (String) -> Unit,
    onExecuteResult: (WalkerResult) -> Unit,
    onPinApp: (String) -> Unit,
    onFloatApp: (AppInfo) -> Unit = {},
    onSplitApp: (AppInfo) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val focusRequester = remember { FocusRequester() }
    var activeTab by remember { mutableStateOf(WalkerFilterTab.RECENT) }

    val allAppsMap = remember(results) {
        results.filterIsInstance<WalkerResult.AppMatch>().associate { it.app.packageName to it.app }
    }

    // Top 5 Quick Access apps (combines local most-used/recent launches + system recentApps)
    val quickAccessApps = remember(results, recentApps, appLaunchCounts, appLastUsed) {
        val ranked = allAppsMap.values.sortedWith(
            compareByDescending<AppInfo> { appLaunchCounts[it.packageName] ?: 0 }
                .thenByDescending { appLastUsed[it.packageName] ?: 0L },
        ).filter { (appLaunchCounts[it.packageName] ?: 0) > 0 || (appLastUsed[it.packageName] ?: 0L) > 0L }

        val merged = LinkedHashMap<String, AppInfo>()
        ranked.forEach { merged[it.packageName] = it }
        recentApps.forEach { if (it.packageName in allAppsMap) merged.putIfAbsent(it.packageName, it) }
        merged.values.take(5).toList()
    }

    val displayedResults = remember(query, results, activeTab, recentApps, appLaunchCounts, appLastUsed) {
        if (query.isNotBlank()) {
            results
        } else {
            when (activeTab) {
                WalkerFilterTab.ALL -> results
                WalkerFilterTab.WEB -> results.filterIsInstance<WalkerResult.WebAppMatch>()
                WalkerFilterTab.RECENT -> {
                    val appMatches = results.filterIsInstance<WalkerResult.AppMatch>()
                    val byRecent = appMatches.sortedWith(
                        compareByDescending<WalkerResult.AppMatch> { appLastUsed[it.app.packageName] ?: 0L }
                            .thenBy {
                                val idx = recentApps.indexOfFirst { r -> r.packageName == it.app.packageName }
                                if (idx >= 0) idx else Int.MAX_VALUE
                            }
                            .thenBy { it.app.label.lowercase() },
                    )
                    val usedOnly = byRecent.filter {
                        (appLastUsed[it.app.packageName] ?: 0L) > 0L ||
                            recentApps.any { r -> r.packageName == it.app.packageName }
                    }
                    usedOnly.ifEmpty { byRecent.take(20) }
                }
                WalkerFilterTab.TOP_USED -> {
                    val appMatches = results.filterIsInstance<WalkerResult.AppMatch>()
                    val byCount = appMatches.sortedWith(
                        compareByDescending<WalkerResult.AppMatch> { appLaunchCounts[it.app.packageName] ?: 0 }
                            .thenByDescending { appLastUsed[it.app.packageName] ?: 0L }
                            .thenBy { it.app.label.lowercase() },
                    )
                    val usedOnly = byCount.filter { (appLaunchCounts[it.app.packageName] ?: 0) > 0 }
                    usedOnly.ifEmpty { byCount.take(20) }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .imePadding()
            .padding(start = 16.dp, end = 16.dp, top = 46.dp, bottom = 18.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.background.copy(alpha = 0.95f))
                .border(1.5.dp, c.accent.copy(alpha = 0.9f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
        ) {
            // Split-Tile Picker banner when triggered from Waybar long-press
            if (splitTargetWorkspace != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SPLIT WORKSPACE $splitTargetWorkspace WITH...",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp,
                        ),
                        color = c.accent,
                    )
                    Text(
                        text = "PICK APP",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.foreground.copy(alpha = 0.7f),
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = c.accent.copy(alpha = 0.35f))
            }

            // Search prompt row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search apps, >cmd, =calc, ?web...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.foreground.copy(alpha = 0.5f),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.brightForeground),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { results.firstOrNull()?.let(onExecuteResult) },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = c.foreground.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            if (query.isNotEmpty()) onQueryChange("") else onDismiss()
                        },
                )
            }

            // Filter tabs + Quick Prefix pills (when browsing with empty query)
            if (query.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WalkerFilterTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val chipShape = RoundedCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(if (selected) c.accent.copy(alpha = 0.22f) else c.darkerBackground.copy(alpha = 0.6f))
                                .border(
                                    1.dp,
                                    if (selected) c.accent else c.foreground.copy(alpha = 0.14f),
                                    chipShape,
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = if (selected) c.accent else c.foreground.copy(alpha = 0.72f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    PrefixPill(">cmd", c.accent) { onQueryChange(">") }
                    PrefixPill("=calc", c.green) { onQueryChange("=") }
                    PrefixPill("?web", c.cyan) { onQueryChange("?") }
                }

                // Compact Quick Access strip of top 5 most-used apps right above RECENT (1-tap launch!)
                if (activeTab == WalkerFilterTab.RECENT && quickAccessApps.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.10f))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "QUICK ACCESS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
                            ),
                            color = c.accent.copy(alpha = 0.75f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            quickAccessApps.forEach { app ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (splitTargetWorkspace != null) {
                                                    onSplitApp(app)
                                                } else {
                                                    onExecuteResult(WalkerResult.AppMatch(app, score = 100))
                                                }
                                            },
                                            onLongClick = { onPinApp(app.packageName) },
                                        )
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = app.label,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .background(c.accent.copy(alpha = 0.2f), RoundedCornerShape(9.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = app.label.take(1).uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = c.accent,
                                            )
                                        }
                                    }
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = c.foreground.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Quick prefix pills while typing
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrefixPill(">cmd", c.accent) { onQueryChange(">") }
                    PrefixPill(">theme", c.magenta) { onQueryChange(">theme ") }
                    PrefixPill("=calc", c.green) { onQueryChange("=") }
                    PrefixPill("?web", c.cyan) { onQueryChange("?") }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = c.foreground.copy(alpha = 0.12f))

            // Clean borderless result rows (top match subtly highlighted like Omarchy cursor row)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                itemsIndexed(displayedResults) { index, item ->
                    val highlight = index == 0 && query.isNotBlank()
                    val rowBg = if (highlight) c.foreground.copy(alpha = 0.10f) else Color.Transparent

                    when (item) {
                        is WalkerResult.AppMatch -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .combinedClickable(
                                        onClick = {
                                            if (splitTargetWorkspace != null) {
                                                onSplitApp(item.app)
                                            } else {
                                                onExecuteResult(item)
                                            }
                                        },
                                        onLongClick = { onPinApp(item.app.packageName) },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (item.app.icon != null) {
                                    Image(
                                        bitmap = item.app.icon,
                                        contentDescription = item.app.label,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .background(c.accent.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = item.app.label.take(1).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.accent,
                                        )
                                    }
                                }
                                Text(
                                    text = item.app.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (highlight) c.brightForeground else c.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (canSplit && splitTargetWorkspace == null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(c.accent.copy(alpha = 0.16f))
                                            .border(1.dp, c.accent.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                            .clickable { onSplitApp(item.app) }
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = "SPLIT",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.accent,
                                        )
                                    }
                                }
                                if (splitTargetWorkspace == null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(c.background.copy(alpha = 0.72f))
                                            .border(1.dp, c.accent.copy(alpha = 0.40f), RoundedCornerShape(4.dp))
                                            .clickable { onFloatApp(item.app) }
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = "FLOAT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.foreground.copy(alpha = 0.72f),
                                        )
                                    }
                                }
                            }
                        }

                        is WalkerResult.WebAppMatch -> {
                            val webIcon = rememberWebAppIcon(item.webApp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable { onExecuteResult(item) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (webIcon != null) {
                                    Image(
                                        bitmap = webIcon,
                                        contentDescription = item.webApp.name,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(6.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .background(c.cyan.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                                            .border(1.dp, c.cyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = c.cyan,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = item.webApp.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (highlight) c.brightForeground else c.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "WEB APP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.cyan,
                                )
                            }
                        }

                        is WalkerResult.CommandMatch -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable { onExecuteResult(item) }
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = c.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.brightForeground,
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.foreground.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }

                        is WalkerResult.CalcResult -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.foreground.copy(alpha = 0.08f))
                                    .clickable { onExecuteResult(item) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Calculate,
                                        contentDescription = null,
                                        tint = c.green,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = item.expression,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = c.foreground,
                                    )
                                }
                                Text(
                                    text = "= ${item.value}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = c.green,
                                )
                            }
                        }

                        is WalkerResult.WebSearchResult -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable { onExecuteResult(item) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = c.cyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Search web for \"${item.query}\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.cyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefixPill(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}
