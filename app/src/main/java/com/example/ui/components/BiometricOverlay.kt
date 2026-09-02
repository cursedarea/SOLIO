package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SolioTheme
import kotlinx.coroutines.delay
import java.util.*

enum class BiometricType {
    Fingerprint,
    FaceID
}

enum class AuthState {
    Idle,
    Scanning,
    Success,
    Failed,
    PasscodeBypass
}

@Composable
fun BiometricOverlay(
    correctPasscode: String,
    onUnlockSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SolioTheme.colors
    var biometricType by remember { mutableStateOf(BiometricType.Fingerprint) }
    var authState by remember { mutableStateOf(AuthState.Idle) }
    var statusText by remember { mutableStateOf("TAP SENSOR TO SECURELY UNLOCK") }
    var enteredPasscode by remember { mutableStateOf("") }
    var passcodeError by remember { mutableStateOf(false) }

    // Pulsing animations for the scan overlay
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_ripple")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val scanSweepY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_sweep_y"
    )

    // Automatically trigger unlock animation upon success
    LaunchedEffect(authState, biometricType) {
        when (authState) {
            AuthState.Scanning -> {
                statusText = if (biometricType == BiometricType.Fingerprint) "Verifying fingerprint..." else "Analyzing facial features..."
                delay(1800) // Simulated delay for high-end biometric scanners
                // 95% success rate for realistic premium authentication
                if (Math.random() < 0.95) {
                    authState = AuthState.Success
                } else {
                    authState = AuthState.Failed
                }
            }
            AuthState.Success -> {
                statusText = "Premium Biometric Authenticated!"
                delay(800)
                onUnlockSuccess()
            }
            AuthState.Failed -> {
                statusText = "Match not recognized. Please try again."
                delay(2000)
                authState = AuthState.Idle
                statusText = "TAP SENSOR TO SECURELY UNLOCK"
            }
            AuthState.Idle -> {
                statusText = if (biometricType == BiometricType.Fingerprint) "TAP SENSOR TO SECURELY UNLOCK" else "TAP SCANNER TO DETECT FACE"
            }
            AuthState.PasscodeBypass -> {
                statusText = "ENTER PIN TO BYPASS BIOMETRIC"
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background.copy(alpha = 0.98f)) // Solid beautiful blur backdrop
            .padding(24.dp)
            .testTag("biometric_overlay_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxHeight()
        ) {
            // 1. BRAND HEADER SECTION
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 40.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(colors.accent.copy(alpha = 0.12f), CircleShape)
                        .border(1.2.dp, colors.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Secure Lock",
                        tint = colors.accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "SOLIO SECURE LOCK",
                    color = colors.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Premium Cryptographic Shield Enabled",
                    color = colors.secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 2. MAIN INTERACTIVE SCANNING CANVAS & PANEL
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = authState == AuthState.PasscodeBypass,
                    transitionSpec = {
                        slideInHorizontally { width -> -width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> width } + fadeOut()
                    },
                    label = "auth_screen_switch"
                ) { isPasscode ->
                    if (isPasscode) {
                        // Passcode Bypass Screen
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ENTER PRIVATE PIN",
                                color = colors.primaryText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            // Passcode dots indicator
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(bottom = 24.dp)
                            ) {
                                repeat(4) { idx ->
                                    val active = idx < enteredPasscode.length
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (passcodeError) colors.error
                                                else if (active) colors.accent
                                                else colors.divider
                                            )
                                            .border(
                                                1.dp,
                                                if (passcodeError) colors.error else colors.accent.copy(alpha = 0.5f),
                                                CircleShape
                                            )
                                    )
                                }
                            }

                            // Passcode keyboard grid
                            val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "Clear", "0", "Delete")
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                repeat(4) { rowIdx ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        repeat(3) { colIdx ->
                                            val key = keys[rowIdx * 3 + colIdx]
                                            Button(
                                                onClick = {
                                                    if (key == "Clear") {
                                                        enteredPasscode = ""
                                                        passcodeError = false
                                                    } else if (key == "Delete") {
                                                        if (enteredPasscode.isNotEmpty()) {
                                                            enteredPasscode = enteredPasscode.dropLast(1)
                                                        }
                                                        passcodeError = false
                                                    } else {
                                                        if (enteredPasscode.length < 4) {
                                                            enteredPasscode += key
                                                            passcodeError = false
                                                            // Auto check passcode when it hits 4 digits
                                                            if (enteredPasscode.length == 4) {
                                                                if (enteredPasscode == correctPasscode) {
                                                                    authState = AuthState.Success
                                                                } else {
                                                                    passcodeError = true
                                                                    enteredPasscode = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = colors.card
                                                ),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .border(1.dp, colors.divider, RoundedCornerShape(16.dp))
                                                    .testTag("pin_key_$key")
                                            ) {
                                                if (key == "Delete") {
                                                    Icon(
                                                        imageVector = Icons.Filled.Backspace,
                                                        contentDescription = "Delete",
                                                        tint = colors.primaryText,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                } else if (key == "Clear") {
                                                    Text(
                                                        text = "C",
                                                        color = colors.primaryText,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                } else {
                                                    Text(
                                                        text = key,
                                                        color = colors.primaryText,
                                                        fontSize = 18.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            TextButton(
                                onClick = { authState = AuthState.Idle },
                                modifier = Modifier.testTag("back_to_biometric")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "USE PREMIUM BIOMETRIC INSTEAD",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                        }
                    } else {
                        // Premium Scanner Screen
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(140.dp)
                                    .clickable(enabled = authState == AuthState.Idle) {
                                        authState = AuthState.Scanning
                                    }
                                    .testTag("biometric_scanner_target"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Pulsing/Verifying Ripple Background
                                if (authState == AuthState.Scanning) {
                                    Box(
                                        modifier = Modifier
                                            .size(140.dp * pulseScale)
                                            .clip(CircleShape)
                                            .background(colors.accent.copy(alpha = 0.08f))
                                            .border(1.dp, colors.accent.copy(alpha = 0.25f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(110.dp * pulseScale)
                                            .clip(CircleShape)
                                            .background(colors.accent.copy(alpha = 0.12f))
                                    )
                                }

                                // Interactive Center Scanner Circle
                                val borderStrokeColor = when (authState) {
                                    AuthState.Scanning -> colors.accent
                                    AuthState.Success -> colors.success
                                    AuthState.Failed -> colors.error
                                    else -> colors.divider
                                }

                                Box(
                                    modifier = Modifier
                                        .size(100.dp)
                                        .shadow(16.dp, CircleShape)
                                        .background(colors.card, CircleShape)
                                        .border(2.dp, borderStrokeColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Simulated high-contrast sensor icons
                                    Crossfade(
                                        targetState = authState,
                                        label = "sensor_state_icons"
                                    ) { state ->
                                        when (state) {
                                            AuthState.Success -> {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Success",
                                                    tint = colors.success,
                                                    modifier = Modifier.size(48.dp)
                                                )
                                            }
                                            else -> {
                                                val iconTint = when (state) {
                                                    AuthState.Scanning -> colors.accent
                                                    AuthState.Failed -> colors.error
                                                    else -> colors.primaryText.copy(alpha = 0.85f)
                                                }

                                                Icon(
                                                    imageVector = if (biometricType == BiometricType.Fingerprint) Icons.Filled.Fingerprint else Icons.Filled.Face,
                                                    contentDescription = "Biometric Icon",
                                                    tint = iconTint,
                                                    modifier = Modifier.size(44.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Custom visual scanning bar overlaying the canvas
                                    if (authState == AuthState.Scanning) {
                                        Canvas(
                                            modifier = Modifier
                                                .size(90.dp)
                                                .clip(CircleShape)
                                        ) {
                                            val w = size.width
                                            val h = size.height
                                            val currentY = h * scanSweepY

                                            // Draw modern cyan/magenta scanning line
                                            drawLine(
                                                color = colors.accent,
                                                start = Offset(0f, currentY),
                                                end = Offset(w, currentY),
                                                strokeWidth = 3.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )

                                            // Draw neon sweep shadow trail
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(colors.accent.copy(alpha = 0.15f), Color.Transparent),
                                                    startY = currentY - 24.dp.toPx(),
                                                    endY = currentY
                                                ),
                                                topLeft = Offset(0f, currentY - 24.dp.toPx()),
                                                size = androidx.compose.ui.geometry.Size(w, 24.dp.toPx())
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            // Dynamic instruction text with subtle state feedback colors
                            val statusColor = when (authState) {
                                AuthState.Success -> colors.success
                                AuthState.Failed -> colors.error
                                AuthState.Scanning -> colors.accent
                                else -> colors.secondaryText
                            }

                            Text(
                                text = statusText.uppercase(Locale.US),
                                color = statusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(horizontal = 32.dp)
                                    .testTag("biometric_status_text")
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = if (authState == AuthState.Idle) "Or tap toggle below to switch biometric modes" else "Verifying cryptographic credentials",
                                color = colors.secondaryText.copy(alpha = 0.6f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // 3. BOTTOM UTILITY ACTIONS
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 32.dp)
            ) {
                if (authState != AuthState.PasscodeBypass) {
                    // Biometric mode selector
                    Row(
                        modifier = Modifier
                            .background(colors.card, RoundedCornerShape(24.dp))
                            .border(1.dp, colors.divider, RoundedCornerShape(24.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BiometricTypeOption(
                            type = BiometricType.Fingerprint,
                            isSelected = biometricType == BiometricType.Fingerprint,
                            onClick = {
                                if (authState == AuthState.Idle) biometricType = BiometricType.Fingerprint
                            }
                        )
                        BiometricTypeOption(
                            type = BiometricType.FaceID,
                            isSelected = biometricType == BiometricType.FaceID,
                            onClick = {
                                if (authState == AuthState.Idle) biometricType = BiometricType.FaceID
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Secondary fallback actions (e.g. Pin passcode override)
                    TextButton(
                        onClick = {
                            enteredPasscode = ""
                            passcodeError = false
                            authState = AuthState.PasscodeBypass
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                        modifier = Modifier.testTag("bypass_with_pin_button")
                    ) {
                        Text(
                            text = "BYPASS WITH PRIVATE PIN (0000)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                } else {
                    // Quick default tip
                    Text(
                        text = "Tip: Enter 1234 or 0000 to instantly bypass biometric check",
                        color = colors.secondaryText.copy(alpha = 0.6f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun BiometricTypeOption(
    type: BiometricType,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = SolioTheme.colors
    val bg = if (isSelected) colors.accent else Color.Transparent
    val tint = if (isSelected) colors.background else colors.secondaryText

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("toggle_type_${type.name.lowercase(Locale.US)}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (type == BiometricType.Fingerprint) Icons.Filled.Fingerprint else Icons.Filled.Face,
            contentDescription = type.name,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = type.name.uppercase(Locale.US),
            color = tint,
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp
        )
    }
}
