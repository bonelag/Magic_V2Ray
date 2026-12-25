package com.huskydg.magicv2ray.ui.screens

import android.app.Activity
import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AltRoute
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.huskydg.magicv2ray.AdbPairActivity
import com.huskydg.magicv2ray.AppLogItem
import com.huskydg.magicv2ray.MainUiState
import com.huskydg.magicv2ray.MainViewModel
import com.huskydg.magicv2ray.ToastKind
import com.huskydg.magicv2ray.TrustedAppItem
import com.huskydg.magicv2ray.ui.i18n.LocalStrings
import com.huskydg.magicv2ray.ui.theme.LocalMvColors
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

private const val MV_LOCAL_DNS_HOST = "localdns"
private const val MV_DEFAULT_FOREIGN_DNS = "https://one.one.one.one/dns-query, https://dns.google/dns-query"
private const val MV_DEFAULT_DIRECT_DNS_DOMAINS = "geosite:cn, geosite:private"

private data class DnsPresetBundle(
    val directDns: String,
    val directDnsDomains: String,
    val foreignDns: String,
    val dnsOutboundDomain: String
)

private val MV_DNS_PRESETS = mapOf(
    "global" to DnsPresetBundle("", "", MV_DEFAULT_FOREIGN_DNS, MV_LOCAL_DNS_HOST),
    "chinese" to DnsPresetBundle("quic+local://223.5.5.5", MV_DEFAULT_DIRECT_DNS_DOMAINS, MV_DEFAULT_FOREIGN_DNS, MV_LOCAL_DNS_HOST),
    "russian" to DnsPresetBundle("https://common.dot.dns.yandex.net/dns-query", "geosite:category-ru, geosite:private", MV_DEFAULT_FOREIGN_DNS, MV_LOCAL_DNS_HOST),
    "iranian" to DnsPresetBundle(MV_LOCAL_DNS_HOST, "geosite:category-ir, geosite:private", MV_DEFAULT_FOREIGN_DNS, MV_LOCAL_DNS_HOST)
)

private val CN_TZ_RE = Regex("^Asia/(Shanghai|Urumqi|Chongqing|Chungking|Harbin|Kashgar)$")
private val RU_TZ_RE = Regex("^(Europe/(Moscow|Kaliningrad|Samara|Volgograd|Astrakhan|Kirov|Saratov|Ulyanovsk)|Asia/(Yekaterinburg|Omsk|Novosibirsk|Barnaul|Tomsk|Novokuznetsk|Krasnoyarsk|Irkutsk|Chita|Yakutsk|Khandyga|Vladivostok|Ust-Nera|Magadan|Sakhalin|Srednekolymsk|Kamchatka|Anadyr))$")
private val IR_TZ_RE = Regex("^(Asia/Tehran|Iran)$")

private fun resolveAutoDnsPresetName(): String {
    val tz = TimeZone.getDefault().id.orEmpty()
    return when {
        CN_TZ_RE.matches(tz) -> "chinese"
        RU_TZ_RE.matches(tz) -> "russian"
        IR_TZ_RE.matches(tz) -> "iranian"
        else -> "global"
    }
}

