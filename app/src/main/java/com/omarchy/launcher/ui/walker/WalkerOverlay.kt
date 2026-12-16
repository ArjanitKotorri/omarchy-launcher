package com.omarchy.launcher.ui.walker

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.remember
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
import com.omarchy.launcher.data.WalkerResult
import com.omarchy.launcher.data.rememberWebAppIcon
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Sleek floating Walker Universal Search Palette (matches Omarchy's Quickshell / Walker look).
 * Clean translucent surface, crisp 1.5dp accent border, real app icons, zero visual clutter.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalkerOverlay(
    query: String,
    results: List<WalkerResult>,
    onQueryChange: (String) -> Unit,
    onExecuteResult: (WalkerResult) -> Unit,
    onPinApp: (String) -> Unit,
    onFloatApp: (com.omarchy.launcher.data.AppInfo) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val focusRequester = remember { FocusRequester() }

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

            // Quick prefix pills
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

            HorizontalDivider(thickness = 1.dp, color = c.foreground.copy(alpha = 0.12f))

            // Clean borderless result rows (top match subtly highlighted like Omarchy cursor row)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            ) {
                itemsIndexed(results) { index, item ->
                    val highlight = index == 0 && query.isNotBlank()
                    val rowBg = if (highlight) c.foreground.copy(alpha = 0.10f) else Color.Transparent

                    when (item) {
                        is WalkerResult.AppMatch -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .combinedClickable(
                                        onClick = { onExecuteResult(item) },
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
