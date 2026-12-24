package jp.meishireader.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object MeishiSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

object MeishiRadius {
    val card = 16.dp
    val button = 12.dp
    val chip = 8.dp
    val pill = 50.dp
}

object MeishiElevation {
    val flat = 0.dp
    val low = 2.dp
    val medium = 4.dp
    val high = 8.dp
}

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

    // Dark Mode Palette
    val DarkBackground = Color(0xFF0A131F)
    val DarkSurface = Color(0xFF121F30)
    val DarkSurfaceVariant = Color(0xFF1A2C42)
    val DarkBorderOutline = Color(0xFF2A4260)
    val DarkTextPrimary = Color(0xFFE6F0FA)
    val DarkTextSecondary = Color(0xFF90A8C0)
    val DarkNavyPrimary = Color(0xFF78A2D4)
    val DarkTealPrimary = Color(0xFF4CD1E0)
}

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

private val MeishiReaderDarkColorScheme = darkColorScheme(
    primary = MeishiReaderColors.DarkNavyPrimary,
    onPrimary = MeishiReaderColors.DarkBackground,
    primaryContainer = MeishiReaderColors.DarkSurfaceVariant,
    onPrimaryContainer = MeishiReaderColors.DarkTextPrimary,
    secondary = MeishiReaderColors.DarkTealPrimary,
    onSecondary = MeishiReaderColors.DarkBackground,
    secondaryContainer = Color(0xFF004F56),
    onSecondaryContainer = Color(0xFFA6EEF8),
    background = MeishiReaderColors.DarkBackground,
    onBackground = MeishiReaderColors.DarkTextPrimary,
    surface = MeishiReaderColors.DarkSurface,
    onSurface = MeishiReaderColors.DarkTextPrimary,
    surfaceVariant = MeishiReaderColors.DarkSurfaceVariant,
    onSurfaceVariant = MeishiReaderColors.DarkTextSecondary,
    outline = MeishiReaderColors.DarkBorderOutline,
    outlineVariant = MeishiReaderColors.DarkBorderOutline
)

// Typography scale optimized for Japanese & English
val JapaneseTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp
    )
)

@Composable
fun MeishiReaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) MeishiReaderDarkColorScheme else MeishiReaderLightColorScheme
    MaterialTheme(
        colorScheme = colors,
        typography = JapaneseTypography,
        content = content
    )
}

@Composable
fun navyButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun tealButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.secondary,
    contentColor = MaterialTheme.colorScheme.onSecondary,
    disabledContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun navyTealCardColors(containerColor: Color = MaterialTheme.colorScheme.surface): CardColors =
    CardDefaults.cardColors(
        containerColor = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface
    )

@Composable
fun navyTealBorder(color: Color = MaterialTheme.colorScheme.outline): BorderStroke =
    BorderStroke(1.dp, color)

@Composable
fun navyTealFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.secondary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.secondary,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
)

val CardShape = RoundedCornerShape(16.dp)
val PillShape = RoundedCornerShape(50)
val SectionHeadingWeight = FontWeight.SemiBold

// Shared UI Components
@Composable
fun MeishiPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = tealButtonColors(),
        shape = RoundedCornerShape(MeishiRadius.button),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(MeishiSpacing.sm))
        }
        Text(text = text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun MeishiSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        border = navyTealBorder(MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(MeishiRadius.button),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(MeishiSpacing.sm))
        }
        Text(text = text, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun MeishiStatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(MeishiRadius.chip),
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MeishiSpacing.sm, vertical = MeishiSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MeishiSpacing.xs)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
            }
            Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = contentColor)
        }
    }
}

@Composable
fun MeishiEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info,
    actionButton: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(MeishiSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MeishiSpacing.md)
    ) {
        Surface(
            shape = RoundedCornerShape(MeishiRadius.card),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
            }
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actionButton != null) {
            actionButton()
        }
    }
}

@Composable
fun MeishiLoadingState(
    message: String = "",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(MeishiSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MeishiSpacing.md)
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(36.dp))
        if (message.isNotBlank()) {
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
