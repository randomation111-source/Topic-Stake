package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val TopikStakeColorScheme = darkColorScheme(
    primary = StakeAmber,
    onPrimary = ObsidianBg,
    primaryContainer = StakeAmberDim,
    onPrimaryContainer = StakeAmber,
    secondary = WinEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = WinEmeraldDim,
    onSecondaryContainer = WinEmerald,
    tertiary = OverdriveViolet,
    onTertiary = TextPrimary,
    error = FuseCrimson,
    onError = TextPrimary,
    errorContainer = FuseCrimsonDim,
    onErrorContainer = FuseCrimson,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    outlineVariant = TextMuted
)

private val ArcadeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun TopikStakeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TopikStakeColorScheme,
        typography = Typography,
        shapes = ArcadeShapes,
        content = content
    )
}

@Composable
fun Modifier.grayscaleContainer(enabled: Boolean): Modifier {
    if (!enabled) return this
    val grayscalePaint = remember {
        Paint().apply {
            colorFilter = ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0f) }
            )
        }
    }
    return this.drawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, size.width, size.height), grayscalePaint)
            drawContent()
            canvas.restore()
        }
    }
}
