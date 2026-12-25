package com.huskydg.magicv2ray

import androidx.compose.runtime.Immutable

@Immutable
data class SubUsage(
    val up: Long = 0L,
    val down: Long = 0L,
    val total: Long = 0L,
    val expire: Long = 0L
)

@Immutable
data class NodeItem(
    val id: String,
    val name: String,
    val protocol: String,
    val address: String,
    val port: String,
    val uuid: String = "",
    val security: String = "none",
    val rawUri: String = "",
    val loc: String = "",
    val locFail: Long = 0L,
    val groupId: String = ""
) {
    val isGroup: Boolean get() = protocol == "group" || rawUri.startsWith("pgroup://")
    val isChain: Boolean get() = protocol == "chain"
}

@Immutable
data class PolicyGroup(
    val id: String,
    val name: String,
    val type: String = "random",     // random | roundRobin | leastPing | leastLoad | failover
    val mode: String = "manual",     // manual | regex | all
    val category: String = "",       // "" means all categories
    val regex: String = "",
    val nodes: List<String> = emptyList()
)

@Immutable
data class CategoryGroup(
    val name: String,
    val id: String = "",
    val url: String? = null,
    val custom: Boolean = false,
    val customOrder: Boolean = false,
    val dedup: Boolean = true,
    val autoUpdate: Boolean = false,
    val userAgent: String = "",
    val insecure: Boolean = false,
    val website: String = "",
    val icon: String = "",
    val siteTitle: String = "",
    val usage: SubUsage? = null,
    val nodes: List<NodeItem> = emptyList()
)

@Immutable
data class PingResult(
    val text: String,
    val isSuccess: Boolean,
    val isMuted: Boolean = false
)

@Immutable
data class RoutingRule(
    val remarks: String = "",
    val locked: Boolean = false,
    val domain: String = "",
    val ip: String = "",
    val port: String = "",
    val sourceIP: String = "",
    val sourcePort: String = "",
    val protocol: String = "",
    val network: String = "",
    val process: List<String> = emptyList(),
    val outboundTag: String = "direct",
    val subscriptionId: String = "",
    val nodeId: String = "",
    val ext: Boolean = false,
    val enabled: Boolean = true
)

@Immutable
data class HostEntry(
    val domain: String,
    val ips: List<String>
)

@Immutable
data class AppEntry(
    val packageName: String,
    val appLabel: String,
    val isSystem: Boolean,
    val uid: Int = 0,
    val userId: Int = 0,
    val userName: String = "",
    val ownerOnly: Boolean = true,
    val key: String = packageName
)

@Immutable
data class GeoAssetItem(
    val name: String,
    val sizeBytes: Long,
    val mtimeSec: Long,
    val bundled: Boolean
)

@Immutable
data class ProxyInfoData(
    val ip: String = "-",
    val isp: String = "-",
    val org: String = "-",
    val asn: String = "-",
    val node: String = "-",
    val latencyText: String = "-",
    val serverText: String = "-",
    val serverOk: Boolean? = null,
    val country: String = "-",
    val region: String = "-",
    val city: String = "-",
    val timezone: String = "-",
    val postal: String = "-",
    val continent: String = "-",
    val lat: String = "-",
    val lon: String = "-",
    val stateMessage: String = "",
    val isError: Boolean = false,
    val isLoading: Boolean = false
)

@Immutable
data class TrafficDevice(
    val key: String,
    val isSelf: Boolean,
    val mac: String,
    val ips: List<String>,
    val upBytes: Long,
    val downBytes: Long,
    val upRate: Double,
    val downRate: Double,
    val blocked: Boolean = false,
    val limitBytes: Long = 0L,
    val limitByDefault: Boolean = false,
    val leftBytes: Long = 0L
)

