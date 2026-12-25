package com.huskydg.magicv2ray.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow

enum class NavTab { Home, Servers, Monitor, Settings }

private data class NavTabItem(
    val tab: NavTab,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating Liquid Glass bottom navigation capsule powered by Kyant0/AndroidLiquidGlass (`backdrop`).
 * Reserved EXCLUSIVELY for the main 4-tab bar so glass effects never clutter cards, sheets, or modals.
 */
@Composable
fun LiquidGlassBottomBar(
    backdrop: LayerBackdrop,
    selected: NavTab,
    labels: List<String>, // [home, nodes, monitor, settings]
    onSelect: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalMvColors.current
    val cs = MaterialTheme.colorScheme
    val items = listOf(
        NavTabItem(NavTab.Home, labels.getOrElse(0) { "Home" }, Icons.Rounded.Home),
        NavTabItem(NavTab.Servers, labels.getOrElse(1) { "Servers" }, Icons.Rounded.Dns),
        NavTabItem(NavTab.Monitor, labels.getOrElse(2) { "Monitor" }, Icons.Rounded.ShowChart),
        NavTabItem(NavTab.Settings, labels.getOrElse(3) { "Settings" }, Icons.Rounded.Settings)
    )

    val borderCol = if (ext.isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF0F234B).copy(alpha = 0.10f)
    val glassSurface = if (ext.isDark) ext.surface1.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.76f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val barModifier = Modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .height(66.dp)
            .let { base ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    base.drawBackdrop(
                        backdrop = backdrop,
                        shape = { CircleShape },
                        effects = {
                            vibrancy()
                            blur(radius = 24.dp.toPx())
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                lens(
                                    refractionHeight = 14.dp.toPx(),
                                    refractionAmount = 24.dp.toPx(),
                                    depthEffect = true
                                )
                            }
                        },
                        highlight = { Highlight.Default },
                        shadow = { Shadow.Default },
                        onDrawSurface = { drawRect(glassSurface) }
                    )
                } else {
                    base
                        .shadow(16.dp, CircleShape)
                        .clip(CircleShape)
                        .background(if (ext.isDark) ext.surface2.copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f))
                }
            }
            .border(1.dp, borderCol, CircleShape)
            .padding(horizontal = 6.dp, vertical = 5.dp)

        Row(
            modifier = barModifier,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.tab == selected
                val interaction = remember { MutableInteractionSource() }
                val activeTint = if (ext.isDark) ext.primaryBright else cs.primary
                val tint = if (isSelected) activeTint else cs.onSurfaceVariant
                val pillBrush = Brush.linearGradient(
                    listOf(
                        cs.primary.copy(alpha = if (ext.isDark) 0.24f else 0.16f),
                        ext.cyan.copy(alpha = if (ext.isDark) 0.14f else 0.08f)
                    )
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(pillBrush)
                                    .border(1.dp, activeTint.copy(alpha = 0.42f), CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(item.tab) }
                        )
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
