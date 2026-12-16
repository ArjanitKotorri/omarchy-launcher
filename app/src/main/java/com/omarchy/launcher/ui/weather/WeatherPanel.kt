package com.omarchy.launcher.ui.weather

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.omarchy.launcher.data.CityWeather
import com.omarchy.launcher.data.WeatherCity
import com.omarchy.launcher.theme.LocalOmarchyColors

/**
 * Omarchy World Weather & Multi-Location Panel (inspired by Omarchy Quattro's weather + elsewhen).
 * - Shows detailed weather for your active Waybar location (Temp, Feels Like, H/L, Wind, Humidity)
 * - Lists all saved locations with their local time & temperature (tap to pin to Waybar)
 * - Built-in city search via Open-Meteo Geocoding (zero API key)
 */
@Composable
fun WeatherPanel(
    weatherList: List<CityWeather>,
    activeCityId: String,
    isLoading: Boolean,
    searchResults: List<WeatherCity>,
    onSearchCity: (String) -> Unit,
    onAddCity: (WeatherCity) -> Unit,
    onRemoveCity: (String) -> Unit,
    onSelectActiveCity: (String) -> Unit,
    onDetectCurrentLocation: () -> Unit = {},
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalOmarchyColors.current
    val context = LocalContext.current
    var showAddSearch by remember { mutableStateOf(false) }
    var cityQuery by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) onDetectCurrentLocation()
    }

    val triggerCurrentLocation: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onDetectCurrentLocation()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val activeWeather = remember(weatherList, activeCityId) {
        weatherList.find { it.city.id == activeCityId } ?: weatherList.firstOrNull()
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
            .padding(top = 56.dp, start = 18.dp, end = 18.dp, bottom = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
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
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = c.yellow,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "WEATHER // WORLD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = c.accent,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Use Current Location",
                        tint = c.cyan,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = triggerCurrentLocation),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add City",
                        tint = c.accent,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { showAddSearch = !showAddSearch },
                    )
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = c.foreground.copy(alpha = 0.75f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onRefresh),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.foreground.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onDismiss),
                    )
                }
            }

            // Optional Add City Geocoding Search
            if (showAddSearch) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.darkerBackground.copy(alpha = 0.85f))
                            .border(1.dp, c.accent.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (cityQuery.isEmpty()) {
                                Text(
                                    text = "Search city (e.g. Pristina, Berlin, NYC)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.foreground.copy(alpha = 0.45f),
                                )
                            }
                            BasicTextField(
                                value = cityQuery,
                                onValueChange = {
                                    cityQuery = it
                                    onSearchCity(it)
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.brightForeground),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    searchResults.forEach { candidate ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.darkerBackground.copy(alpha = 0.6f))
                                .clickable {
                                    onAddCity(candidate)
                                    cityQuery = ""
                                    showAddSearch = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${candidate.name}, ${candidate.country}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.brightForeground,
                            )
                            Text(
                                text = "+ ADD",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.green,
                            )
                        }
                    }
                }
            }

            // Active City Hero Weather Readout
            if (activeWeather != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.darkerBackground.copy(alpha = 0.75f))
                        .border(1.dp, c.accent.copy(alpha = 0.45f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column {
                            Text(
                                text = "${activeWeather.city.name.uppercase()}, ${activeWeather.city.country}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.accent,
                            )
                            Text(
                                text = "${activeWeather.tempC}°C",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Light,
                                ),
                                color = c.brightForeground,
                            )
                            Text(
                                text = "${activeWeather.conditionLabel}  ·  Feels ${activeWeather.feelsLikeC}°",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.foreground,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = activeWeather.localTimeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.brightForeground,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "H:${activeWeather.highC}°  L:${activeWeather.lowC}°",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.yellow,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.WaterDrop, null, tint = c.cyan, modifier = Modifier.size(14.dp))
                            Text("${activeWeather.humidityPercent}%", style = MaterialTheme.typography.labelSmall, color = c.foreground)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Rounded.Air, null, tint = c.green, modifier = Modifier.size(14.dp))
                            Text("${activeWeather.windKmh} km/h", style = MaterialTheme.typography.labelSmall, color = c.foreground)
                        }
                    }
                }
            } else if (isLoading) {
                Text(
                    text = "Loading live weather...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.accent,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.14f))

            // Saved World Locations (World Clock + Weather comparison)
            Text(
                text = "SAVED LOCATIONS (TAP TO PIN TO WAYBAR)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = c.foreground.copy(alpha = 0.55f),
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                items(weatherList, key = { it.city.id }) { cw ->
                    val isActive = cw.city.id == activeWeather?.city?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isActive) c.foreground.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onSelectActiveCity(cw.city.id) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${cw.city.name} (${cw.city.country})",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (isActive) c.accent else c.brightForeground,
                            )
                            Text(
                                text = "${cw.localTimeLabel}  ·  ${cw.conditionLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.foreground.copy(alpha = 0.6f),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "${cw.tempC}°",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.brightForeground,
                            )
                            if (weatherList.size > 1) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove city",
                                    tint = c.foreground.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onRemoveCity(cw.city.id) },
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = c.foreground.copy(alpha = 0.08f))
                }
            }
        }
    }
}
