package com.example.tubespabaplikasiskormahjongyuks.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MahjongColorScheme = lightColorScheme(
    primary = Jade,
    onPrimary = PureWhite,
    primaryContainer = JadeMist,
    onPrimaryContainer = JadeDeep,
    secondary = Gold,
    onSecondary = InkDark,
    secondaryContainer = GoldMist,
    onSecondaryContainer = GoldDeep,
    tertiary = JadeDeep,
    onTertiary = PureWhite,
    background = PaperWhite,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = JadeMist,
    onSurfaceVariant = InkMuted,
    outline = LineSoft,
    error = ErrorRed,
)

// Tema sengaja tanpa dynamic color agar identitas Jade Green, White, Gold tetap konsisten.
@Composable
fun TubesPABAplikasiSkorMahjongyuksTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MahjongColorScheme,
        typography = Typography,
        content = content
    )
}
