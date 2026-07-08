package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    isUserLoggedIn: Boolean,
    onNavigateNext: (String) -> Unit
) {
    // Elegant pulsing animation for the AI orb
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    // Cosmic background gradients
    val gradientBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0F0C1B), // Dark space black
                Color(0xFF1F1A3A), // Deep cosmic purple
                Color(0xFF0C0A15)  // Rich slate
            )
        )
    }

    LaunchedEffect(key1 = true) {
        delay(2500) // Beautiful cinematic duration
        if (isUserLoggedIn) {
            onNavigateNext("main")
        } else {
            onNavigateNext("login")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Glowing AI voice assistant orb representing Aura
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF8E2DE2), // Radiant magenta-purple
                                Color(0xFF4A00E0), // Deep energetic blue
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Outer ring
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF100C24).copy(alpha = 0.6f))
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Display Headings
            Text(
                text = "A U R A",
                style = MaterialTheme.typography.displayMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 8.sp,
                    fontFamily = FontFamily.SansSerif
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Personal Hybrid AI Voice Assistant",
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = Color.White.copy(alpha = 0.6f),
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
            )
        }

        // Subtext bottom footer
        Text(
            text = "Offline Processing & NVIDIA NIM",
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.3f),
                letterSpacing = 2.sp
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
        )
    }
}
