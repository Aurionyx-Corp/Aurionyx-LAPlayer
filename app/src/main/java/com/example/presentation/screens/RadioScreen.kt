package com.example.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.RadioStation
import com.example.domain.model.Track
import com.example.domain.model.UserProfile
import com.example.presentation.components.HarmonyKeyboardTextFieldScope
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.MorphingPlayPauseIcon
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.components.harmonyKeyboardField
import com.example.presentation.components.harmonyOverscrollStretch
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily

@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    currentTrack: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    errorMessage: String?,
    strings: AppStrings,
    userProfile: UserProfile,
    onPlayStation: (RadioStation) -> Unit,
    onAddAndPlayStation: (name: String, url: String) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onDeleteStation: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    var showAddPanel by remember { mutableStateOf(false) }
    var stationName by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showFavoritesOnly by remember { mutableStateOf(false) }

    val filteredStations = remember(stations, searchQuery, showFavoritesOnly) {
        stations.filter { station ->
            val matchesFav = !showFavoritesOnly || station.isFavorite
            val matchesQuery = searchQuery.isBlank() ||
                station.name.contains(searchQuery, ignoreCase = true) ||
                station.genre.contains(searchQuery, ignoreCase = true)
            matchesFav && matchesQuery
        }
    }

    val isLiveActive = currentTrack?.isRadioStream == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .testTag("radio_screen_root")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                val menuInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onOpenDrawer,
                    interactionSource = menuInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = menuInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(colors.surfaceGlass)
                        .border(colors.glassBorder, CircleShape)
                        .testTag("radio_drawer_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = strings.navigationDrawer,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.radio,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                fontSize = 19.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = LocalLiquidMonoFontFamily.current,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                    Text(
                        text = strings.liveRadio,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val profileInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = profileInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(colors.surfaceGlass)
                        .border(
                            if (userProfile.isLoggedIn) BorderStroke(1.dp, colors.accentCyan) else colors.glassBorder,
                            CircleShape
                        )
                        .clickable(interactionSource = profileInteraction, indication = null) { onOpenProfile() },
                    contentAlignment = Alignment.Center
                ) {
                    if (!userProfile.avatarUri.isNullOrEmpty()) {
                        AsyncImage(
                            model = userProfile.avatarUri,
                            contentDescription = strings.profileLabel,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = strings.profileLabel,
                            tint = if (userProfile.isLoggedIn) colors.accentCyan else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val addInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { showAddPanel = !showAddPanel },
                    interactionSource = addInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = addInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(if (showAddPanel) colors.primary else colors.surfaceGlass)
                        .border(colors.glassBorder, CircleShape)
                        .testTag("radio_add_url_btn")
                ) {
                    Icon(
                        imageVector = if (showAddPanel) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = strings.addCustomRadio,
                        tint = if (showAddPanel) Color.White else colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Expandable Add Custom Radio URL Panel (Auto-Saves & Plays Immediately)
        AnimatedVisibility(
            visible = showAddPanel,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            )
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = colors.surfaceGlass,
                elevation = 16.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.addCustomRadio,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = stationName,
                        onValueChange = { stationName = it },
                        placeholder = {
                            Text(strings.customStationPlaceholder, color = colors.textSecondary, fontSize = 13.sp)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radio_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        placeholder = {
                            Text(strings.customStreamUrlPlaceholder, color = colors.textSecondary, fontSize = 13.sp)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radio_url_input")
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cancelInteraction = remember { MutableInteractionSource() }
                        TextButton(
                            onClick = { showAddPanel = false },
                            interactionSource = cancelInteraction,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress(interactionSource = cancelInteraction, pressedScale = 0.95f)
                        ) {
                            Text(strings.cancel, color = colors.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val playBtnInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                if (streamUrl.isNotBlank()) {
                                    onAddAndPlayStation(stationName, streamUrl)
                                    stationName = ""
                                    streamUrl = ""
                                    showAddPanel = false
                                }
                            },
                            enabled = streamUrl.isNotBlank(),
                            interactionSource = playBtnInteraction,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress(
                                    interactionSource = playBtnInteraction,
                                    enabled = streamUrl.isNotBlank(),
                                    pressedScale = 0.95f
                                )
                                .testTag("radio_play_save_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.playStreamBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Search & Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                HarmonyKeyboardTextFieldScope {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchPlaceholder, color = colors.textTertiary, fontSize = 13.5.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.surfaceGlass,
                            unfocusedContainerColor = colors.surfaceGlass.copy(alpha = 0.72f),
                            focusedBorderColor = colors.primary.copy(alpha = 0.6f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .harmonyKeyboardField(
                                fieldKey = "radio_search_input",
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                actionLabel = strings.imeActionSearch
                            )
                            .testTag("radio_search_input")
                    )
                }
            }

            val favFilterInteraction = remember { MutableInteractionSource() }
            IconButton(
                onClick = { showFavoritesOnly = !showFavoritesOnly },
                interactionSource = favFilterInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .harmonyElasticPress(interactionSource = favFilterInteraction, pressedScale = 0.95f)
                    .clip(CircleShape)
                    .background(if (showFavoritesOnly) colors.accentPink.copy(alpha = 0.2f) else colors.surfaceGlass)
                    .border(colors.glassBorder, CircleShape)
            ) {
                Icon(
                    imageVector = if (showFavoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = strings.favoriteLabel,
                    tint = if (showFavoritesOnly) colors.accentPink else colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Active Live Stream Card
        AnimatedVisibility(
            visible = isLiveActive,
            enter = expandVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
            exit = shrinkVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
        ) {
            currentTrack?.let { liveTrack ->
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("radio_now_playing_card"),
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                    border = colors.glowBorder,
                    onClick = onOpenFullPlayer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.primaryGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.Radio,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlaying) Color(0xFF4ADE80) else colors.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBuffering) strings.bufferPlaying else "LIVE",
                                    color = colors.primary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Text(
                                text = liveTrack.title,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = liveTrack.artist,
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val playPauseInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onTogglePlayPause,
                            interactionSource = playPauseInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(interactionSource = playPauseInteraction, pressedScale = 0.95f)
                                .clip(CircleShape)
                                .background(colors.primaryGradient)
                        ) {
                            MorphingPlayPauseIcon(
                                isPlaying = isPlaying,
                                tint = Color.White,
                                contentDescription = if (isPlaying) strings.pauseLabel else strings.playLabel,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Stream Error Banner if playback failed
        if (!errorMessage.isNullOrBlank() && currentTrack?.isRadioStream == true) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // Station List
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .harmonyOverscrollStretch(glowColor = colors.accentCyan),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 144.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredStations, key = { it.id }) { station ->
                val isCurrentStream = currentTrack?.isRadioStream == true &&
                    (currentTrack.id == "radio_${station.id}" || currentTrack.uri == station.streamUrl)

                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radio_station_card_${station.id}"),
                    shape = RoundedCornerShape(24.dp),
                    backgroundColor = if (isCurrentStream) colors.primary.copy(alpha = 0.16f) else colors.surfaceGlass,
                    border = if (isCurrentStream) colors.glowBorder else colors.glassBorder,
                    onClick = { onPlayStation(station) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 72.dp)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrentStream) colors.primary else colors.surfaceGlass
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isCurrentStream && isPlaying) Icons.Default.GraphicEq else Icons.Default.Radio,
                                contentDescription = station.name,
                                tint = if (isCurrentStream) Color.White else colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = station.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrentStream) colors.primary else colors.textPrimary,
                                    fontSize = 14.5.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${station.genre} • ${station.bitrate}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val favInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { onToggleFavorite(station.id) },
                            interactionSource = favInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(interactionSource = favInteraction, pressedScale = 0.95f)
                        ) {
                            Icon(
                                imageVector = if (station.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = strings.favoriteLabel,
                                tint = if (station.isFavorite) colors.accentPink else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (station.country.equals("Custom", ignoreCase = true)) {
                            val delInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { onDeleteStation(station.id) },
                                interactionSource = delInteraction,
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(interactionSource = delInteraction, pressedScale = 0.95f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
