package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.NodeEditorState
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import org.json.JSONObject
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodeEditorScreen(
    editor: NodeEditorState,
    categories: List<String>,
    vm: MainViewModel,
    activity: Activity?,
    isNonRoot: Boolean
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val proto = editor.protocol.lowercase(Locale.ROOT)
    val accentCol = if (ext.isDark) ext.primaryBright else cs.primary

    var selectedCategory by remember(editor.nodeId, editor.category) { mutableStateOf(editor.category) }
    var d by remember(editor.nodeId, editor.details) {
        mutableStateOf(prettyInitDetails(editor.details))
    }
    var spoofEnabled by remember(editor.nodeId, editor.details) {
        val rawSpoof = editor.details.optString("spoof", "")
        val m = editor.details.optString("spoofMethod", "wrong-sequence")
        mutableStateOf(rawSpoof.isNotEmpty() && (!isNonRoot || m == "decoy222"))
    }

    LaunchedEffect(editor.details) {
        d = prettyInitDetails(editor.details)
        val rawSpoof = editor.details.optString("spoof", "")
        val m = editor.details.optString("spoofMethod", "wrong-sequence")
        spoofEnabled = rawSpoof.isNotEmpty() && (!isNonRoot || m == "decoy222")
    }

    fun field(key: String, def: String = ""): String = d.optString(key, def)
    fun boolField(key: String, def: Boolean = false): Boolean = d.optBoolean(key, def)
    fun setField(key: String, value: Any) {
        val next = JSONObject(d.toString())
        next.put(key, value)
        d = next
    }

    fun buildSavePayload(): JSONObject {
        val out = JSONObject(d.toString())
        val rawMethod = out.optString("spoofMethod", "wrong-sequence")
        val keepHiddenSpoof = isNonRoot && rawMethod != "decoy222" && editor.details.optString("spoof").isNotEmpty()
        if (!spoofEnabled && !keepHiddenSpoof) {
            out.put("spoof", "")
        } else if (spoofEnabled && isNonRoot) {
            out.put("spoofMethod", "decoy222")
        }
        if (proto != "hysteria2") {
            out.put("allowInsecure", false)
        } else {
            val obfsType = out.optString("hy2ObfsType", "none").ifEmpty { "none" }
            if (obfsType == "none") {
                out.put("hy2ObfsPassword", "")
                out.put("hy2MinPacket", "")
                out.put("hy2MaxPacket", "")
            } else if (obfsType != "gecko") {
                out.put("hy2MinPacket", "")
                out.put("hy2MaxPacket", "")
            }
        }
        return out
    }

    val isClassic = proto in setOf("vless", "vmess", "trojan", "shadowsocks")

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ext.surface0
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = { vm.closeNodeEditor() }) {
                    Icon(Icons.Rounded.Close, contentDescription = s["confirm_cancel"])
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editor.isNew) s["add_${if (proto == "wireguard") "wireguard" else proto}"] else s["modal_edit_title"],
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    MvStatusBadge(
                        text = proto.uppercase(Locale.ROOT),
                        containerColor = cs.primary.copy(alpha = 0.14f),
                        contentColor = accentCol
                    )
                }
                Button(
                    onClick = { vm.saveNodeEditor(activity, buildSavePayload(), selectedCategory) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(s["confirm_ok"], fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = ext.outlineVariant)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. General
                MvCard(tonalLevel = 1) {
                    MvSectionHeader(
                        title = if (s.lang == "vi") "Thông tin chung" else "General",
                        icon = Icons.Rounded.Info,
                        tint = accentCol
                    )
                    Spacer(Modifier.height(10.dp))
                    EditorField(s["lbl_remarks"], field("name")) { setField("name", it) }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorField(s["lbl_address"], field("address"), Modifier.weight(2f), mono = true) { setField("address", it) }
                        EditorField(s["lbl_port"], field("port", "443"), Modifier.weight(1f), mono = true, numeric = true) { setField("port", it) }
                    }
                    Spacer(Modifier.height(10.dp))
                    val catOptions = remember(categories, selectedCategory) {
                        (listOf("Manual") + categories + selectedCategory).distinct()
                    }
                    Text(s["lbl_node_category"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        catOptions.forEach { cName ->
                            FilterChip(
                                selected = selectedCategory == cName,
                                onClick = { selectedCategory = cName },
                                label = { Text(cName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = cs.primary,
                                    selectedLabelColor = cs.onPrimary
                                )
                            )
                        }
                    }
                }

                // 2. Protocol Credentials
                MvCard(tonalLevel = 1) {
                    MvSectionHeader(
                        title = proto.uppercase(Locale.ROOT),
                        icon = Icons.Rounded.Key,
                        tint = ext.violet
                    )
                    Spacer(Modifier.height(10.dp))
                    when (proto) {
                        "vless" -> {
                            val sec = field("security", "none")
                            EditorField(s["lbl_id"], field("uuid"), mono = true) { setField("uuid", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(
                                label = s["lbl_vless_encryption"],
                                value = field("vlessEncryption").let { if (it == "none") "" else it },
                                mono = true,
                                placeholder = "none"
                            ) { setField("vlessEncryption", it.ifBlank { "none" }) }
                            Spacer(Modifier.height(4.dp))
                            Text(s["hint_vless_encryption"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            if (sec == "tls" || sec == "reality") {
                                Spacer(Modifier.height(10.dp))
                                ChipSelectorRow(s["lbl_flow"], listOf("", "xtls-rprx-vision", "xtls-rprx-vision-udp443"), field("flow")) {
                                    setField("flow", it)
                                }
                            }
                        }
                        "vmess" -> {
                            EditorField(s["lbl_id"], field("uuid"), mono = true) { setField("uuid", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_alterid"], field("alterId", "0"), numeric = true) { setField("alterId", it) }
                            Spacer(Modifier.height(10.dp))
                            ChipSelectorRow(
                                label = s["lbl_encryption"],
                                options = listOf("auto", "none", "zero", "aes-128-gcm", "chacha20-poly1305"),
                                selected = field("encryption", "auto").ifEmpty { "auto" }
                            ) { setField("encryption", it) }
                        }
                        "trojan" -> {
                            EditorField(s["lbl_id"], field("uuid"), mono = true) { setField("uuid", it) }
                        }
                        "shadowsocks" -> {
                            EditorField(s["lbl_id"], field("uuid"), mono = true) { setField("uuid", it) }
                            Spacer(Modifier.height(10.dp))
                            ChipSelectorRow(
                                label = s["lbl_ss_method"],
                                options = listOf(
                                    "aes-256-gcm",
                                    "aes-128-gcm",
                                    "chacha20-poly1305",
                                    "xchacha20-poly1305",
                                    "2022-blake3-aes-128-gcm",
                                    "2022-blake3-aes-256-gcm",
                                    "2022-blake3-chacha20-poly1305",
                                    "none",
                                    "plain"
                                ),
                                selected = field("ssMethod", "aes-256-gcm")
                            ) { setField("ssMethod", it) }
                        }
                        "wireguard" -> {
                            OutlinedButton(
                                onClick = { vm.generateWarpInEditor() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = accentCol)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(s["btn_generate_warp"], fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(s["hint_generate_warp"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            EditorField(s["lbl_wg_secret_key"], field("wgSecretKey"), mono = true) { setField("wgSecretKey", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_wg_public_key"], field("wgPublicKey"), mono = true) { setField("wgPublicKey", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_wg_preshared_key"], field("wgPresharedKey"), mono = true) { setField("wgPresharedKey", it) }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorField(s["lbl_wg_reserved"], field("wgReserved"), Modifier.weight(1f), mono = true, placeholder = "0,0,0") { setField("wgReserved", it) }
                                EditorField("MTU", field("wgMTU", "1420"), Modifier.weight(1f), numeric = true) { setField("wgMTU", it) }
                            }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_wg_local_address"], field("wgLocalAddress", "172.16.0.2/32"), mono = true) { setField("wgLocalAddress", it) }
                        }
                        "hysteria2" -> {
                            EditorField(s["lbl_id"], field("uuid"), mono = true) { setField("uuid", it) }
                            Spacer(Modifier.height(10.dp))
                            val obfsType = field("hy2ObfsType").ifEmpty { "none" }
                            ChipSelectorRow(s["lbl_hy2_obfs_type"], listOf("none", "salamander", "gecko"), obfsType) {
                                setField("hy2ObfsType", if (it == "none") "" else it)
                            }
                            if (obfsType != "none") {
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_hy2_obfs_password"], field("hy2ObfsPassword"), mono = true) { setField("hy2ObfsPassword", it) }
                                if (obfsType == "gecko") {
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        EditorField(s["lbl_hy2_min_packet"], field("hy2MinPacket"), Modifier.weight(1f), numeric = true, placeholder = "512") { setField("hy2MinPacket", it) }
                                        EditorField(s["lbl_hy2_max_packet"], field("hy2MaxPacket"), Modifier.weight(1f), numeric = true, placeholder = "1200") { setField("hy2MaxPacket", it) }
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorField(s["lbl_hy2_port_hopping"], field("hy2PortHopping"), Modifier.weight(1f), mono = true, placeholder = "20000-30000") { setField("hy2PortHopping", it) }
                                EditorField(s["lbl_hy2_hop_interval"], field("hy2HopInterval"), Modifier.weight(1f), numeric = true, placeholder = "30") { setField("hy2HopInterval", it) }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorField(s["lbl_hy2_bandwidth_down"], field("hy2BandwidthDown"), Modifier.weight(1f), mono = true, placeholder = "100m") { setField("hy2BandwidthDown", it) }
                                EditorField(s["lbl_hy2_bandwidth_up"], field("hy2BandwidthUp"), Modifier.weight(1f), mono = true, placeholder = "20m") { setField("hy2BandwidthUp", it) }
                            }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_hy2_tls"], field("hy2Sni"), mono = true) { setField("hy2Sni", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_hy2_ech"], field("ech"), mono = true) { setField("ech", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_hy2_pcs"], field("pcs"), mono = true) { setField("pcs", it) }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(s["lbl_hy2_allowinsecure"], modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = boolField("allowInsecure"), onCheckedChange = { setField("allowInsecure", it) })
                            }
                        }
                        "masque" -> {
                            ChipSelectorRow(
                                label = s["lbl_masque_http_version"],
                                options = listOf("h2,http/1.1", "h2", "http/1.1", "h3,h2,http/1.1", "h3,h2", "h3"),
                                selected = field("alpn", "h3").ifEmpty { "h3" }
                            ) { setField("alpn", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_sni"], field("sni"), mono = true) { setField("sni", it) }
                            Spacer(Modifier.height(10.dp))
                            ChipSelectorRow(
                                label = s["lbl_masque_fp"],
                                options = listOf("", "chrome", "firefox", "safari", "ios", "android", "edge", "360", "qq", "random", "randomized"),
                                selected = field("fingerprint", "chrome")
                            ) { setField("fingerprint", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_host"], field("masqueHost"), mono = true) { setField("masqueHost", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_path"], field("masquePath"), mono = true) { setField("masquePath", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_headers"], field("masqueHeaders"), mono = true, multiline = true) { setField("masqueHeaders", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_remote_dns"], field("masqueDns"), mono = true) { setField("masqueDns", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_pcs"], field("pcs"), mono = true) { setField("pcs", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_vcn"], field("vcn"), mono = true) { setField("vcn", it) }
                            Spacer(Modifier.height(12.dp))
                            Text(s["lbl_masque_warp_title"], style = MaterialTheme.typography.labelLarge, color = accentCol, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            EditorField(s["lbl_masque_warp_private_key"], field("masqueWarpPrivateKey"), mono = true) { setField("masqueWarpPrivateKey", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_warp_public_key"], field("masqueWarpPublicKey"), mono = true) { setField("masqueWarpPublicKey", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_masque_tunnel_address"], field("masqueAddress"), mono = true) { setField("masqueAddress", it) }
                            Spacer(Modifier.height(4.dp))
                            Text(s["hint_masque_warp"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_proxy_username"], field("proxyUsername")) { setField("proxyUsername", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_proxy_password"], field("proxyPassword")) { setField("proxyPassword", it) }
                        }
                        "socks", "http" -> {
                            EditorField(s["lbl_proxy_username"], field("proxyUsername")) { setField("proxyUsername", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_proxy_password"], field("proxyPassword")) { setField("proxyPassword", it) }
                        }
                    }
                }

                // 3. Transport Card (classic protocols)
                if (isClassic) {
                    val net = field("network", "tcp")
                    val netOptions = if (proto == "vless") {
                        listOf("tcp", "kcp", "ws", "httpupgrade", "xhttp", "h2", "grpc", "xdrive")
                    } else {
                        listOf("tcp", "kcp", "ws", "httpupgrade", "xhttp", "h2", "grpc")
                    }
                    MvCard(tonalLevel = 1) {
                        MvSectionHeader(
                            title = "Transport",
                            icon = Icons.Rounded.Hub,
                            tint = ext.cyan
                        )
                        Spacer(Modifier.height(10.dp))
                        ChipSelectorRow(s["lbl_transport_net"], netOptions, net) { setField("network", it) }
                        Spacer(Modifier.height(10.dp))
                        when (net) {
                            "tcp" -> {
                                ChipSelectorRow(s["lbl_header_type"], listOf("none", "http"), field("tcpHeaderType", "none")) { setField("tcpHeaderType", it) }
                                if (field("tcpHeaderType") == "http") {
                                    Spacer(Modifier.height(10.dp))
                                    EditorField(s["lbl_tcp_http_host"], field("tcpHttpHost"), mono = true) { setField("tcpHttpHost", it) }
                                    Spacer(Modifier.height(10.dp))
                                    EditorField(s["lbl_tcp_http_path"], field("tcpHttpPath", "/"), mono = true) { setField("tcpHttpPath", it) }
                                }
                            }
                            "kcp", "mkcp" -> {
                                ChipSelectorRow(
                                    label = s["lbl_kcp_header"],
                                    options = listOf("none", "srtp", "utp", "wechat-video", "dtls", "wireguard", "dns"),
                                    selected = field("kcpHeader", "none")
                                ) { setField("kcpHeader", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_kcp_host"], field("kcpHost"), mono = true) { setField("kcpHost", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_kcp_seed"], field("kcpSeed"), mono = true) { setField("kcpSeed", it) }
                            }
                            "ws" -> {
                                EditorField(s["lbl_ws_path"], field("wsPath", "/"), mono = true) { setField("wsPath", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_ws_host"], field("wsHost"), mono = true) { setField("wsHost", it) }
                            }
                            "httpupgrade" -> {
                                EditorField(s["lbl_httpupgrade_host"], field("httpupgradeHost"), mono = true) { setField("httpupgradeHost", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_httpupgrade_path"], field("httpupgradePath", "/"), mono = true) { setField("httpupgradePath", it) }
                            }
                            "xhttp", "splithttp" -> {
                                ChipSelectorRow(s["lbl_xhttp_mode"], listOf("auto", "packet-up", "stream-up", "stream-one"), field("xhttpMode", "auto")) {
                                    setField("xhttpMode", it)
                                }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xhttp_host"], field("xhttpHost"), mono = true) { setField("xhttpHost", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xhttp_path"], field("xhttpPath", "/"), mono = true) { setField("xhttpPath", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xhttp_extra"], field("xhttpExtra"), mono = true, multiline = true) { setField("xhttpExtra", it) }
                            }
                            "xdrive" -> {
                                ChipSelectorRow(s["lbl_xdrive_service"], listOf("google-drive", "s3", "template", "local"), field("xdriveService", "google-drive")) {
                                    setField("xdriveService", it)
                                }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xdrive_folder"], field("xdriveFolder"), mono = true, placeholder = "/xdrive/remote/folder") { setField("xdriveFolder", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xdrive_secrets"], field("xdriveSecrets"), mono = true) { setField("xdriveSecrets", it) }
                                Spacer(Modifier.height(4.dp))
                                Text(s["hint_xdrive_secrets"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_xdrive_extra"], field("xdriveExtra"), mono = true, multiline = true) { setField("xdriveExtra", it) }
                                Spacer(Modifier.height(4.dp))
                                Text(s["hint_xdrive_extra"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            "h2", "http" -> {
                                EditorField(s["lbl_h2_host"], field("h2Host"), mono = true) { setField("h2Host", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_h2_path"], field("h2Path", "/"), mono = true) { setField("h2Path", it) }
                            }
                            "grpc" -> {
                                ChipSelectorRow(s["lbl_grpc_mode"], listOf("gun", "multi"), field("grpcMode", "gun")) { setField("grpcMode", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_grpc_auth"], field("grpcAuth"), mono = true) { setField("grpcAuth", it) }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_grpc_service"], field("grpcServiceName"), mono = true) { setField("grpcServiceName", it) }
                            }
                        }
                    }
                }

                // 4. FinalMask (classic + Hysteria2 + MASQUE)
                if (isClassic || proto == "hysteria2" || proto == "masque") {
                    MvCard(tonalLevel = 1) {
                        MvSectionHeader(
                            title = s["lbl_finalmask"],
                            icon = Icons.Rounded.Layers,
                            tint = ext.amber
                        )
                        Spacer(Modifier.height(10.dp))
                        EditorField(
                            label = s["lbl_finalmask_json"],
                            value = field("finalMask"),
                            mono = true,
                            multiline = true,
                            minLines = 3,
                            maxLines = 8
                        ) { setField("finalMask", it) }
                        Spacer(Modifier.height(4.dp))
                        Text(s["hint_finalmask"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }

                // 5. Security (TLS / REALITY + Spoof SNI)
                if (isClassic) {
                    val sec = field("security", "none")
                    MvCard(tonalLevel = 1) {
                        MvSectionHeader(
                            title = s["lbl_tls"],
                            icon = Icons.Rounded.Lock,
                            tint = ext.emerald
                        )
                        Spacer(Modifier.height(10.dp))
                        ChipSelectorRow(
                            label = s["lbl_tls"],
                            options = if (proto == "vmess") listOf("none", "tls") else listOf("none", "tls", "reality"),
                            selected = sec
                        ) { setField("security", it) }

                        if (sec == "tls" || sec == "reality") {
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_sni"], field("sni"), mono = true) { setField("sni", it) }
                            Spacer(Modifier.height(10.dp))
                            ChipSelectorRow(
                                label = s["lbl_fingerprint"],
                                options = listOf("", "chrome", "firefox", "safari", "ios", "android", "edge", "360", "qq", "random", "randomized"),
                                selected = field("fingerprint", "chrome")
                            ) { setField("fingerprint", it) }
                            Spacer(Modifier.height(10.dp))
                            ChipSelectorRow(
                                label = s["lbl_alpn"],
                                options = listOf("", "h2,http/1.1", "h2", "http/1.1", "h3,h2,http/1.1", "h3,h2", "h3"),
                                selected = field("alpn"),
                                emptyDisplay = "(default)"
                            ) { setField("alpn", it) }

                            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))

                            // Spoof SNI (100% parity with index.html + main.js L985)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val nextOn = !spoofEnabled
                                        spoofEnabled = nextOn
                                        if (nextOn && field("spoof").isBlank()) {
                                            val addr = field("address").trim()
                                            if ('.' in addr && !isIpAddressLiteral(addr)) setField("spoof", addr)
                                        }
                                        if (nextOn && isNonRoot) setField("spoofMethod", "decoy222")
                                    }
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(s["lbl_spoof"], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(s["hint_spoof"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                                Switch(
                                    checked = spoofEnabled,
                                    onCheckedChange = { nextOn ->
                                        spoofEnabled = nextOn
                                        if (nextOn && field("spoof").isBlank()) {
                                            val addr = field("address").trim()
                                            if ('.' in addr && !isIpAddressLiteral(addr)) setField("spoof", addr)
                                        }
                                        if (nextOn && isNonRoot) setField("spoofMethod", "decoy222")
                                    }
                                )
                            }

                            if (spoofEnabled) {
                                val method = if (isNonRoot) "decoy222" else field("spoofMethod", "wrong-sequence").ifEmpty { "wrong-sequence" }
                                Spacer(Modifier.height(10.dp))
                                EditorField(s["lbl_spoof_domain"], field("spoof"), mono = true, placeholder = "www.speedtest.com") {
                                    setField("spoof", it)
                                }
                                Spacer(Modifier.height(10.dp))
                                val methods = listOf("wrong-sequence", "wrong-checksum", "wrong-ack", "wrong-md5", "wrong-timestamp", "low-ttl", "decoy222")
                                Text(s["lbl_spoof_method"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    methods.forEach { m ->
                                        val enabledOpt = !isNonRoot || m == "decoy222"
                                        val lbl = if (m == "decoy222") "decoy222 (non-root)" else m
                                        FilterChip(
                                            selected = method == m,
                                            enabled = enabledOpt,
                                            onClick = { setField("spoofMethod", m) },
                                            label = { Text(lbl) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = cs.primary,
                                                selectedLabelColor = cs.onPrimary
                                            )
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    EditorField(
                                        label = s["lbl_spoof_count"],
                                        value = field("spoofCount", "1"),
                                        modifier = Modifier.weight(1f),
                                        numeric = true,
                                        enabled = method != "decoy222",
                                        placeholder = "1"
                                    ) { setField("spoofCount", it) }
                                    EditorField(
                                        label = s["lbl_spoof_ttl"],
                                        value = field("spoofTTL"),
                                        modifier = Modifier.weight(1f),
                                        numeric = true,
                                        placeholder = "auto"
                                    ) { setField("spoofTTL", it) }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(s["hint_spoof_ttl"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }

                        if (sec == "tls") {
                            HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = s["lbl_allowinsecure"],
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium.copy(textDecoration = TextDecoration.LineThrough),
                                    color = cs.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                                Switch(checked = false, enabled = false, onCheckedChange = {})
                            }
                            Spacer(Modifier.height(6.dp))
                            MvWarningBanner(s["warn_allowinsecure_removed"], isError = true)
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_pcs"], field("pcs"), mono = true, placeholder = "base64 or hex sha256") { setField("pcs", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_vcn"], field("vcn"), mono = true, placeholder = "cert.example.com") { setField("vcn", it) }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_ech"], field("ech"), mono = true, placeholder = "base64 echConfigList") { setField("ech", it) }
                        }

                        if (sec == "reality") {
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_pbk"], field("publicKey"), mono = true) { setField("publicKey", it) }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EditorField(s["lbl_sid"], field("shortId"), Modifier.weight(1f), mono = true) { setField("shortId", it) }
                                EditorField(s["lbl_spx"], field("spiderX"), Modifier.weight(1f), mono = true, placeholder = "/") { setField("spiderX", it) }
                            }
                            Spacer(Modifier.height(10.dp))
                            EditorField(s["lbl_pqv"], field("pqv"), mono = true, placeholder = "mldsa65Verify") { setField("pqv", it) }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun prettyInitDetails(src: JSONObject): JSONObject {
    val copy = JSONObject(src.toString())
    val fm = copy.optString("finalMask", "").trim()
    if (fm.isNotEmpty()) {
        runCatching { copy.put("finalMask", JSONObject(fm).toString(2)) }
    }
    return copy
}

private fun isIpAddressLiteral(raw: String): Boolean {
    val clean = raw.removePrefix("[").removeSuffix("]")
    if (clean.contains(':')) return true
    return Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(clean)
}

@Composable
private fun EditorField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    numeric: Boolean = false,
    multiline: Boolean = false,
    minLines: Int = 2,
    maxLines: Int = 6,
    enabled: Boolean = true,
    placeholder: String? = null,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        enabled = enabled,
        singleLine = !multiline,
        minLines = if (multiline) minLines else 1,
        maxLines = if (multiline) maxLines else 1,
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        textStyle = if (mono) MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyMedium,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipSelectorRow(
    label: String,
    options: List<String>,
    selected: String,
    emptyDisplay: String = "none",
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { opt ->
                val display = opt.ifEmpty { emptyDisplay }
                FilterChip(
                    selected = selected == opt,
                    onClick = { onSelect(opt) },
                    label = { Text(display) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cs.primary,
                        selectedLabelColor = cs.onPrimary
                    )
                )
            }
        }
    }
}
