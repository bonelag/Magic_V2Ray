package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.huskydg.magicv2ray.AppStage
import com.huskydg.magicv2ray.ExternalPendingRequest
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.Subpage
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LiquidGlassBottomBar
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import com.huskydg.magicv2ray.ui.theme.MagicV2RayTheme
import com.huskydg.magicv2ray.ui.theme.NavTab
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun MagicAppRoot(
    vm: MainViewModel,
    activity: Activity?,
    onChromeChanged: (bgArgb: Int, lightBars: Boolean) -> Unit,
    onPickWallpaper: () -> Unit,
    onImportTextFile: (onRead: (String) -> Unit) -> Unit,
    onSaveTextFile: (defaultName: String, content: String) -> Unit,
    onImportGeoFile: () -> Unit,
    onExitApp: () -> Unit
) {
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current

    var showAddSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showNewCatDialog by remember { mutableStateOf(false) }
    var showAddProviderDialog by remember { mutableStateOf(false) }
    var showNewChainDialog by remember { mutableStateOf(false) }
    var showNewPolicyGroupDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (showAddSheet) {
            showAddSheet = false
            return@BackHandler
        }
        if (!vm.closeSubpage()) {
            activity?.moveTaskToBack(true)
        }
    }

    CompositionLocalProvider(LocalStrings provides state.strings) {
        MagicV2RayTheme(
            prefs = state.appearance,
            hasWallpaper = state.wallpaperBitmap != null,
            isRtl = state.strings.isRtl,
            onChromeChanged = onChromeChanged
        ) {
            val s = LocalStrings.current
            val ext = LocalMvColors.current
            val cs = MaterialTheme.colorScheme
            val backdrop = rememberLayerBackdrop()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ext.surface0)
            ) {
                // Backdrop-captured layer (background wallpaper / aurora glow + main screens)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(backdrop)
                ) {
                    val bmp = state.wallpaperBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        val dimAlpha = (state.appearance.bgDim.coerceIn(0, 80) / 100f)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (ext.isDark) Color.Black.copy(alpha = dimAlpha)
                                    else Color.White.copy(alpha = dimAlpha * 0.72f)
                                )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            cs.primary.copy(alpha = if (ext.isDark) 0.16f else 0.08f),
                                            Color.Transparent
                                        ),
                                        center = Offset(140f, 0f),
                                        radius = 780f
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            ext.cyan.copy(alpha = if (ext.isDark) 0.09f else 0.05f),
                                            Color.Transparent
                                        ),
                                        center = Offset(940f, 80f),
                                        radius = 640f
                                    )
                                )
                        )
                    }

                    when (val stage = state.stage) {
                        AppStage.TermsRequired -> TermsScreen(
                            onAgree = { vm.acceptTerms() },
                            onDecline = onExitApp,
                            onReadFull = {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/vincentng295/Magic_V2Ray/tree/alpha/TERM.md")))
                                }
                            }
                        )
                        AppStage.Welcome -> WelcomeScreen(
                            onChooseRoot = { vm.chooseRootMode() },
                            onChooseVpn = { vm.chooseVpnMode() }
                        )
                        is AppStage.SetupBusy -> SetupBusyScreen(stage.msgRes)
                        is AppStage.SetupError -> SetupErrorScreen(
                            titleRes = stage.titleRes,
                            detail = stage.detail,
                            offerNonRoot = stage.offerNonRoot,
                            onRetry = { vm.startSetup() },
                            onUseNonRoot = { vm.chooseVpnMode() },
                            onExit = onExitApp
                        )
                        AppStage.Ready -> {
                            when (state.subpage) {
                                Subpage.None -> when (state.currentTab) {
                                    NavTab.Home -> HomeScreen(
                                        state = state,
                                        vm = vm,
                                        activity = activity,
                                        onOpenAddSheet = { showAddSheet = true },
                                        onOpenSubDialog = { showImportDialog = true },
                                        onOpenUpdateDialog = { vm.selectNavTab(NavTab.Settings) }
                                    )
                                    NavTab.Servers -> ServersScreen(
                                        state = state,
                                        vm = vm,
                                        activity = activity,
                                        onOpenAddSheet = { showAddSheet = true },
                                        onOpenImportDialog = { showImportDialog = true }
                                    )
                                    NavTab.Monitor -> MonitorScreen(state = state, vm = vm)
                                    NavTab.Settings -> SettingsHubScreen(
                                        state = state,
                                        vm = vm,
                                        activity = activity,
                                        onPickWallpaper = onPickWallpaper,
                                        onSaveBackupFile = { name, content -> onSaveTextFile(name, content) },
                                        onPickBackupFile = onImportTextFile
                                    )
                                }
                                Subpage.ProxyInfo -> ProxyInfoSubpage(state = state, vm = vm)
                                Subpage.Routing -> RoutingSubpage(
                                    state = state,
                                    vm = vm,
                                    activity = activity,
                                    onImportGeoFile = onImportGeoFile,
                                    onImportRulesFile = onImportTextFile,
                                    onExportRulesFile = { json -> onSaveTextFile("magic_v2ray_rules.json", json) }
                                )
                                Subpage.ExcludeApps -> ExcludeAppsSubpage(state = state, vm = vm, activity = activity)
                                Subpage.CustomHosts -> CustomHostsSubpage(
                                    state = state,
                                    vm = vm,
                                    activity = activity,
                                    onImportHostsFile = onImportTextFile,
                                    onExportHostsFile = { txt -> onSaveTextFile("magic_v2ray_hosts.txt", txt) }
                                )
                                Subpage.TrafficSettings -> TrafficSettingsSubpage(state = state, vm = vm, activity = activity)
                                Subpage.NetworkSettings -> NetworkSettingsSubpage(state = state, vm = vm, activity = activity)
                                Subpage.AccessPermissions -> AccessPermissionsSubpage(state = state, vm = vm)
                                Subpage.About -> AboutSubpage(state = state, vm = vm)
                            }
                        }
                    }
                }

                // Floating Kyant0 Liquid Glass 4-Tab Bar (reserved exclusively for main navigation)
                if (state.stage == AppStage.Ready && state.subpage == Subpage.None && state.nodeEditor == null) {
                    LiquidGlassBottomBar(
                        backdrop = backdrop,
                        selected = state.currentTab,
                        labels = listOf(s["nav_home"], s["nav_nodes"], s["nav_monitor"], s["nav_settings"]),
                        onSelect = { vm.selectNavTab(it) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Full-screen Node Editor Overlay
                state.nodeEditor?.let { ed ->
                    NodeEditorScreen(
                        editor = ed,
                        categories = state.profiles.keys.toList(),
                        vm = vm,
                        activity = activity,
                        isNonRoot = state.isNonRoot
                    )
                }

                // Bottom Sheets & Dialogs
                if (showAddSheet) {
                    AddConfigBottomSheet(
                        proMode = state.settingsObj.optBoolean("proMode", false),
                        onDismiss = { showAddSheet = false },
                        onImportClipboard = {
                            showAddSheet = false
                            vm.importFromClipboard()
                        },
                        onOpenImportText = {
                            showAddSheet = false
                            showImportDialog = true
                        },
                        onImportFile = {
                            showAddSheet = false
                            onImportTextFile { txt -> vm.importRawInput(txt) }
                        },
                        onNewCategory = {
                            showAddSheet = false
                            showNewCatDialog = true
                        },
                        onAddProvider = {
                            showAddSheet = false
                            showAddProviderDialog = true
                        },
                        onNewChain = {
                            showAddSheet = false
                            showNewChainDialog = true
                        },
                        onNewPolicyGroup = {
                            showAddSheet = false
                            showNewPolicyGroupDialog = true
                        },
                        onNewProtocolNode = { proto ->
                            showAddSheet = false
                            vm.openNewNodeEditor(proto)
                        },
                        onToggleProMode = { en ->
                            showAddSheet = false
                            vm.setProMode(activity, en)
                            if (en) vm.selectNavTab(NavTab.Servers)
                        }
                    )
                }

                if (showImportDialog) {
                    ImportUrlOrTextDialog(
                        onDismiss = { showImportDialog = false },
                        onImport = { raw ->
                            showImportDialog = false
                            vm.importRawInput(raw)
                        }
                    )
                }

                if (showNewCatDialog) {
                    SimpleNameDialog(
                        title = s["modal_add_category_title"],
                        label = s["lbl_sub_cat_name"],
                        onDismiss = { showNewCatDialog = false },
                        onConfirm = { name ->
                            showNewCatDialog = false
                            vm.createEmptyCategory(name)
                        }
                    )
                }

                if (showAddProviderDialog) {
                    AddProviderDialog(
                        onDismiss = { showAddProviderDialog = false },
                        onConfirm = { url, name ->
                            showAddProviderDialog = false
                            vm.addProviderCategory(url, name)
                        }
                    )
                }

                if (showNewChainDialog) {
                    ProxyChainDialog(
                        profiles = state.profiles,
                        editingCategory = null,
                        editingNode = null,
                        vm = vm,
                        onDismiss = { showNewChainDialog = false },
                        onSave = { name, hops ->
                            showNewChainDialog = false
                            vm.saveProxyChain(null, null, name, hops)
                        }
                    )
                }

                if (showNewPolicyGroupDialog) {
                    PolicyGroupDialog(
                        profiles = state.profiles,
                        editingGroup = null,
                        onDismiss = { showNewPolicyGroupDialog = false },
                        onSave = { name, type, mode, cat, containerCat, regex, members ->
                            showNewPolicyGroupDialog = false
                            vm.savePolicyGroup(null, name, type, mode, cat, containerCat, regex, members)
                        }
                    )
                }

                state.pendingExternal?.let { req ->
                    ExternalRequestDialog(
                        req = req,
                        onRespond = { allow, trust -> vm.respondPendingExternal(activity, allow, trust) }
                    )
                }

                state.confirmDialog?.let { dlg ->
                    MvConfirmDialog(
                        state = dlg,
                        onDismiss = { vm.dismissConfirm() }
                    )
                }

                MvLoadingOverlay(state.loadingMessage)

                MvToastOverlay(
                    toasts = state.toasts,
                    onDismiss = { id -> vm.dismissToast(id) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (state.stage == AppStage.Ready && state.subpage == Subpage.None && state.nodeEditor == null) 94.dp else 18.dp
                        )
                )
            }
        }
    }
}

