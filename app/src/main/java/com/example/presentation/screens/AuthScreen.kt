package com.example.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun AuthScreen(
    strings: AppStrings,
    onLogin: (email: String, password: String) -> Unit,
    onRegister: (email: String, password: String, displayName: String) -> Unit,
    onGuestLogin: () -> Unit = {},
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val liquidColors = LocalLiquidColors.current
    val focusManager = LocalFocusManager.current

    var isRegisterMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var localValidationErr by remember { mutableStateOf<String?>(null) }

    val activeError = localValidationErr ?: errorMessage

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .wrapContentHeight()
                .shadow(16.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(28.dp),
            backgroundColor = liquidColors.surface.copy(alpha = 0.90f),
            border = liquidColors.glassBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Titanium Emblem
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(liquidColors.primary.copy(alpha = 0.85f), liquidColors.secondary.copy(alpha = 0.75f))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "LAPLAYER 3.0",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = liquidColors.textPrimary,
                        letterSpacing = 2.sp
                    )
                )

                Text(
                    text = strings.authSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = liquidColors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = strings.authLocalNotice,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = liquidColors.textTertiary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Spacer(Modifier.height(16.dp))

                // Mode Selector Tabs (Sign In vs Register)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(liquidColors.surfaceGlass)
                        .border(liquidColors.glassBorder, RoundedCornerShape(16.dp))
                        .padding(4.dp)
                ) {
                    val signInBg by animateColorAsState(if (!isRegisterMode) liquidColors.primary.copy(alpha = 0.24f) else Color.Transparent)
                    val regBg by animateColorAsState(if (isRegisterMode) liquidColors.primary.copy(alpha = 0.24f) else Color.Transparent)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(signInBg)
                            .clickable {
                                isRegisterMode = false
                                localValidationErr = null
                                onClearError()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.authSignInTab,
                            color = if (!isRegisterMode) liquidColors.primary else liquidColors.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(regBg)
                            .clickable {
                                isRegisterMode = true
                                localValidationErr = null
                                onClearError()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.authRegisterTab,
                            color = if (isRegisterMode) liquidColors.primary else liquidColors.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Error Banner
                AnimatedVisibility(visible = activeError != null) {
                    val errorColor = MaterialTheme.colorScheme.error
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(errorColor.copy(alpha = 0.16f))
                            .border(1.dp, errorColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = activeError ?: "",
                            color = errorColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Display Name (if Register mode)
                if (isRegisterMode) {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text(strings.authDisplayNameOptional) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = liquidColors.primary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = liquidColors.primary,
                            unfocusedBorderColor = liquidColors.surfaceGlassBorder,
                            focusedTextColor = liquidColors.textPrimary,
                            unfocusedTextColor = liquidColors.textPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                    )
                    Spacer(Modifier.height(8.dp))
                }

                // Email field
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        localValidationErr = null
                        onClearError()
                    },
                    label = { Text(strings.authEmailAddress) },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = liquidColors.primary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = liquidColors.primary,
                        unfocusedBorderColor = liquidColors.surfaceGlassBorder,
                        focusedTextColor = liquidColors.textPrimary,
                        unfocusedTextColor = liquidColors.textPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) })
                )

                Spacer(Modifier.height(8.dp))

                // Password field
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localValidationErr = null
                        onClearError()
                    },
                    label = { Text(strings.authPasswordMin6) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = liquidColors.primary) },
                    trailingIcon = {
                        IconButton(
                            onClick = { isPasswordVisible = !isPasswordVisible },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = strings.authTogglePassword,
                                tint = liquidColors.textSecondary
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = liquidColors.primary,
                        unfocusedBorderColor = liquidColors.surfaceGlassBorder,
                        focusedTextColor = liquidColors.textPrimary,
                        unfocusedTextColor = liquidColors.textPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = { focusManager.clearFocus() }
                    )
                )

                // Confirm Password (if Register mode)
                if (isRegisterMode) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            localValidationErr = null
                            onClearError()
                        },
                        label = { Text(strings.authConfirmPassword) },
                        leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null, tint = liquidColors.primary) },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = liquidColors.primary,
                            unfocusedBorderColor = liquidColors.surfaceGlassBorder,
                            focusedTextColor = liquidColors.textPrimary,
                            unfocusedTextColor = liquidColors.textPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                    )
                }

                Spacer(Modifier.height(24.dp))

                // Submit Action Button
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        val cleanEmail = email.trim()
                        if (cleanEmail.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                            localValidationErr = strings.authErrInvalidEmail
                            return@Button
                        }
                        if (password.length < 6) {
                            localValidationErr = strings.authErrPasswordShort
                            return@Button
                        }
                        if (isRegisterMode) {
                            if (password != confirmPassword) {
                                localValidationErr = strings.authErrPasswordsMismatch
                                return@Button
                            }
                            onRegister(cleanEmail, password, displayName)
                        } else {
                            onLogin(cleanEmail, password)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = liquidColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = if (isRegisterMode) strings.authCreateLocalProfile else strings.authSignInTab,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Guest Mode / Quick Start option
                TextButton(
                    onClick = {
                        onGuestLogin()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = strings.authContinueGuest,
                        color = liquidColors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
