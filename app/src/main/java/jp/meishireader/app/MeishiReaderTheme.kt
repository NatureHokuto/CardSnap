package jp.meishireader.app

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

object MeishiReaderColors {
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

// Backward compatibility alias if needed
typealias CardSnapColors = MeishiReaderColors

private val MeishiReaderLightColorScheme = lightColorScheme(
    primary = MeishiReaderColors.NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = MeishiReaderColors.NavyContainer,
    onPrimaryContainer = MeishiReaderColors.OnNavyContainer,
    secondary = MeishiReaderColors.TealPrimary,
    onSecondary = Color.White,
    secondaryContainer = MeishiReaderColors.TealContainer,
    onSecondaryContainer = MeishiReaderColors.OnTealContainer,
    background = MeishiReaderColors.ScreenBackground,
    onBackground = MeishiReaderColors.TextPrimary,
    surface = MeishiReaderColors.CardSurface,
    onSurface = MeishiReaderColors.TextPrimary,
    surfaceVariant = MeishiReaderColors.SubtleSurface,
    onSurfaceVariant = MeishiReaderColors.TextSecondary,
    outline = MeishiReaderColors.BorderOutline,
    outlineVariant = MeishiReaderColors.BorderOutline
)

@Composable
fun MeishiReaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MeishiReaderLightColorScheme,
        content = content
    )
}

@Composable
fun navyButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MeishiReaderColors.NavyPrimary,
    contentColor = Color.White,
    disabledContainerColor = MeishiReaderColors.NavyContainer,
    disabledContentColor = MeishiReaderColors.TextSecondary
)

@Composable
fun tealButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MeishiReaderColors.TealPrimary,
    contentColor = Color.White,
    disabledContainerColor = MeishiReaderColors.TealContainer,
    disabledContentColor = MeishiReaderColors.TextSecondary
)

@Composable
fun navyTealCardColors(containerColor: Color = MeishiReaderColors.CardSurface): CardColors =
    CardDefaults.cardColors(
        containerColor = containerColor,
        contentColor = MeishiReaderColors.TextPrimary
    )

@Composable
fun navyTealBorder(color: Color = MeishiReaderColors.BorderOutline): BorderStroke =
    BorderStroke(1.dp, color)

@Composable
fun navyTealFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MeishiReaderColors.TealPrimary,
    unfocusedBorderColor = MeishiReaderColors.BorderOutline,
    focusedLabelColor = MeishiReaderColors.NavyPrimary,
    unfocusedLabelColor = MeishiReaderColors.TextSecondary,
    cursorColor = MeishiReaderColors.TealPrimary,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = MeishiReaderColors.SubtleSurface
)

val CardShape = RoundedCornerShape(16.dp)
val PillShape = RoundedCornerShape(50)
val SectionHeadingWeight = FontWeight.SemiBold