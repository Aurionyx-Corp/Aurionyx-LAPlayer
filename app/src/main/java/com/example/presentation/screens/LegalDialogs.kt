package com.example.presentation.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

enum class LegalDialogType {
    PRIVACY_POLICY,
    OFFER_TERMS,
    TERMS_OF_USE,
    CONTACTS
}

@Composable
fun LegalInfoDialog(
    type: LegalDialogType,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onOpenSupport: () -> Unit = {}
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current

    val (title, icon, textContent) = when (type) {
        LegalDialogType.PRIVACY_POLICY -> Triple(
            strings.legalPrivacyTitle,
            Icons.Default.Security,
            strings.legalPrivacyBody
        )
        LegalDialogType.OFFER_TERMS -> Triple(
            strings.legalOfferTitle,
            Icons.Default.Gavel,
            strings.legalOfferBody
        )
        LegalDialogType.TERMS_OF_USE -> Triple(
            strings.legalTermsTitle,
            Icons.Default.Description,
            strings.legalTermsBody
        )
        LegalDialogType.CONTACTS -> Triple(
            strings.legalContactsTitle,
            Icons.Default.ContactMail,
            strings.legalContactsBody
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.82f)
                    .clip(RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = colors.surface.copy(alpha = 0.94f),
                border = colors.glassBorder
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.16f))
                                    .border(colors.glassBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 18.sp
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
                                .testTag("close_legal_dialog_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Text Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = textContent,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textSecondary,
                                lineHeight = 20.sp,
                                fontSize = 12.sp
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bottom action row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:cooolget06@gmail.com")
                                }
                                try {
                                    context.startActivity(emailIntent)
                                } catch (_: Exception) {}
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            border = colors.glassBorder
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("cooolget06@gmail.com", color = colors.primary, fontSize = 11.sp, maxLines = 1)
                        }

                        Button(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dismiss_legal_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(strings.okLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
