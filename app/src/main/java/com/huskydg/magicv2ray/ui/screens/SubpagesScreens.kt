package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.huskydg.magicv2ray.HostEntry
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.RoutingRule
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// ------------------------------------------------------------------ 1. Proxy Info Subpage

@Composable
fun ProxyInfoSubpage(state: MainUiState, vm: MainViewModel) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val p = state.proxyInfo

    MvSubpageScaffold(
        title = s["pinfo_title"],
        onBack = { vm.closeSubpage() },
        actions = {
            IconButton(onClick = { vm.refreshProxyInfo() }) {
                if (p.isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(Icons.Rounded.Refresh, contentDescription = s["pinfo_refresh"])
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MvCard(tonalLevel = 1, accentBorder = cs.primary.copy(alpha = 0.35f)) {
                Text(s["pinfo_ip"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = p.ip,
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (p.isError) cs.error else cs.primary
                )
                if (p.stateMessage.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = p.stateMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (p.isError) cs.error else cs.onSurfaceVariant
                    )
                }
            }

            MvCard(tonalLevel = 1) {
                Text(s["pinfo_sec_conn"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                Spacer(Modifier.height(8.dp))
                InfoKvRow(s["pinfo_node"], p.node)
                InfoKvRow(s["pinfo_latency"], p.latencyText)
                InfoKvRow(s["pinfo_server"], p.serverText)
                InfoKvRow(s["pinfo_isp"], p.isp)
                InfoKvRow(s["pinfo_org"], p.org)
                InfoKvRow(s["pinfo_asn"], p.asn)
            }

            MvCard(tonalLevel = 1) {
                Text(s["pinfo_sec_loc"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                Spacer(Modifier.height(8.dp))
                InfoKvRow(s["pinfo_country"], p.country)
                InfoKvRow(s["pinfo_region"], p.region)
                InfoKvRow(s["pinfo_city"], p.city)
                InfoKvRow(s["pinfo_timezone"], p.timezone)
                InfoKvRow(s["pinfo_postal"], p.postal)
                InfoKvRow(s["pinfo_continent"], p.continent)
                InfoKvRow(s["pinfo_sec_coord"], "${p.lat}, ${p.lon}")
            }
        }
    }
}

@Composable
internal fun InfoKvRow(k: String, v: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            k,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            v.ifEmpty { "-" },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.62f)
        )
    }
}

// ------------------------------------------------------------------ 2. Routing & Geo Assets Subpage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutingSubpage(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?,
    onImportGeoFile: () -> Unit,
    onImportRulesFile: (onRead: (String) -> Unit) -> Unit,
    onExportRulesFile: (String) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    val rules = remember(state.settingsObj, state.settingsRev) {
        parseRoutingRules(state.settingsObj.optJSONArray("routingRules"))
    }
    var strategy by remember(state.settingsObj, state.settingsRev) {
        mutableStateOf(state.settingsObj.optString("domainStrategy", "AsIs"))
    }

    var editingRulePair by remember { mutableStateOf<Pair<Int, RoutingRule>?>(null) }
    var showImportRulesDialog by remember { mutableStateOf(false) }
    var showDownloadGeoDialog by remember { mutableStateOf(false) }
    var renamingGeo by remember { mutableStateOf<String?>(null) }

    MvSubpageScaffold(
        title = s["routing_title"],
        onBack = { vm.closeSubpage() },
        actions = {
            IconButton(onClick = { editingRulePair = -1 to RoutingRule() }) {
                Icon(Icons.Rounded.Add, contentDescription = s["modal_add_rule_title"])
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Domain Strategy & Preset actions
            item {
                MvCard(tonalLevel = 1) {
                    Text(s["lbl_domain_strategy"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("AsIs", "IPIfNonMatch", "IPOnDemand").forEach { ds ->
                            FilterChip(
                                selected = strategy == ds,
                                onClick = {
                                    strategy = ds
                                    vm.saveRoutingRules(activity, rules, ds)
                                },
                                label = { Text(ds) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                            )
                        }
                    }
                    val dsHintKey = when (strategy) {
                        "IPIfNonMatch" -> "hint_ds_ifnonmatch"
                        "IPOnDemand" -> "hint_ds_ondemand"
                        else -> "hint_ds_asis"
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(s[dsHintKey], style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))
                    Text(s["menu_reset_rules"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("auto", "global", "cn", "ru", "ir").forEach { p ->
                            OutlinedButton(
                                onClick = {
                                    vm.askConfirm(s["confirm_reset_rules"], isDestructive = true) { ch ->
                                        if (ch == "ok") vm.resetRoutingPreset(activity, p)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text(p.uppercase()) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showImportRulesDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(s["menu_import_presets"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        OutlinedButton(
                            onClick = {
                                val arr = state.settingsObj.optJSONArray("routingRules") ?: JSONArray()
                                onExportRulesFile(arr.toString(2))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(s["menu_export_presets"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }

            if (rules.isEmpty()) {
                item {
                    MvCard(tonalLevel = 1) {
                        Text(s["routing_empty"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                }
            }

            items(rules.size, key = { idx -> "${idx}_${rules[idx].remarks}_${rules[idx].outboundTag}" }) { idx ->
                val rule = rules[idx]
                MvCard(
                    tonalLevel = 1,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { editingRulePair = idx to rule }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { en ->
                                val next = rules.toMutableList()
                                next[idx] = rule.copy(enabled = en)
                                vm.saveRoutingRules(activity, next)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val displayRemark = remember(rule.remarks, s.lang) {
                                localizePresetRemark(rule.remarks, s.lang) ?: s["rule_untitled"]
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (rule.locked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = ext.amber, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = displayRemark,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val cond = listOfNotNull(
                                rule.domain.takeIf { it.isNotEmpty() }?.let { "domain:$it" },
                                rule.ip.takeIf { it.isNotEmpty() }?.let { "ip:$it" },
                                rule.port.takeIf { it.isNotEmpty() }?.let { "port:$it" },
                                rule.sourceIP.takeIf { it.isNotEmpty() }?.let { "srcIP:$it" },
                                rule.sourcePort.takeIf { it.isNotEmpty() }?.let { "srcPort:$it" },
                                rule.protocol.takeIf { it.isNotEmpty() }?.let { "proto:$it" },
                                rule.network.takeIf { it.isNotEmpty() }?.let { "net:$it" },
                                rule.process.takeIf { it.isNotEmpty() }?.let { "proc:${it.size}" }
                            ).joinToString(" · ").ifEmpty { s["rule_no_conditions"] }
                            Text(cond, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            val policyGroups = remember(state.settingsObj, state.settingsRev) {
                                vm.repo.parsePolicyGroups(state.settingsObj)
                            }
                            val (outLabel, tagColor) = when {
                                rule.outboundTag == "direct" -> s["opt_outbound_direct"] to ext.cyan
                                rule.outboundTag == "block" || rule.outboundTag == "drop" -> s["opt_outbound_${rule.outboundTag}"] to cs.error
                                rule.outboundTag == "node" -> {
                                    val nodeName = state.profiles[rule.subscriptionId]?.nodes?.firstOrNull { it.id == rule.nodeId }?.name
                                    val label = nodeName ?: s.t("opt_outbound_node_missing", "name" to rule.nodeId)
                                    label to ext.violet
                                }
                                rule.outboundTag.startsWith("group:") -> {
                                    val gid = rule.outboundTag.removePrefix("group:")
                                    val gname = policyGroups.firstOrNull { it.id == gid }?.name ?: gid
                                    gname to ext.emerald
                                }
                                else -> s["opt_outbound_proxy"] to cs.primary
                            }
                            MvStatusBadge(outLabel.uppercase(), tagColor.copy(alpha = 0.14f), tagColor)
                        }
                        if (!rule.locked) {
                            Column {
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val next = rules.toMutableList()
                                        val item = next.removeAt(idx)
                                        next.add(idx - 1, item)
                                        vm.saveRoutingRules(activity, next)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                IconButton(
                                    enabled = idx < rules.lastIndex,
                                    onClick = {
                                        val next = rules.toMutableList()
                                        val item = next.removeAt(idx)
                                        next.add(idx + 1, item)
                                        vm.saveRoutingRules(activity, next)
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            }
                            IconButton(onClick = {
                                vm.askConfirm(s["confirm_delete_rule"], isDestructive = true) { ch ->
                                    if (ch == "ok") {
                                        val next = rules.toMutableList().apply { removeAt(idx) }
                                        vm.saveRoutingRules(activity, next)
                                        vm.toast(s["toast_rule_deleted"])
                                    }
                                }
                            }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Geo Assets Section
            item {
                Spacer(Modifier.height(6.dp))
                MvSectionLabel(s["geo_title"])
                MvCard(tonalLevel = 1) {
                    Text(s["geo_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { showDownloadGeoDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(s["geo_menu_download"], maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(onClick = onImportGeoFile, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(s["geo_menu_import"], maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (state.geoAssets.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(s["geo_empty"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    } else {
                        Spacer(Modifier.height(10.dp))
                        state.geoAssets.forEach { asset ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asset.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    val tag = if (asset.bundled) s["geo_bundled"] else s["geo_custom"]
                                    Text("$tag · ${formatBytes(asset.sizeBytes)}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                if (!asset.bundled) {
                                    IconButton(onClick = { renamingGeo = asset.name }) {
                                        Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { vm.removeGeoAsset(activity, asset.name) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRulePair?.let { (idx, initialRule) ->
        RoutingRuleEditDialog(
            isNew = idx < 0,
            initial = initialRule,
            state = state,
            vm = vm,
            onDismiss = { editingRulePair = null },
            onSave = { savedRule ->
                val next = rules.toMutableList()
                if (idx in next.indices) next[idx] = savedRule else next.add(0, savedRule)
                vm.saveRoutingRules(activity, next)
                vm.toast(s["toast_rule_saved"])
                editingRulePair = null
            }
        )
    }

    if (showImportRulesDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportRulesDialog = false },
            containerColor = ext.surface2,
            title = { Text(s["modal_import_rules_title"]) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(s["import_rules_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text(s["lbl_rules_import_url"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            placeholder = { Text(s["import_rules_url_placeholder"]) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = urlInput.isNotBlank(),
                            onClick = { vm.fetchRoutingPresetUrl(urlInput) { jsonInput = it } },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text(s["btn_fetch"], maxLines = 1) }
                    }
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        placeholder = { Text(s["import_rules_placeholder"]) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { onImportRulesFile { jsonInput = it } }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(s["sio_btn_from_file"])
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val arr = runCatching { JSONArray(jsonInput.trim()) }.getOrNull()
                    if (arr == null) {
                        vm.toast(s["toast_rules_import_invalid"], ToastKind.Error)
                    } else {
                        val lockedRules = rules.filter { it.locked }
                        val imported = parseRoutingRules(arr)
                        vm.saveRoutingRules(activity, lockedRules + imported)
                        vm.toast(s.t("toast_rules_imported", "count" to imported.size))
                        showImportRulesDialog = false
                    }
                }) { Text(s["confirm_ok"]) }
            },
            dismissButton = { TextButton(onClick = { showImportRulesDialog = false }) { Text(s["confirm_cancel"]) } }
        )
    }

    if (showDownloadGeoDialog) {
        var url by remember { mutableStateOf("https://") }
        var fname by remember { mutableStateOf("custom.dat") }
        AlertDialog(
            onDismissRequest = { showDownloadGeoDialog = false },
            containerColor = ext.surface2,
            title = { Text(s["geo_menu_download"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s["geo_dl_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL (.dat)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = fname, onValueChange = { fname = it }, label = { Text("Filename") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.downloadGeoAsset(activity, url, fname)
                    showDownloadGeoDialog = false
                }) { Text(s["confirm_ok"]) }
            },
            dismissButton = { TextButton(onClick = { showDownloadGeoDialog = false }) { Text(s["confirm_cancel"]) } }
        )
    }

    renamingGeo?.let { oldName ->
        SimpleNameDialog(
            title = s["geo_btn_rename"],
            label = "Filename (.dat)",
            initial = oldName,
            onDismiss = { renamingGeo = null },
            onConfirm = { newName ->
                vm.renameGeoAsset(activity, oldName, newName)
                renamingGeo = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutingRuleEditDialog(
    isNew: Boolean,
    initial: RoutingRule,
    state: MainUiState,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onSave: (RoutingRule) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    var remarks by remember { mutableStateOf(initial.remarks) }
    var locked by remember { mutableStateOf(initial.locked) }
    var domain by remember { mutableStateOf(initial.domain) }
    var ip by remember { mutableStateOf(initial.ip) }
    var port by remember { mutableStateOf(initial.port) }
    var sourceIP by remember { mutableStateOf(initial.sourceIP) }
    var sourcePort by remember { mutableStateOf(initial.sourcePort) }
    var protocol by remember { mutableStateOf(initial.protocol) }
    var network by remember { mutableStateOf(initial.network) }
    var outboundTag by remember { mutableStateOf(initial.outboundTag) }
    var subscriptionId by remember { mutableStateOf(initial.subscriptionId) }
    var nodeId by remember { mutableStateOf(initial.nodeId) }
    var procText by remember { mutableStateOf(initial.process.joinToString(", ")) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showNodePicker by remember { mutableStateOf(false) }

    val policyGroups = remember(state.settingsObj, state.settingsRev) {
        vm.repo.parsePolicyGroups(state.settingsObj)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        containerColor = ext.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s[if (isNew) "modal_add_rule_title" else "modal_edit_rule_title"]) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { locked = !locked }.padding(vertical = 4.dp)
                ) {
                    Checkbox(checked = locked, onCheckedChange = { locked = it })
                    Text(s["lbl_rule_locked"], style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = domain, onValueChange = { domain = it }, label = { Text(s["lbl_domain"]) }, placeholder = { Text(s["rule_match_placeholder"]) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ip, onValueChange = { ip = it }, label = { Text(s["lbl_ip"]) }, placeholder = { Text(s["rule_match_placeholder"]) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sourceIP, onValueChange = { sourceIP = it }, label = { Text(s["lbl_source_ip"]) }, placeholder = { Text(s["rule_match_placeholder"]) }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sourcePort, onValueChange = { sourcePort = it }, label = { Text("Src Port") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = protocol, onValueChange = { protocol = it }, label = { Text(s["lbl_protocol"]) }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = network, onValueChange = { network = it }, label = { Text(s["lbl_network"]) }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = procText,
                    onValueChange = { procText = it },
                    label = { Text(s["lbl_process"]) },
                    placeholder = { Text(s["ph_rule_process"]) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            vm.ensureInstalledAppsLoaded()
                            showAppPicker = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(s["btn_process_pick"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = {
                            val list = procText.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                            if ("__unknown_apps__" in list) list.remove("__unknown_apps__") else list.add("__unknown_apps__")
                            procText = list.joinToString(", ")
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(s["btn_process_unknown"], maxLines = 1, fontFamily = FontFamily.Monospace) }
                }

                Text(s["lbl_outbound_tag"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("proxy" to s["opt_outbound_proxy"], "direct" to s["opt_outbound_direct"], "block" to s["opt_outbound_block"], "drop" to s["opt_outbound_drop"]).forEach { (tag, label) ->
                        FilterChip(
                            selected = outboundTag == tag,
                            onClick = {
                                outboundTag = tag
                                subscriptionId = ""
                                nodeId = ""
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                    policyGroups.forEach { pg ->
                        val gTag = "group:${pg.id}"
                        FilterChip(
                            selected = outboundTag == gTag,
                            onClick = {
                                outboundTag = gTag
                                subscriptionId = ""
                                nodeId = ""
                            },
                            label = { Text(pg.name, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ext.emerald, selectedLabelColor = Color.White)
                        )
                    }
                }
                if (state.profiles.values.any { it.nodes.any { n -> !n.isGroup } }) {
                    val curNodeName = if (outboundTag == "node") {
                        state.profiles[subscriptionId]?.nodes?.firstOrNull { it.id == nodeId }?.name
                            ?: s.t("opt_outbound_node_missing", "name" to nodeId)
                    } else null
                    OutlinedButton(
                        onClick = { showNodePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (curNodeName != null) "${s["ext_lbl_node"]}: $curNodeName" else s["ext_lbl_node"],
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val procs = procText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                onSave(
                    initial.copy(
                        remarks = remarks.trim(),
                        locked = locked,
                        domain = domain.trim(),
                        ip = ip.trim(),
                        port = port.trim(),
                        sourceIP = sourceIP.trim(),
                        sourcePort = sourcePort.trim(),
                        protocol = protocol.trim(),
                        network = network.trim(),
                        process = procs,
                        outboundTag = outboundTag,
                        subscriptionId = subscriptionId,
                        nodeId = nodeId
                    )
                )
            }) { Text(s["confirm_ok"]) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) } }
    )

    if (showAppPicker) {
        val currentProcs = remember(procText) {
            mutableStateListOf<String>().apply {
                addAll(procText.split(',').map { it.trim() }.filter { it.isNotEmpty() })
            }
        }
        val uniqueApps = remember(state.installedApps) {
            state.installedApps.distinctBy { it.packageName }
        }
        var appQuery by remember { mutableStateOf("") }
        var onlyPicked by remember { mutableStateOf(false) }
        val shownApps = remember(uniqueApps, appQuery, onlyPicked, currentProcs.size) {
            val q = appQuery.trim().lowercase(Locale.ROOT)
            uniqueApps.filter { app ->
                (!onlyPicked || app.packageName in currentProcs) &&
                    (q.isEmpty() || app.appLabel.lowercase(Locale.ROOT).contains(q) || app.packageName.lowercase(Locale.ROOT).contains(q))
            }
        }
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = { Text(s["modal_process_picker_title"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = appQuery,
                        onValueChange = { appQuery = it },
                        placeholder = { Text(s["ph_exclude_search"]) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !onlyPicked, onClick = { onlyPicked = false }, label = { Text(s["exclude_filter_all"]) })
                        FilterChip(selected = onlyPicked, onClick = { onlyPicked = true }, label = { Text(s["process_filter_picked"]) })
                    }
                    if (state.appsLoading) {
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(shownApps, key = { it.packageName }) { app ->
                                val picked = app.packageName in currentProcs
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (picked) currentProcs.remove(app.packageName) else currentProcs.add(app.packageName)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(checked = picked, onCheckedChange = { ch ->
                                        if (ch) {
                                            if (app.packageName !in currentProcs) currentProcs.add(app.packageName)
                                        } else currentProcs.remove(app.packageName)
                                    })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.appLabel, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    procText = currentProcs.distinct().joinToString(", ")
                    showAppPicker = false
                }) { Text(s["confirm_ok"]) }
            },
            dismissButton = { TextButton(onClick = { showAppPicker = false }) { Text(s["confirm_cancel"]) } }
        )
    }

    if (showNodePicker) {
        AlertDialog(
            onDismissRequest = { showNodePicker = false },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = { Text(s["ext_lbl_node"]) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.profiles.forEach { (catName, catGroup) ->
                        val candidates = catGroup.nodes.filter { !it.isGroup }
                        if (candidates.isNotEmpty()) {
                            Text(catName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.primary)
                            candidates.forEach { n ->
                                val selected = outboundTag == "node" && subscriptionId == catName && nodeId == n.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) cs.primary.copy(alpha = 0.14f) else ext.surface1,
                                    border = BorderStroke(1.dp, if (selected) cs.primary else ext.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                        outboundTag = "node"
                                        subscriptionId = catName
                                        nodeId = n.id
                                        showNodePicker = false
                                    }
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(n.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        MvStatusBadge(n.protocol.uppercase(), cs.primary.copy(alpha = 0.12f), cs.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNodePicker = false }) { Text(s["confirm_cancel"]) } }
        )
    }
}

private fun localizePresetRemark(remark: String, lang: String): String? {
    val clean = remark.trim()
    if (clean.isEmpty()) return null
    if (lang == "zh" || lang == "zh-tw") return clean
    return when (clean) {
        "代理Google" -> if (lang == "vi") "Proxy Google" else "Proxy Google"
        "绕过局域网IP" -> if (lang == "vi") "Bỏ qua IP mạng nội bộ (LAN)" else "Bypass LAN IP"
        "绕过局域网域名" -> if (lang == "vi") "Bỏ qua tên miền nội bộ" else "Bypass LAN Domains"
        "阻断udp443" -> if (lang == "vi") "Chặn QUIC (UDP 443)" else "Block QUIC (UDP 443)"
        "绕过中国IP" -> if (lang == "vi") "Bỏ qua IP Trung Quốc" else "Bypass CN IP"
        "绕过中国域名" -> if (lang == "vi") "Bỏ qua tên miền Trung Quốc" else "Bypass CN Domains"
        else -> clean
    }
}

private fun parseRoutingRules(arr: JSONArray?): List<RoutingRule> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val pArr = o.optJSONArray("process")
        val procs = if (pArr != null) (0 until pArr.length()).map { pArr.optString(it) }.filter { it.isNotEmpty() } else emptyList()
        RoutingRule(
            remarks = o.optString("remarks"),
            locked = o.optBoolean("locked", false),
            domain = o.optString("domain"),
            ip = o.optString("ip"),
            port = o.optString("port"),
            sourceIP = o.optString("sourceIP"),
            sourcePort = o.optString("sourcePort"),
            protocol = o.optString("protocol"),
            network = o.optString("network"),
            process = procs,
            outboundTag = o.optString("outboundTag", "direct"),
            subscriptionId = o.optString("subscriptionId"),
            nodeId = o.optString("nodeId"),
            ext = o.optBoolean("ext", false),
            enabled = o.optBoolean("enabled", true)
        )
    }
}

// ------------------------------------------------------------------ 3. Exclude Apps Subpage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExcludeAppsSubpage(state: MainUiState, vm: MainViewModel, activity: Activity?) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    var enabled by remember(state.settingsObj, state.settingsRev) {
        mutableStateOf(state.settingsObj.optBoolean("excludeApps", false))
    }
    var autoApply by remember(state.settingsObj, state.settingsRev) {
        mutableStateOf(state.settingsObj.optBoolean("excludeAutoApply", false))
    }
    var filter by remember { mutableStateOf("user") }
    var userFilter by remember { mutableIntStateOf(-1) } // -1 = all users, 0 = owner, >0 = work/dual profile
    var search by remember { mutableStateOf("") }
    var userEdited by remember { mutableStateOf(false) }
    val excludedSet = remember(state.excludeList) {
        mutableStateListOf<String>().apply { addAll(state.excludeList) }
    }

    LaunchedEffect(autoApply, enabled, excludedSet.toSet(), userEdited) {
        if (autoApply && userEdited) {
            delay(650)
            userEdited = false
            vm.saveExcludeApps(activity, enabled, excludedSet.toSet())
        }
    }

    val secondaryUsers = remember(state.installedApps) {
        state.installedApps.filter { it.userId != 0 }
            .distinctBy { it.userId }
            .sortedBy { it.userId }
    }

    val filtered = remember(state.installedApps, filter, userFilter, search, excludedSet.size) {
        val q = search.trim().lowercase(Locale.ROOT)
        state.installedApps.filter { app ->
            val passFilter = when (filter) {
                "user" -> !app.isSystem
                "system" -> app.isSystem
                "excluded" -> app.key in excludedSet
                else -> true
            }
            val passUser = userFilter < 0 || app.userId == userFilter
            val passQuery = q.isEmpty() || app.appLabel.lowercase(Locale.ROOT).contains(q) || app.packageName.lowercase(Locale.ROOT).contains(q)
            passFilter && passUser && passQuery
        }
    }

    MvSubpageScaffold(
        title = s["exclude_title"],
        onBack = { vm.closeSubpage() },
        actions = {
            Button(
                onClick = {
                    userEdited = false
                    vm.saveExcludeApps(activity, enabled, excludedSet.toSet())
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(s["confirm_ok"], maxLines = 1)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MvWarningBanner(text = s["exclude_notice"])

            MvCard(tonalLevel = 1, contentPadding = PaddingValues(0.dp)) {
                MvSettingSwitchRow(
                    title = s["lbl_exclude_enabled"],
                    subtitle = s["desc_exclude_enabled"],
                    checked = enabled,
                    icon = Icons.Rounded.Shield,
                    onCheckedChange = {
                        enabled = it
                        userEdited = true
                    }
                )
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                MvSettingSwitchRow(
                    title = s["lbl_exclude_autoapply"],
                    subtitle = s["desc_exclude_autoapply"],
                    checked = autoApply,
                    onCheckedChange = {
                        autoApply = it
                        vm.saveExcludeAutoApply(it)
                    }
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s["ph_exclude_search"]) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Clear, contentDescription = null) }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("user" to s["exclude_filter_user"], "system" to s["exclude_filter_system"], "all" to s["exclude_filter_all"], "excluded" to s["exclude_filter_excluded"]).forEach { (k, lbl) ->
                    FilterChip(
                        selected = filter == k,
                        onClick = { filter = k },
                        label = { Text(lbl, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                    )
                }
            }

            if (secondaryUsers.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = userFilter == -1,
                        onClick = { userFilter = -1 },
                        label = { Text(s["exclude_users_all"], maxLines = 1) }
                    )
                    FilterChip(
                        selected = userFilter == 0,
                        onClick = { userFilter = 0 },
                        label = { Text(s["exclude_users_owner"], maxLines = 1) }
                    )
                    secondaryUsers.forEach { u ->
                        val uLabel = u.userName.ifEmpty { "User" } + " (${u.userId})"
                        FilterChip(
                            selected = userFilter == u.userId,
                            onClick = { userFilter = u.userId },
                            label = { Text(uLabel, maxLines = 1) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MvStatusBadge(
                    text = s.t("exclude_count", "count" to excludedSet.size),
                    containerColor = cs.primary.copy(alpha = 0.14f),
                    contentColor = cs.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        enabled = filtered.isNotEmpty(),
                        onClick = {
                            filtered.forEach { a -> if (a.key !in excludedSet) excludedSet.add(a.key) }
                            userEdited = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text(s["exclude_select_visible"], style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                    OutlinedButton(
                        enabled = filtered.isNotEmpty(),
                        onClick = {
                            val visibleKeys = filtered.map { it.key }.toSet()
                            excludedSet.removeAll(visibleKeys)
                            userEdited = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text(s["exclude_clear_visible"], style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                }
            }

            if (state.appsLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.key }) { app ->
                        val isExcluded = app.key in excludedSet
                        val iconBmp by produceState<Bitmap?>(initialValue = null, app.packageName) {
                            value = withContext(Dispatchers.IO) {
                                vm.repo.getAppIcon(app.packageName)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.surface1,
                            border = BorderStroke(1.dp, if (isExcluded) cs.primary.copy(alpha = 0.5f) else ext.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (isExcluded) excludedSet.remove(app.key) else excludedSet.add(app.key)
                                    userEdited = true
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (iconBmp != null) {
                                    Image(bitmap = iconBmp!!.asImageBitmap(), contentDescription = null, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
                                } else {
                                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(34.dp), tint = cs.primary)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(app.appLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                        if (app.userId != 0) {
                                            MvStatusBadge("u${app.userId}", ext.violetContainer, ext.violet)
                                        }
                                    }
                                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Checkbox(checked = isExcluded, onCheckedChange = { ch ->
                                    if (ch) {
                                        if (app.key !in excludedSet) excludedSet.add(app.key)
                                    } else excludedSet.remove(app.key)
                                    userEdited = true
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 4. Custom Hosts Subpage

@Composable
fun CustomHostsSubpage(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?,
    onImportHostsFile: (onRead: (String) -> Unit) -> Unit,
    onExportHostsFile: (String) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    var search by remember { mutableStateOf("") }
    var editingHost by remember { mutableStateOf<HostEntry?>(null) }

    val filtered = remember(state.hostsEntries, search) {
        val q = search.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) state.hostsEntries
        else state.hostsEntries.filter { h ->
            h.domain.lowercase(Locale.ROOT).contains(q) || h.ips.any { it.contains(q) }
        }
    }

    MvSubpageScaffold(
        title = s["hosts_title"],
        onBack = { vm.closeSubpage() },
        actions = {
            IconButton(onClick = { vm.reloadHostsFromDisk() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = s["btn_reload_hosts"])
            }
            IconButton(onClick = { editingHost = HostEntry("", emptyList()) }) {
                Icon(Icons.Rounded.Add, contentDescription = s["modal_add_host_title"])
            }
        }
    ) {
        val localDnsOn = state.settingsObj.optBoolean("localDns", false)
        val hijackOn = if (state.settingsObj.has("hijackDns")) state.settingsObj.optBoolean("hijackDns", true) else true

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!localDnsOn || !hijackOn) {
                MvWarningBanner(text = s["hosts_need_hijack"])
            }
            Text(s["hosts_panel_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onImportHostsFile { vm.importHostsText(activity, it) } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(s["btn_hosts_import"], style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { vm.importHostsText(activity, vm.repo.readClipboard()) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(s["btn_hosts_paste"], style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { onExportHostsFile(state.hostsText) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(s["btn_hosts_export"], style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (state.hostsEntries.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        vm.askConfirm(s.t("confirm_clear_hosts", "count" to state.hostsEntries.size), isDestructive = true) { ch ->
                            if (ch == "ok") {
                                vm.saveHostsEntries(activity, emptyList())
                                vm.toast(s["toast_hosts_cleared"])
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                    border = BorderStroke(1.dp, cs.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s["btn_hosts_clear"], maxLines = 1)
                }
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s["ph_hosts_search"]) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(s["hosts_empty"], color = cs.onSurfaceVariant)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.domain }) { entry ->
                        MvCard(
                            tonalLevel = 1,
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(12.dp),
                            onClick = { editingHost = entry }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.domain, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(entry.ips.joinToString(", "), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = cs.primary)
                                }
                                IconButton(onClick = {
                                    vm.askConfirm(s["confirm_delete_host"], isDestructive = true) { ch ->
                                        if (ch == "ok") {
                                            vm.saveHostsEntries(activity, state.hostsEntries.filterNot { it.domain == entry.domain })
                                        }
                                    }
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingHost?.let { initial ->
        var dom by remember { mutableStateOf(initial.domain) }
        var ips by remember { mutableStateOf(initial.ips.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { editingHost = null },
            containerColor = ext.surface2,
            title = { Text(s[if (initial.domain.isEmpty()) "modal_add_host_title" else "modal_edit_host_title"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = dom, onValueChange = { dom = it }, label = { Text(s["ph_host_domain"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ips, onValueChange = { ips = it }, label = { Text(s["lbl_host_ips"]) }, placeholder = { Text(s["ph_host_ips"]) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val dClean = dom.trim()
                    val ipList = ips.split(Regex("[,\\s]+")).map { it.trim() }.filter { it.isNotEmpty() }
                    if (dClean.isEmpty() || ipList.isEmpty()) {
                        vm.toast(s["toast_host_needs_fields"], ToastKind.Error)
                    } else {
                        val next = state.hostsEntries.filterNot { it.domain == initial.domain || it.domain == dClean } + HostEntry(dClean, ipList)
                        vm.saveHostsEntries(activity, next)
                        editingHost = null
                    }
                }) { Text(s["confirm_ok"]) }
            },
            dismissButton = { TextButton(onClick = { editingHost = null }) { Text(s["confirm_cancel"]) } }
        )
    }
}

// ------------------------------------------------------------------ 8. About Subpage

@Composable
fun AboutSubpage(state: MainUiState, vm: MainViewModel) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val ctx = LocalContext.current

    fun openUrl(url: String) {
        if (url.isNotEmpty()) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    MvSubpageScaffold(title = s["tab_about"], onBack = { vm.closeSubpage() }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MvCard(tonalLevel = 1, cornerRadius = 22.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(cs.primary, ext.primaryDeep))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column {
                        val pkgVer = remember {
                            runCatching {
                                val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                                val ver = pi.versionName.orEmpty()
                                val prefixed = if (ver.startsWith("v", ignoreCase = true)) ver else "v$ver"
                                "$prefixed (${pi.longVersionCode})"
                            }.getOrDefault(state.updateStatus.currentName)
                        }
                        Text("Magic V2Ray", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(pkgVer, style = MaterialTheme.typography.bodySmall, color = cs.primary, fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(s["about_tagline"], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(s["about_intro"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }

            // Links
            MvCard(tonalLevel = 1, contentPadding = PaddingValues(vertical = 4.dp)) {
                val links = listOf(
                    s["about_link_github"] to "https://github.com/vincentng295/Magic_V2Ray",
                    s["about_link_releases"] to "https://github.com/vincentng295/Magic_V2Ray/releases/latest",
                    s["about_link_issues"] to "https://github.com/vincentng295/Magic_V2Ray/issues",
                    s["about_link_website"] to "https://magicv2ray.duckdns.org/"
                )
                links.forEachIndexed { idx, (label, url) ->
                    if (idx > 0) HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    MvSettingActionRow(
                        title = label,
                        trailing = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp)) },
                        onClick = { openUrl(url) }
                    )
                }
            }

            // Donate
            MvCard(tonalLevel = 1) {
                Text(s["about_donate_title"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                Spacer(Modifier.height(4.dp))
                Text(s["about_donate_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = ext.surface2) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s["about_donate_bank"], style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text("BIDV · 6110710542", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text("NGUYEN HOANG THE VI", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = {
                            vm.repo.writeClipboard("6110710542")
                            vm.toast(s["about_donate_copied"])
                        }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.size(4.dp))
                            Text(s["about_donate_copy"])
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openUrl("https://paypal.me/huskydg") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s["about_donate_paypal"])
                }
            }

            // Donors
            MvCard(tonalLevel = 1) {
                Text(s["about_donors_title"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.primary)
                Spacer(Modifier.height(8.dp))
                when {
                    state.aboutDonorsLoading -> CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    state.aboutDonorsFailed -> Text(s["about_donors_failed"], style = MaterialTheme.typography.bodySmall, color = cs.error)
                    state.aboutDonors.isEmpty() -> Text(s["about_donors_empty"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    else -> state.aboutDonors.forEach { (name, amt, link) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (link.isNotEmpty()) Modifier.clickable { openUrl(link) } else Modifier)
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(amt, style = MaterialTheme.typography.bodySmall, color = cs.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Text(
                text = s["about_license"],
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
