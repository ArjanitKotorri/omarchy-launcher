package com.omarchy.launcher.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.theme.LocalOmarchyColors

enum class FocusSearchEngine(val label: String) {
    BRAVE("Brave"),
    DDG("DDG"),
    GOOGLE("Google"),
}

/**
 * Ultra-minimal, distraction-free Focus Search overlay targeting Brave Browser.
 * Zero news feeds, zero trending suggestions, zero bloat — just type and jump straight to results.
 */
@Composable
fun FocusSearchModal(
    onSubmit: (query: String, engine: FocusSearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    var query by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf(FocusSearchEngine.BRAVE) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val submitNow: () -> Unit = {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            onSubmit(clean, engine)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp, vertical = 96.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.background.copy(alpha = 0.96f))
                .border(1.5.dp, c.accent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "FOCUS SEARCH // BRAVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = c.accent,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = c.foreground.copy(alpha = 0.65f),
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss),
                )
            }

            // Distraction-free Search Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.darkerBackground.copy(alpha = 0.9f))
                    .border(1.dp, c.accent.copy(alpha = 0.7f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search or enter URL...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.foreground.copy(alpha = 0.45f),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.brightForeground),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitNow() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        text = "GO ›",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.accent,
                        modifier = Modifier
                            .background(c.accent.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .border(0.75.dp, c.accent, RoundedCornerShape(4.dp))
                            .clickable(onClick = submitNow)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Minimal Engine Selector (defaults to Brave Search, always opens in Brave Browser)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FocusSearchEngine.entries.forEach { item ->
                        val active = item == engine
                        Box(
                            modifier = Modifier
                                .background(
                                    if (active) c.accent.copy(alpha = 0.20f) else c.darkerBackground.copy(alpha = 0.7f),
                                    RoundedCornerShape(4.dp),
                                )
                                .border(
                                    0.75.dp,
                                    if (active) c.accent else c.foreground.copy(alpha = 0.16f),
                                    RoundedCornerShape(4.dp),
                                )
                                .clickable { engine = item }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (active) c.accent else c.foreground.copy(alpha = 0.75f),
                            )
                        }
                    }
                }

                Text(
                    text = "opens in Brave",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.foreground.copy(alpha = 0.5f),
                )
            }
        }
    }
}
