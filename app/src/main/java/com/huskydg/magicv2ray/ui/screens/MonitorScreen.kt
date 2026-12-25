package com.huskydg.magicv2ray.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.WrapText
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huskydg.magicv2ray.LogLine
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.TrafficDayPoint
import com.huskydg.magicv2ray.TrafficDevice
import com.huskydg.magicv2ray.TrafficHistoryPeriod
import com.huskydg.magicv2ray.TrafficHistorySummary
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun MonitorScreen(
    state: MainUiState,
    vm: MainViewModel
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = s["monitor_title"],
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MvSegmentedPillBar(
                items = listOf(
                    Icons.Rounded.SwapVert to s["monitor_seg_traffic"],
                    Icons.Rounded.Speed to s["monitor_seg_latency"],
                    Icons.Rounded.Terminal to s["monitor_seg_log"]
                ),
                selectedIndex = state.monitorSegment,
                onSelect = { vm.selectMonitorSegment(it) }
            )
        }
        HorizontalDivider(color = ext.outlineVariant)

        when (state.monitorSegment) {
            0 -> TrafficMonitorSegment(state, vm)
            1 -> LatencyMonitorSegment(state, vm)
            else -> LogsMonitorSegment(state, vm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrafficMonitorSegment(
    state: MainUiState,
    vm: MainViewModel
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val t = state.traffic

    // null = closed, "*" = limit all devices, "<mac>" = limit specific device
    var quotaTargetMac by remember { mutableStateOf<String?>(null) }
    var quotaValueInput by remember { mutableStateOf("") }
    var quotaUnitBytes by remember { mutableLongStateOf(1024L * 1024L * 1024L) } // MB or GB

    fun openQuotaDialog(mac: String, currentBytes: Long) {
        val gb = 1024L * 1024L * 1024L
        val mb = 1024L * 1024L
        if (currentBytes >= gb && currentBytes % (gb / 10L) == 0L) {
            quotaUnitBytes = gb
            val d = currentBytes.toDouble() / gb
            quotaValueInput = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(java.util.Locale.US, "%.1f", d)
        } else if (currentBytes > 0L) {
            quotaUnitBytes = mb
            quotaValueInput = max(1L, currentBytes / mb).toString()
        } else {
            quotaUnitBytes = gb
            quotaValueInput = ""
        }
        quotaTargetMac = mac
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.isNonRoot) {
            MvSegmentedPillBar(
                items = listOf(
                    Icons.Rounded.Router to s["traffic_sub_tun"],
                    Icons.Rounded.Devices to "${s["traffic_ip_stat_devices"]} (${t.devices.size})"
                ),
                selectedIndex = if (state.trafficDevicesMode) 1 else 0,
                onSelect = { idx -> vm.setTrafficDevicesMode(idx == 1) }
            )
        }

        val showDevices = !state.isNonRoot && state.trafficDevicesMode
        if (!showDevices) {
            // Sub-tab 1: Tunnel (xraytun0 or non-root VpnService interface, updated every 1s)
            MvCard(
                tonalLevel = 1,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (t.live) ext.emerald else cs.onSurfaceVariant.copy(alpha = 0.4f))
                    )
                    Text(
                        text = t.iface.ifEmpty { if (state.isNonRoot) "VPN" else "xraytun0" },
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    MvStatusBadge(
                        text = if (t.live) "LIVE" else "IDLE",
                        containerColor = if (t.live) ext.emeraldContainer else ext.surface3,
                        contentColor = if (t.live) ext.emerald else cs.onSurfaceVariant
                    )
                }
                if (t.note.isNotEmpty() || state.isNonRoot) {
                    val msg = if (t.note.isNotEmpty()) t.note else s["traffic_note_nonroot"]
                    Spacer(Modifier.height(6.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                if (state.isNonRoot && t.uidUpTotal >= 0L && t.uidDownTotal >= 0L) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = s.t("traffic_extra_app", "up" to formatBytes(t.uidUpTotal), "down" to formatBytes(t.uidDownTotal)),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            // 2x2 Speed & Total Stat Cards
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = s["traffic_stat_down_rate"],
                    value = formatRate(t.downRate),
                    accent = ext.emerald,
                    icon = Icons.Rounded.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = s["traffic_stat_up_rate"],
                    value = formatRate(t.upRate),
                    accent = ext.amber,
                    icon = Icons.Rounded.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = s["traffic_stat_down_total"],
                    value = formatBytes(t.downTotal),
                    accent = ext.emerald,
                    icon = Icons.Rounded.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = s["traffic_stat_up_total"],
                    value = formatBytes(t.upTotal),
                    accent = ext.amber,
                    icon = Icons.Rounded.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Dual-Curve Waveform Canvas Chart (Zero label wrapping collision!)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LegendDot(ext.emerald, s["traffic_legend_down"])
                        LegendDot(ext.amber, s["traffic_legend_up"])
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.surface2,
                        border = BorderStroke(1.dp, ext.outlineVariant)
                    ) {
                        Text(
                            text = s.t("traffic_peak", "v" to formatRate(t.peakRate)),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurface,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                TrafficSparkChart(
                    downHistory = t.historyDown,
                    upHistory = t.historyUp,
                    downColor = ext.emerald,
                    upColor = ext.amber,
                    gridColor = ext.outlineVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                )
            }

            TrafficHistorySection(
                summary = state.trafficHistory,
                onSelectPeriod = { vm.selectTrafficHistoryPeriod(it) },
                onClear = {
                    vm.askConfirm(s["traffic_hist_clear_confirm"], isDestructive = true) { choice ->
                        if (choice == "ok") vm.clearTrafficHistory()
                    }
                }
            )
        } else {
            // Sub-tab 2: Root Per-Device / Hotspot Monitor (`traffic_poll` -> STUB_DIR/run/traffic)
            MvCard(
                tonalLevel = 1,
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (t.countingOn && !t.iptError) ext.emerald else cs.error)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s["traffic_ip_title"],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = t.devicesNote.ifEmpty { s["traffic_ip_note"] },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Counting ON/OFF + Reset Counters (full readable labels, zero ellipsis cutoff!)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val verb = if (t.countingOn) "traffic_stop" else "traffic_start"
                            val toastKey = if (t.countingOn) "toast_traffic_stopped" else "toast_traffic_started"
                            vm.runTrafficControl(verb, toastKey)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (t.countingOn) cs.error else cs.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            if (t.countingOn) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.size(5.dp))
                        Text(
                            text = s[if (t.countingOn) "traffic_stop" else "traffic_start"],
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = { vm.runTrafficControl("traffic_reset", "toast_traffic_reset") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text(
                            text = s["traffic_reset"],
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openQuotaDialog("*", t.limitAllBytes) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (t.limitAllBytes > 0) {
                            s.t("traffic_limit_all_on", "limit" to formatBytes(t.limitAllBytes))
                        } else {
                            s["traffic_limit_all"]
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Aggregate Hotspot / LAN Client Metrics
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = s["traffic_stat_down_rate"],
                    value = if (t.countingOn) formatRate(t.devicesDownRate) else "—",
                    accent = ext.emerald,
                    icon = Icons.Rounded.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = s["traffic_stat_up_rate"],
                    value = if (t.countingOn) formatRate(t.devicesUpRate) else "—",
                    accent = ext.amber,
                    icon = Icons.Rounded.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = s["traffic_stat_down_total"],
                    value = if (t.countingOn) formatBytes(t.devicesDownTotal) else "—",
                    accent = ext.emerald,
                    icon = Icons.Rounded.ArrowDownward,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = s["traffic_stat_up_total"],
                    value = if (t.countingOn) formatBytes(t.devicesUpTotal) else "—",
                    accent = ext.amber,
                    icon = Icons.Rounded.ArrowUpward,
                    modifier = Modifier.weight(1f)
                )
            }

            // Per-Device Cards
            if (!t.countingOn) {
                MvCard(tonalLevel = 2) {
                    Text(s["traffic_ip_stopped"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            } else if (t.devices.isEmpty() && t.unknownUp == 0L && t.unknownDown == 0L) {
                MvCard(tonalLevel = 1) {
                    Text(s["traffic_ip_empty"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            } else {
                val grandTotal = max(1L, t.devices.sumOf { it.upBytes + it.downBytes } + t.unknownUp + t.unknownDown)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    t.devices.forEach { dev ->
                        DeviceTrafficCard(
                            dev = dev,
                            shareRatio = ((dev.upBytes + dev.downBytes).toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f),
                            onBlockToggle = {
                                if (dev.mac.isNotEmpty()) {
                                    if (!dev.blocked) {
                                        vm.askConfirm(s.t("confirm_traffic_block", "mac" to dev.mac), isDestructive = true) { c ->
                                            if (c == "ok") vm.runTrafficControl("traffic_block ${dev.mac}", "toast_traffic_blocked")
                                        }
                                    } else {
                                        vm.runTrafficControl("traffic_unblock ${dev.mac}", "toast_traffic_unblocked")
                                    }
                                }
                            },
                            onSetLimit = {
                                if (dev.mac.isNotEmpty()) openQuotaDialog(dev.mac, dev.limitBytes)
                            },
                            onReset = {
                                if (dev.mac.isNotEmpty()) vm.runTrafficControl("traffic_reset_mac ${dev.mac}", "toast_traffic_dev_reset")
                            }
                        )
                    }
                    if (t.unknownUp > 0L || t.unknownDown > 0L) {
                        MvCard(tonalLevel = 2, cornerRadius = 16.dp, contentPadding = PaddingValues(14.dp)) {
                            Text(s["traffic_other"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "↑ ${formatBytes(t.unknownUp)}  ·  ↓ ${formatBytes(t.unknownDown)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(114.dp))
    }

    if (quotaTargetMac != null) {
        val target = quotaTargetMac!!
        val mb = 1024L * 1024L
        val gb = 1024L * 1024L * 1024L
        AlertDialog(
            onDismissRequest = { quotaTargetMac = null },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    if (target == "*") s["traffic_limit_title_all"]
                    else s.t("traffic_limit_title_dev", "mac" to target)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s["traffic_limit_hint"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(mb to "MB", gb to "GB").forEach { (unitBytes, unitLabel) ->
                            FilterChip(
                                selected = quotaUnitBytes == unitBytes,
                                onClick = { quotaUnitBytes = unitBytes },
                                label = { Text(unitLabel) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = quotaValueInput,
                        onValueChange = { quotaValueInput = it },
                        singleLine = true,
                        label = { Text(if (quotaUnitBytes == gb) "GB" else "MB") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val raw = quotaValueInput.trim().replace(',', '.')
                    val bytes: Long? = if (raw.isEmpty()) 0L else {
                        val n = raw.toDoubleOrNull()
                        if (n == null || !n.isFinite() || n < 0.0 || n * quotaUnitBytes > 1e15) null
                        else (n * quotaUnitBytes).roundToLong()
                    }
                    if (bytes == null) {
                        vm.toast(s["traffic_limit_invalid"], ToastKind.Error)
                    } else {
                        val cmd = if (target == "*") "traffic_limit_all $bytes" else "traffic_limit $target $bytes"
                        val msgKey = if (bytes == 0L) "toast_traffic_limit_cleared" else "toast_traffic_limit_set"
                        vm.runTrafficControl(cmd, msgKey)
                        quotaTargetMac = null
                    }
                }) { Text(s["confirm_ok"]) }
            },
            dismissButton = {
                TextButton(onClick = { quotaTargetMac = null }) { Text(s["confirm_cancel"]) }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceTrafficCard(
    dev: TrafficDevice,
    shareRatio: Float,
    onBlockToggle: () -> Unit,
    onSetLimit: () -> Unit,
    onReset: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val title = when {
        dev.isSelf -> s["traffic_this_device"]
        dev.mac.isNotEmpty() -> dev.mac
        else -> dev.ips.firstOrNull().orEmpty().ifEmpty { dev.key }
    }
    val subIps = remember(dev.ips, dev.mac, dev.isSelf) {
        if (!dev.isSelf && dev.mac.isEmpty()) ""
        else {
            val head = dev.ips.take(3).toMutableList()
            if (dev.ips.size > 3) head.add(s.t("traffic_ip_more", "n" to (dev.ips.size - 3)))
            head.joinToString(" · ")
        }
    }

    MvCard(
        tonalLevel = 2,
        cornerRadius = 16.dp,
        accentBorder = if (dev.blocked) cs.error.copy(alpha = 0.45f) else null,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = if (dev.isSelf) FontFamily.SansSerif else FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subIps.isNotEmpty()) {
                    Text(
                        text = subIps,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (dev.blocked) {
                MvStatusBadge(s["traffic_blocked"], ext.roseContainer, ext.rose)
            } else if (dev.limitBytes > 0L && dev.leftBytes <= 0L) {
                MvStatusBadge(s["traffic_limit_reached"], ext.roseContainer, ext.rose)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "↑ ${formatBytes(dev.upBytes)} · ${formatRate(dev.upRate)}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = ext.amber
            )
            Text(
                text = "↓ ${formatBytes(dev.downBytes)} · ${formatRate(dev.downRate)}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = ext.emerald
            )
        }

        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(ext.surface3)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(shareRatio.coerceAtLeast(0.03f))
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(ext.emerald, cs.primary)))
            )
        }

        if (dev.limitBytes > 0L) {
            Spacer(Modifier.height(6.dp))
            val used = max(0L, dev.limitBytes - dev.leftBytes)
            val limText = s.t("traffic_limit_used", "used" to formatBytes(used), "limit" to formatBytes(dev.limitBytes)) +
                if (dev.limitByDefault) " · ${s["traffic_limit_default"]}" else ""
            Text(limText, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }

        if (dev.mac.isNotEmpty() && !dev.isSelf) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallToolChip(
                    label = s[if (dev.blocked) "traffic_unblock" else "traffic_block"],
                    active = dev.blocked,
                    icon = Icons.Rounded.Block,
                    onClick = onBlockToggle
                )
                SmallToolChip(
                    label = s["traffic_limit"],
                    active = dev.limitBytes > 0L,
                    onClick = onSetLimit
                )
                SmallToolChip(
                    label = s["traffic_reset_one"],
                    active = false,
                    onClick = onReset
                )
            }
        }
    }
}

@Composable
private fun LatencyMonitorSegment(
    state: MainUiState,
    vm: MainViewModel
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val valid = remember(state.latencySamples) { state.latencySamples.mapNotNull { it.ms } }
    val avg = if (valid.isEmpty()) "—" else "${valid.average().toLong()} ms"
    val minV = if (valid.isEmpty()) "—" else "${valid.min()} ms"
    val maxV = if (valid.isEmpty()) "—" else "${valid.max()} ms"
    val loss = if (state.latencySamples.isEmpty()) "0%" else {
        val lost = state.latencySamples.count { it.ms == null }
        "${(lost * 100) / state.latencySamples.size}%"
    }
    var huntDraft by remember(state.ipHuntList) { mutableStateOf(state.ipHuntList) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(cs.primary.copy(alpha = 0.22f), ext.cyan.copy(alpha = 0.14f)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = if (ext.isDark) ext.primaryBright else cs.primary)
                }
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(s["monitor_seg_latency"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val cur = state.latencySamples.lastOrNull()?.ms
                    Text(
                        text = if (!state.latencyEnabled) s["latency_empty"] else if (cur == null) s["latency_timeout_label"] else "$cur ms",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = if (cur != null && state.latencyEnabled) ext.emerald else cs.onSurfaceVariant
                    )
                }
                Switch(checked = state.latencyEnabled, onCheckedChange = { vm.toggleLatencyMonitor(it) })
            }
            Spacer(Modifier.height(14.dp))
            LatencyBarChart(
                samples = state.latencySamples.map { it.ms },
                fastColor = ext.emerald,
                okColor = if (ext.isDark) ext.primaryBright else cs.primary,
                slowColor = ext.amber,
                errColor = ext.rose,
                gridColor = ext.outlineVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(ext.emerald, s["latency_legend_ok"])
                LegendDot(ext.rose, s["latency_legend_timeout"])
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile(s["latency_stat_avg"], avg, if (ext.isDark) ext.primaryBright else cs.primary, null, Modifier.weight(1f))
            MetricTile(s["latency_stat_loss"], loss, ext.amber, null, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile(s["latency_stat_min"], minV, ext.emerald, null, Modifier.weight(1f))
            MetricTile(s["latency_stat_max"], maxV, ext.violet, null, Modifier.weight(1f))
        }

        // Network Interfaces Card
        MvCard(tonalLevel = 1) {
            Text(s["latency_net_iface"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (ext.isDark) ext.primaryBright else cs.primary)
            Spacer(Modifier.height(8.dp))
            if (state.netIfaces.isEmpty()) {
                Text(s["latency_net_none"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.netIfaces.forEach { ni ->
                        Surface(shape = RoundedCornerShape(12.dp), color = ext.surface2, border = BorderStroke(1.dp, ext.outlineVariant)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(ni.iface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (ext.isDark) ext.primaryBright else cs.primary)
                                Text("${s["latency_net_ipv4"]}: ${ni.ipv4}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                                Text("${s["latency_net_ipv6"]}: ${ni.ipv6}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Root-only Mobile IP Hunter (100% parity with index.html)
        if (!state.isNonRoot) {
            MvCard(tonalLevel = 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s["ip_hunter_title"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (ext.isDark) ext.primaryBright else cs.primary)
                        Text(s["ip_hunter_enable"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Switch(
                        checked = state.ipHunterEnabled,
                        onCheckedChange = { en -> vm.toggleIpHunter(en, huntDraft) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = huntDraft,
                    onValueChange = { huntDraft = it },
                    singleLine = true,
                    placeholder = { Text(s["ip_hunter_placeholder"]) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(s["ip_hunter_hint"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.toggleIpHunter(true, huntDraft) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s["confirm_ok"])
                }
            }
        }

        Spacer(Modifier.height(114.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogsMonitorSegment(
    state: MainUiState,
    vm: MainViewModel
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val listState = rememberLazyListState()

    val filtered = remember(state.logs, state.logFilter) {
        if (state.logFilter == "all") state.logs
        else state.logs.filter { it.level == state.logFilter }
    }

    LaunchedEffect(filtered.size, state.logTail) {
        if (state.logTail && filtered.isNotEmpty()) {
            listState.scrollToItem(filtered.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Wrap-Safe Log Toolbar
        MvCard(
            tonalLevel = 1,
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (state.logAutoRefresh) ext.emerald else cs.onSurfaceVariant)
                    )
                    Text(
                        text = "${filtered.size} lines",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.refreshLogsNow() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = {
                        val txt = filtered.joinToString("\n") { it.raw }
                        vm.repo.writeClipboard(txt)
                        vm.toast(s[if (txt.isNotEmpty()) "toast_log_copied" else "toast_log_copy_fail"])
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { vm.clearXrayLogs() }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = cs.error, modifier = Modifier.size(19.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallToolChip(label = "A−", active = false, onClick = { vm.changeLogFontSize(-1) })
                SmallToolChip(label = "A+", active = false, onClick = { vm.changeLogFontSize(1) })
                SmallToolChip(label = "Wrap", icon = Icons.AutoMirrored.Rounded.WrapText, active = state.logWrap, onClick = { vm.toggleLogWrap() })
                SmallToolChip(label = "Tail", icon = Icons.Rounded.VerticalAlignBottom, active = state.logTail, onClick = { vm.toggleLogTail() })
                SmallToolChip(
                    label = if (state.logAutoRefresh) "${state.logIntervalMs / 1000}s ●" else s["log_autorefresh"],
                    active = state.logAutoRefresh,
                    onClick = { vm.setLogAutoRefresh(!state.logAutoRefresh) }
                )
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(2000, 5000, 10000, 30000).forEach { ms ->
                    SmallToolChip(
                        label = "${ms / 1000}s",
                        active = state.logIntervalMs == ms && state.logAutoRefresh,
                        onClick = {
                            if (!state.logAutoRefresh) vm.setLogAutoRefresh(true)
                            vm.setLogInterval(ms)
                        }
                    )
                }
                listOf(100, 200, 500, 1000).forEach { lim ->
                    SmallToolChip(
                        label = "$lim",
                        active = state.logTailLimit == lim,
                        onClick = { vm.setLogTailLimit(lim) }
                    )
                }
            }
        }

        // Wrapping level filter chips (all 5 levels always visible!)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val levels = listOf(
                "all" to s["log_filter_all"],
                "debug" to "Debug",
                "info" to "Info",
                "warning" to "Warn",
                "error" to "Error"
            )
            levels.forEach { (key, label) ->
                val selected = state.logFilter == key
                FilterChip(
                    selected = selected,
                    onClick = { vm.setLogFilter(key) },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cs.primary,
                        selectedLabelColor = cs.onPrimary,
                        containerColor = ext.surface1,
                        labelColor = cs.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ext.outlineVariant
                    )
                )
            }
        }

        // Log Viewport Card
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 110.dp),
            shape = RoundedCornerShape(18.dp),
            color = ext.surface1,
            border = BorderStroke(1.dp, ext.outlineVariant)
        ) {
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(s["log_empty"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            } else {
                val hScroll = rememberScrollState()
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!state.logWrap) Modifier.horizontalScroll(hScroll) else Modifier)
                ) {
                    items(filtered, key = { "${it.number}_${it.raw.hashCode()}" }) { line: LogLine ->
                        val lineColor = when (line.level) {
                            "error" -> ext.rose
                            "warning" -> ext.amber
                            "info" -> if (ext.isDark) Color(0xFFE2E8F0) else cs.onSurface
                            "debug" -> cs.onSurfaceVariant
                            else -> cs.onSurface
                        }
                        Text(
                            text = "${line.number}  ${line.raw}",
                            color = lineColor,
                            fontSize = state.logFontSizeSp.sp,
                            lineHeight = (state.logFontSizeSp + 4).sp,
                            fontFamily = FontFamily.Monospace,
                            softWrap = state.logWrap
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallToolChip(
    label: String,
    active: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val activeCol = if (ext.isDark) ext.primaryBright else cs.primary
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) cs.primary.copy(alpha = 0.18f) else ext.surface2,
        border = BorderStroke(1.dp, if (active) activeCol.copy(alpha = 0.5f) else ext.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) activeCol else cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) activeCol else cs.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector?,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    MvCard(
        modifier = modifier,
        tonalLevel = 1,
        cornerRadius = 16.dp,
        accentBorder = accent.copy(alpha = 0.22f),
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun TrafficSparkChart(
    downHistory: List<Double>,
    upHistory: List<Double>,
    downColor: Color,
    upColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        val peak = max(1024.0, max(downHistory.maxOrNull() ?: 0.0, upHistory.maxOrNull() ?: 0.0))

        fun drawSmoothSeries(vals: List<Double>, strokeCol: Color, fillAlpha: Float) {
            if (vals.size < 2) return
            val linePath = Path()
            val fillPath = Path()
            val step = w / (vals.size - 1).coerceAtLeast(1)
            val pts = vals.mapIndexed { idx, v ->
                val x = idx * step
                val y = h - ((v / peak).coerceIn(0.0, 1.0).toFloat() * (h - 14f)) - 6f
                Offset(x, y)
            }
            linePath.moveTo(pts[0].x, pts[0].y)
            fillPath.moveTo(pts[0].x, h)
            fillPath.lineTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val cur = pts[i]
                val midX = (prev.x + cur.x) / 2f
                linePath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                fillPath.cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
            fillPath.lineTo(pts.last().x, h)
            fillPath.close()
            drawPath(
                fillPath,
                Brush.verticalGradient(listOf(strokeCol.copy(alpha = fillAlpha), Color.Transparent))
            )
            drawPath(linePath, strokeCol, style = Stroke(width = 4.2f, cap = StrokeCap.Round))
        }

        drawSmoothSeries(downHistory, downColor, fillAlpha = 0.28f)
        drawSmoothSeries(upHistory, upColor, fillAlpha = 0.16f)
    }
}

@Composable
private fun TrafficHistorySection(
    summary: TrafficHistorySummary,
    onSelectPeriod: (TrafficHistoryPeriod) -> Unit,
    onClear: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    var selectedDateKey by remember(summary.period) { mutableStateOf<String?>(null) }
    val selectedDay = summary.days.firstOrNull { it.dateKey == selectedDateKey }

    val periods = listOf(
        TrafficHistoryPeriod.Today to s["traffic_hist_today"],
        TrafficHistoryPeriod.Week to s["traffic_hist_week"],
        TrafficHistoryPeriod.Month to s["traffic_hist_month"]
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 3-Segment Period Selector ("Hôm nay" | "Tuần này" | "Tháng này")
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ext.surface1,
            border = BorderStroke(1.dp, ext.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                periods.forEach { (period, label) ->
                    val selected = summary.period == period
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            cs.primary.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
                        } else {
                            Color.Transparent
                        },
                        border = if (selected) BorderStroke(1.dp, cs.primary.copy(alpha = 0.30f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPeriod(period) }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                if (ext.isDark) cs.onSurface else cs.primary
                            } else {
                                cs.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        // Card 1: Period Summary ("Lưu lượng trong kỳ")
        MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s["traffic_hist_period_title"],
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurfaceVariant
                )
                if (summary.totalBytes > 0L) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClear),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatBytes(summary.totalBytes),
                fontSize = 31.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(ext.surface3)
            ) {
                if (summary.totalBytes > 0L) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        when {
                            summary.totalDown > 0L && summary.totalUp > 0L -> {
                                val downRatio = (summary.totalDown.toFloat() / summary.totalBytes.toFloat()).coerceIn(0.04f, 0.96f)
                                Box(
                                    modifier = Modifier
                                        .weight(downRatio)
                                        .fillMaxHeight()
                                        .background(ext.cyan)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f - downRatio)
                                        .fillMaxHeight()
                                        .background(ext.violet)
                                )
                            }
                            summary.totalDown > 0L -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ext.cyan)
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(ext.violet)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ext.cyan))
                        Text(
                            text = s["traffic_legend_down"],
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formatBytes(summary.totalDown),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ext.violet))
                        Text(
                            text = s["traffic_legend_up"],
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formatBytes(summary.totalUp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Card 2: Daily Breakdown Bar Chart ("Lưu lượng theo ngày")
        MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = s["traffic_hist_daily_title"],
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = s.t(
                            "traffic_hist_peak",
                            "v" to formatBytes(summary.peakBytes),
                            "day" to summary.peakDayLabel.ifEmpty { "-" }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ext.cyanContainer,
                    border = BorderStroke(1.dp, ext.cyan.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = s.t("traffic_hist_days", "n" to summary.days.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ext.cyan,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            if (selectedDay != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outlineVariant)
                ) {
                    Text(
                        text = s.t(
                            "traffic_hist_day_detail",
                            "day" to selectedDay.dayLabel,
                            "down" to formatBytes(selectedDay.downBytes),
                            "up" to formatBytes(selectedDay.upBytes)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = cs.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            DailyTrafficBarChart(
                days = summary.days,
                selectedDateKey = selectedDateKey,
                barColor = ext.cyan,
                emptyColor = ext.surface3,
                onSelectDay = { day ->
                    selectedDateKey = if (selectedDateKey == day.dateKey) null else day.dateKey
                }
            )
        }
    }
}

@Composable
private fun DailyTrafficBarChart(
    days: List<TrafficDayPoint>,
    selectedDateKey: String?,
    barColor: Color,
    emptyColor: Color,
    onSelectDay: (TrafficDayPoint) -> Unit
) {
    if (days.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    val maxBytes = remember(days) { max(1L, days.maxOf { it.totalBytes }) }
    val chartHeight = 132.dp
    val denseMonth = days.size > 10

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            horizontalArrangement = if (days.size == 1) Arrangement.Center else Arrangement.spacedBy(if (denseMonth) 2.dp else 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { day ->
                val isSelected = selectedDateKey == day.dateKey
                val total = day.totalBytes
                val ratio = if (total <= 0L) 0f else (total.toFloat() / maxBytes.toFloat()).coerceIn(0.06f, 1f)
                val activeColor = when {
                    total <= 0L -> emptyColor
                    selectedDateKey == null || isSelected -> barColor
                    else -> barColor.copy(alpha = 0.45f)
                }
                val itemMod = if (days.size == 1) {
                    Modifier.width(56.dp).fillMaxHeight()
                } else {
                    Modifier.weight(1f).fillMaxHeight()
                }
                Box(
                    modifier = itemMod
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectDay(day) },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val barWidthMod = if (days.size == 1) Modifier.width(30.dp) else Modifier.fillMaxWidth(if (denseMonth) 0.78f else 0.56f)
                    val corner = if (denseMonth) 3.dp else 6.dp
                    val barHeight = if (total <= 0L) 4.dp else (chartHeight * ratio).coerceAtLeast(8.dp)
                    Box(
                        modifier = barWidthMod
                            .height(barHeight)
                            .clip(RoundedCornerShape(corner))
                            .background(activeColor)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (!denseMonth) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (days.size == 1) Arrangement.Center else Arrangement.spacedBy(8.dp)
            ) {
                days.forEach { day ->
                    val labelMod = if (days.size == 1) Modifier.width(56.dp) else Modifier.weight(1f)
                    Text(
                        text = day.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (day.isToday || selectedDateKey == day.dateKey) FontWeight.Bold else FontWeight.Normal,
                        color = if (selectedDateKey == day.dateKey) barColor else if (day.isToday) cs.onSurface else cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = labelMod
                    )
                }
            }
        } else {
            val totalDays = days.size
            val markerIndices = remember(totalDays) {
                val targets = mutableListOf(1, 5, 10, 15, 20)
                if (totalDays - 25 >= 4) targets.add(25)
                targets.add(totalDays)
                targets.map { (it - 1).coerceIn(0, totalDays - 1) }.distinct()
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val stepW = maxWidth / totalDays
                markerIndices.forEach { idx ->
                    val day = days[idx]
                    val labelW = 24.dp
                    val rawX = stepW * (idx + 0.5f) - labelW / 2f
                    val clampedX = rawX.coerceIn(0.dp, (maxWidth - labelW).coerceAtLeast(0.dp))
                    Text(
                        text = day.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (day.isToday) cs.onSurface else cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(x = clampedX)
                            .width(labelW)
                    )
                }
            }
        }
    }
}

@Composable
private fun LatencyBarChart(
    samples: List<Long?>,
    fastColor: Color,
    okColor: Color,
    slowColor: Color,
    errColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        for (i in 1..3) {
            val y = h * i / 4f
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
        }
        if (samples.isEmpty()) return@Canvas
        val maxMs = max(200L, samples.filterNotNull().maxOrNull() ?: 200L).toFloat()
        val count = samples.size.coerceAtLeast(12)
        val slotW = w / count
        val barW = (slotW * 0.62f).coerceIn(4f, 16f)
        val offsetIdx = (count - samples.size).coerceAtLeast(0)
        samples.forEachIndexed { idx, v ->
            val x = (offsetIdx + idx) * slotW + (slotW - barW) / 2f
            if (v == null) {
                drawLine(errColor, Offset(x, h - 18f), Offset(x + barW, h - 4f), strokeWidth = 3f)
                drawLine(errColor, Offset(x + barW, h - 18f), Offset(x, h - 4f), strokeWidth = 3f)
            } else {
                val barH = ((v / maxMs).coerceIn(0.06f, 1f)) * (h - 12f)
                val col = when {
                    v < 120 -> fastColor
                    v < 280 -> okColor
                    else -> slowColor
                }
                drawRoundRect(
                    color = col,
                    topLeft = Offset(x, h - barH),
                    size = androidx.compose.ui.geometry.Size(barW, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f, 5f)
                )
            }
        }
    }
}

fun formatBytes(b: Long): String {
    if (b <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = b.toDouble()
    var u = 0
    while (v >= 1024.0 && u < units.lastIndex) {
        v /= 1024.0
        u++
    }
    return if (u == 0) "$b B" else String.format(java.util.Locale.US, "%.2f %s", v, units[u])
}

fun formatRate(bps: Double): String {
    if (bps <= 0.0) return "0 B/s"
    val units = arrayOf("B/s", "KB/s", "MB/s", "GB/s")
    var v = bps
    var u = 0
    while (v >= 1024.0 && u < units.lastIndex) {
        v /= 1024.0
        u++
    }
    return String.format(java.util.Locale.US, if (u == 0) "%.0f %s" else "%.1f %s", v, units[u])
}
