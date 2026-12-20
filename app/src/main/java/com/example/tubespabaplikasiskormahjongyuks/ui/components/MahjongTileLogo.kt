package com.example.tubespabaplikasiskormahjongyuks.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Gold
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Jade
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.PureWhite

/** Logo berbentuk ubin mahjong "發" (Fa), ubin hijau yang identik dengan Mahjong. */
@Composable
fun MahjongTileLogo(modifier: Modifier = Modifier, width: Dp = 72.dp) {
    Surface(
        modifier = modifier.size(width = width, height = width * 1.25f),
        shape = RoundedCornerShape(width * 0.16f),
        color = PureWhite,
        border = BorderStroke(width * 0.045f, Gold),
        shadowElevation = 6.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "發",
                color = Jade,
                fontSize = (width.value * 0.58f).sp,
                style = MaterialTheme.typography.displaySmall,
            )
        }
    }
}