private fun parseDnsEntries(raw: String): List<String> =
    raw.split(Regex("[\\s,]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()

private fun resolveEffectiveDnsLists(
    preset: String,
    directDns: String,
    directDnsDomains: String,
    foreignDns: String,
    dnsOutboundDomain: String
): DnsPresetBundle {
    val resolvedName = if (preset == "auto") resolveAutoDnsPresetName() else preset
    return MV_DNS_PRESETS[resolvedName] ?: DnsPresetBundle(directDns, directDnsDomains, foreignDns, dnsOutboundDomain)
}

private fun inferInitialDnsPreset(o: JSONObject): String {
    val rawPreset = o.optString("dnsPreset", "")
    if (rawPreset in setOf("auto", "global", "chinese", "russian", "iranian", "custom")) return rawPreset
    if (o.has("dnsPreset")) return "custom"
    val cn = MV_DNS_PRESETS.getValue("chinese")
    val sameLists = o.optString("directDns") == cn.directDns &&
        o.optString("directDnsDomains") == cn.directDnsDomains &&
        o.optString("foreignDns") == cn.foreignDns
    val outDom = o.optString("dnsOutboundDomain")
    val sysRes = if (o.has("dnsSystemResolveOutbound")) o.optBoolean("dnsSystemResolveOutbound", true) else true
    val sameOut = outDom == cn.dnsOutboundDomain || (sysRes && outDom == "$MV_LOCAL_DNS_HOST, $MV_DEFAULT_FOREIGN_DNS")
    return if (sameLists && sameOut) "chinese" else "custom"
}

private fun optBoolDefault(o: JSONObject, key: String, defaultVal: Boolean): Boolean =
    if (o.has(key)) o.optBoolean(key, defaultVal) else defaultVal

// ------------------------------------------------------------------ 5. Traffic Settings Subpage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrafficSettingsSubpage(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val rev = state.settingsRev
    val o = state.settingsObj

    var loglevel by remember(rev) { mutableStateOf(o.optString("loglevel", "info").ifEmpty { "none" }) }
    var sniffing by remember(rev) { mutableStateOf(o.optBoolean("sniffing", true)) }
    var routeOnly by remember(rev) { mutableStateOf(o.optBoolean("routeOnly", false)) }
    var queryStrategy by remember(rev) {
        val q = o.optString("queryStrategy", "")
        val init = when {
            q in setOf("UseIP", "UseIPv4", "UseIPv6", "UseSystem") -> q
            o.has("preferIpv6") -> if (o.optBoolean("preferIpv6", false)) "UseIPv6" else "UseIPv4"
            else -> "UseIPv4"
        }
        mutableStateOf(init)
    }

    var mux by remember(rev) { mutableStateOf(o.optBoolean("mux", false)) }
    var muxConn by remember(rev) { mutableStateOf(o.optInt("mux_connections", 8).coerceIn(1, 1024).toString()) }

    var autoSpoofSni by remember(rev) { mutableStateOf(o.optBoolean("auto_spoof_sni", false)) }

    var fragment by remember(rev) { mutableStateOf(o.optBoolean("fragment", false)) }
    var fragPackets by remember(rev) { mutableStateOf(o.optString("fragment_packets", "tlshello").let { if (it == "1-3") "1-3" else "tlshello" }) }
    var fragLength by remember(rev) { mutableStateOf(o.optString("fragment_length", "50-100")) }
    var fragInterval by remember(rev) { mutableStateOf(o.optString("fragment_interval", "10-20")) }
    var fragMaxSplit by remember(rev) { mutableStateOf(o.optString("fragment_maxsplit", "")) }

    var tcpFastOpen by remember(rev) { mutableStateOf(o.optBoolean("tcpFastOpen", false)) }
    var mtu by remember(rev) { mutableStateOf(o.optInt("mtu", 1350).coerceIn(1280, 9000).toString()) }

    var exposeSocks by remember(rev) { mutableStateOf(o.optBoolean("exposeSocks", false)) }
    var exposePort by remember(rev) { mutableStateOf(o.optInt("exposeSocksPort", 10808).toString()) }
    var exposeAuth by remember(rev) { mutableStateOf(o.optBoolean("exposeSocksAuth", false)) }
    var exposeUser by remember(rev) { mutableStateOf(o.optString("exposeSocksUser", "")) }
    var exposePass by remember(rev) { mutableStateOf(o.optString("exposeSocksPass", "")) }

    // DNS Configuration + Engine Options
    var localDns by remember(rev) { mutableStateOf(o.optBoolean("localDns", false)) }
    var dnsViaProxy by remember(rev) { mutableStateOf(optBoolDefault(o, "dnsViaProxy", true)) }
    var hijackDns by remember(rev) { mutableStateOf(optBoolDefault(o, "hijackDns", true)) }
    var fakeDnsLocal by remember(rev) { mutableStateOf(o.optBoolean("fakeDnsLocal", false)) }
    var dnsPreset by remember(rev) { mutableStateOf(inferInitialDnsPreset(o)) }
    var directDns by remember(rev) { mutableStateOf(o.optString("directDns", "quic+local://223.5.5.5")) }
    var directDnsDomains by remember(rev) { mutableStateOf(o.optString("directDnsDomains", MV_DEFAULT_DIRECT_DNS_DOMAINS)) }
    var foreignDns by remember(rev) { mutableStateOf(o.optString("foreignDns", MV_DEFAULT_FOREIGN_DNS)) }
    var dnsOutboundDomain by remember(rev) { mutableStateOf(o.optString("dnsOutboundDomain", MV_LOCAL_DNS_HOST).ifBlank { "$MV_LOCAL_DNS_HOST, $MV_DEFAULT_FOREIGN_DNS" }) }

    var dnsDisableCache by remember(rev) { mutableStateOf(o.optBoolean("dnsDisableCache", false)) }
    var dnsServeStale by remember(rev) { mutableStateOf(o.optBoolean("dnsServeStale", false)) }
    var dnsServeTtl by remember(rev) { mutableStateOf(max(0, o.optInt("dnsServeExpiredTTL", 0)).toString()) }
    var dnsDisableFallback by remember(rev) { mutableStateOf(o.optBoolean("dnsDisableFallback", false)) }
    var dnsDisableFallbackIfMatch by remember(rev) { mutableStateOf(o.optBoolean("dnsDisableFallbackIfMatch", false)) }
    var dnsParallelQuery by remember(rev) { mutableStateOf(optBoolDefault(o, "dnsParallelQuery", true)) }
    var dnsUseSystemHosts by remember(rev) { mutableStateOf(o.optBoolean("dnsUseSystemHosts", false)) }
    var dnsSystemResolveOutbound by remember(rev) { mutableStateOf(optBoolDefault(o, "dnsSystemResolveOutbound", true)) }

    var showDnsModal by remember { mutableStateOf(false) }

    fun saveAll() {
        val portNum = exposePort.trim().toIntOrNull()
        if (exposeSocks && (portNum == null || portNum !in 1024..65535)) {
            vm.toast(s["toast_exposesocks_port_invalid"], ToastKind.Error)
            return
        }
        val uTrim = exposeUser.trim()
        if (exposeSocks && exposeAuth && (uTrim.isEmpty() || exposePass.isEmpty())) {
            vm.toast(s["toast_exposesocks_auth_empty"], ToastKind.Error)
            return
        }
        val next = JSONObject(state.settingsObj.toString()).apply {
            remove("preferIpv6")
            put("loglevel", loglevel)
            put("sniffing", sniffing)
            put("routeOnly", routeOnly)
            put("queryStrategy", queryStrategy)
            put("mux", mux)
            put("mux_connections", (muxConn.toIntOrNull() ?: 8).coerceIn(1, 1024))
            put("auto_spoof_sni", autoSpoofSni)
            put("fragment", fragment)
            put("fragment_packets", fragPackets)
            put("fragment_length", fragLength.trim().ifEmpty { "50-100" })
            put("fragment_interval", fragInterval.trim().ifEmpty { "10-20" })
            put("fragment_maxsplit", fragMaxSplit.trim())
            put("tcpFastOpen", tcpFastOpen)
            put("mtu", (mtu.toIntOrNull() ?: 1350).coerceIn(1280, 9000))
            put("exposeSocks", exposeSocks)
            put("exposeSocksPort", (portNum ?: 10808).coerceIn(1024, 65535))
            put("exposeSocksAuth", exposeAuth)
            put("exposeSocksUser", uTrim)
            put("exposeSocksPass", exposePass)
            put("localDns", localDns)
            put("dnsViaProxy", dnsViaProxy)
            put("hijackDns", hijackDns)
            put("fakeDnsLocal", fakeDnsLocal)
            put("dnsPreset", dnsPreset)
            put("directDns", directDns)
            put("directDnsDomains", directDnsDomains)
            put("foreignDns", foreignDns)
            put("dnsOutboundDomain", dnsOutboundDomain.ifBlank { "$MV_LOCAL_DNS_HOST, $MV_DEFAULT_FOREIGN_DNS" })
            put("dnsDisableCache", dnsDisableCache)
            put("dnsServeStale", dnsServeStale)
            put("dnsServeExpiredTTL", max(0, dnsServeTtl.trim().toIntOrNull() ?: 0))
            put("dnsDisableFallback", dnsDisableFallback)
            put("dnsDisableFallbackIfMatch", dnsDisableFallbackIfMatch)
            put("dnsParallelQuery", dnsParallelQuery)
            put("dnsUseSystemHosts", dnsUseSystemHosts)
            put("dnsSystemResolveOutbound", dnsSystemResolveOutbound)
        }
        vm.saveTrafficSettings(activity, next)
    }

    MvSubpageScaffold(
        title = s["tab_settings"],
        onBack = { vm.closeSubpage() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Routing & Core Protocol
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["group_routing"], Icons.Rounded.AltRoute, cs.primary)
                Spacer(Modifier.height(10.dp))

                Text(s["lbl_loglevel"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("none", "error", "warning", "info", "debug").forEach { lvl ->
                        FilterChip(
                            selected = loglevel == lvl,
                            onClick = { loglevel = lvl },
                            label = { Text(lvl.uppercase()) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                MvSettingSwitchRow(
                    title = s["lbl_sniffing"],
                    subtitle = s["desc_sniffing"],
                    checked = sniffing,
                    onCheckedChange = { sniffing = it }
                )
                MvSettingSwitchRow(
                    title = s["lbl_routeonly"],
                    subtitle = s["desc_routeonly"],
                    checked = routeOnly,
                    onCheckedChange = { routeOnly = it }
                )

                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                Text(s["lbl_query_strategy"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(s["desc_query_strategy"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("UseIP", "UseIPv4", "UseIPv6", "UseSystem").forEach { qs ->
                        FilterChip(
                            selected = queryStrategy == qs,
                            onClick = { queryStrategy = qs },
                            label = { Text(qs, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }
                val qsHintKey = when (queryStrategy) {
                    "UseIP" -> "hint_qs_useip"
                    "UseIPv6" -> "hint_qs_useipv6"
                    "UseSystem" -> "hint_qs_usesystem"
                    else -> "hint_qs_useipv4"
                }
                Spacer(Modifier.height(4.dp))
                Text(s[qsHintKey], style = MaterialTheme.typography.bodySmall, color = cs.primary)
            }

            // 2. Multiplexing (MUX)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        MvSectionHeader(s["group_mux"], Icons.Rounded.Hub, ext.cyan)
                    }
                    Switch(checked = mux, onCheckedChange = { mux = it })
                }
                AnimatedVisibility(visible = mux) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = muxConn,
                            onValueChange = { muxConn = it.filter { ch -> ch.isDigit() } },
                            label = { Text(s["lbl_mux_concurrency"]) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 3. Standalone Auto Spoof SNI Card (explicitly outside Fragment, matching webroot!)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp, contentPadding = PaddingValues(0.dp)) {
                MvSettingSwitchRow(
                    title = s["lbl_auto_spoof"],
                    subtitle = s["hint_auto_spoof"],
                    checked = autoSpoofSni,
                    icon = Icons.Rounded.Shield,
                    onCheckedChange = { autoSpoofSni = it }
                )
            }

            // 4. Firewall Fragment (Anti-DPI)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        MvSectionHeader(s["group_fragment"], Icons.Rounded.Security, ext.violet)
                    }
                    Switch(checked = fragment, onCheckedChange = { fragment = it })
                }
                AnimatedVisibility(visible = fragment) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        Text(s["lbl_frag_packets"], style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("tlshello", "1-3").forEach { pk ->
                                FilterChip(
                                    selected = fragPackets == pk,
                                    onClick = { fragPackets = pk },
                                    label = { Text(pk) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = fragLength,
                                onValueChange = { fragLength = it },
                                label = { Text(s["lbl_frag_length"]) },
                                placeholder = { Text("50-100") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = fragInterval,
                                onValueChange = { fragInterval = it },
                                label = { Text(s["lbl_frag_interval"]) },
                                placeholder = { Text("10-20") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = fragMaxSplit,
                            onValueChange = { fragMaxSplit = it },
                            label = { Text(s["lbl_frag_maxsplit"]) },
                            placeholder = { Text("0") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 5. TCP Fast Open + MTU
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSettingSwitchRow(
                    title = s["lbl_tcpfastopen"],
                    subtitle = s["desc_tcpfastopen"],
                    checked = tcpFastOpen,
                    icon = Icons.Rounded.Speed,
                    onCheckedChange = { tcpFastOpen = it }
                )
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                OutlinedTextField(
                    value = mtu,
                    onValueChange = { mtu = it.filter { ch -> ch.isDigit() } },
                    label = { Text(s["lbl_mtu"]) },
                    placeholder = { Text("1350") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 6. Non-Root Random Loopback
            if (state.isNonRoot) {
                MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                    MvSectionHeader(s["group_socks_loopback"], Icons.Rounded.Lock, ext.amber)
                    Spacer(Modifier.height(6.dp))
                    Text(s["desc_socks_loopback"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.surface2,
                        border = BorderStroke(1.dp, ext.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(s["lbl_socks_loopback"], style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            Text(
                                text = state.socksLoopbackSpec.ifEmpty { "-" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { vm.rerollSocksLoopback(activity) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(s["btn_socks_loopback_roll"])
                    }
                }
            }

            // 7. Expose SOCKS5 Port to LAN
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSettingSwitchRow(
                    title = s["lbl_exposesocks"],
                    subtitle = s["desc_exposesocks"],
                    checked = exposeSocks,
                    icon = Icons.Rounded.Lan,
                    onCheckedChange = {
                        exposeSocks = it
                        if (it) vm.refreshLocalAddresses()
                    }
                )
                AnimatedVisibility(visible = exposeSocks) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedTextField(
                            value = exposePort,
                            onValueChange = { exposePort = it.filter { ch -> ch.isDigit() } },
                            label = { Text(s["lbl_exposesocks_port"]) },
                            supportingText = { Text(s["desc_exposesocks_port"]) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_exposesocks_auth"],
                            subtitle = s["desc_exposesocks_auth"],
                            checked = exposeAuth,
                            onCheckedChange = { exposeAuth = it }
                        )
                        if (exposeAuth) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = exposeUser,
                                    onValueChange = { exposeUser = it },
                                    label = { Text(s["lbl_exposesocks_user"]) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = exposePass,
                                    onValueChange = { exposePass = it },
                                    label = { Text(s["lbl_exposesocks_pass"]) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = ext.outlineVariant)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(s["lbl_exposesocks_conn"], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { vm.refreshLocalAddresses() }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                        if (state.localAddresses.isEmpty()) {
                            Text(s["desc_exposesocks_noaddr"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        } else {
                            val pShow = exposePort.toIntOrNull()?.takeIf { it in 1024..65535 } ?: 10808
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                state.localAddresses.forEach { (iface, ip) ->
                                    val hostFmt = if (ip.contains(':')) "[$ip]" else ip
                                    val endpoint = "socks5://$hostFmt:$pShow"
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ext.surface2,
                                        border = BorderStroke(1.dp, ext.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                vm.repo.writeClipboard(endpoint)
                                                vm.toast(s["toast_exposesocks_copied"])
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MvStatusBadge(iface, cs.primary.copy(alpha = 0.14f), cs.primary)
                                            Text(
                                                text = endpoint,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = cs.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. DNS Configuration + Master Toggle + Presets + 4-Card Modal + Engine Options
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        MvSectionHeader(s["group_dns"], Icons.Rounded.Dns, cs.primary)
                        Text(s["lbl_localdns"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                    Switch(checked = localDns, onCheckedChange = { localDns = it })
                }

                AnimatedVisibility(visible = localDns) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                        if (!dnsViaProxy || !hijackDns) {
                            MvWarningBanner(text = s["warn_dns_leak"])
                            Spacer(Modifier.height(4.dp))
                        }

                        MvSettingSwitchRow(
                            title = s["lbl_dnsviaproxy"],
                            subtitle = s["desc_dnsviaproxy"],
                            checked = dnsViaProxy,
                            onCheckedChange = { dnsViaProxy = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_hijackdns"],
                            subtitle = s["desc_hijackdns"],
                            checked = hijackDns,
                            onCheckedChange = { hijackDns = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_fakedns_local"],
                            subtitle = buildString {
                                append(s["desc_fakedns_local"])
                                if (!hijackDns) append("\n• ${s["hint_fakedns_needs_hijack"]}")
                            },
                            checked = fakeDnsLocal,
                            enabled = hijackDns,
                            onCheckedChange = { fakeDnsLocal = it }
                        )

                        HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 6.dp))

                        Text(s["lbl_dns_servers"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        val eff = resolveEffectiveDnsLists(dnsPreset, directDns, directDnsDomains, foreignDns, dnsOutboundDomain)
                        val summaryCounts = s.t(
                            "dns_summary",
                            "direct" to parseDnsEntries(eff.directDns).size,
                            "domains" to parseDnsEntries(eff.directDnsDomains).size,
                            "proxy" to parseDnsEntries(eff.foreignDns).size,
                            "outbound" to parseDnsEntries(eff.dnsOutboundDomain).size
                        )
                        val autoLabel = if (dnsPreset == "auto") "${s["dns_preset_${resolveAutoDnsPresetName()}"]} · " else ""
                        Text("$autoLabel$summaryCounts", style = MaterialTheme.typography.bodySmall, color = cs.primary)

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("auto", "global", "chinese", "russian", "iranian", "custom").forEach { p ->
                                FilterChip(
                                    selected = dnsPreset == p,
                                    onClick = { dnsPreset = p },
                                    label = { Text(s["dns_preset_$p"], maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                                )
                            }
                        }
                        if (dnsPreset == "custom") {
                            OutlinedButton(
                                onClick = { showDnsModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(s["btn_configure"])
                            }
                        }

                        HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                        Text(
                            text = s["group_dns_engine"],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )

                        MvSettingSwitchRow(
                            title = s["lbl_dns_disablecache"],
                            subtitle = s["desc_dns_disablecache"],
                            checked = dnsDisableCache,
                            onCheckedChange = { dnsDisableCache = it }
                        )
                        val staleEnabled = !dnsDisableCache
                        MvSettingSwitchRow(
                            title = s["lbl_dns_servestale"],
                            subtitle = s["desc_dns_servestale"],
                            checked = dnsServeStale,
                            enabled = staleEnabled,
                            onCheckedChange = { dnsServeStale = it }
                        )
                        OutlinedTextField(
                            value = dnsServeTtl,
                            onValueChange = { dnsServeTtl = it.filter { ch -> ch.isDigit() } },
                            enabled = !dnsDisableCache && dnsServeStale,
                            label = { Text(s["lbl_dns_servettl"]) },
                            supportingText = { Text(s["desc_dns_servettl"]) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_dns_disablefallback"],
                            subtitle = s["desc_dns_disablefallback"],
                            checked = dnsDisableFallback,
                            onCheckedChange = { dnsDisableFallback = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_dns_disablefallbackifmatch"],
                            subtitle = s["desc_dns_disablefallbackifmatch"],
                            checked = dnsDisableFallbackIfMatch,
                            enabled = !dnsDisableFallback,
                            onCheckedChange = { dnsDisableFallbackIfMatch = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_dns_parallel"],
                            subtitle = s["desc_dns_parallel"],
                            checked = dnsParallelQuery,
                            onCheckedChange = { dnsParallelQuery = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_dns_systemhosts"],
                            subtitle = s["desc_dns_systemhosts"],
                            checked = dnsUseSystemHosts,
                            onCheckedChange = { dnsUseSystemHosts = it }
                        )
                        MvSettingSwitchRow(
                            title = s["lbl_dns_sysresolve"],
                            subtitle = s["desc_dns_sysresolve"],
                            checked = dnsSystemResolveOutbound,
                            onCheckedChange = { dnsSystemResolveOutbound = it }
                        )
                    }
                }
            }

            // Bottom Save & Reset Actions
            Button(
                onClick = ::saveAll,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(s["btn_save_settings"], fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = { vm.resetTrafficSettings(activity) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                border = BorderStroke(1.dp, cs.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(s["btn_reset_traffic"], fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDnsModal) {
        DnsConfigModal(
            directInit = directDns,
            domainsInit = directDnsDomains,
            proxyInit = foreignDns,
            outboundInit = dnsOutboundDomain,
            onDismiss = { showDnsModal = false },
            onSave = { d, dom, p, out ->
                directDns = d
                directDnsDomains = dom
                foreignDns = p
                dnsOutboundDomain = out.ifBlank { "$MV_LOCAL_DNS_HOST, $MV_DEFAULT_FOREIGN_DNS" }
                showDnsModal = false
                vm.toast(s["toast_dns_staged"])
            }
        )
    }
}

private data class DnsModalCardSpec(
    val key: String,
    val titleKey: String,
    val descKey: String,
    val placeholder: String
)

@Composable
private fun DnsConfigModal(
    directInit: String,
    domainsInit: String,
    proxyInit: String,
    outboundInit: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current

    val specs = remember {
        listOf(
            DnsModalCardSpec("direct", "dns_card_direct", "dns_card_direct_desc", "quic+local://223.5.5.5"),
            DnsModalCardSpec("domains", "dns_card_domains", "dns_card_domains_desc", "geosite:cn"),
            DnsModalCardSpec("proxy", "dns_card_proxy", "dns_card_proxy_desc", "https://8.8.8.8/dns-query"),
            DnsModalCardSpec("outbound", "dns_card_outbound", "dns_card_outbound_desc", MV_LOCAL_DNS_HOST)
        )
    }

    val draftLists = remember {
        mapOf(
            "direct" to mutableStateListOf<String>().apply { addAll(parseDnsEntries(directInit)) },
            "domains" to mutableStateListOf<String>().apply { addAll(parseDnsEntries(domainsInit)) },
            "proxy" to mutableStateListOf<String>().apply { addAll(parseDnsEntries(proxyInit)) },
            "outbound" to mutableStateListOf<String>().apply { addAll(parseDnsEntries(outboundInit)) }
        )
    }
    var bulkFlags by remember { mutableStateOf(emptyMap<String, Boolean>()) }
    var bulkTexts by remember {
        mutableStateOf(
            mapOf(
                "direct" to draftLists.getValue("direct").joinToString("\n"),
                "domains" to draftLists.getValue("domains").joinToString("\n"),
                "proxy" to draftLists.getValue("proxy").joinToString("\n"),
                "outbound" to draftLists.getValue("outbound").joinToString("\n")
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.94f),
        containerColor = ext.surface2,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(s["lbl_dns_servers"], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                specs.forEach { spec ->
                    val list = draftLists.getValue(spec.key)
                    val isBulk = bulkFlags[spec.key] == true
                    var addInput by remember(spec.key) { mutableStateOf("") }
                    var editingIdx by remember(spec.key) { mutableStateOf(-1) }
                    var editingVal by remember(spec.key) { mutableStateOf("") }

                    fun addFromInput() {
                        val added = parseDnsEntries(addInput)
                        if (added.isNotEmpty()) {
                            val merged = (list + added).distinct()
                            list.clear()
                            list.addAll(merged)
                            addInput = ""
                        }
                    }

                    MvCard(tonalLevel = 1, cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s[spec.titleKey], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(s[spec.descKey], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = {
                                    if (!isBulk) {
                                        bulkTexts = bulkTexts + (spec.key to list.joinToString("\n"))
                                        bulkFlags = bulkFlags + (spec.key to true)
                                    } else {
                                        val parsed = parseDnsEntries(bulkTexts[spec.key].orEmpty())
                                        list.clear()
                                        list.addAll(parsed)
                                        bulkFlags = bulkFlags + (spec.key to false)
                                    }
                                    editingIdx = -1
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    if (isBulk) Icons.Rounded.Check else Icons.Rounded.EditNote,
                                    contentDescription = s[if (isBulk) "dns_btn_done" else "dns_btn_edit_all"],
                                    tint = cs.primary
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (isBulk) {
                            OutlinedTextField(
                                value = bulkTexts[spec.key].orEmpty(),
                                onValueChange = { bulkTexts = bulkTexts + (spec.key to it) },
                                placeholder = { Text(s["dns_bulk_ph"]) },
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                minLines = 3,
                                maxLines = 7,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = addInput,
                                    onValueChange = { addInput = it },
                                    placeholder = { Text(spec.placeholder) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { addFromInput() }),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = ::addFromInput,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cs.primary.copy(alpha = 0.14f))
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = s["dns_btn_add"], tint = cs.primary)
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            if (list.isEmpty()) {
                                Text(
                                    text = s[if (spec.key == "domains") "hint_dns_domains_empty" else "dns_list_empty"],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    list.forEachIndexed { idx, value ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = ext.surface2,
                                            border = BorderStroke(1.dp, ext.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (editingIdx == idx) {
                                                    OutlinedTextField(
                                                        value = editingVal,
                                                        onValueChange = { editingVal = it },
                                                        singleLine = true,
                                                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            val parts = parseDnsEntries(editingVal)
                                                            if (parts.isNotEmpty()) {
                                                                val next = list.toMutableList()
                                                                next.removeAt(idx)
                                                                next.addAll(idx, parts)
                                                                list.clear()
                                                                list.addAll(next.distinct())
                                                            }
                                                            editingIdx = -1
                                                        },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = ext.emerald, modifier = Modifier.size(16.dp))
                                                    }
                                                } else {
                                                    Text(
                                                        text = value,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    IconButton(
                                                        onClick = { editingIdx = idx; editingVal = value },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Edit, contentDescription = s["dns_btn_edit_item"], tint = cs.primary, modifier = Modifier.size(15.dp))
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (editingIdx == idx) editingIdx = -1
                                                        list.removeAt(idx)
                                                    },
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = s["btn_delete"], tint = cs.error, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    fun finalJoined(k: String): String {
                        val items = if (bulkFlags[k] == true) parseDnsEntries(bulkTexts[k].orEmpty()) else draftLists.getValue(k)
                        return items.joinToString(", ")
                    }
                    onSave(
                        finalJoined("direct"),
                        finalJoined("domains"),
                        finalJoined("proxy"),
                        finalJoined("outbound")
                    )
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

// ------------------------------------------------------------------ 6. Network Settings Subpage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkSettingsSubpage(
    state: MainUiState,
    vm: MainViewModel,
    activity: Activity?
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    val ctx = LocalContext.current
    val rev = state.settingsRev
    val o = state.settingsObj

    var networkMode by remember(rev) { mutableStateOf(o.optInt("networkMode", 0).coerceIn(0, 2)) }
    var upstreamIface by remember(rev) { mutableStateOf(o.optString("upstreamIface", "auto").ifEmpty { "auto" }) }
    var enableIPv6 by remember(rev) { mutableStateOf(o.optBoolean("enableIPv6", false)) }
    var enableIPv6ULA by remember(rev) { mutableStateOf(o.optBoolean("enableIPv6ULA", false)) }
    var rootEngine by remember(rev) {
        mutableStateOf(o.optString("rootEngine", "tun").let { if (it in setOf("tun", "tproxy", "bpf2socks")) it else "tun" })
    }
    var allowTether by remember(rev) { mutableStateOf(optBoolDefault(o, "allowTether", true)) }
    var bypassVpn by remember(rev) { mutableStateOf(optBoolDefault(o, "bypassVpnService", true)) }
    var bypassIfaceEnabled by remember(rev, state.bypassIfaceEnabled) { mutableStateOf(state.bypassIfaceEnabled) }
    var bypassIfacesText by remember(rev, state.bypassIfacesRaw) { mutableStateOf(state.bypassIfacesRaw) }

    var shizukuUsb by remember(rev) { mutableStateOf(o.optBoolean("shizukuShareUsb", false)) }
    var shizukuAuto by remember(rev) { mutableStateOf(o.optBoolean("shizukuShareAuto", false)) }

    // `lanProxyCidrs` lists ranges routed THROUGH Xray (meaning NOT bypassed).
    val lanProxySet = remember(rev) {
        mutableStateListOf<String>().apply {
            val arr = o.optJSONArray("lanProxyCidrs")
            if (arr != null) for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let { add(it) }
        }
    }
    var lanExpanded by remember { mutableStateOf(false) }

    val lanDisabled = state.isNonRoot && Build.VERSION.SDK_INT < 33

    MvSubpageScaffold(
        title = s["network_settings_title"],
        onBack = { vm.closeSubpage() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MvWarningBanner(text = s["network_restart_notice"])
            if (state.isNonRoot) {
                MvWarningBanner(text = s["nonroot_notice"])
            }

            // 1. Run Mode Switcher (Root vs Non-root VpnService)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["group_runmode"], Icons.Rounded.Tune, cs.primary)
                Spacer(Modifier.height(6.dp))
                Text(s["lbl_runmode"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(s["desc_runmode"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                MvSegmentedPillBar(
                    items = listOf(null to s["runmode_root"], null to s["runmode_nonroot"]),
                    selectedIndex = if (state.isNonRoot) 1 else 0,
                    onSelect = { idx ->
                        val targetNonRoot = idx == 1
                        if (state.isNonRoot != targetNonRoot) {
                            vm.askConfirm(s["runmode_switch_confirm"]) { ch ->
                                if (ch == "ok") vm.switchRunMode(activity, targetNonRoot)
                            }
                        }
                    }
                )
            }

            // 2. Interfaces, Tethering & IPv6 + Root Engine + Bypass Interface
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["group_network_os"], Icons.Rounded.SettingsEthernet, ext.cyan)
                Spacer(Modifier.height(10.dp))

                Text(s["lbl_networkmode"], style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(
                    text = s[if (state.isNonRoot) "desc_networkmode_nonroot" else "desc_networkmode"],
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        0 to s["network_mode_all"],
                        1 to s["network_mode_wifi"],
                        2 to s["network_mode_mobile"]
                    ).forEach { (mode, lbl) ->
                        FilterChip(
                            selected = networkMode == mode,
                            onClick = { networkMode = mode },
                            label = { Text(lbl, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                // Upstream Interface (root only)
                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    text = s["lbl_upstreamiface"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (!state.isNonRoot) cs.onSurface else cs.onSurface.copy(alpha = 0.45f)
                )
                Text(s["desc_upstreamiface"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val ifaceChoices = buildList {
                    add("auto" to s["upstream_iface_auto"])
                    state.upstreamIfaces.forEach { add(it to it) }
                    if (upstreamIface != "auto" && upstreamIface !in state.upstreamIfaces) {
                        add(upstreamIface to s.t("upstream_iface_missing", "name" to upstreamIface))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ifaceChoices.forEach { (ifaceVal, label) ->
                        FilterChip(
                            enabled = !state.isNonRoot,
                            selected = upstreamIface == ifaceVal,
                            onClick = { upstreamIface = ifaceVal },
                            label = { Text(label, maxLines = 1, fontFamily = if (ifaceVal == "auto") FontFamily.Default else FontFamily.Monospace) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary)
                        )
                    }
                }

                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                // IPv6 + Advertise IPv6 ULA
                MvSettingSwitchRow(
                    title = s["lbl_enableipv6"],
                    subtitle = s["desc_enableipv6"],
                    checked = enableIPv6,
                    onCheckedChange = { enableIPv6 = it }
                )
                AnimatedVisibility(visible = enableIPv6) {
                    MvSettingSwitchRow(
                        title = s["lbl_enableipv6ula"],
                        subtitle = s["desc_enableipv6ula"],
                        checked = enableIPv6ULA,
                        enabled = !state.isNonRoot,
                        onCheckedChange = { enableIPv6ULA = it }
                    )
                }

                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                // Root Engine selector (`tun` / `tproxy` / `bpf2socks`)
                Text(
                    text = s["lbl_rootengine"],
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (!state.isNonRoot) cs.onSurface else cs.onSurface.copy(alpha = 0.45f)
                )
                Text(s["desc_rootengine"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val engineOptions = listOf("tun", "tproxy", "bpf2socks")
                MvSegmentedPillBar(
                    items = listOf(null to "TUN", null to "TPROXY", null to "bpf2socks"),
                    selectedIndex = engineOptions.indexOf(rootEngine).coerceAtLeast(0),
                    enabled = !state.isNonRoot,
                    onSelect = { idx -> rootEngine = engineOptions[idx] }
                )

                HorizontalDivider(color = ext.outlineVariant, modifier = Modifier.padding(vertical = 8.dp))

                // Allow Tether from Proxy + offload warning
                MvSettingSwitchRow(
                    title = s["lbl_allowtether"],
                    subtitle = s["desc_allowtether"],
                    checked = allowTether,
                    enabled = !state.isNonRoot,
                    onCheckedChange = { allowTether = it }
                )
                val offloadState = state.shizukuState.tetherOffloadDisabled
                if (!state.isNonRoot && allowTether && offloadState !in setOf("1", "?", "")) {
                    Spacer(Modifier.height(4.dp))
                    MvWarningBanner(text = s["warn_tether_offload"])
                }

                // Bypass VpnService
                MvSettingSwitchRow(
                    title = s["lbl_bypassvpn"],
                    subtitle = s["desc_bypassvpn"],
                    checked = bypassVpn,
                    enabled = !state.isNonRoot,
                    onCheckedChange = { bypassVpn = it }
                )

                // Bypass Network Interface (backed by bypassIface.txt)
                MvSettingSwitchRow(
                    title = s["lbl_bypassiface"],
                    subtitle = s["desc_bypassiface"],
                    checked = bypassIfaceEnabled,
                    enabled = !state.isNonRoot,
                    onCheckedChange = {
                        bypassIfaceEnabled = it
                        if (it && bypassIfacesText.isBlank()) bypassIfacesText = "tailscale0, wt0"
                    }
                )
                AnimatedVisibility(visible = bypassIfaceEnabled && !state.isNonRoot) {
                    OutlinedTextField(
                        value = bypassIfacesText,
                        onValueChange = { bypassIfacesText = it },
                        label = { Text(s["lbl_bypassiface_list"]) },
                        placeholder = { Text("tailscale0,wt0") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    )
                }
            }

            // 3. Share Proxy via Root Shell (Hotspot) / Shizuku / ADB (visible in BOTH modes!)
            val sh = state.shizukuState
            if (sh.supported) {
                MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                    MvSectionHeader(s["group_shizuku_share"], Icons.Rounded.WifiTethering, ext.emerald)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = s[if (sh.root) "desc_shizuku_share_root" else "desc_shizuku_share"],
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))

                    val adbReady = !sh.root && sh.adbPaired && sh.shizuku != "ok"
                    val statusText = when {
                        sh.state == "STARTING" -> s["shizuku_state_starting"]
                        sh.state == "ACTIVE" -> s.t(
                            "shizuku_state_active",
                            "n" to sh.clients,
                            "up" to formatBytesSimple(sh.txBytes),
                            "down" to formatBytesSimple(sh.rxBytes)
                        )
                        !sh.engineRunning -> s["shizuku_state_engine_off"]
                        !sh.root && !adbReady && sh.shizuku == "not_installed" -> s["shizuku_state_not_installed"]
                        !sh.root && !adbReady && sh.shizuku == "not_running" -> s["shizuku_state_not_running"]
                        !sh.root && !adbReady && sh.shizuku == "permission" -> s["shizuku_state_permission"]
                        else -> s["shizuku_state_ready"]
                    }.let { base ->
                        if (sh.detail.isNotEmpty() && sh.state in setOf("STARTING", "ACTIVE")) "$base (${sh.detail})" else base
                    }

                    val (actionLabel, onActionClick, isStopBtn) = when {
                        sh.state == "STARTING" || sh.state == "ACTIVE" -> Triple<String, () -> Unit, Boolean>(
                            s["btn_shizuku_stop"],
                            { vm.toggleShizukuHotspot(activity, start = false, wifi = true, usb = shizukuUsb) },
                            true
                        )
                        !sh.root && !sh.adbPaired && sh.shizuku == "not_installed" -> Triple<String, () -> Unit, Boolean>(
                            s["btn_shizuku_install"],
                            { vm.openShizukuApp(activity) },
                            false
                        )
                        !sh.root && !sh.adbPaired && sh.shizuku == "not_running" -> Triple<String, () -> Unit, Boolean>(
                            s["btn_shizuku_open"],
                            { vm.openShizukuApp(activity) },
                            false
                        )
                        !sh.root && !sh.adbPaired && sh.shizuku == "permission" -> Triple<String, () -> Unit, Boolean>(
                            s["btn_shizuku_grant"],
                            { vm.requestShizukuPermission() },
                            false
                        )
                        else -> Triple<String, () -> Unit, Boolean>(
                            s["btn_shizuku_start"],
                            { vm.toggleShizukuHotspot(activity, start = true, wifi = true, usb = shizukuUsb) },
                            false
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (sh.state == "ACTIVE") ext.emeraldContainer.copy(alpha = 0.65f) else ext.surface2,
                        border = BorderStroke(1.dp, if (sh.state == "ACTIVE") ext.emerald.copy(alpha = 0.45f) else ext.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (sh.state) {
                                                "ACTIVE" -> ext.emerald
                                                "STARTING" -> ext.amber
                                                else -> cs.onSurfaceVariant.copy(alpha = 0.45f)
                                            }
                                        )
                                )
                                Text(s["lbl_shizuku_status"], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.weight(1f))
                                MvStatusBadge(
                                    text = sh.state,
                                    containerColor = if (sh.state == "ACTIVE") ext.emerald.copy(alpha = 0.18f) else ext.surface3,
                                    contentColor = if (sh.state == "ACTIVE") ext.emerald else cs.onSurfaceVariant
                                )
                            }
                            Text(statusText, style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                            Button(
                                onClick = onActionClick,
                                enabled = !sh.busy && (isStopBtn || sh.engineRunning || (!sh.root && sh.shizuku != "ok")),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isStopBtn) cs.error else cs.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (!sh.root && sh.shizuku != "ok") {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s["lbl_adb_pair"], style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                val adbMsg = s[when {
                                    sh.adbPaired && sh.adbTcp -> "adb_state_paired_tcp"
                                    sh.adbPaired -> "adb_state_paired"
                                    else -> "adb_state_unpaired"
                                }]
                                Text(adbMsg, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { ctx.startActivity(Intent(ctx, AdbPairActivity::class.java)) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(s[if (sh.adbPaired) "btn_adb_repair" else "btn_adb_pair"], maxLines = 1)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    MvSettingSwitchRow(
                        title = s["lbl_shizuku_usb"],
                        subtitle = s["desc_shizuku_usb"],
                        checked = shizukuUsb,
                        onCheckedChange = {
                            shizukuUsb = it
                            vm.saveShizukuSharePrefs(it, shizukuAuto)
                        }
                    )
                    MvSettingSwitchRow(
                        title = s["lbl_shizuku_auto"],
                        subtitle = s["desc_shizuku_auto"],
                        checked = shizukuAuto,
                        onCheckedChange = {
                            shizukuAuto = it
                            vm.saveShizukuSharePrefs(shizukuUsb, it)
                        }
                    )
                }
            }

            // 4. Bypass LAN
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["group_lan_bypass"], Icons.Rounded.Router, cs.primary)
                Spacer(Modifier.height(6.dp))
                Text(s["desc_lan_bypass"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))

                val totalLan = state.lanCidrs.size
                val bypassedCount = state.lanCidrs.count { it.cidr !in lanProxySet }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = !lanDisabled,
                        onClick = { lanProxySet.clear() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(s["btn_lan_select_all"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    OutlinedButton(
                        enabled = !lanDisabled,
                        onClick = {
                            lanProxySet.clear()
                            lanProxySet.addAll(state.lanCidrs.map { it.cidr })
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(s["btn_lan_select_none"], maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }

                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surface2,
                    border = BorderStroke(1.dp, ext.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { lanExpanded = !lanExpanded }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.t("lan_bypass_summary", "on" to bypassedCount, "total" to totalLan),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (lanExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = lanExpanded) {
                    Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(4 to "IPv4", 6 to "IPv6").forEach { (fam, label) ->
                            val familyCidrs = state.lanCidrs.filter { it.family == fam }
                            if (familyCidrs.isNotEmpty()) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                )
                                familyCidrs.forEach { item ->
                                    val isBypassed = item.cidr !in lanProxySet
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = !lanDisabled) {
                                                if (isBypassed) lanProxySet.add(item.cidr) else lanProxySet.remove(item.cidr)
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = isBypassed,
                                            enabled = !lanDisabled,
                                            onCheckedChange = { ch ->
                                                if (ch) lanProxySet.remove(item.cidr)
                                                else if (item.cidr !in lanProxySet) lanProxySet.add(item.cidr)
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.cidr, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                                            Text(item.name, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Save & Restart Engine button
            Button(
                onClick = {
                    val next = JSONObject(state.settingsObj.toString()).apply {
                        put("networkMode", networkMode)
                        put("upstreamIface", upstreamIface)
                        put("enableIPv6", enableIPv6)
                        put("enableIPv6ULA", enableIPv6ULA)
                        put("rootEngine", rootEngine)
                        put("allowTether", allowTether)
                        put("bypassVpnService", bypassVpn)
                        put("shizukuShareWifi", true)
                        put("shizukuShareUsb", shizukuUsb)
                        put("shizukuShareAuto", shizukuAuto)
                        put("lanProxyCidrs", JSONArray(lanProxySet.toList()))
                    }
                    vm.saveNetworkSettings(activity, next, bypassIfaceEnabled, bypassIfacesText)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(s["btn_save_network"], fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ------------------------------------------------------------------ 7. Access Permissions Subpage

@Composable
fun AccessPermissionsSubpage(
    state: MainUiState,
    vm: MainViewModel
) {
    val s = LocalStrings.current
    val cs = MaterialTheme.colorScheme
    val ext = LocalMvColors.current
    var search by remember { mutableStateOf("") }
    var inspectingApp by remember { mutableStateOf<TrustedAppItem?>(null) }
    var inspectingLogs by remember { mutableStateOf<List<AppLogItem>>(emptyList()) }

    val filteredApps = remember(state.trustedApps, search) {
        val q = search.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) state.trustedApps
        else state.trustedApps.filter {
            it.label.lowercase(Locale.ROOT).contains(q) || it.pkg.lowercase(Locale.ROOT).contains(q)
        }
    }

    MvSubpageScaffold(
        title = s["access_title"],
        onBack = { vm.closeSubpage() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.extSession.active) {
                val es = state.extSession
                MvCard(
                    tonalLevel = 2,
                    cornerRadius = 20.dp,
                    accentBorder = ext.emerald.copy(alpha = 0.55f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ext.emerald)
                        )
                        Text(
                            text = es.name.ifEmpty { es.callerLabel.ifEmpty { s["ext_lbl_node"] } },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (es.callerLabel.isNotEmpty()) {
                        Text("${s["ext_lbl_caller"]}: ${es.callerLabel}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    if (es.uri.isNotEmpty()) {
                        Text("${s["ext_lbl_uri"]}: ${es.uri}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (es.exclude.isNotEmpty()) {
                        Text("${s["ext_lbl_exclude"]}: ${es.exclude}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { vm.endExternalSession() },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(s["ext_btn_disconnect"])
                    }
                }
            }

            MvWarningBanner(
                text = s["access_notice"],
                icon = Icons.Rounded.VerifiedUser
            )

            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["access_trusted_title"], Icons.Rounded.Security, cs.primary)
                Spacer(Modifier.height(4.dp))
                Text(s["access_trusted_hint"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))

                if (state.trustedApps.isNotEmpty()) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(s["ph_exclude_search"]) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (search.isNotEmpty()) {
                                IconButton(onClick = { search = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = null)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (filteredApps.isEmpty()) {
                    Text(s["access_trusted_empty"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredApps.forEach { app ->
                            val sinceFmt = remember(app.since) {
                                if (app.since > 0L) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(app.since)) else "-"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ext.surface2,
                                border = BorderStroke(1.dp, ext.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(app.label.ifEmpty { app.pkg }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(app.pkg, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant)
                                        }
                                        if (!app.installed) {
                                            MvStatusBadge(s["access_not_installed"], cs.errorContainer, cs.onErrorContainer)
                                        } else {
                                            MvStatusBadge(s["access_badge_allowed"], ext.emeraldContainer, ext.emerald)
                                        }
                                    }
                                    Text(
                                        text = s.t("access_since", "date" to sinceFmt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                inspectingApp = app
                                                inspectingLogs = vm.loadAppAccessLogs(app.pkg)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text(s["applog_title"], maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val displayName = app.label.ifEmpty { app.pkg }
                                                vm.askConfirm(
                                                    s.t("access_revoke_confirm", "name" to displayName),
                                                    isDestructive = true
                                                ) { ch ->
                                                    if (ch == "ok") vm.revokeTrustedApp(app.pkg)
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error),
                                            border = BorderStroke(1.dp, cs.error.copy(alpha = 0.4f)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(s["access_revoke"], maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // How apps connect (complete Intent & URI developer reference)
            MvCard(tonalLevel = 1, cornerRadius = 20.dp) {
                MvSectionHeader(s["access_howto_title"], Icons.Rounded.NetworkCheck, ext.cyan)
                Spacer(Modifier.height(6.dp))
                Text(s["access_howto_text"], style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surface0,
                    border = BorderStroke(1.dp, ext.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = """
                                magicv2ray://connect?uri=vless://...&name=MyNode&exclude=com.pkg
                                Intent("com.huskydg.magicv2ray.CONNECT")
                                  .setPackage("com.huskydg.magicv2ray")
                                  .putExtra("uri", uri)
                                  .putExtra("name", name)
                                  .putExtra("exclude", arrayOf("com.pkg"))
                            """.trimIndent(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = cs.primary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    inspectingApp?.let { app ->
        AlertDialog(
            onDismissRequest = { inspectingApp = null },
            containerColor = ext.surface2,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text("${s["applog_title"]} — ${app.label.ifEmpty { app.pkg }}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (inspectingLogs.isEmpty()) {
                        Text(s["applog_empty"], style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    } else {
                        inspectingLogs.forEach { item ->
                            val tsText = if (item.ts > 0L) {
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(item.ts))
                            } else "-"
                            val kindLabel = s["applog_${item.kind}"].let { translated ->
                                if (translated == "applog_${item.kind}") item.kind else translated
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.surface1,
                                border = BorderStroke(1.dp, ext.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tsText, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.onSurfaceVariant)
                                    Text(kindLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    if (item.detail.isNotEmpty()) {
                                        Text(item.detail, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = cs.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingApp = null }) { Text(s["access_help_close"]) }
            },
            dismissButton = {
                if (inspectingLogs.isNotEmpty()) {
                    TextButton(onClick = {
                        vm.clearAppAccessLogs(app.pkg)
                        inspectingLogs = emptyList()
                    }) {
                        Text(s["applog_clear"], color = cs.error)
                    }
                }
            }
        )
    }
}

private fun formatBytesSimple(b: Long): String {
    if (b < 0L) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = b.toDouble()
    var i = 0
    while (v >= 1024.0 && i < units.lastIndex) {
        v /= 1024.0
        i++
    }
    return if (i == 0) "${v.toLong()} B" else String.format(Locale.US, "%.2f %s", v, units[i])
}