@Immutable
data class TrafficSnapshot(
    val upTotal: Long = 0L,
    val downTotal: Long = 0L,
    val upRate: Double = 0.0,
    val downRate: Double = 0.0,
    val uidUpTotal: Long = -1L,
    val uidDownTotal: Long = -1L,
    val iface: String = "",
    val note: String = "",
    val live: Boolean = false,
    val historyUp: List<Double> = emptyList(),
    val historyDown: List<Double> = emptyList(),
    val peakRate: Double = 0.0,
    // Root per-device snapshot fields (from `traffic_poll` -> STUB_DIR/run/traffic)
    val countingOn: Boolean = true,
    val iptError: Boolean = false,
    val devices: List<TrafficDevice> = emptyList(),
    val devicesUpTotal: Long = 0L,
    val devicesDownTotal: Long = 0L,
    val devicesUpRate: Double = 0.0,
    val devicesDownRate: Double = 0.0,
    val unknownUp: Long = 0L,
    val unknownDown: Long = 0L,
    val limitAllBytes: Long = 0L,
    val devicesNote: String = ""
)

enum class TrafficHistoryPeriod { Today, Week, Month }

@Immutable
data class TrafficDayPoint(
    val dateKey: String,
    val dayLabel: String,
    val downBytes: Long,
    val upBytes: Long,
    val isToday: Boolean
) {
    val totalBytes: Long get() = downBytes + upBytes
}

@Immutable
data class TrafficHistorySummary(
    val period: TrafficHistoryPeriod = TrafficHistoryPeriod.Today,
    val totalDown: Long = 0L,
    val totalUp: Long = 0L,
    val days: List<TrafficDayPoint> = emptyList(),
    val peakBytes: Long = 0L,
    val peakDayLabel: String = ""
) {
    val totalBytes: Long get() = totalDown + totalUp
}

@Immutable
data class LatencySample(
    val ms: Long?
)

@Immutable
data class NetIfaceInfo(
    val iface: String = "-",
    val ipv4: String = "-",
    val ipv6: String = "-"
)

@Immutable
data class LogLine(
    val number: Int,
    val raw: String,
    val level: String
)

@Immutable
data class TrustedAppItem(
    val pkg: String,
    val label: String,
    val since: Long,
    val installed: Boolean
)

@Immutable
data class AppLogItem(
    val ts: Long,
    val kind: String,
    val detail: String
)

@Immutable
data class ExternalSessionState(
    val active: Boolean = false,
    val name: String = "",
    val uri: String = "",
    val caller: String = "",
    val callerLabel: String = "",
    val exclude: String = "",
    val wasRunning: Boolean = false
)

@Immutable
data class ExternalPendingRequest(
    val requestJson: String,
    val action: String,
    val uri: String,
    val name: String,
    val caller: String,
    val callerLabel: String,
    val exclude: List<String>,
    val fromBrowser: Boolean,
    val canTrust: Boolean,
    val overridesSummary: String,
    val warnings: List<String>
)

@Immutable
data class RemoteWebUiState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val bind: String = "0.0.0.0,::",
    val port: Int = 9090,
    val defaultPort: Int = 9090,
    val user: String = "",
    val hasPassword: Boolean = false,
    val mode: String = "nonroot",
    val listening: Boolean = false,
    val log: String = "",
    val urls: List<String> = emptyList()
)

@Immutable
data class UpdateStatus(
    val currentName: String = "",
    val currentCode: Int = 0,
    val latestTag: String = "",
    val latestCode: Int = 0,
    val notes: String = "",
    val hasUpdate: Boolean = false,
    val checkedAt: Long = 0L,
    val checking: Boolean = false,
    val error: String = "",
    val downloading: Boolean = false,
    val downloadPercent: Int = -1,
    val apkState: String = "",
    val autoCheckEnabled: Boolean = true
)

@Immutable
data class ShizukuHotspotState(
    val supported: Boolean = false,
    val sdk: Int = 0,
    val root: Boolean = false,
    val shizuku: String = "not_installed",
    val adbPaired: Boolean = false,
    val adbTcp: Boolean = false,
    val backend: String = "",
    val engineRunning: Boolean = false,
    val state: String = "IDLE",
    val detail: String = "",
    val errorCode: String = "",
    val iface: String = "",
    val clients: Int = 0,
    val txBytes: Long = 0L,
    val rxBytes: Long = 0L,
    val busy: Boolean = false,
    val tetherOffloadDisabled: String = "?"
) {
    val running: Boolean get() = state == "ACTIVE" || state == "STARTING"
}

@Immutable
data class AlwaysOnVpnState(
    val available: Boolean = false,
    val known: Boolean = false,
    val alwaysOn: Boolean = false,
    val lockdown: Boolean = false
)

enum class EngineStatus { Stopped, Pending, Running, Crashed }
