package com.omarchy.launcher.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omarchy.launcher.theme.CustomThemeConfig
import com.omarchy.launcher.theme.LocalOmarchyColors
import com.omarchy.launcher.theme.extractColorsFromBitmap
import com.omarchy.launcher.theme.parseHexOr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class BasePreset(
    val label: String,
    val bgHex: String,
    val fgHex: String,
    val isDark: Boolean,
)

private val BasePresets = listOf(
    BasePreset("Dark", "#14161F", "#D8DEE9", true),
    BasePreset("AMOLED", "#000000", "#E5E9F0", true),
    BasePreset("Slate", "#1E222D", "#ECEFF4", true),
    BasePreset("Light", "#F4F5F7", "#232733", false),
)

private val AccentSwatches = listOf(
    "#50FA7B", // Neon Green
    "#7AA2F7", // Tokyo Blue
    "#7DCFFF", // Cyber Cyan
    "#F7768E", // Rose Red
    "#E0AF68", // Amber Gold
    "#BB9AF7", // Neon Purple
    "#FF9E64", // Coral Orange
    "#2AC3DE", // Mint Teal
    "#F5C2E7", // Catppuccin Pink
    "#A6E3A1", // Soft Sage
    "#E5E9F0", // Crisp Ice
    "#FF5555", // Crimson
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomThemeCreatorModal(
    onSave: (CustomThemeConfig, List<Uri>) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current

    var themeName by remember { mutableStateOf("") }
    var bgHex by remember { mutableStateOf("#14161F") }
    var fgHex by remember { mutableStateOf("#D8DEE9") }
    var accentHex by remember { mutableStateOf("#50FA7B") }
    var isDark by remember { mutableStateOf(true) }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var previewBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris.take(8)
        }
    }

    // Decode small preview thumbnails & auto-extract matching colors when first photo is picked
    LaunchedEffect(selectedUris) {
        if (selectedUris.isEmpty()) {
            previewBitmaps = emptyList()
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) {
            selectedUris.mapNotNull { uri ->
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    var sample = 1
                    while ((bounds.outWidth / sample) > 480 || (bounds.outHeight / sample) > 480) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }.getOrNull()
            }
        }
        previewBitmaps = decoded
        decoded.firstOrNull()?.let { firstBmp ->
            val extracted = withContext(Dispatchers.Default) { extractColorsFromBitmap(firstBmp) }
            bgHex = extracted.backgroundHex
            fgHex = extracted.foregroundHex
            accentHex = extracted.accentHex
            isDark = extracted.isDark
        }
    }

    val previewBg = parseHexOr(bgHex, Color(0xFF14161F))
    val previewFg = parseHexOr(fgHex, Color(0xFFD8DEE9))
    val previewAccent = parseHexOr(accentHex, Color(0xFF50FA7B))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 18.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .background(c.background.copy(alpha = 0.97f))
                .border(1.5.dp, c.accent.copy(alpha = 0.9f))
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
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "THEME STUDIO // CUSTOM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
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

            HorizontalDivider(thickness = 0.75.dp, color = c.foreground.copy(alpha = 0.16f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Live Mini Omarchy Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(previewBg)
                        .border(1.5.dp, previewAccent, RoundedCornerShape(6.dp)),
                ) {
                    previewBitmaps.firstOrNull()?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Wallpaper Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.32f)),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Mini Waybar preview
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ">_  •  1",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                ),
                                color = previewAccent,
                            )
                            Text(
                                text = "06:35  100%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = previewFg,
                            )
                        }
                        // Mini Clock + Theme Name preview
                        Column {
                            Text(
                                text = "06:35",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Light,
                                ),
                                color = previewFg,
                            )
                            Text(
                                text = "— ${themeName.ifBlank { "CUSTOM THEME" }.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
                                color = previewAccent,
                            )
                        }
                    }
                }

                // 1. Theme Name
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "1. THEME NAME",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = c.foreground.copy(alpha = 0.6f),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.darkerBackground)
                            .border(1.dp, c.foreground.copy(alpha = 0.22f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (themeName.isEmpty()) {
                            Text(
                                text = "e.g. Cyber Forest, Midnight Gold...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.foreground.copy(alpha = 0.42f),
                            )
                        }
                        BasicTextField(
                            value = themeName,
                            onValueChange = { themeName = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                            cursorBrush = SolidColor(c.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 2. Wallpapers (Pick 1 or multiple photos + Auto-Match Colors)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "2. WALLPAPERS (${selectedUris.size})",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = c.foreground.copy(alpha = 0.6f),
                        )
                        if (previewBitmaps.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clickable {
                                        previewBitmaps.firstOrNull()?.let { bmp ->
                                            val ex = extractColorsFromBitmap(bmp)
                                            bgHex = ex.backgroundHex
                                            fgHex = ex.foregroundHex
                                            accentHex = ex.accentHex
                                            isDark = ex.isDark
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Auto-Match Colors",
                                    tint = c.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "Auto-Match",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.accent,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.accent.copy(alpha = 0.12f))
                            .border(1.dp, c.accent.copy(alpha = 0.55f))
                            .clickable { photoPicker.launch("image/*") }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (selectedUris.isEmpty()) "Pick Background Photo(s)" else "Change / Pick Photos (${selectedUris.size})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.accent,
                        )
                    }

                    if (previewBitmaps.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(previewBitmaps) { _, bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 58.dp, height = 42.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .border(1.dp, previewAccent.copy(alpha = 0.7f), RoundedCornerShape(4.dp)),
                                )
                            }
                        }
                    }
                }

                // 3. Base Surface Preset (1-tap!)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "3. BASE SURFACE",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                        color = c.foreground.copy(alpha = 0.6f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BasePresets.forEach { preset ->
                            val selected = bgHex.equals(preset.bgHex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (selected) c.accent.copy(alpha = 0.18f) else c.darkerBackground,
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) c.accent else c.foreground.copy(alpha = 0.18f),
                                    )
                                    .clickable {
                                        bgHex = preset.bgHex
                                        fgHex = preset.fgHex
                                        isDark = preset.isDark
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    ),
                                    color = if (selected) c.accent else c.foreground,
                                )
                            }
                        }
                    }
                }

                // 4. Accent Swatches (12 vibrant 1-tap Omarchy colors + hex display)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "4. ACCENT COLOR",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = c.foreground.copy(alpha = 0.6f),
                        )
                        Text(
                            text = accentHex.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = previewAccent,
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AccentSwatches.forEach { hex ->
                            val swatchColor = parseHexOr(hex, c.accent)
                            val selected = accentHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape,
                                    )
                                    .clickable { accentHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.75.dp, color = c.foreground.copy(alpha = 0.16f))

            // Save & Apply Action Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(c.darkerBackground)
                        .border(1.dp, c.foreground.copy(alpha = 0.22f))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "CANCEL",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.foreground,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.6f)
                        .background(previewAccent.copy(alpha = 0.22f))
                        .border(1.dp, previewAccent)
                        .clickable {
                            val cleanName = themeName.trim().ifBlank { "Custom Theme" }
                            val baseSlug = cleanName
                                .lowercase()
                                .replace(Regex("[^a-z0-9]+"), "-")
                                .trim('-')
                                .ifBlank { "custom" }
                            val uniqueSlug = "custom-${baseSlug}-${System.currentTimeMillis() % 10000}"
                            onSave(
                                CustomThemeConfig(
                                    slug = uniqueSlug,
                                    displayName = cleanName,
                                    backgroundHex = bgHex,
                                    foregroundHex = fgHex,
                                    accentHex = accentHex,
                                    isDark = isDark,
                                ),
                                selectedUris,
                            )
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "SAVE & APPLY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = previewAccent,
                    )
                }
            }
        }
    }
}
