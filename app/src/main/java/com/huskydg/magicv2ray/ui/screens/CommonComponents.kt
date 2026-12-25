package com.huskydg.magicv2ray.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huskydg.magicv2ray.ConfirmDialogState
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.ToastMessage
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import com.huskydg.magicv2ray.ui.theme.MV_THEME_PRESETS
import kotlinx.coroutines.delay
import android.graphics.Color as AndroidColor

@Composable
fun MvCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    tonalLevel: Int = 1,
    accentBorder: Color? = null,
    backgroundBrush: Brush? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalMvColors.current
    val bg = when (tonalLevel) {
        0 -> ext.surface0
        2 -> ext.surface2
        3 -> ext.surface3
        else -> ext.surface1
    }
    val borderStroke = if (accentBorder != null) {
        BorderStroke(1.dp, accentBorder)
    } else if (ext.isDark) {
        BorderStroke(1.dp, Brush.verticalGradient(listOf(ext.topHighlight, ext.outlineVariant)))
    } else {
        BorderStroke(1.dp, ext.outlineVariant)
    }
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = if (backgroundBrush != null) Color.Transparent else bg,
        border = borderStroke,
        shadowElevation = if (!ext.isDark && tonalLevel >= 1 && backgroundBrush == null) 1.5.dp else 0.dp,
        tonalElevation = 0.dp
    ) {
        val innerModifier = if (backgroundBrush != null) {
            Modifier.background(backgroundBrush).padding(contentPadding)
        } else {
            Modifier.padding(contentPadding)
        }
        Column(modifier = innerModifier, content = content)
    }
}

@Composable
fun MvSectionHeader(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MvSegmentedPillBar(
    items: List<Pair<ImageVector?, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val compact = items.size >= 3 || items.any { it.second.length > 14 }
    val activeBrush = Brush.linearGradient(listOf(cs.primary, ext.primaryDeep))
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ext.surface1,
        border = BorderStroke(1.dp, ext.outlineVariant),
        modifier = modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.48f)
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEachIndexed { idx, (icon, title) ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (selected) Modifier.background(activeBrush)
                            else Modifier.background(Color.Transparent)
                        )
                        .clickable(enabled = enabled) { onSelect(idx) }
                        .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                    ) {
                        if (icon != null) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                                modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                            )
                        }
                        Text(
                            text = title,
                            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                            color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

internal fun stripLeadingFlagEmoji(name: String): String {
    var i = 0
    var flags = 0
    while (i < name.length && flags < 2) {
        val cp = name.codePointAt(i)
        if (cp in 0x1F1E6..0x1F1FF) {
            i += Character.charCount(cp)
            flags++
        } else {
            break
        }
    }
    if (flags == 2) {
        while (i < name.length && name[i].isWhitespace()) i++
        return name.substring(i).ifEmpty { name }
    }
    return name
}

@Composable
fun MvWarningBanner(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    icon: ImageVector = Icons.Rounded.WarningAmber
) {
    val ext = LocalMvColors.current
    val cs = MaterialTheme.colorScheme
    val fg = if (isError) cs.error else ext.amber
    val bg = if (isError) cs.errorContainer.copy(alpha = 0.7f) else ext.amberContainer.copy(alpha = if (ext.isDark) 0.55f else 0.75f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp).padding(top = 1.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (ext.isDark) cs.onSurface else Color(0xFF1F2937)
            )
        }
    }
}

@Composable
fun MvSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.9.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

@Composable
fun MvSettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(19.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.45f),
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = cs.onPrimary,
                checkedTrackColor = cs.primary,
                uncheckedThumbColor = cs.onSurfaceVariant,
                uncheckedTrackColor = LocalMvColors.current.surface3
            )
        )
    }
}

@Composable
fun MvSettingActionRow(
    title: String,
    subtitle: String? = null,
    valueText: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tint = iconTint ?: cs.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            if (!valueText.isNullOrBlank()) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun MvSubpageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.surface0)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(
            color = ext.surface0,
            tonalElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = cs.onSurface)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    actions()
                }
                HorizontalDivider(color = ext.outlineVariant)
            }
        }
        Column(modifier = Modifier.fillMaxSize(), content = content)
    }
}

