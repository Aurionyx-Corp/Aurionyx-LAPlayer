package com.example.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.AppTheme
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.ThemeColors
import com.example.presentation.theme.getThemeColors

fun AppTheme.getLocalizedName(strings: AppStrings?): String {
    if (strings == null) return displayName
    return when (this) {
        AppTheme.WATER_ON_SAND -> strings.themeWaterOnSand
        AppTheme.DEEP_OCEAN -> strings.themeDeepOcean
        AppTheme.COFFEE_CREAM -> strings.themeCoffeeCream
        AppTheme.WINE_ROSE -> strings.themeWineRose
        AppTheme.MINT_WATER -> strings.themeMintWater
        AppTheme.SUNSET_LIQUID -> strings.themeSunsetLiquid
        AppTheme.COSMIC_FLUID -> strings.themeCosmicFluid
        AppTheme.CULTURAL_RUSSIA -> strings.themeCulturalRussia
        AppTheme.CULTURAL_BELARUS -> strings.themeCulturalBelarus
        AppTheme.CULTURAL_UKRAINE -> strings.themeCulturalUkraine
        AppTheme.CULTURAL_ENGLAND -> strings.themeCulturalEngland
        AppTheme.CULTURAL_POLAND -> strings.themeCulturalPoland
        AppTheme.CULTURAL_KAZAKHSTAN -> strings.themeCulturalKazakhstan
        AppTheme.CULTURAL_BULGARIA -> strings.themeCulturalBulgaria
        AppTheme.CULTURAL_CHINA -> strings.themeCulturalChina
        AppTheme.ADAPTIVE -> strings.themeAdaptive
        else -> displayName
    }
}

fun AppTheme.getLocalizedDesc(strings: AppStrings?): String {
    if (strings == null) return mood
    return when (this) {
        AppTheme.WATER_ON_SAND -> strings.themeWaterOnSandDesc
        AppTheme.DEEP_OCEAN -> strings.themeDeepOceanDesc
        AppTheme.COFFEE_CREAM -> strings.themeCoffeeCreamDesc
        AppTheme.WINE_ROSE -> strings.themeWineRoseDesc
        AppTheme.MINT_WATER -> strings.themeMintWaterDesc
        AppTheme.SUNSET_LIQUID -> strings.themeSunsetLiquidDesc
        AppTheme.COSMIC_FLUID -> strings.themeCosmicFluidDesc
        AppTheme.CULTURAL_RUSSIA -> strings.themeCulturalRussiaDesc
        AppTheme.CULTURAL_BELARUS -> strings.themeCulturalBelarusDesc
        AppTheme.CULTURAL_UKRAINE -> strings.themeCulturalUkraineDesc
        AppTheme.CULTURAL_ENGLAND -> strings.themeCulturalEnglandDesc
        AppTheme.CULTURAL_POLAND -> strings.themeCulturalPolandDesc
        AppTheme.CULTURAL_KAZAKHSTAN -> strings.themeCulturalKazakhstanDesc
        AppTheme.CULTURAL_BULGARIA -> strings.themeCulturalBulgariaDesc
        AppTheme.CULTURAL_CHINA -> strings.themeCulturalChinaDesc
        AppTheme.ADAPTIVE -> strings.themeAdaptiveDesc
        else -> mood
    }
}

@Composable
fun ThemePickerDialog(
    currentTheme: AppTheme,
    strings: AppStrings? = null,
    onThemeSelected: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalLiquidColors.current
    val culturalThemes = remember { AppTheme.entries.filter { it.culturalLanguage != null } }
    val signatureThemes = remember {
        AppTheme.entries
            .filter { it.culturalLanguage == null }
            .let { themes -> listOf(AppTheme.DEEP_OCEAN) + themes.filterNot { it == AppTheme.DEEP_OCEAN } }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surface.copy(alpha = 0.94f))
                .border(colors.glassBorder, RoundedCornerShape(24.dp))
                .shadow(24.dp, RoundedCornerShape(24.dp))
                .padding(24.dp)
                .testTag("theme_picker_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header (strict 8dp grid & 48dp close touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.16f))
                                .border(colors.glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = strings?.chooseTheme ?: "Choose Theme",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 18.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings?.designLanguageSubtitle ?: "Liquid Calm Design Language",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val closeInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onDismiss,
                        interactionSource = closeInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = closeInteraction, pressedScale = 0.95f)
                            .clip(CircleShape)
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, CircleShape)
                            .testTag("theme_picker_close_btn")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = strings?.closeLabel ?: "Close",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Grouped 2-column grid: Exclusive Cultural Heritage Editions + Signature Liquid Themes
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(span = { GridItemSpan(2) }) {
                        ThemeSectionHeader(
                            title = strings?.themeSectionCultural ?: "Cultural Heritage Editions",
                            isCultural = true
                        )
                    }

                    items(culturalThemes, key = { it.id }) { theme ->
                        ThemeGridCard(
                            theme = theme,
                            isSelected = theme == currentTheme,
                            palette = getThemeColors(theme),
                            strings = strings,
                            isCultural = true,
                            onSelect = { onThemeSelected(theme) }
                        )
                    }

                    item(span = { GridItemSpan(2) }) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ThemeSectionHeader(
                            title = strings?.themeSectionSignature ?: "Liquid Signature",
                            isCultural = false
                        )
                    }

                    items(signatureThemes, key = { it.id }) { theme ->
                        ThemeGridCard(
                            theme = theme,
                            isSelected = theme == currentTheme,
                            palette = getThemeColors(theme),
                            strings = strings,
                            isCultural = false,
                            onSelect = { onThemeSelected(theme) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSectionHeader(
    title: String,
    isCultural: Boolean
) {
    val colors = LocalLiquidColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isCultural) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                color = if (isCultural) colors.primary else colors.textSecondary,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemeGridCard(
    theme: AppTheme,
    isSelected: Boolean,
    palette: ThemeColors,
    strings: AppStrings?,
    isCultural: Boolean,
    onSelect: () -> Unit
) {
    val colors = LocalLiquidColors.current

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .testTag("theme_card_${theme.id}"),
        shape = RoundedCornerShape(24.dp),
        backgroundColor = if (isSelected) palette.primary.copy(alpha = 0.18f) else colors.surfaceGlass,
        border = if (isSelected) {
            BorderStroke(1.5.dp, palette.primary)
        } else {
            colors.glassBorder
        },
        onClick = onSelect
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = theme.getLocalizedName(strings),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) palette.primary else colors.textPrimary,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(palette.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                } else if (isCultural && theme.culturalLanguage != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = theme.culturalLanguage?.code?.uppercase().orEmpty(),
                            color = palette.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = theme.getLocalizedDesc(strings),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textSecondary,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.primary)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.background)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                )
            }
        }
    }
}
