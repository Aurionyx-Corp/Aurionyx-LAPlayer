package com.example.presentation.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun FooterPanel(
    strings: AppStrings,
    onSupportClick: () -> Unit,
    onContactsClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onOfferTermsClick: () -> Unit,
    onTermsOfUseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Decorative divider line
        HorizontalDivider(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(bottom = 20.dp),
            thickness = 1.dp,
            color = colors.textSecondary.copy(alpha = 0.2f)
        )

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            backgroundColor = colors.surfaceGlass.copy(alpha = 0.65f),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Aurionyx Brand Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.accentCyan.copy(alpha = 0.2f))
                            .border(1.dp, colors.accentCyan.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Spa,
                            contentDescription = strings.brandName,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Aurionyx",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp,
                            color = colors.accentCyan,
                            fontSize = 18.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "LAPlayer",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontSize = 13.sp
                    )
                )

                Text(
                    text = strings.footerArchitectureDesc,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Social Icons Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Telegram
                    SocialIconButton(
                        label = "Telegram",
                        icon = Icons.Default.Send,
                        testTag = "footer_social_telegram",
                        onClick = {
                            openUrl(context, "https://t.me/aurionyx_audio")
                        }
                    )
                    // VK
                    SocialIconButton(
                        label = "VK",
                        icon = Icons.Default.Public,
                        testTag = "footer_social_vk",
                        onClick = {
                            openUrl(context, "https://vk.com/aurionyx")
                        }
                    )
                    // Email
                    SocialIconButton(
                        label = "Email",
                        icon = Icons.Default.Email,
                        testTag = "footer_social_email",
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:cooolget06@gmail.com")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    )
                    // GitHub / Web
                    SocialIconButton(
                        label = "GitHub",
                        icon = Icons.Default.Code,
                        testTag = "footer_social_github",
                        onClick = {
                            openUrl(context, "https://github.com/Aurionyx")
                        }
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Links Grid (Поддержка, Контакты, Политика, Условия Оферты, Условия Пользования)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Left Column
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FooterLinkItem(
                            title = "🎧 ${strings.feedbackSupport}",
                            testTag = "footer_link_support",
                            onClick = onSupportClick
                        )
                        FooterLinkItem(
                            title = "🛡️ ${strings.privacyPolicy}",
                            testTag = "footer_link_privacy",
                            onClick = onPrivacyPolicyClick
                        )
                    }

                    // Right Column
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FooterLinkItem(
                            title = "📬 ${strings.contacts}",
                            testTag = "footer_link_contacts",
                            onClick = onContactsClick
                        )
                        FooterLinkItem(
                            title = "📜 ${strings.offerTerms}",
                            testTag = "footer_link_offer",
                            onClick = onOfferTermsClick
                        )
                        FooterLinkItem(
                            title = "⚖️ ${strings.termsOfUse}",
                            testTag = "footer_link_terms",
                            onClick = onTermsOfUseClick
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Copyright
                Text(
                    text = strings.allRightsReserved,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textTertiary,
                        fontSize = 11.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "cooolget06@gmail.com",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.accentCyan.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SocialIconButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalLiquidColors.current
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(colors.surfaceGlass)
            .border(colors.glassBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.accentCyan,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun FooterLinkItem(
    title: String,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = LocalLiquidColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.bodySmall.copy(
            color = colors.textSecondary,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(testTag)
    )
}

private fun openUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}
