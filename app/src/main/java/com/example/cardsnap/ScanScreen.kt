package com.example.cardsnap.ui.scan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScanScreen(
    lang: String,
    onCaptureClick: () -> Unit,
    onGalleryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isJa = lang.equals("ja", ignoreCase = true)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isJa) "名刺をスキャン" else "Scan a Business Card",
            style = typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        BusinessCardCaptureCard(
            isJa = isJa,
            onCaptureClick = onCaptureClick,
            contentDesc = if (isJa) "名刺をスキャン" else "Scan a Business Card",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.55f)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onGalleryClick,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isJa) "ギャラリー読込" else "Gallery import",
                    style = typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BusinessCardCaptureCard(
    isJa: Boolean,
    onCaptureClick: () -> Unit,
    contentDesc: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .clip(cardShape)
            .clickable(
                role = Role.Button,
                onClick = onCaptureClick
            ),
        shape = cardShape,
        color = colorScheme.surfaceContainerLowest,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 1.5.dp,
            color = colorScheme.primary.copy(alpha = 0.35f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colorScheme.surfaceContainerLowest,
                            colorScheme.primaryContainer.copy(alpha = 0.24f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                ViewfinderCorner(flipHorizontal = false, flipVertical = false)
                ViewfinderCorner(flipHorizontal = true, flipVertical = false)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primary.copy(alpha = 0.12f),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = contentDesc,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = if (isJa) {
                        "タップしてスマートスキャン"
                    } else {
                        "Tap for Smart Card Scanner"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScannerFeaturePill(
                        icon = Icons.Outlined.CropFree,
                        label = if (isJa) "自動補正" else "Auto-Crop",
                        modifier = Modifier
                    )
                    ScannerFeaturePill(
                        icon = Icons.Outlined.Flip,
                        label = if (isJa) "表面・裏面" else "Front & Back",
                        modifier = Modifier
                    )
                    ScannerFeaturePill(
                        icon = Icons.Outlined.AutoAwesome,
                        label = if (isJa) "日英AI抽出" else "EN / JA OCR",
                        modifier = Modifier
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                ViewfinderCorner(flipHorizontal = false, flipVertical = true)
                ViewfinderCorner(flipHorizontal = true, flipVertical = true)
            }
        }
    }
}

@Composable
private fun ScannerFeaturePill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = colorScheme.secondaryContainer.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ViewfinderCorner(
    flipHorizontal: Boolean,
    flipVertical: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val armLength = 18.dp
    val strokeThickness = 2.5.dp

    Box(modifier = modifier.size(armLength)) {
        Box(
            modifier = Modifier
                .width(armLength)
                .height(strokeThickness)
                .align(if (flipVertical) Alignment.BottomStart else Alignment.TopStart)
                .background(accentColor)
        )
        Box(
            modifier = Modifier
                .width(strokeThickness)
                .height(armLength)
                .align(
                    when {
                        flipHorizontal && flipVertical -> Alignment.BottomEnd
                        flipHorizontal -> Alignment.TopEnd
                        flipVertical -> Alignment.BottomStart
                        else -> Alignment.TopStart
                    }
                )
                .background(accentColor)
        )
    }
}