package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.huskydg.magicv2ray.CategoryGroup
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.NodeItem
import com.huskydg.magicv2ray.PolicyGroup
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ServersScreen(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?,
    onOpenAddSheet: () -> Unit,
    onOpenImportDialog: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    var menuCategory by remember { mutableStateOf<String?>(null) }
    var menuNode by remember { mutableStateOf<Pair<String, NodeItem>?>(null) }

    var editingSubCategory by remember { mutableStateOf<CategoryGroup?>(null) }
    var movingNodeTarget by remember { mutableStateOf<Pair<String, NodeItem>?>(null) }
    var editingChainNode by remember { mutableStateOf<Pair<String, NodeItem>?>(null) }
    var editingPolicyGroup by remember { mutableStateOf<PolicyGroup?>(null) }

    val proMode = state.settingsObj.optBoolean("proMode", false)
    val q = state.searchQuery.trim().lowercase(Locale.ROOT)
    val catEntries = remember(state.profiles) { state.profiles.entries.toList() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Header + Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ext.surface0)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s["categories_title"],
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onOpenAddSheet,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(s["btn_add"], fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.setSearchQuery(it) },
                placeholder = { Text(s["ph_nodes_search"], maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = cs.onSurfaceVariant) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { vm.setSearchQuery("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
        HorizontalDivider(color = ext.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (proMode) {
                item(key = "__pro_editor__") {
                    ProModeEditorCard(state = state, vm = vm, activity = activity)
                }
            }

            // Built-in Direct Routing card
            item(key = "__builtin_direct__") {
                val isDirectActive = state.activeConfig == null && !proMode
                MvCard(
                    tonalLevel = if (isDirectActive) 2 else 1,
                    cornerRadius = 18.dp,
                    accentBorder = if (isDirectActive) cs.primary else ext.outlineVariant,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = { vm.selectDirectNode(activity) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(cs.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Route, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s["builtin_direct_name"],
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = s["builtin_direct_meta"],
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isDirectActive) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(cs.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            if (catEntries.isEmpty() && !proMode) {
                item(key = "__empty_nodes__") {
                    MvCard(tonalLevel = 1, cornerRadius = 20.dp, onClick = onOpenImportDialog) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = cs.primary, modifier = Modifier.size(34.dp))
                            Text(
                                text = s["home_empty_desc"],
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Button(onClick = onOpenAddSheet, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(s["btn_add"])
                            }
                        }
                    }
                }
            }

            items(catEntries, key = { it.key }) { (catName, catGroup) ->
                val filteredNodes = remember(catGroup.nodes, q) {
                    if (q.isEmpty()) catGroup.nodes
                    else catGroup.nodes.filter { n ->
                        n.name.lowercase(Locale.ROOT).contains(q) ||
                            n.protocol.lowercase(Locale.ROOT).contains(q) ||
                            n.address.lowercase(Locale.ROOT).contains(q)
                    }
                }
                if (q.isNotEmpty() && filteredNodes.isEmpty() && !catName.lowercase(Locale.ROOT).contains(q)) {
                    return@items
                }

                val expanded = (catName in state.expandedCategories) || q.isNotEmpty()
                val isFetching = catName in state.fetchingCategories
                CategoryCard(
                    cat = catGroup,
                    nodes = filteredNodes,
                    expanded = expanded,
                    isFetching = isFetching,
                    activeConfig = state.activeConfig,
                    pings = state.pings,
                    onToggleExpand = { vm.toggleCategoryExpanded(catName) },
                    onOpenCategoryMenu = { menuCategory = catName },
                    onSelectNode = { node -> vm.selectNode(activity, catName, node.id) },
                    onMoveNode = { node, delta -> vm.moveNodeOrder(catName, node.id, delta) },
                    onOpenNodeMenu = { node -> menuNode = catName to node }
                )
            }
        }
    }

    // Category 3-dot ModalBottomSheet (NEVER clips behind nav bar!)
    menuCategory?.let { catName ->
        val cat = state.profiles[catName]
        if (cat != null) {
            CategoryActionsSheet(
                cat = cat,
                onDismiss = { menuCategory = null },
                onReload = { menuCategory = null; vm.reloadSubscription(catName) },
                onTcpingAll = { menuCategory = null; vm.runCategoryProbe(catName, "tcp") },
                onHttpAll = { menuCategory = null; vm.runCategoryProbe(catName, "http") },
                onIpAll = { menuCategory = null; vm.runCategoryProbe(catName, "ip") },
                onFlagsAll = { menuCategory = null; vm.launchCategoryFlagLookup(catName, onlyMissing = false) },
                onDeduplicate = { menuCategory = null; vm.deduplicateCategory(catName) },
                onOpenProvider = { menuCategory = null; vm.openProviderWebsite(activity, catName) },
                onPinProvider = { menuCategory = null; vm.pinProviderShortcut(activity, catName) },
                onEditSub = { menuCategory = null; editingSubCategory = cat },
                onDelete = { menuCategory = null; vm.deleteCategory(catName) }
            )
        }
    }

    // Node 3-dot ModalBottomSheet (scrollable + safe bottom padding, NEVER clips!)
    menuNode?.let { (catName, node) ->
        NodeActionsSheet(
            catName = catName,
            node = node,
            onDismiss = { menuNode = null },
            onEdit = {
                menuNode = null
                when {
                    node.isChain -> editingChainNode = catName to node
                    node.isGroup -> {
                        val groups = vm.repo.parsePolicyGroups(state.settingsObj)
                        editingPolicyGroup = groups.find { it.id == node.id } ?: PolicyGroup(id = node.id, name = node.name)
                    }
                    else -> vm.openNodeEditor(catName, node.id)
                }
            },
            onMoveCategory = { menuNode = null; movingNodeTarget = catName to node },
            onMoveUp = { menuNode = null; vm.moveNodeOrder(catName, node.id, -1) },
            onMoveDown = { menuNode = null; vm.moveNodeOrder(catName, node.id, 1) },
            onCopyUri = { menuNode = null; vm.copyNodeUri(catName, node.id) },
            onCopyConfig = { menuNode = null; vm.copyNodeFullConfig(catName, node.id) },
            onTcping = { menuNode = null; vm.runSingleNodeProbe(catName, node.id, "tcp") },
            onHttpDelay = { menuNode = null; vm.runSingleNodeProbe(catName, node.id, "http") },
            onCheckIp = { menuNode = null; vm.runSingleNodeProbe(catName, node.id, "ip") },
            onGetFlag = { menuNode = null; vm.runSingleNodeProbe(catName, node.id, "flag") },
            onDelete = { menuNode = null; vm.deleteNode(catName, node.id) }
        )
    }

    editingSubCategory?.let { cat ->
        EditSubscriptionDialog(
            cat = cat,
            onDismiss = { editingSubCategory = null },
            onSave = { name, url, ua, dedup, insecure, autoUp ->
                vm.editSubscriptionCategory(cat.name, name, url, ua, dedup, insecure, autoUp)
                editingSubCategory = null
            }
        )
    }

    movingNodeTarget?.let { (fromCat, node) ->
        MoveNodeDialog(
            fromCategory = fromCat,
            categories = state.profiles.keys.toList(),
            onDismiss = { movingNodeTarget = null },
            onMove = { targetCat, newName ->
                vm.moveNodeToCategory(fromCat, node.id, targetCat, newName)
                movingNodeTarget = null
            }
        )
    }

    editingChainNode?.let { (catName, node) ->
        ProxyChainDialog(
            profiles = state.profiles,
            editingCategory = catName,
            editingNode = node,
            vm = vm,
            onDismiss = { editingChainNode = null },
            onSave = { name, hops ->
                vm.saveProxyChain(catName, node.id, name, hops)
                editingChainNode = null
            }
        )
    }

    editingPolicyGroup?.let { grp ->
        PolicyGroupDialog(
            profiles = state.profiles,
            editingGroup = grp,
            onDismiss = { editingPolicyGroup = null },
            onSave = { name, type, mode, cat, containerCat, regex, members ->
                vm.savePolicyGroup(grp.id, name, type, mode, cat, containerCat, regex, members)
                editingPolicyGroup = null
            }
        )
    }
}

@Composable
private fun CategoryCard(
    cat: CategoryGroup,
    nodes: List<NodeItem>,
    expanded: Boolean,
    isFetching: Boolean,
    activeConfig: String?,
    pings: Map<String, com.huskydg.magicv2ray.PingResult>,
    onToggleExpand: () -> Unit,
    onOpenCategoryMenu: () -> Unit,
    onSelectNode: (NodeItem) -> Unit,
    onMoveNode: (NodeItem, Int) -> Unit,
    onOpenNodeMenu: (NodeItem) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    MvCard(
        tonalLevel = 1,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        // Category Header (zero ugly grey drag squares!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = cat.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.primary.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = nodes.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    if (isFetching) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    }
                }
                if (cat.usage != null) {
                    val u = cat.usage
                    val used = u.up + u.down
                    val quota = if (u.total > 0) "${formatBytes(used)} / ${formatBytes(u.total)}" else formatBytes(used)
                    val expStr = if (u.expire > 0) {
                        val ms = u.expire * 1000L
                        val dStr = DateFormat.getDateInstance(DateFormat.SHORT).format(Date(ms))
                        if (ms < System.currentTimeMillis()) s.t("sub_expired_at", "date" to dStr)
                        else s.t("sub_valid_until", "date" to dStr)
                    } else ""
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (expStr.isNotEmpty()) "$quota · $expStr" else quota,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (u.total > 0) {
                        Spacer(Modifier.height(4.dp))
                        val pct = (used.toFloat() / u.total.toFloat()).coerceIn(0f, 1f)
                        val barColor = when {
                            pct > 0.88f -> ext.rose
                            pct > 0.70f -> ext.amber
                            else -> ext.emerald
                        }
                        LinearProgressIndicator(
                            progress = { pct },
                            color = barColor,
                            trackColor = ext.surface3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                        )
                    }
                }
            }
            IconButton(onClick = onOpenCategoryMenu, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = ext.outlineVariant)
                if (nodes.isEmpty()) {
                    Text(
                        text = if (isFetching) s["sub_fetching_row"] else s["no_configs"],
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                    )
                } else {
                    nodes.forEachIndexed { idx, node ->
                        val key = "${cat.name}:${node.id}"
                        val isActive = activeConfig == key
                        NodeRowCard(
                            node = node,
                            isActive = isActive,
                            ping = pings[key],
                            canMoveUp = idx > 0,
                            canMoveDown = idx < nodes.lastIndex,
                            onSelect = { onSelectNode(node) },
                            onMoveUp = { onMoveNode(node, -1) },
                            onMoveDown = { onMoveNode(node, 1) },
                            onOpenMenu = { onOpenNodeMenu(node) }
                        )
                    }
                }
            }
        }
    }
}