@Composable
fun MvStatusBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MvConfirmDialog(
    state: ConfirmDialogState,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = null,
        text = {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurface
            )
        },
        confirmButton = {
            Button(
                onClick = { state.onResult("ok") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.isDestructive) cs.error else cs.primary,
                    contentColor = if (state.isDestructive) cs.onError else cs.onPrimary
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(state.okText)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!state.neutralText.isNullOrBlank()) {
                    TextButton(onClick = { state.onResult("neutral") }) {
                        Text(state.neutralText)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(state.cancelText, color = cs.onSurfaceVariant)
                }
            }
        }
    )
}

@Composable
fun MvLoadingOverlay(message: String?) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = LocalMvColors.current.surface2,
                border = BorderStroke(1.dp, LocalMvColors.current.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Text(
                        text = message.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun MvToastOverlay(
    toasts: List<ToastMessage>,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        toasts.forEach { toast ->
            LaunchedEffect(toast.id) {
                delay(2800)
                onDismiss(toast.id)
            }
            val (bg, fg, icon) = when (toast.kind) {
                ToastKind.Success -> Triple(ext.surface3, Color(0xFF10B981), Icons.Rounded.CheckCircle)
                ToastKind.Error -> Triple(cs.errorContainer, cs.onErrorContainer, Icons.Rounded.Error)
                ToastKind.Info -> Triple(ext.surface3, cs.primary, Icons.Rounded.Info)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bg,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
                shadowElevation = 6.dp,
                modifier = Modifier.clickable { onDismiss(toast.id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                    Text(
                        text = toast.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun MvColorPickerDialog(
    initialHex: String,
    onSelectHex: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val startArgb = runCatching { AndroidColor.parseColor(initialHex) }.getOrDefault(0xFF1677FF.toInt())
    val startHsv = FloatArray(3).apply { AndroidColor.colorToHSV(startArgb, this) }

    var hue by remember { mutableFloatStateOf(startHsv[0]) }
    var sat by remember { mutableFloatStateOf(startHsv[1]) }
    var valV by remember { mutableFloatStateOf(startHsv[2]) }
    var hexInput by remember { mutableStateOf(initialHex.uppercase()) }

    fun syncHexFromHsv() {
        val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, valV)) and 0xFFFFFF
        hexInput = String.format("#%06X", rgb)
    }

    val previewColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, valV)))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.surface2,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(2.dp, cs.onSurface.copy(alpha = 0.25f), CircleShape)
                )
                Text(s["cp_title"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(126.dp)
                ) {
                    items(MV_THEME_PRESETS) { preset ->
                        val c = Color(AndroidColor.parseColor(preset.hex))
                        val selected = hexInput.equals(preset.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (selected) 2.5.dp else 1.dp, if (selected) cs.onSurface else Color.White.copy(alpha = 0.25f), CircleShape)
                                .clickable {
                                    val argb = AndroidColor.parseColor(preset.hex)
                                    val arr = FloatArray(3)
                                    AndroidColor.colorToHSV(argb, arr)
                                    hue = arr[0]; sat = arr[1]; valV = arr[2]
                                    hexInput = preset.hex.uppercase()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Text("${s["cp_hue"]} (${hue.toInt()}°)", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Slider(
                    value = hue,
                    onValueChange = { hue = it; syncHexFromHsv() },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor)
                )

                Text("${s["cp_saturation"]} (${(sat * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Slider(
                    value = sat,
                    onValueChange = { sat = it; syncHexFromHsv() },
                    valueRange = 0f..1f
                )

                Text("${s["cp_brightness"]} (${(valV * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Slider(
                    value = valV,
                    onValueChange = { valV = it; syncHexFromHsv() },
                    valueRange = 0.2f..1f
                )

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw.uppercase()
                        if (Regex("^#[0-9A-F]{6}$").matches(hexInput)) {
                            val argb = AndroidColor.parseColor(hexInput)
                            val arr = FloatArray(3)
                            AndroidColor.colorToHSV(argb, arr)
                            hue = arr[0]; sat = arr[1]; valV = arr[2]
                        }
                    },
                    singleLine = true,
                    label = { Text("HEX") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val outHex = if (Regex("^#[0-9A-F]{6}$").matches(hexInput)) hexInput else {
                        String.format("#%06X", AndroidColor.HSVToColor(floatArrayOf(hue, sat, valV)) and 0xFFFFFF)
                    }
                    onSelectHex(outHex)
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(s["confirm_ok"])
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}