@Composable
private fun ExternalRequestDialog(
    req: ExternalPendingRequest,
    onRespond: (allow: Boolean, alwaysTrust: Boolean) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var alwaysTrust by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onRespond(false, false) },
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["ext_confirm_title"], fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${s["ext_lbl_caller"]}: ${req.callerLabel.ifEmpty { req.caller.ifEmpty { s["ext_caller_unknown"] } }}", style = MaterialTheme.typography.bodyMedium)
                if (req.name.isNotEmpty()) {
                    Text("${s["ext_lbl_name"]}: ${req.name}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                if (req.uri.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = LocalMvColors.current.surface1, border = BorderStroke(1.dp, LocalMvColors.current.outlineVariant)) {
                        Text(
                            req.uri,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 4,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (req.exclude.isNotEmpty()) {
                    Text("${s["ext_lbl_exclude"]}: ${req.exclude.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Text(s["ext_note_temp"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                if (req.canTrust) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alwaysTrust, onCheckedChange = { alwaysTrust = it })
                        Text(s["ext_trust_label"], style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onRespond(true, alwaysTrust) }) { Text(s["ext_btn_connect"]) }
        },
        dismissButton = {
            OutlinedButton(onClick = { onRespond(false, false) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error)) {
                Text(s["ext_btn_deny"])
            }
        }
    )
}