private fun protocolAccentColor(
    node: NodeItem,
    cs: androidx.compose.material3.ColorScheme,
    ext: com.huskydg.magicv2ray.ui.theme.MvExtendedColors
): Color = when {
    node.isChain -> Color(0xFF14B8A6)
    node.isGroup -> ext.amber
    node.protocol == "vless" -> if (ext.isDark) ext.primaryBright else cs.primary
    node.protocol == "vmess" -> ext.violet
    node.protocol == "trojan" -> ext.rose
    node.protocol == "shadowsocks" -> ext.amber
    node.protocol == "wireguard" -> ext.emerald
    node.protocol == "hysteria2" -> Color(0xFFA855F7)
    node.protocol == "masque" -> ext.cyan
    else -> cs.secondary
}

@Composable
private fun NodeRowCard(
    node: NodeItem,
    isActive: Boolean,
    ping: com.huskydg.magicv2ray.PingResult?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val protoCode = when {
        node.isChain -> "CHN"
        node.isGroup -> "GRP"
        else -> node.protocol.uppercase(Locale.ROOT).take(4)
    }
    val accentCol = protocolAccentColor(node, cs, ext)
    val cardBg = if (isActive) {
        androidx.compose.ui.graphics.Brush.horizontalGradient(
            listOf(cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f), ext.surface2)
        )
    } else {
        androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(ext.surface2, ext.surface2))
    }

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) (if (ext.isDark) ext.primaryBright else cs.primary) else ext.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(cardBg)
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlagOrCodeBadge(iso = node.loc, code = protoCode, accentColor = accentCol)

            Column(modifier = Modifier.weight(1f)) {
                val rawName = node.name.ifEmpty { node.address }
                val cleanName = if (node.loc.isNotEmpty()) stripLeadingFlagEmoji(rawName) else rawName
                Text(
                    text = cleanName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) (if (ext.isDark) ext.primaryBright else cs.primary) else cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val meta = when {
                    node.isChain -> "CHAIN · ${node.port} hops"
                    node.isGroup -> "${node.address} · ${node.port}"
                    else -> "${node.protocol.uppercase(Locale.ROOT)} · ${node.address}:${node.port}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (ping != null) {
                val msNum = ping.text.removeSuffix("ms").trim().toIntOrNull()
                val (bg, fg) = when {
                    ping.isMuted -> ext.surface3 to cs.onSurfaceVariant
                    !ping.isSuccess -> cs.errorContainer to cs.error
                    msNum != null && msNum >= 350 -> ext.warningContainer to ext.warning
                    else -> Color(0xFF10B981).copy(alpha = 0.16f) to Color(0xFF10B981)
                }
                MvStatusBadge(text = ping.text, containerColor = bg, contentColor = fg)
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(cs.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(14.dp))
                }
            }

            IconButton(onClick = onOpenMenu, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProModeEditorCard(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    var draft by remember(state.customConfigText) { mutableStateOf(state.customConfigText) }

    MvCard(tonalLevel = 1, accentBorder = cs.primary.copy(alpha = 0.45f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Code, contentDescription = null, tint = cs.primary)
                Text(s["pro_title"], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Switch(checked = true, onCheckedChange = { if (!it) vm.setProMode(activity, false) })
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            placeholder = { Text(s["pro_placeholder"]) },
            minLines = 7,
            maxLines = 14,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.applyProConfig(activity, draft) }, shape = RoundedCornerShape(12.dp)) {
                Text(s["btn_pro_apply"])
            }
            OutlinedButton(onClick = {
                vm.validateProConfigNow(draft) { ok, msg ->
                    vm.toast(msg, if (ok) ToastKind.Success else ToastKind.Error)
                }
            }, shape = RoundedCornerShape(12.dp)) {
                Text(s["btn_pro_validate"])
            }
            OutlinedButton(onClick = {
                val formatted = runCatching { JSONObject(draft).toString(2) }.getOrNull()
                if (formatted != null) {
                    draft = formatted
                    vm.toast(s["toast_pro_formatted"])
                } else {
                    vm.toast(s["pro_err_json"].replace("{reason}", "Invalid JSON"), ToastKind.Error)
                }
            }, shape = RoundedCornerShape(12.dp)) {
                Text(s["btn_pro_format"])
            }
            OutlinedButton(onClick = {
                vm.askConfirm(s["confirm_pro_template"]) { ch ->
                    if (ch == "ok") vm.loadProTemplate()
                }
            }, shape = RoundedCornerShape(12.dp)) {
                Text(s["btn_pro_template"])
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryActionsSheet(
    cat: CategoryGroup,
    onDismiss: () -> Unit,
    onReload: () -> Unit,
    onTcpingAll: () -> Unit,
    onHttpAll: () -> Unit,
    onIpAll: () -> Unit,
    onFlagsAll: () -> Unit,
    onDeduplicate: () -> Unit,
    onOpenProvider: () -> Unit,
    onPinProvider: () -> Unit,
    onEditSub: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface2,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = cat.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))

            if (!cat.url.isNullOrEmpty()) {
                SheetActionRow(Icons.Rounded.Refresh, s["menu_reload"], onClick = onReload)
            }
            SheetActionRow(Icons.Rounded.NetworkCheck, s["menu_tcping"], onClick = onTcpingAll)
            SheetActionRow(Icons.Rounded.Speed, s["menu_check_http"], onClick = onHttpAll)
            SheetActionRow(Icons.Rounded.Public, s["menu_check_ip"], onClick = onIpAll)
            SheetActionRow(Icons.Rounded.Flag, s["menu_get_flag"], onClick = onFlagsAll)
            SheetActionRow(Icons.Rounded.CleaningServices, s["menu_deduplicate"], onClick = onDeduplicate)
            if (cat.website.isNotEmpty()) {
                SheetActionRow(Icons.Rounded.Language, s["menu_open_provider"], onClick = onOpenProvider)
                SheetActionRow(Icons.Rounded.PushPin, s["menu_pin_provider"], onClick = onPinProvider)
            }
            SheetActionRow(Icons.Rounded.Edit, s["menu_edit_sub"], onClick = onEditSub)
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
            SheetActionRow(Icons.Rounded.DeleteOutline, s["menu_delete"], tint = cs.error, onClick = onDelete)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeActionsSheet(
    catName: String,
    node: NodeItem,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onMoveCategory: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onCopyUri: () -> Unit,
    onCopyConfig: () -> Unit,
    onTcping: () -> Unit,
    onHttpDelay: () -> Unit,
    onCheckIp: () -> Unit,
    onGetFlag: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface2,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                FlagOrCodeBadge(iso = node.loc, code = node.protocol.uppercase(Locale.ROOT).take(4))
                Column(modifier = Modifier.weight(1f)) {
                    val sheetTitle = node.name.ifEmpty { node.address }.let {
                        if (node.loc.isNotEmpty()) stripLeadingFlagEmoji(it) else it
                    }
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$catName · ${node.protocol.uppercase(Locale.ROOT)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))

            SheetActionRow(Icons.Rounded.Edit, s["menu_edit"], onClick = onEdit)
            SheetActionRow(Icons.AutoMirrored.Rounded.DriveFileMove, s["menu_move_node"], onClick = onMoveCategory)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onMoveUp,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(s["btn_move_up"], style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onMoveDown,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(s["btn_move_down"], style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!node.isGroup) {
                Spacer(Modifier.height(4.dp))
                SheetActionRow(Icons.Rounded.ContentCopy, s["menu_copy_payload"], onClick = onCopyUri)
                SheetActionRow(Icons.Rounded.Code, s["menu_copy_full_config"], onClick = onCopyConfig)
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
                SheetActionRow(Icons.Rounded.NetworkCheck, s["menu_tcping"], onClick = onTcping)
                SheetActionRow(Icons.Rounded.Speed, s["menu_check_http"], onClick = onHttpDelay)
                SheetActionRow(Icons.Rounded.Public, s["menu_check_ip"], onClick = onCheckIp)
                SheetActionRow(Icons.Rounded.Flag, s["menu_get_flag"], onClick = onGetFlag)
            }
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
            SheetActionRow(Icons.Rounded.DeleteOutline, s["menu_delete"], tint = cs.error, onClick = onDelete)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val fg = tint ?: cs.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint ?: cs.primary, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = fg,
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddConfigBottomSheet(
    proMode: Boolean,
    onDismiss: () -> Unit,
    onImportClipboard: () -> Unit,
    onOpenImportText: () -> Unit,
    onImportFile: () -> Unit,
    onNewCategory: () -> Unit,
    onAddProvider: () -> Unit,
    onNewChain: () -> Unit,
    onNewPolicyGroup: () -> Unit,
    onNewProtocolNode: (String) -> Unit,
    onToggleProMode: (Boolean) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.surface2,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s["sheet_add_title"], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            MvSectionLabel(s["sheet_sec_quick"])
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SheetQuickBtn(Icons.Rounded.ContentPasteGo, s["btn_paste"], Modifier.weight(1f), onImportClipboard)
                SheetQuickBtn(Icons.Rounded.Link, "URL / Sub", Modifier.weight(1f), onOpenImportText)
                SheetQuickBtn(Icons.Rounded.FileOpen, "File", Modifier.weight(1f), onImportFile)
            }

            MvSectionLabel(s["sheet_sec_org"])
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChipBtn(Icons.Rounded.CreateNewFolder, s["add_category"], onNewCategory)
                AssistChipBtn(Icons.Rounded.Language, s["add_provider_site"], onAddProvider)
                AssistChipBtn(Icons.Rounded.Hub, s["add_proxy_chain"], onNewChain)
                AssistChipBtn(Icons.Rounded.Layers, s["add_policy_group"], onNewPolicyGroup)
            }

            MvSectionLabel(s["sheet_sec_manual"])
            val protocols = listOf(
                "vless" to s["add_vless"],
                "vmess" to s["add_vmess"],
                "trojan" to s["add_trojan"],
                "shadowsocks" to s["add_shadowsocks"],
                "wireguard" to s["add_wireguard"],
                "hysteria2" to s["add_hysteria2"],
                "masque" to s["add_masque"],
                "socks" to s["add_socks"],
                "http" to s["add_http"]
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                protocols.forEach { (proto, label) ->
                    FilterChip(
                        selected = false,
                        onClick = { onNewProtocolNode(proto) },
                        label = { Text(label.removePrefix("Add ").removePrefix("Thêm "), maxLines = 1) },
                        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = ext.outlineVariant)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.surface1,
                border = BorderStroke(1.dp, ext.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleProMode(!proMode) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, tint = cs.primary)
                    Spacer(Modifier.size(12.dp))
                    Text(s["pro_title"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(checked = proMode, onCheckedChange = onToggleProMode)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SheetQuickBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = ext.surface1,
        border = BorderStroke(1.dp, ext.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AssistChipBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.surface1,
        border = BorderStroke(1.dp, ext.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ImportUrlOrTextDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    val s = LocalStrings.current
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["import_title"]) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(s["import_placeholder"]) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onImport(text) }) { Text(s["btn_import"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@Composable
fun SimpleNameDialog(
    title: String,
    label: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val s = LocalStrings.current
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Button(onClick = { onConfirm(text) }) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@Composable
fun AddProviderDialog(
    onDismiss: () -> Unit,
    onConfirm: (url: String, name: String) -> Unit
) {
    val s = LocalStrings.current
    var url by remember { mutableStateOf("https://") }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["modal_add_provider_title"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s["lbl_sub_cat_name"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(url, name) }) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@Composable
private fun EditSubscriptionDialog(
    cat: CategoryGroup,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, ua: String, dedup: Boolean, insecure: Boolean, autoUpdate: Boolean) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf(cat.name) }
    var url by remember { mutableStateOf(cat.url.orEmpty()) }
    var ua by remember { mutableStateOf(cat.userAgent) }
    var dedup by remember { mutableStateOf(cat.dedup) }
    var insecure by remember { mutableStateOf(cat.insecure) }
    var autoUpdate by remember { mutableStateOf(cat.autoUpdate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["modal_edit_sub_title"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s["lbl_sub_cat_name"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(s["lbl_sub_url"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ua, onValueChange = { ua = it }, label = { Text(s["lbl_sub_useragent"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s["lbl_sub_dedup"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = dedup, onCheckedChange = { dedup = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s["lbl_sub_insecure"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = insecure, onCheckedChange = { insecure = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s["lbl_sub_autoupdate"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoUpdate, onCheckedChange = { autoUpdate = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, url, ua, dedup, insecure, autoUpdate) }) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@Composable
private fun MoveNodeDialog(
    fromCategory: String,
    categories: List<String>,
    onDismiss: () -> Unit,
    onMove: (target: String, newName: String?) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var selected by remember { mutableStateOf(categories.firstOrNull { it != fromCategory } ?: fromCategory) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["modal_move_node_title"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s["lbl_move_target"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Column(modifier = Modifier.height(160.dp).verticalScroll(rememberScrollState())) {
                    categories.filter { it != fromCategory }.forEach { cat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selected = cat; newName = "" }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                if (selected == cat && newName.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (selected == cat && newName.isEmpty()) cs.primary else cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(cat, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(s["lbl_move_newcat"]) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onMove(selected, newName.ifBlank { null }) }) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@Composable
fun ProxyChainDialog(
    profiles: Map<String, CategoryGroup>,
    editingCategory: String?,
    editingNode: NodeItem?,
    vm: MainViewModel,
    onDismiss: () -> Unit,
    onSave: (name: String, hops: List<String>) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val allNodes = remember(profiles) {
        profiles.values.flatMap { cat ->
            cat.nodes.filter { !it.isGroup && !it.isChain }.map { cat.name to it }
        }
    }
    var chainName by remember { mutableStateOf(editingNode?.name.orEmpty()) }
    val selectedHops = remember { mutableStateListOf<String>() }

    LaunchedEffect(editingNode) {
        if (editingNode != null) {
            val hops = vm.compiler.parseChainHops(editingNode.rawUri)
            selectedHops.clear()
            selectedHops.addAll(hops)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["modal_proxy_chain_title"]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(s["proxy_chain_desc"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                OutlinedTextField(value = chainName, onValueChange = { chainName = it }, label = { Text(s["lbl_chain_name"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("${s["chain_select_node"]} (${selectedHops.size})", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                Column(modifier = Modifier.height(210.dp).verticalScroll(rememberScrollState())) {
                    allNodes.forEach { (cat, n) ->
                        val ref = n.rawUri
                        val checked = ref in selectedHops
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedHops.remove(ref) else selectedHops.add(ref)
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) selectedHops.add(ref) else selectedHops.remove(ref)
                            })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$cat · ${n.protocol}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedHops.size >= 2,
                onClick = { onSave(chainName, selectedHops.toList()) }
            ) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PolicyGroupDialog(
    profiles: Map<String, CategoryGroup>,
    editingGroup: PolicyGroup?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: String, mode: String, category: String, containerCategory: String, regex: String, members: List<String>) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var name by remember { mutableStateOf(editingGroup?.name.orEmpty()) }
    var type by remember { mutableStateOf(editingGroup?.type ?: "leastPing") }
    var mode by remember { mutableStateOf(editingGroup?.mode ?: "all") }
    var category by remember { mutableStateOf(editingGroup?.category.orEmpty()) }
    val currentContainer = remember(profiles, editingGroup) {
        if (editingGroup == null) "Manual"
        else profiles.entries.find { (_, c) -> c.nodes.any { it.id == editingGroup.id } }?.key ?: "Manual"
    }
    var containerCategory by remember(currentContainer) { mutableStateOf(currentContainer) }
    var regex by remember { mutableStateOf(editingGroup?.regex.orEmpty()) }
    val selectedMembers = remember { mutableStateListOf<String>().apply { addAll(editingGroup?.nodes.orEmpty()) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s[if (editingGroup == null) "modal_add_pg_title" else "modal_edit_pg_title"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s["lbl_pg_name"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (editingGroup == null) {
                    val destCats = remember(profiles) { (listOf("Manual") + profiles.keys).distinct() }
                    Text(s["lbl_pg_container"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        destCats.forEach { catName ->
                            FilterChip(
                                selected = containerCategory == catName,
                                onClick = { containerCategory = catName },
                                label = { Text(catName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                            )
                        }
                    }
                }

                Text(s["lbl_pg_type"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("leastPing", "leastLoad", "random", "roundRobin", "failover").forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(s["pg_type_$t"], maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                Text(s["lbl_pg_category"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = category.isEmpty(),
                        onClick = { category = "" },
                        label = { Text(s["opt_pg_all"]) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                    )
                    profiles.keys.forEach { catName ->
                        FilterChip(
                            selected = category == catName,
                            onClick = { category = catName },
                            label = { Text(catName, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to s["opt_pg_all"], "regex" to "Regex", "manual" to "Manual").forEach { (m, lbl) ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(lbl) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                if (mode == "regex") {
                    OutlinedTextField(value = regex, onValueChange = { regex = it }, label = { Text(s["lbl_pg_filter"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (mode == "manual") {
                    val pool = profiles.entries
                        .filter { category.isEmpty() || it.key == category }
                        .flatMap { (cn, c) -> c.nodes.filter { !it.isGroup }.map { "$cn:${it.id}" to it.name } }
                    Column(modifier = Modifier.height(140.dp).verticalScroll(rememberScrollState())) {
                        pool.forEach { (ref, nName) ->
                            val picked = ref in selectedMembers
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                                if (picked) selectedMembers.remove(ref) else selectedMembers.add(ref)
                            }) {
                                Checkbox(checked = picked, onCheckedChange = { if (it) selectedMembers.add(ref) else selectedMembers.remove(ref) })
                                Text(nName, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Text(s["pg_probe_note"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, type, mode, category, containerCategory, regex, selectedMembers.toList()) }) { Text(s["confirm_ok"]) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) }
        }
    )
}
