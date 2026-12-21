package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppDestination
import com.example.domain.model.UserProfile
import com.example.presentation.localization.AppStrings
import com.example.presentation.platform.platformNavigationBarsPadding
import com.example.presentation.platform.platformStatusBarsPadding
import com.example.presentation.theme.LocalLiquidColors

enum class DrawerItemType {
    AUDIO,
    VIDEO,
    SETTINGS,
    EQUALIZER,
    PLAYLISTS,
    RADIO,
    VINYL_MODE,
    PROFILE,
    ABOUT
}

data class DrawerItem(
    val type: DrawerItemType,
    val title: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun LiquidDrawerContent(
    currentDestination: AppDestination,
    userProfile: UserProfile,
    strings: AppStrings,
    onNavigateToDestination: (AppDestination) -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenVinylMode: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    onCloseDrawer: () -> Unit,
    advancedModeEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val scrollState = rememberScrollState()

    val drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
    val frostedBorder = BorderStroke(
        1.dp,
        Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f)
    )

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 280.dp, max = 340.dp)
            .clip(drawerShape)
            .border(frostedBorder, shape = drawerShape)
            .testTag("liquid_navigation_drawer"),
        color = colors.surface.copy(alpha = 0.94f),
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .platformStatusBarsPadding()
                .platformNavigationBarsPadding()
                .padding(vertical = 16.dp, horizontal = 16.dp)
                .verticalScroll(scrollState)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.24f),
                                    colors.secondary.copy(alpha = 0.18f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = strings.appTitle,
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "LAPlayer",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 20.sp,
                                letterSpacing = 0.5.sp
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primary.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "5 NEXT",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    Text(
                        text = strings.drawerEditionSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.24f))
            )

            Spacer(modifier = Modifier.height(16.dp))

            DrawerSectionHeader(title = strings.drawerMainSection)

            DrawerNavRow(
                icon = Icons.Outlined.MusicNote,
                title = strings.audioTab,
                isSelected = currentDestination == AppDestination.LIBRARY,
                testTag = "drawer_nav_audio",
                onClick = {
                    onNavigateToDestination(AppDestination.LIBRARY)
                    onCloseDrawer()
                }
            )

            if (advancedModeEnabled) {
                DrawerNavRow(
                    icon = Icons.Outlined.Movie,
                    title = strings.videoTab,
                    isSelected = currentDestination == AppDestination.VIDEO,
                    testTag = "drawer_nav_video",
                    onClick = {
                        onNavigateToDestination(AppDestination.VIDEO)
                        onCloseDrawer()
                    }
                )
            }

            DrawerNavRow(
                icon = Icons.Outlined.Settings,
                title = strings.settings,
                isSelected = currentDestination == AppDestination.SETTINGS,
                testTag = "drawer_nav_settings",
                onClick = {
                    onNavigateToDestination(AppDestination.SETTINGS)
                    onCloseDrawer()
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            DrawerSectionHeader(title = strings.drawerToolsSection)

            if (advancedModeEnabled) {
                DrawerNavRow(
                    icon = Icons.Outlined.Tune,
                    title = strings.equalizer,
                    isSelected = currentDestination == AppDestination.EQUALIZER,
                    testTag = "drawer_nav_equalizer",
                    onClick = {
                        onNavigateToDestination(AppDestination.EQUALIZER)
                        onCloseDrawer()
                    }
                )
            }

            DrawerNavRow(
                icon = Icons.Outlined.QueueMusic,
                title = strings.playlists,
                isSelected = false,
                testTag = "drawer_nav_playlists",
                onClick = {
                    onOpenPlaylists()
                    onCloseDrawer()
                }
            )

            if (advancedModeEnabled) {
                DrawerNavRow(
                    icon = Icons.Outlined.Radio,
                    title = strings.radio,
                    isSelected = false,
                    testTag = "drawer_nav_radio",
                    onClick = {
                        onOpenRadio()
                        onCloseDrawer()
                    }
                )

                DrawerNavRow(
                    icon = Icons.Outlined.Album,
                    title = strings.drawerVinylMode,
                    isSelected = false,
                    testTag = "drawer_nav_vinyl",
                    onClick = {
                        onOpenVinylMode()
                        onCloseDrawer()
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            DrawerSectionHeader(title = strings.drawerAccountSection)

            DrawerNavRow(
                icon = Icons.Outlined.Person,
                title = if (userProfile.displayName.isNotBlank()) userProfile.displayName else strings.profileLabel,
                isSelected = false,
                testTag = "drawer_nav_profile",
                onClick = {
                    onOpenProfile()
                    onCloseDrawer()
                }
            )

            DrawerNavRow(
                icon = Icons.Outlined.Info,
                title = strings.aboutPlayerTitle,
                isSelected = false,
                testTag = "drawer_nav_about",
                onClick = {
                    onOpenAbout()
                    onCloseDrawer()
                }
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "LAPlayer 5 NEXT • Spatial Glass",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(title: String) {
    val colors = LocalLiquidColors.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            color = colors.textSecondary.copy(alpha = 0.85f),
            fontSize = 11.sp
        ),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    title: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalLiquidColors.current

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.015f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drawer_row_scale"
    )

    val itemShape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .heightIn(min = 48.dp)
            .harmonyElasticPress(pressedScale = 0.96f)
            .clip(itemShape)
            .then(
                if (isSelected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.18f),
                                    colors.secondary.copy(alpha = 0.10f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f), itemShape)
                } else {
                    Modifier.background(Color.Transparent)
                }
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .scale(scale),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isSelected) colors.primary else colors.textSecondary,
                modifier = Modifier.size(22.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) colors.primary else colors.textPrimary,
                    fontSize = 14.5.sp
                ),
                maxLines = 1
            )
        }
    }
}
