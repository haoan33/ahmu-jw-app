package com.haoan.ahmujw.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Type 7 UI Control: Unified multi-condition filter card (`cornerRadius = 16.dp`)
 * preferred whenever a screen has 3 or more filter dimensions.
 */
@Composable
fun UnifiedFilterCard(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .softCardSurface(cornerRadius = 16.dp, isDark = isDark),
        content = content
    )
}

fun filterCardHairlineColor(isDark: Boolean): Color =
    if (isDark) Color.White.copy(alpha = 0.07f) else Color(0xFF0F172A).copy(alpha = 0.06f)

fun filterTrackBackground(isDark: Boolean): Color =
    if (isDark) Color(0xFF1B1F28) else Color(0xFFF3F5F8)

/**
 * Hairline divider matching `prototypes/index.html` `--line` (`rgba(15, 23, 42, 0.06)`).
 * Avoids calling `.copy(alpha = ...)` on `MaterialTheme.colorScheme.outline`, which already
 * bakes in low alpha and would otherwise overwrite it into a heavy dark line.
 */
@Composable
fun FilterCardHairlineDivider(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(filterCardHairlineColor(isDark))
    )
}

@Composable
fun FilterSegmentItem(
    label: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val segShape = RoundedCornerShape(8.dp)
    val shadowCol = if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF0F172A).copy(alpha = 0.08f)
    Box(
        modifier = modifier
            .let { m ->
                if (selected) {
                    m.softBoxShadow(shape = segShape, blurRadius = 6.dp, offsetY = 1.dp, color = shadowCol)
                        .clip(segShape)
                        .background(MaterialTheme.colorScheme.surface)
                } else {
                    m.clip(segShape)
                }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}
