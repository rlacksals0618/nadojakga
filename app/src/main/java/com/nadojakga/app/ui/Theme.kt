package com.nadojakga.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 하얀색 + 파란색, 네모반듯한 디자인 */
object Palette {
    val Blue = Color(0xFF1E4FA3)        // 기본 파랑
    val BlueDark = Color(0xFF163C7D)
    val BlueLight = Color(0xFFE8EFFA)   // 옅은 파랑 배경
    val BlueLine = Color(0xFFC9D6EC)    // 테두리
    val White = Color(0xFFFFFFFF)
    val Page = Color(0xFFF6F8FC)        // 화면 바탕 (아주 옅은 회청색)
    val Text = Color(0xFF1A2233)
    val TextSub = Color(0xFF5B6B85)
    val TextHint = Color(0xFF98A5BA)
    val Red = Color(0xFFC62828)
    val Green = Color(0xFF2E7D4F)
}

private val colors = lightColorScheme(
    primary = Palette.Blue,
    onPrimary = Palette.White,
    primaryContainer = Palette.BlueLight,
    onPrimaryContainer = Palette.BlueDark,
    secondary = Palette.Blue,
    onSecondary = Palette.White,
    secondaryContainer = Palette.BlueLight,
    onSecondaryContainer = Palette.BlueDark,
    background = Palette.Page,
    onBackground = Palette.Text,
    surface = Palette.White,
    onSurface = Palette.Text,
    surfaceVariant = Palette.BlueLight,
    onSurfaceVariant = Palette.TextSub,
    surfaceContainer = Palette.White,
    surfaceContainerHigh = Palette.White,
    surfaceContainerHighest = Palette.White,
    surfaceContainerLow = Palette.White,
    surfaceContainerLowest = Palette.White,
    outline = Palette.BlueLine,
    outlineVariant = Palette.BlueLine,
    error = Palette.Red,
)

/** 모서리를 거의 둥글리지 않는다 (2dp) */
private val square = RoundedCornerShape(2.dp)
val SquareShape = square
private val shapes = Shapes(
    extraSmall = square,
    small = square,
    medium = square,
    large = square,
    extraLarge = square,
)

private val typography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NadoJakgaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, shapes = shapes, typography = typography, content = content)
}
