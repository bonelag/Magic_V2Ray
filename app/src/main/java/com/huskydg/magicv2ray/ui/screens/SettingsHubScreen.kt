package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.Subpage
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import com.huskydg.magicv2ray.ui.theme.MV_DEFAULT_SEED
import com.huskydg.magicv2ray.ui.theme.MV_THEME_PRESETS
import android.graphics.Color as AndroidColor
import android.os.Build

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHubScreen(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?,
    onPickWallpaper: () -> Unit,
    onSaveBackupFile: (defaultName: String, content: String) -> Unit,
    onPickBackupFile: (onLoaded: (String) -> Unit) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    var showColorPicker by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showRemoteWebDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showChangelogDialog by remember { mutableStateOf(false) }

    val ap = state.appearance
    val activeHex = when {
        ap.color == "default" -> MV_DEFAULT_SEED
        ap.color == "custom" -> ap.seed.uppercase()
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = s["app_settings_title"],
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
        )

        // 2x3 Bento Quick-Nav Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoNavTile(
                    icon = Icons.AutoMirrored.Rounded.AltRoute,
                    title = s["tab_routing"],
                    tint = cs.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.Routing) }
                )
                BentoNavTile(
                    icon = Icons.Rounded.Tune,
                    title = s["tab_settings"],
                    tint = ext.cyan,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.TrafficSettings) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoNavTile(
                    icon = Icons.Rounded.SettingsEthernet,
                    title = s["tab_network"],
                    tint = ext.violet,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.NetworkSettings) }
                )
                BentoNavTile(
                    icon = Icons.Rounded.AppBlocking,
                    title = s["tab_exclude"],
                    tint = cs.primary,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.ExcludeApps) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                BentoNavTile(
                    icon = Icons.Rounded.Dns,
                    title = s["tab_hosts"],
                    tint = ext.cyan,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.CustomHosts) }
                )
                BentoNavTile(
                    icon = Icons.Rounded.Security,
                    title = s["tab_access"],
                    tint = ext.warning,
                    modifier = Modifier.weight(1f),
                    onClick = { vm.openSubpage(Subpage.AccessPermissions) }
                )
            }
        }

        // Appearance & Dynamic 18-Color Theme Card
        MvSectionLabel(s["grp_appearance"])
        MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
            // Light / Dark / System
            Text(s["lbl_theme"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            val themeKeys = listOf("system", "light", "dark")
            MvSegmentedPillBar(
                items = listOf(null to s["theme_system"], null to s["theme_light"], null to s["theme_dark"]),
                selectedIndex = themeKeys.indexOf(ap.theme).coerceAtLeast(0),
                onSelect = { idx -> vm.updateAppearance { it.copy(theme = themeKeys[idx]) } }
            )

            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))

            // Color source mode (Default Azure / System Android 13+ / Custom Picker)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s["lbl_theme_presets"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(s["desc_theme_presets"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                TextButton(onClick = { showColorPicker = true }) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(s["color_custom"])
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)) {
                    FilterChip(
                        selected = ap.color == "system",
                        onClick = { vm.updateAppearance { it.copy(color = "system") } },
                        label = { Text(s["color_system"]) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                    )
                    FilterChip(
                        selected = ap.color != "system",
                        onClick = { vm.updateAppearance { it.copy(color = if (it.seed == MV_DEFAULT_SEED) "default" else "custom") } },
                        label = { Text(MV_THEME_PRESETS.find { it.hex.equals(activeHex, true) }?.name ?: ap.seed) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                    )
                }
            }

            // 18 Curated Color Swatches (6 per row x 3 rows)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MV_THEME_PRESETS.chunked(6).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowPresets.forEach { preset ->
                            val col = Color(AndroidColor.parseColor(preset.hex))
                            val selected = ap.color != "system" && activeHex.equals(preset.hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) cs.onSurface else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable { vm.selectPresetColor(preset.hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = preset.name, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))

            // UI Scale
            Text(s["lbl_ui_scale"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(70, 80, 90, 100, 110, 125, 150).forEach { pct ->
                    FilterChip(
                        selected = ap.dpi == pct,
                        onClick = {
                            vm.updateAppearance { it.copy(dpi = pct) }
                            activity?.recreate()
                        },
                        label = { Text(if (pct == 100) s["dpi_default"] else "$pct%") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                    )
                }
            }

            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

            // Language
            val curLang = state.settingsObj.optString("lang", "auto")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLanguageDialog = true }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = cs.primary)
                Text(s["lbl_language"], style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text(curLang.uppercase(), style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }

            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

            // Wallpaper & Theme Extraction
            Text(s["grp_background"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onPickWallpaper, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s["btn_bg_choose"], maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (state.wallpaperBitmap != null) {
                    OutlinedButton(onClick = { vm.removeWallpaper() }, shape = RoundedCornerShape(12.dp)) {
                        Text(s["btn_bg_remove"])
                    }
                }
            }
            if (state.wallpaperBitmap != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s["lbl_bg_theme"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = ap.bgTheme, onCheckedChange = { on -> vm.updateAppearance { it.copy(bgTheme = on) } })
                }
                Text("${s["lbl_bg_dim"]} (${ap.bgDim}%)", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Slider(
                    value = ap.bgDim.toFloat(),
                    onValueChange = { v -> vm.updateAppearance { it.copy(bgDim = v.toInt()) } },
                    valueRange = 0f..80f
                )
            }
        }

        // General App Preferences
        MvCard(tonalLevel = 1, cornerRadius = 20.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
            MvSettingSwitchRow(
                title = s["lbl_auto_flag"],
                subtitle = s["desc_auto_flag"],
                checked = state.autoFlagEnabled,
                icon = Icons.Rounded.Flag,
                onCheckedChange = { vm.setAutoFlagEnabled(it) }
            )
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
            MvSettingSwitchRow(
                title = s["lbl_notif_traffic"],
                subtitle = s["desc_notif_traffic"],
                checked = state.notifTrafficEnabled,
                icon = Icons.Rounded.NotificationsActive,
                onCheckedChange = { vm.setNotifTraffic(it) }
            )
            if (state.isNonRoot) {
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                val ao = state.alwaysOnVpn
                val aoStatus = when {
                    !ao.known -> s["always_on_unknown"]
                    ao.alwaysOn && ao.lockdown -> s["always_on_on_lockdown"]
                    ao.alwaysOn -> s["always_on_on"]
                    else -> s["always_on_off"]
                }
                MvSettingActionRow(
                    title = s["lbl_always_on"],
                    subtitle = s["desc_always_on"],
                    valueText = aoStatus,
                    icon = Icons.Rounded.VpnLock,
                    onClick = { vm.openAlwaysOnSettings(activity) }
                )
            }
            if (state.remoteWebUi.available) {
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                MvSettingActionRow(
                    title = s["grp_remote_web"],
                    subtitle = if (state.remoteWebUi.listening) "${s["remote_status_up"]} · :${state.remoteWebUi.port}" else s["remote_status_down"],
                    valueText = if (state.remoteWebUi.enabled) "ON" else "OFF",
                    icon = Icons.Rounded.Web,
                    onClick = {
                        vm.refreshRemoteWebUi()
                        showRemoteWebDialog = true
                    }
                )
            }
        }

        // Updates, Backup, Logs & About
        MvCard(tonalLevel = 1, cornerRadius = 20.dp, contentPadding = PaddingValues(vertical = 4.dp)) {
            val u = state.updateStatus
            MvSettingActionRow(
                title = s["lbl_check_update"],
                subtitle = if (u.hasUpdate) s.t("update_available", "version" to u.latestTag, "current" to u.currentName) else "${u.currentName} (${u.currentCode})",
                valueText = if (u.checking) s["update_checking"] else if (u.hasUpdate) u.latestTag else s["btn_check_update"],
                icon = Icons.Rounded.SystemUpdate,
                onClick = {
                    if (u.hasUpdate) showChangelogDialog = true
                    else vm.checkForUpdatesManual()
                }
            )
            MvSettingSwitchRow(
                title = s["lbl_auto_update"],
                subtitle = s["desc_auto_update"],
                checked = u.autoCheckEnabled,
                onCheckedChange = { vm.setAutoUpdateCheck(it) }
            )
            if (u.downloading) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        s.t("apk_dl_progress", "percent" to u.downloadPercent.coerceAtLeast(0)),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (u.downloadPercent.coerceIn(0, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                    )
                }
            }
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
            MvSettingActionRow(
                title = "${s["sio_export_title"]} / ${s["sio_import_title"]}",
                icon = Icons.Rounded.Backup,
                onClick = { showBackupDialog = true }
            )
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
            MvSettingActionRow(
                title = s["lbl_export_logs"],
                subtitle = s["desc_export_logs"],
                icon = Icons.Rounded.Archive,
                onClick = { vm.exportAppLogs() }
            )
            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
            MvSettingActionRow(
                title = s["tab_about"],
                subtitle = s["about_tagline"],
                icon = Icons.Rounded.Info,
                onClick = { vm.openSubpage(Subpage.About) }
            )
        }

        Spacer(Modifier.height(104.dp))
    }

    if (showColorPicker) {
        MvColorPickerDialog(
            initialHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(ap.seed)) ap.seed else MV_DEFAULT_SEED,
            onSelectHex = { hex ->
                vm.selectPresetColor(hex)
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false }
        )
    }

    if (showLanguageDialog) {
        val options = listOf(
            "auto" to s["lang_auto"],
            "en" to "English",
            "vi" to "Tiếng Việt",
            "zh" to "简体中文",
            "zh-tw" to "繁體中文",
            "ru" to "Русский",
            "fa" to "فارسی"
        )
        val cur = state.settingsObj.optString("lang", "auto")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = { Text(s["lbl_language"]) },
            text = {
                Column {
                    options.forEach { (code, name) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    vm.setLanguage(code)
                                    showLanguageDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (cur == code) FontWeight.Bold else FontWeight.Normal,
                                color = if (cur == code) cs.primary else cs.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (cur == code) Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.primary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguageDialog = false }) { Text(s["confirm_cancel"]) } }
        )
    }

    if (showRemoteWebDialog) {
        RemoteWebUiDialog(
            state = state.remoteWebUi,
            onCopyUrl = { url ->
                vm.repo.writeClipboard(url)
                vm.toast(s["toast_exposesocks_copied"])
            },
            onDismiss = { showRemoteWebDialog = false },
            onSave = { en, bind, port, user, pass ->
                vm.saveRemoteWebUi(en, bind, port, user, pass)
                showRemoteWebDialog = false
            }
        )
    }

    if (showBackupDialog) {
        BackupRestoreDialog(
            vm = vm,
            activity = activity,
            onSaveToFile = { content ->
                onSaveBackupFile("magic_v2ray_backup.json", content)
            },
            onLoadFromFile = onPickBackupFile,
            onDismiss = { showBackupDialog = false }
        )
    }

    if (showChangelogDialog) {
        val u = state.updateStatus
        AlertDialog(
            onDismissRequest = { showChangelogDialog = false },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = { Text("${s["update_modal_title"]} ${u.latestTag}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(u.notes.ifEmpty { s["update_notes_none"] }, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showChangelogDialog = false
                    vm.startUpdateInstall()
                }) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s["btn_update_download_apk"])
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangelogDialog = false }) { Text(s["btn_update_close"]) }
            }
        )
    }
}

