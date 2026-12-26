package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huskydg.magicv2ray.EngineStatus
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.Subpage
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import com.huskydg.magicv2ray.ui.theme.NavTab
import java.util.Locale

private val FLAG_BITMAP_CACHE = HashMap<String, Bitmap?>()

@Composable
fun rememberAssetFlagBitmap(isoRaw: String): Bitmap? {
    val ctx = LocalContext.current
    val iso = isoRaw.trim().lowercase(Locale.ROOT)
    return remember(iso) {
        if (iso.isEmpty() || !iso.matches(Regex("^[a-z]{2}$"))) null
        else FLAG_BITMAP_CACHE.getOrPut(iso) {
            loadFlagFromAssets(ctx, iso)
        }
    }
}

private fun loadFlagFromAssets(context: Context, iso: String): Bitmap? {
    return runCatching {
        context.assets.open("webroot/flag/flags_w40/$iso.png").use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}

@Composable
fun HomeScreen(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?,
    onOpenAddSheet: () -> Unit,
    onOpenSubDialog: () -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    val (nodeCode, nodeName, nodeMeta) = remember(
        state.activeConfig,
        state.profiles,
        state.extSession,
        state.settingsRev,
        s.lang
    ) {
        vm.activeNodeSummary()
    }
    val flagIso = remember(state.activeConfig, state.profiles) { vm.activeNodeFlag() }
    val activePing = state.activeConfig?.let { state.pings[it] }
    val proMode = state.settingsObj.optBoolean("proMode", false)
    val engineLabel = when {
        state.isNonRoot -> "VPN"
        else -> state.settingsObj.optString("rootEngine", "tun").uppercase(Locale.ROOT)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Magic V2Ray",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MvStatusBadge(
                text = s[if (state.isNonRoot) "home_mode_vpn" else "home_mode_root"],
                containerColor = if (state.isNonRoot) ext.violetContainer else cs.primary.copy(alpha = 0.14f),
                contentColor = if (state.isNonRoot) ext.violet else cs.primary
            )
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = ext.surface1,
                border = BorderStroke(1.dp, ext.outlineVariant),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { vm.toggleLightDark() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (ext.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = cs.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = cs.primary,
                contentColor = cs.onPrimary,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAddSheet)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = s["btn_add"], modifier = Modifier.size(22.dp))
                }
            }
        }

        // Update Available Banner
        if (state.updateStatus.hasUpdate) {
            MvCard(
                tonalLevel = 1,
                accentBorder = cs.primary.copy(alpha = 0.45f),
                onClick = onOpenUpdateDialog,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(cs.primary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.t("update_banner_title", "version" to state.updateStatus.latestTag),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        Text(
                            text = s.t("update_banner_sub", "current" to state.updateStatus.currentName),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = cs.primary)
                }
            }
        }

        // External App Session Banner
        if (state.extSession.active) {
            MvCard(
                tonalLevel = 1,
                accentBorder = ext.cyan.copy(alpha = 0.45f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.cyanContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ext.cyan, modifier = Modifier.size(19.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.extSession.name.ifEmpty { s["ext_unnamed"] },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val who = state.extSession.callerLabel.ifEmpty { s["ext_caller_unknown"] }
                        Text(
                            text = s.t("ext_banner_from", "app" to who),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { vm.endExternalSession() }) {
                        Text(s["ext_btn_disconnect"], color = cs.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Hero Power Card
        HeroPowerCard(
            status = state.engineStatus,
            engineLabel = engineLabel,
            traffic = state.traffic,
            onToggle = { vm.togglePower(activity) },
            onInspectExitIp = { vm.openSubpage(Subpage.ProxyInfo) }
        )

        // Active Server Card
        MvCard(
            tonalLevel = 1,
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = { vm.selectNavTab(NavTab.Servers) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s["home_active_node"],
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val actionTint = if (ext.isDark) ext.primaryBright else cs.primary
                    Text(
                        text = s["home_switch_node"].trimEnd('→', ' '),
                        style = MaterialTheme.typography.labelLarge,
                        color = actionTint,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = actionTint, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlagOrCodeBadge(iso = flagIso, code = nodeCode)
                Column(modifier = Modifier.weight(1f)) {
                    val displayNodeName = if (flagIso.isNotEmpty()) stripLeadingFlagEmoji(nodeName) else nodeName
                    Text(
                        text = displayNodeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = nodeMeta,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activePing != null) {
                    val pBg = when {
                        activePing.isMuted -> ext.surface3
                        activePing.isSuccess -> Color(0xFF10B981).copy(alpha = 0.16f)
                        else -> cs.errorContainer
                    }
                    val pFg = when {
                        activePing.isMuted -> cs.onSurfaceVariant
                        activePing.isSuccess -> Color(0xFF10B981)
                        else -> cs.error
                    }
                    MvStatusBadge(text = activePing.text, containerColor = pBg, contentColor = pFg)
                }
            }
        }

        // Quick Actions 2x2 Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    icon = Icons.Rounded.ContentPasteGo,
                    label = s["home_quick_clipboard"],
                    tint = cs.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.importFromClipboard() }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Link,
                    label = s["home_quick_sub"],
                    tint = ext.cyan,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSubDialog
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionTile(
                    icon = Icons.Rounded.Speed,
                    label = s["home_quick_latency"],
                    tint = ext.violet,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.selectMonitorSegment(1) }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Code,
                    label = s["home_quick_pro"],
                    tint = if (proMode) Color(0xFF10B981) else cs.primary,
                    badge = if (proMode) "ON" else null,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.setProMode(activity, !proMode) }
                )
            }
        }

        // Empty state onboarding hint if no server categories added yet
        if (state.profiles.isEmpty() && !proMode) {
            MvCard(
                tonalLevel = 2,
                cornerRadius = 20.dp,
                onClick = onOpenAddSheet
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CallSplit, contentDescription = null, tint = cs.primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s["home_empty_title"],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = s["home_empty_desc"],
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.primary,
                    contentColor = cs.onPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(s["home_empty_import"], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(104.dp))
    }
}

@Composable
private fun HeroPowerCard(
    status: EngineStatus,
    engineLabel: String,
    traffic: com.huskydg.magicv2ray.TrafficSnapshot,
    onToggle: () -> Unit,
    onInspectExitIp: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    val isRunning = status == EngineStatus.Running
    val isPending = status == EngineStatus.Pending
    val isCrashed = status == EngineStatus.Crashed

    val pulseTransition = rememberInfiniteTransition(label = "orbPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRunning) 1.09f else 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val orbScale by animateFloatAsState(
        targetValue = if (isRunning) 1.03f else 1f,
        animationSpec = tween(250),
        label = "orbScale"
    )

    val statusText = if (s.lang == "vi") {
        when (status) {
            EngineStatus.Running -> "ĐANG CHẠY"
            EngineStatus.Pending -> "ĐANG KHỞI ĐỘNG"
            EngineStatus.Crashed -> "LỖI LÕI"
            EngineStatus.Stopped -> "ĐÃ DỪNG"
        }
    } else {
        when (status) {
            EngineStatus.Running -> "RUNNING"
            EngineStatus.Pending -> "STARTING"
            EngineStatus.Crashed -> "CRASHED"
            EngineStatus.Stopped -> "STOPPED"
        }
    }
    val statusBg by animateColorAsState(
        targetValue = when (status) {
            EngineStatus.Running -> ext.emeraldContainer
            EngineStatus.Pending -> ext.warningContainer
            EngineStatus.Crashed -> cs.errorContainer
            EngineStatus.Stopped -> ext.surface3
        },
        label = "statusBg"
    )
    val statusFg by animateColorAsState(
        targetValue = when (status) {
            EngineStatus.Running -> ext.emerald
            EngineStatus.Pending -> ext.warning
            EngineStatus.Crashed -> cs.error
            EngineStatus.Stopped -> cs.onSurfaceVariant
        },
        label = "statusFg"
    )

    val hintText = when (status) {
        EngineStatus.Running -> s["home_tap_stop"]
        EngineStatus.Pending -> s["home_tap_starting"]
        else -> s["home_tap_start"]
    }

    val orbBrush = when {
        isRunning -> Brush.linearGradient(listOf(cs.primary, ext.primaryBright, ext.cyan))
        isPending -> Brush.linearGradient(listOf(cs.primary.copy(alpha = 0.78f), ext.violet.copy(alpha = 0.78f)))
        isCrashed -> Brush.linearGradient(listOf(cs.error, cs.error.copy(alpha = 0.8f)))
        else -> Brush.linearGradient(listOf(ext.surface3, ext.surface4))
    }

    val cardBrush = if (isRunning) {
        Brush.verticalGradient(
            listOf(
                cs.primary.copy(alpha = if (ext.isDark) 0.18f else 0.09f),
                ext.surface1
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                ext.surface2.copy(alpha = if (ext.isDark) 0.65f else 0.35f),
                ext.surface1
            )
        )
    }

    MvCard(
        tonalLevel = 1,
        cornerRadius = 26.dp,
        accentBorder = if (isRunning) ext.primaryBright.copy(alpha = 0.45f) else null,
        backgroundBrush = cardBrush,
        contentPadding = PaddingValues(top = 18.dp, start = 18.dp, end = 18.dp, bottom = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MvStatusBadge(
                    text = statusText,
                    containerColor = statusBg,
                    contentColor = statusFg
                )
                MvStatusBadge(
                    text = engineLabel,
                    containerColor = cs.primary.copy(alpha = 0.14f),
                    contentColor = if (ext.isDark) ext.primaryBright else cs.primary
                )
            }

            Spacer(Modifier.height(18.dp))

            Box(modifier = Modifier.size(146.dp), contentAlignment = Alignment.Center) {
                if (isRunning) {
                    Box(
                        modifier = Modifier
                            .size(146.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(cs.primary.copy(alpha = 0.28f), ext.cyan.copy(alpha = 0.08f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .clip(CircleShape)
                            .border(1.dp, ext.cyan.copy(alpha = 0.28f), CircleShape)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .scale(orbScale)
                        .shadow(if (isRunning) 20.dp else 6.dp, CircleShape, ambientColor = cs.primary, spotColor = cs.primary)
                        .clip(CircleShape)
                        .background(orbBrush)
                        .border(
                            width = 2.dp,
                            color = if (isRunning) Color.White.copy(alpha = 0.36f) else ext.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable(enabled = !isPending, onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = Color.White,
                            strokeWidth = 3.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = statusText,
                            tint = if (isRunning || isCrashed) Color.White else (if (ext.isDark) ext.primaryBright else cs.primary),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = hintText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isRunning) (if (ext.isDark) ext.primaryBright else cs.primary) else cs.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            if (isRunning && (traffic.live || traffic.downTotal > 0L || traffic.upTotal > 0L)) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "↓ ${formatRate(traffic.downRate)}  ·  ↑ ${formatRate(traffic.upRate)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = ext.emerald
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = ext.outlineVariant)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onInspectExitIp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val linkTint = if (ext.isDark) ext.primaryBright else cs.primary
                Icon(Icons.Rounded.Public, contentDescription = null, tint = linkTint, modifier = Modifier.size(18.dp))
                Text(
                    text = s["status_ip_label"].trimEnd(':', ' '),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = s["home_check_ip"],
                    style = MaterialTheme.typography.labelLarge,
                    color = linkTint,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = linkTint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FlagOrCodeBadge(
    iso: String,
    code: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val fg = accentColor ?: if (ext.isDark) ext.primaryBright else cs.primary
    val bmp = rememberAssetFlagBitmap(iso)
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = iso.uppercase(),
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(width = 36.dp, height = 26.dp)
                .clip(RoundedCornerShape(7.dp))
                .border(1.dp, ext.outlineVariant, RoundedCornerShape(7.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(width = 40.dp, height = 28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(fg.copy(alpha = 0.15f))
                .border(1.dp, fg.copy(alpha = 0.28f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = code.take(4).ifEmpty { "SRV" },
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    MvCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        tonalLevel = 1,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.09f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            if (badge != null) {
                MvStatusBadge(text = badge, containerColor = tint.copy(alpha = 0.18f), contentColor = tint)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
