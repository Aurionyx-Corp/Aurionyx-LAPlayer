package com.example.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.domain.model.AppLanguage
import com.example.presentation.components.LaPlayerCoverShowcase
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.SisterAuthorCreditBadge
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.util.DailyQuotes

data class FeatureItem(
    val title: String,
    val icon: ImageVector,
    val accentColor: Color
)

@Composable
fun AboutDialog(
    strings: AppStrings,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val colors = LocalLiquidColors.current
    val dailyWish = remember(language) { DailyQuotes.getDailyWish(language) }

    val features = listOf(
        FeatureItem(strings.aboutFeat1, Icons.Default.GraphicEq, colors.primary),
        FeatureItem(strings.aboutFeat2, Icons.Default.Tune, colors.secondary),
        FeatureItem(strings.aboutFeat3, Icons.Default.SurroundSound, colors.accent),
        FeatureItem(strings.aboutFeat4, Icons.Default.AutoAwesome, colors.primary),
        FeatureItem(strings.aboutFeat5, Icons.Default.Waves, colors.secondary),
        FeatureItem(strings.aboutFeat6, Icons.Default.BlurOn, colors.accent),
        FeatureItem(strings.aboutFeat7, Icons.Default.EditNote, colors.primary),
        FeatureItem(strings.aboutFeat8, Icons.Default.Bedtime, colors.secondary),
        FeatureItem(strings.aboutFeat9, Icons.Default.NotificationsActive, colors.accent),
        FeatureItem(strings.aboutFeat10, Icons.Default.Headphones, colors.secondary),
        FeatureItem(strings.aboutFeat11, Icons.Default.Translate, colors.primary)
    )

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(8.dp)
                .testTag("about_dialog"),
            shape = RoundedCornerShape(24.dp),
            border = colors.glassBorder,
            backgroundColor = colors.surface.copy(alpha = 0.94f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                // Header with close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = strings.aboutPlayerTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 19.sp
                            )
                        )
                        Text(
                            text = strings.aboutHeaderSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.accentCyan,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, CircleShape)
                            .testTag("close_about_dialog_btn")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = strings.closeLabel,
                            tint = colors.textPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Interactive Sister Cover Showcase (performance-gated parallax & text shimmer)
                LaPlayerCoverShowcase(
                    strings = strings,
                    versionName = BuildConfig.VERSION_NAME
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Cover Edition Metadata
                SisterAuthorCreditBadge(strings = strings)

                Spacer(modifier = Modifier.height(14.dp))

                // Daily Wish / Motivational Quote Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.16f),
                                    colors.secondary.copy(alpha = 0.14f)
                                )
                            )
                        )
                        .border(colors.glassBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.dailyWish.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.sp
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = dailyWish,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // App Description
                Text(
                    text = strings.aboutPlayerSummaryShort,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.aboutDescription,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons: Privacy Policy, Send Feedback, Rate App, Share App
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val context = androidx.compose.ui.platform.LocalContext.current

                    // Privacy Policy
                    var showPrivacyDialog by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = colors.glassBorder,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.privacyPolicy, fontWeight = FontWeight.SemiBold)
                    }

                    if (showPrivacyDialog) {
                        AlertDialog(
                            onDismissRequest = { showPrivacyDialog = false },
                            title = { Text(strings.aboutLocalPrivacyTitle, fontWeight = FontWeight.Bold) },
                            text = {
                                Text(strings.aboutLocalPrivacyBody)
                            },
                            confirmButton = {
                                Button(
                                    onClick = { showPrivacyDialog = false },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(strings.aboutGotIt)
                                }
                            }
                        )
                    }

                    // Send Feedback
                    OutlinedButton(
                        onClick = {
                            val intent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                                data = android.net.Uri.parse("mailto:cooolget06@gmail.com")
                                putExtra(android.content.Intent.EXTRA_SUBJECT, strings.aboutFeedbackEmailSubject)
                            }
                            try {
                                context.startActivity(android.content.Intent.createChooser(intent, strings.aboutFeedbackChooser))
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = colors.glassBorder,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.secondary)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.aboutFeedbackBtn} (cooolget06@gmail.com)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }

                    // Share App & Rate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val sendIntent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    putExtra(android.content.Intent.EXTRA_TEXT, strings.aboutShareAppText)
                                    type = "text/plain"
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, strings.aboutShareChooser))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = colors.glassBorder
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.aboutShareBtn, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val rateIntent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("market://details?id=${context.packageName}")
                                ).apply {
                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY or android.content.Intent.FLAG_ACTIVITY_NEW_DOCUMENT or android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                                }
                                try {
                                    context.startActivity(rateIntent)
                                } catch (_: Exception) {
                                    try {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                                            )
                                        )
                                    } catch (_: Exception) {}
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = colors.glassBorder
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.aboutRateAppBtn, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Feature List Heading
                Text(
                    text = strings.keyFeatures.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        letterSpacing = 1.2.sp
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Features
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    features.forEach { feat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(feat.accentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    feat.icon,
                                    contentDescription = null,
                                    tint = feat.accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = feat.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Metadata Cards (Version & Developer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = strings.version.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.textTertiary,
                                    fontSize = 10.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = BuildConfig.VERSION_NAME,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    fontSize = 13.sp
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = strings.developer.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.textTertiary,
                                    fontSize = 10.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.brandName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.secondary,
                                    fontSize = 13.sp
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Close button
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("about_dialog_ok_btn"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = strings.okLabel,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