@Composable
private fun BentoNavTile(
    icon: ImageVector,
    title: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    MvCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        tonalLevel = 1,
        accentBorder = tint.copy(alpha = 0.22f),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.08f)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RemoteWebUiDialog(
    state: com.huskydg.magicv2ray.RemoteWebUiState,
    onCopyUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, bind: String, port: Int, user: String, password: String) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    var enabled by remember(state.enabled) { mutableStateOf(state.enabled) }
    var bind by remember(state.bind) { mutableStateOf(state.bind) }
    var port by remember(state.port) { mutableStateOf(state.port.toString()) }
    var user by remember(state.user) { mutableStateOf(state.user) }
    var pass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s["grp_remote_web"]) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(s["lbl_remote_enable"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                OutlinedTextField(value = bind, onValueChange = { bind = it }, label = { Text(s["lbl_remote_bind"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text(s["lbl_remote_port"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(s["lbl_remote_user"]) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text(s["lbl_remote_pass"]) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.urls.isNotEmpty() && enabled) {
                    HorizontalDivider(color = LocalMvColors.current.outlineVariant)
                    state.urls.take(4).forEach { ip ->
                        val host = if (ip.contains(':')) "[$ip]" else ip
                        val fullUrl = "http://$host:${port.toIntOrNull() ?: state.defaultPort}"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LocalMvColors.current.surface1,
                            border = BorderStroke(1.dp, LocalMvColors.current.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onCopyUrl(fullUrl) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(fullUrl, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.primary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = cs.primary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(enabled, bind.trim(), port.toIntOrNull() ?: state.defaultPort, user.trim(), pass) }) {
                Text(s["btn_remote_save"])
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s["confirm_cancel"]) } }
    )
}

@Composable
private fun BackupRestoreDialog(
    vm: MainViewModel,
    activity: Activity?,
    onSaveToFile: (String) -> Unit,
    onLoadFromFile: (onLoaded: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val scopeKeys = listOf(
        "profiles" to s["sio_sc_profiles"],
        "traffic" to s["sio_sc_traffic"],
        "network" to s["sio_sc_network"],
        "dns" to s["sio_sc_dns"],
        "routing" to s["sio_sc_routing"],
        "hosts" to s["sio_sc_hosts"],
        "exclude" to s["sio_sc_exclude"],
        "appearance" to s["sio_sc_appearance"]
    )
    val selected = remember { mutableStateMapOf<String, Boolean>().apply { scopeKeys.forEach { put(it.first, true) } } }
    var importRaw by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalMvColors.current.surface2,
        shape = RoundedCornerShape(22.dp),
        title = { Text("${s["sio_export_title"]} / ${s["sio_import_title"]}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(s["sio_hint_export"], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                scopeKeys.forEach { (k, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selected[k] = !(selected[k] ?: true) }
                    ) {
                        Checkbox(checked = selected[k] ?: true, onCheckedChange = { selected[k] = it })
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val activeScopes = selected.filterValues { it }.keys
                            val json = vm.buildBackupJson(activeScopes)
                            onSaveToFile(json)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(s["sio_btn_save"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = {
                            val activeScopes = selected.filterValues { it }.keys
                            vm.repo.writeClipboard(vm.buildBackupJson(activeScopes))
                            vm.toast(s["sio_toast_copied"])
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(s["sio_btn_copy"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                HorizontalDivider(color = LocalMvColors.current.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onLoadFromFile { txt -> importRaw = txt } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(s["sio_btn_from_file"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        onClick = { importRaw = vm.repo.readClipboard() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(s["sio_btn_from_clip"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                if (importRaw.isNotEmpty()) {
                    Button(
                        onClick = {
                            val activeScopes = selected.filterValues { it }.keys
                            vm.applyBackupJson(activity, importRaw, activeScopes)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(s["sio_btn_apply"]) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s["btn_update_close"]) } }
    )
}
