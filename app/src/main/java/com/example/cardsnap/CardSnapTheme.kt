package com.example.cardsnap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object CardSnapColors {
    val NavyPrimary = Color(0xFF0D2B4E)
    val NavyDark = Color(0xFF081C34)
    val NavyContainer = Color(0xFFE3ECF5)
    val OnNavyContainer = Color(0xFF081C34)

    val TealPrimary = Color(0xFF0E7C86)
    val TealDark = Color(0xFF09585F)
    val TealContainer = Color(0xFFE0F4F5)
    val OnTealContainer = Color(0xFF063B40)

    val ScreenBackground = Color(0xFFF4F8FB)
    val CardSurface = Color(0xFFFFFFFF)
    val SubtleSurface = Color(0xFFF9FBFD)
    val BorderOutline = Color(0xFFCFDCE8)
    val TextPrimary = Color(0xFF0E2238)
    val TextSecondary = Color(0xFF4B637A)
}

private val CardSnapLightColorScheme = lightColorScheme(
    primary = CardSnapColors.NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = CardSnapColors.NavyContainer,
    onPrimaryContainer = CardSnapColors.OnNavyContainer,
    secondary = CardSnapColors.TealPrimary,
    onSecondary = Color.White,
    secondaryContainer = CardSnapColors.TealContainer,
    onSecondaryContainer = CardSnapColors.OnTealContainer,
    background = CardSnapColors.ScreenBackground,
    onBackground = CardSnapColors.TextPrimary,
    surface = CardSnapColors.CardSurface,
    onSurface = CardSnapColors.TextPrimary,
    surfaceVariant = CardSnapColors.SubtleSurface,
    onSurfaceVariant = CardSnapColors.TextSecondary,
    outline = CardSnapColors.BorderOutline,
    outlineVariant = CardSnapColors.BorderOutline
)

@Composable
fun CardSnapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CardSnapLightColorScheme,
        content = content
    )
}

@Composable
fun navyButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = CardSnapColors.NavyPrimary,
    contentColor = Color.White,
    disabledContainerColor = CardSnapColors.NavyContainer,
    disabledContentColor = CardSnapColors.TextSecondary
)

@Composable
fun tealButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = CardSnapColors.TealPrimary,
    contentColor = Color.White,
    disabledContainerColor = CardSnapColors.TealContainer,
    disabledContentColor = CardSnapColors.TextSecondary
)

@Composable
fun navyTealCardColors(containerColor: Color = CardSnapColors.CardSurface): CardColors =
    CardDefaults.cardColors(
        containerColor = containerColor,
        contentColor = CardSnapColors.TextPrimary
    )

@Composable
fun navyTealBorder(color: Color = CardSnapColors.BorderOutline): BorderStroke =
    BorderStroke(1.dp, color)

@Composable
fun navyTealFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CardSnapColors.TealPrimary,
    unfocusedBorderColor = CardSnapColors.BorderOutline,
    focusedLabelColor = CardSnapColors.NavyPrimary,
    unfocusedLabelColor = CardSnapColors.TextSecondary,
    cursorColor = CardSnapColors.TealPrimary,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = CardSnapColors.SubtleSurface
)

val CardShape = RoundedCornerShape(16.dp)
val PillShape = RoundedCornerShape(50)
val SectionHeadingWeight = FontWeight.SemiBold