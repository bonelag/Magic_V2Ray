package com.huskydg.magicv2ray

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.huskydg.magicv2ray.ui.i18n.MvI18nStore
import com.huskydg.magicv2ray.ui.i18n.MvStrings
import com.huskydg.magicv2ray.ui.theme.MV_DEFAULT_SEED
import com.huskydg.magicv2ray.ui.theme.MvAppearancePrefs
import com.huskydg.magicv2ray.ui.theme.NavTab
import com.huskydg.magicv2ray.ui.theme.WallpaperStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.max

sealed interface AppStage {
    data object TermsRequired : AppStage
    data object Welcome : AppStage
    data class SetupBusy(val msgRes: Int) : AppStage
    data class SetupError(val titleRes: Int, val detail: String, val offerNonRoot: Boolean) : AppStage
    data object Ready : AppStage
}

enum class Subpage {
    None, ProxyInfo, Routing, ExcludeApps, CustomHosts, TrafficSettings, NetworkSettings, AccessPermissions, About
}

enum class ToastKind { Success, Error, Info }

data class ToastMessage(val id: Long, val text: String, val kind: ToastKind)

data class ConfirmDialogState(
    val message: String,
    val okText: String,
    val cancelText: String,
    val neutralText: String? = null,
    val isDestructive: Boolean = false,
    val onResult: (String) -> Unit
)

data class LanCidrItem(val cidr: String, val family: Int, val name: String)

data class NodeEditorState(
    val isNew: Boolean,
    val category: String,
    val nodeId: String,
    val protocol: String,
    val details: JSONObject,
    val isDirty: Boolean = false
)

data class MainUiState(
    val stage: AppStage = AppStage.TermsRequired,
    val currentTab: NavTab = NavTab.Home,
    val monitorSegment: Int = 0,
    val subpage: Subpage = Subpage.None,
    val appearance: MvAppearancePrefs = MvAppearancePrefs(),
    val wallpaperBitmap: Bitmap? = null,
    val strings: MvStrings = MvStrings("en", emptyMap(), emptyMap()),
    val isNonRoot: Boolean = false,
    val engineStatus: EngineStatus = EngineStatus.Stopped,
    val profiles: LinkedHashMap<String, CategoryGroup> = linkedMapOf(),
    val activeConfig: String? = null,
    val expandedCategories: Set<String> = emptySet(),
    val fetchingCategories: Set<String> = emptySet(),
    val pings: Map<String, PingResult> = emptyMap(),
    val searchQuery: String = "",
    val settingsObj: JSONObject = JSONObject(),
    val settingsRev: Int = 0,
    val customConfigText: String = "",
    val hostsEntries: List<HostEntry> = emptyList(),
    val hostsText: String = "",
    val ipHuntList: String = "",
    val bypassIfacesRaw: String = "",
    val lanCidrs: List<LanCidrItem> = emptyList(),
    val excludeList: Set<String> = emptySet(),
    val installedApps: List<AppEntry> = emptyList(),
    val appsLoading: Boolean = false,
    val geoAssets: List<GeoAssetItem> = emptyList(),
    val upstreamIfaces: List<String> = emptyList(),
    val localAddresses: List<Pair<String, String>> = emptyList(),
    val socksLoopbackSpec: String = "",
    val bypassIfaceEnabled: Boolean = false,
    val ipHunterEnabled: Boolean = false,
    val proxyInfo: ProxyInfoData = ProxyInfoData(),
    val traffic: TrafficSnapshot = TrafficSnapshot(),
    val trafficHistory: TrafficHistorySummary = TrafficHistorySummary(),
    val trafficDevicesMode: Boolean = false,
    val latencyEnabled: Boolean = false,
    val latencySamples: List<LatencySample> = emptyList(),
    val netIfaces: List<NetIfaceInfo> = emptyList(),
    val logs: List<LogLine> = emptyList(),
    val logFilter: String = "all",
    val logFontSizeSp: Int = 12,
    val logWrap: Boolean = true,
    val logTail: Boolean = true,
    val logAutoRefresh: Boolean = true,
    val logIntervalMs: Int = 5000,
    val logTailLimit: Int = 200,
    val updateStatus: UpdateStatus = UpdateStatus(),
    val extSession: ExternalSessionState = ExternalSessionState(),
    val pendingExternal: ExternalPendingRequest? = null,
    val trustedApps: List<TrustedAppItem> = emptyList(),
    val shizukuState: ShizukuHotspotState = ShizukuHotspotState(),
    val remoteWebUi: RemoteWebUiState = RemoteWebUiState(),
    val alwaysOnVpn: AlwaysOnVpnState = AlwaysOnVpnState(),
    val notifTrafficEnabled: Boolean = false,
    val autoFlagEnabled: Boolean = true,
    val loadingMessage: String? = null,
    val toasts: List<ToastMessage> = emptyList(),
    val confirmDialog: ConfirmDialogState? = null,
    val nodeEditor: NodeEditorState? = null,
    val aboutDonors: List<Triple<String, String, String>> = emptyList(),
    val aboutDonorsLoading: Boolean = false,
    val aboutDonorsFailed: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    val compiler = QuickJsCompiler(app)
    val repo = MagicRepository(app, compiler)

    private val _state = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private var trafficJob: Job? = null
    private val trafficMutex = Mutex()
    private val latencyMutex = Mutex()
    private var rootLatencyActive = false
    private var latencyJob: Job? = null
    private var logJob: Job? = null
    private var hotspotJob: Job? = null
    private var prevTrafficTx = -1L
    private var prevTrafficRx = -1L
    private var prevTrafficTs = 0L
    private var prevTrafficSource = ""
    private var lastPolledDevices = false
    private var uiForeground = true
    private var trafficHistDown = ArrayDeque<Double>(120)
    private var trafficHistUp = ArrayDeque<Double>(120)
    private var prevDevMap = HashMap<String, Pair<Long, Long>>()
    private var prevDevTs = 0L
    private var macMemo = HashMap<String, String>()
    private var toastSeq = 1L

    init {
        val prefs = MvAppearancePrefs.fromJsonString(AppPrefs.getJson(app))
        val bmp = if (prefs.bg && WallpaperStore.exists(app)) WallpaperStore.loadBitmap(app) else null
        val initialStrings = MvI18nStore.strings(app, null)
        val autoFlagSp = app.getSharedPreferences("mv_ui_prefs", Context.MODE_PRIVATE)
        _state.update {
            it.copy(
                appearance = prefs,
                wallpaperBitmap = bmp,
                strings = initialStrings,
                isNonRoot = RunMode.isNonRoot(app),
                autoFlagEnabled = autoFlagSp.getBoolean("auto_flag", true),
                notifTrafficEnabled = ProxyNotifier.trafficEnabled(app)
            )
        }
        bootFlow()
    }

    // ---------------------------------------------------------------- Boot & Onboarding

    fun bootFlow() {
        if (!Terms.accepted(app)) {
            _state.update { it.copy(stage = AppStage.TermsRequired) }
            return
        }
        val mode = RunMode.get(app)
        if (mode == null) {
            _state.update { it.copy(stage = AppStage.Welcome) }
        } else {
            startSetup()
        }
    }

    fun acceptTerms() {
        Terms.accept(app)
        bootFlow()
    }

    fun chooseRootMode() {
        RunMode.set(app, RunMode.ROOT)
        startSetup()
    }

    fun chooseVpnMode() {
        RunMode.set(app, RunMode.NONROOT)
        startSetup()
    }

    fun startSetup() {
        val nonRoot = RunMode.isNonRoot(app)
        _state.update { it.copy(isNonRoot = nonRoot) }
        viewModelScope.launch {
            if (nonRoot) {
                _state.update { it.copy(stage = AppStage.SetupBusy(R.string.setup_starting)) }
                RootShell.setNonRoot(true)
                RootShell.init(app)
                val err = withContext(Dispatchers.IO) {
                    runCatching { NonRootEnv.ensure(app) }.exceptionOrNull()?.message
                }
                if (err != null) {
                    _state.update {
                        it.copy(
                            stage = AppStage.SetupError(
                                R.string.err_install_title,
                                app.getString(R.string.err_install) + "\n\n" + err,
                                offerNonRoot = false
                            )
                        )
                    }
                    return@launch
                }
                onSetupReady()
            } else {
                RootShell.setNonRoot(false)
                _state.update { it.copy(stage = AppStage.SetupBusy(R.string.setup_checking_root)) }
                val outcome = withContext(Dispatchers.IO) {
                    ModuleInstaller.ensureInstalled(app) { msgRes ->
                        _state.update { it.copy(stage = AppStage.SetupBusy(msgRes)) }
                    }
                }
                when (outcome.status) {
                    ModuleInstaller.Status.OK -> {
                        if (RunMode.get(app) == null) RunMode.set(app, RunMode.ROOT)
                        OomGuard.start(app)
                        if (outcome.rebootRecommended) {
                            toast(app.getString(R.string.reboot_hint), ToastKind.Info)
                        }
                        onSetupReady()
                    }
                    ModuleInstaller.Status.NO_ROOT -> {
                        _state.update {
                            it.copy(
                                stage = AppStage.SetupError(
                                    R.string.err_no_root_title,
                                    app.getString(R.string.err_no_root_body),
                                    offerNonRoot = true
                                )
                            )
                        }
                    }
                    else -> {
                        _state.update {
                            it.copy(
                                stage = AppStage.SetupError(
                                    R.string.err_install_title,
                                    app.getString(R.string.err_install) + "\n\n" + outcome.detail,
                                    offerNonRoot = true
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun onSetupReady() {
        val loaded = repo.loadAllState()
        val settings = JSONObject(loaded.settingsJson)
        val langPref = settings.optString("lang", "")
        val strings = MvI18nStore.strings(app, langPref)
        val cidrsRaw = JSONArray(compiler.lanBypassCidrsJson())
        val cidrs = (0 until cidrsRaw.length()).map { i ->
            val o = cidrsRaw.getJSONObject(i)
            LanCidrItem(o.getString("cidr"), o.optInt("v", 4), o.optString("name"))
        }
        val cleanBypass = loaded.bypassIfacesRaw
            .split(Regex("[\\s,]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "tun+" }
            .joinToString(", ")
        _state.update {
            it.copy(
                stage = AppStage.Ready,
                isNonRoot = repo.isNonRoot(),
                strings = strings,
                profiles = loaded.profiles,
                activeConfig = loaded.activeConfig,
                settingsObj = settings,
                settingsRev = it.settingsRev + 1,
                customConfigText = loaded.customConfigText,
                hostsText = loaded.hostsFileText,
                hostsEntries = loaded.hostsEntries,
                ipHuntList = loaded.ipHuntList,
                ipHunterEnabled = loaded.ipHuntList.isNotBlank(),
                bypassIfaceEnabled = loaded.bypassIfaceEnabled,
                bypassIfacesRaw = cleanBypass,
                socksLoopbackSpec = repo.socksLoopback(),
                excludeList = loaded.excludeList,
                lanCidrs = cidrs
            )
        }
        refreshEngineStatus()
        refreshExternalSessionState()
        refreshUpdateInfo()
        _state.update { it.copy(trafficHistory = readTrafficHistory(it.trafficHistory.period)) }
        consumePendingSublistIfAny()
        consumePendingWork()
    }

    // ---------------------------------------------------------------- Toasts / Confirm / Navigation

    fun toast(text: String, kind: ToastKind = ToastKind.Success) {
        val id = toastSeq++
        _state.update { st -> st.copy(toasts = st.toasts.takeLast(2) + ToastMessage(id, text, kind)) }
        viewModelScope.launch {
            delay(3000)
            _state.update { st -> st.copy(toasts = st.toasts.filterNot { it.id == id }) }
        }
    }

    fun dismissToast(id: Long) {
        _state.update { st -> st.copy(toasts = st.toasts.filterNot { it.id == id }) }
    }

    fun askConfirm(
        message: String,
        okText: String = _state.value.strings["confirm_ok"],
        cancelText: String = _state.value.strings["confirm_cancel"],
        neutralText: String? = null,
        isDestructive: Boolean = false,
        onResult: (String) -> Unit
    ) {
        _state.update {
            it.copy(
                confirmDialog = ConfirmDialogState(
                    message = message,
                    okText = okText,
                    cancelText = cancelText,
                    neutralText = neutralText,
                    isDestructive = isDestructive,
                    onResult = { choice ->
                        _state.update { s -> s.copy(confirmDialog = null) }
                        onResult(choice)
                    }
                )
            )
        }
    }

    fun dismissConfirm() {
        _state.value.confirmDialog?.onResult?.invoke("cancel")
        _state.update { it.copy(confirmDialog = null) }
    }

    fun selectNavTab(tab: NavTab) {
        _state.update { it.copy(currentTab = tab, subpage = Subpage.None) }
        stopHotspotPolling()
        syncMonitorJobs()
    }

    fun selectMonitorSegment(seg: Int) {
        _state.update { it.copy(currentTab = NavTab.Monitor, monitorSegment = seg, subpage = Subpage.None) }
        stopHotspotPolling()
        syncMonitorJobs()
    }

    fun openSubpage(sub: Subpage) {
        _state.update { it.copy(subpage = sub) }
        if (sub != Subpage.NetworkSettings) stopHotspotPolling()
        syncMonitorJobs()
        when (sub) {
            Subpage.ProxyInfo -> refreshProxyInfo()
            Subpage.Routing -> {
                refreshGeoAssets()
                ensureInstalledAppsLoaded()
            }
            Subpage.ExcludeApps -> openExcludeApps()
            Subpage.NetworkSettings -> openNetworkSettings()
            Subpage.TrafficSettings -> refreshLocalAddresses()
            Subpage.AccessPermissions -> {
                refreshTrustedApps()
                refreshExternalSessionState()
            }
            Subpage.About -> loadAboutDonors()
            else -> Unit
        }
    }

    fun closeSubpage(): Boolean {
        if (_state.value.nodeEditor != null) {
            _state.update { it.copy(nodeEditor = null) }
            return true
        }
        if (_state.value.confirmDialog != null) {
            dismissConfirm()
            return true
        }
        if (_state.value.subpage != Subpage.None) {
            _state.update { it.copy(subpage = Subpage.None) }
            stopHotspotPolling()
            syncMonitorJobs()
            return true
        }
        if (_state.value.currentTab != NavTab.Home) {
            selectNavTab(NavTab.Home)
            return true
        }
        return false
    }

    fun setUiForeground(foreground: Boolean) {
        if (uiForeground == foreground) return
        uiForeground = foreground
        syncMonitorJobs()
    }

    private fun syncMonitorJobs() {
        val s = _state.value
        val readyScreen = uiForeground && s.stage == AppStage.Ready && s.subpage == Subpage.None
        val needTraffic = readyScreen && (
            (s.currentTab == NavTab.Monitor && s.monitorSegment == 0) ||
                (s.currentTab == NavTab.Home && s.engineStatus == EngineStatus.Running)
            )
        if (needTraffic) startTrafficPolling() else stopTrafficPolling(clearRates = s.engineStatus != EngineStatus.Running)
        val activeMon = readyScreen && s.currentTab == NavTab.Monitor
        if (activeMon && s.monitorSegment == 1) {
            if (!s.latencyEnabled) toggleLatencyMonitor(true) else syncLatencyMonitor()
        } else {
            stopLatencyMonitor()
        }
        if (activeMon && s.monitorSegment == 2) startLogPolling() else stopLogPolling()
    }

    // ---------------------------------------------------------------- Engine Control & Active Node

    fun activeNodeSummary(): Triple<String, String, String> {
        val s = _state.value
        if (s.extSession.active) {
            return Triple("EXT", s.extSession.name.ifEmpty { s.strings["ext_unnamed"] }, s.extSession.callerLabel.ifEmpty { "External" })
        }
        if (s.settingsObj.optBoolean("proMode", false)) {
            return Triple("PRO", s.strings["status_node_pro"], s.strings["pro_title"])
        }
        val act = s.activeConfig ?: return Triple("DIR", s.strings["builtin_direct_name"], s.strings["builtin_direct_meta"])
        val sep = act.indexOf(':')
        if (sep <= 0) return Triple("DIR", s.strings["builtin_direct_name"], s.strings["builtin_direct_meta"])
        val cat = act.substring(0, sep)
        val id = act.substring(sep + 1)
        val node = s.profiles[cat]?.nodes?.find { it.id == id }
            ?: return Triple("DIR", s.strings["builtin_direct_name"], s.strings["builtin_direct_meta"])
        val code = when {
            node.isChain -> "CHN"
            node.isGroup -> "GRP"
            else -> node.protocol.uppercase(Locale.ROOT).take(4).ifEmpty { "SRV" }
        }
        val meta = when {
            node.isChain -> "CHAIN · $cat"
            node.isGroup -> {
                val g = repo.parsePolicyGroups(s.settingsObj).find { it.id == node.id }
                g?.let { "${it.type} · ${it.mode}" } ?: cat
            }
            else -> "${node.protocol.uppercase(Locale.ROOT)} · ${node.address}:${node.port}"
        }
        return Triple(code, node.name.ifEmpty { node.address }, meta)
    }

    fun activeNodeFlag(): String {
        val s = _state.value
        val act = s.activeConfig ?: return ""
        val sep = act.indexOf(':')
        if (sep <= 0) return ""
        return s.profiles[act.substring(0, sep)]?.nodes?.find { it.id == act.substring(sep + 1) }?.loc.orEmpty()
    }

    fun refreshEngineStatus() {
        if (_state.value.stage != AppStage.Ready) return
        viewModelScope.launch {
            val label = activeNodeSummary().second
            val st = repo.queryEngineStatus(label)
            _state.update { it.copy(engineStatus = st) }
            syncMonitorJobs()
        }
    }

    fun togglePower(activity: Activity?) {
        val s = _state.value
        if (s.engineStatus == EngineStatus.Pending) return
        if (s.engineStatus == EngineStatus.Running) {
            if (s.extSession.active) {
                endExternalSession()
                return
            }
            _state.update { it.copy(engineStatus = EngineStatus.Pending) }
            viewModelScope.launch {
                repo.proxyControl(activity, "stop")
                pollStatusUntil("stopped")
            }
        } else {
            _state.update { it.copy(engineStatus = EngineStatus.Pending) }
            viewModelScope.launch {
                if (s.extSession.active) {
                    withContext(Dispatchers.IO) { ExternalSession.end(app) }
                    refreshExternalSessionState()
                }
                val res = repo.buildAndWriteActiveConfig(s.activeConfig, s.profiles, s.settingsObj, s.customConfigText)
                if (!res.ok) {
                    toast(s.strings.t("toast_config_invalid", "reason" to res.error), ToastKind.Error)
                    refreshEngineStatus()
                    return@launch
                }
                if (!repo.isNonRoot()) repo.proxyControl(activity, "reapply")
                val (code, err) = repo.proxyControl(activity, "start")
                if (code != 0 && err.isNotEmpty() && repo.isNonRoot()) {
                    toast(err, ToastKind.Error)
                }
                pollStatusUntil("running")
            }
        }
    }

    private suspend fun pollStatusUntil(target: String) {
        val label = activeNodeSummary().second
        repeat(10) {
            val st = repo.queryEngineStatus(label)
            _state.update { it.copy(engineStatus = st) }
            syncMonitorJobs()
            val matched = (target == "running" && st == EngineStatus.Running) || (target == "stopped" && st != EngineStatus.Running)
            if (matched) return
            if (st == EngineStatus.Crashed) {
                toast(_state.value.strings["toast_xray_core_crash"], ToastKind.Error)
                return
            }
            delay(800)
        }
    }

    fun selectNode(activity: Activity?, category: String, nodeId: String) {
        val s = _state.value
        val node = s.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        viewModelScope.launch {
            val compiled = repo.buildAndWriteActiveConfig("$category:$nodeId", s.profiles, s.settingsObj, s.customConfigText)
            if (!compiled.ok) {
                toast(s.strings.t("toast_config_invalid", "reason" to compiled.error), ToastKind.Error)
                return@launch
            }
            val (plainVless, plainTrojan) = compiler.isPlainUriWarnings(node.rawUri)
            val msg = when {
                plainVless -> s.strings.t("warn_plain_vless", "name" to node.name)
                plainTrojan -> s.strings.t("warn_plain_trojan", "name" to node.name)
                else -> s.strings.t("confirm_connect_node", "name" to node.name)
            }
            val okLabel = if (plainVless || plainTrojan) s.strings["warn_plain_vless_ok"] else s.strings["confirm_ok"]
            askConfirm(msg, okText = okLabel) { choice ->
                if (choice != "ok") return@askConfirm
                viewModelScope.launch {
                    val key = "$category:$nodeId"
                    _state.update { it.copy(activeConfig = key) }
                    repo.saveActiveConfig(key)
                    if (s.extSession.active) {
                        toast(s.strings["ext_select_deferred"], ToastKind.Info)
                        return@launch
                    }
                    applyConfigAndReloadIfRunning(activity)
                }
            }
        }
    }

    fun selectDirectNode(activity: Activity?) {
        val s = _state.value
        if (s.activeConfig == null) return
        askConfirm(s.strings["confirm_connect_direct"]) { choice ->
            if (choice != "ok") return@askConfirm
            viewModelScope.launch {
                _state.update { it.copy(activeConfig = null) }
                repo.saveActiveConfig(null)
                applyConfigAndReloadIfRunning(activity)
            }
        }
    }

    private suspend fun applyConfigAndReloadIfRunning(activity: Activity?, forceRestart: Boolean = false) {
        val s = _state.value
        val res = repo.buildAndWriteActiveConfig(s.activeConfig, s.profiles, s.settingsObj, s.customConfigText)
        if (!res.ok) {
            toast(s.strings.t("toast_config_invalid", "reason" to res.error), ToastKind.Error)
            return
        }
        val st = repo.queryEngineStatus(activeNodeSummary().second)
        if (st == EngineStatus.Running) {
            _state.update { it.copy(engineStatus = EngineStatus.Pending) }
            repo.proxyControl(activity, if (forceRestart) "restart" else "reload")
            pollStatusUntil("running")
        }
    }

    // ---------------------------------------------------------------- Import, Subscriptions & Categories

    fun setSearchQuery(q: String) {
        _state.update { it.copy(searchQuery = q) }
    }

    fun toggleCategoryExpanded(cat: String) {
        _state.update { st ->
            val next = if (cat in st.expandedCategories) st.expandedCategories - cat else st.expandedCategories + cat
            st.copy(expandedCategories = next)
        }
    }

    fun importFromClipboard() {
        val text = repo.readClipboard().trim()
        if (text.isEmpty()) {
            toast(_state.value.strings["toast_clipboard_empty"], ToastKind.Error)
            return
        }
        importRawInput(text)
    }

    fun importRawInput(inputRaw: String) {
        val input = inputRaw.trim()
        if (input.isEmpty()) {
            toast(_state.value.strings["toast_empty_import"], ToastKind.Error)
            return
        }
        if (input.startsWith("http://", ignoreCase = true) || input.startsWith("https://", ignoreCase = true)) {
            val host = runCatching { Uri.parse(input).host.orEmpty() }.getOrDefault("").ifEmpty { "Subscription" }
            val existing = _state.value.profiles.entries.find { it.value.url.equals(input, ignoreCase = true) }?.key
            if (existing != null) {
                askConfirm(_state.value.strings.t("confirm_refresh_sub", "name" to existing), okText = _state.value.strings["menu_reload"]) { c ->
                    if (c == "ok") reloadSubscription(existing)
                }
            } else {
                val catName = freeCategoryName(host)
                fetchSubscription(catName, input, isReload = false)
            }
            return
        }
        viewModelScope.launch {
            val existing = _state.value.profiles["Manual"]?.nodes?.map { it.id }?.toSet().orEmpty()
            val nodes = repo.parseNodesFromText(input, existing)
            if (nodes.isEmpty()) {
                toast(_state.value.strings["toast_no_configs_extracted"], ToastKind.Error)
                return@launch
            }
            appendNodesToCategory("Manual", nodes, url = null, isReload = false)
        }
    }

    private fun freeCategoryName(base: String): String {
        val cur = _state.value.profiles
        if (base !in cur && base !in _state.value.fetchingCategories) return base
        var i = 2
        while ("$base ($i)" in cur) i++
        return "$base ($i)"
    }

    fun reloadSubscription(category: String) {
        val cat = _state.value.profiles[category] ?: return
        val url = cat.url ?: run {
            toast(_state.value.strings["toast_no_sub_url"], ToastKind.Info)
            return
        }
        fetchSubscription(category, url, isReload = true)
    }

    private fun fetchSubscription(category: String, url: String, isReload: Boolean) {
        if (category in _state.value.fetchingCategories) return
        val curCat = _state.value.profiles[category]
        if (curCat?.insecure == true) {
            toast(_state.value.strings["toast_sub_insecure_warn"], ToastKind.Info)
        }
        _state.update {
            it.copy(
                fetchingCategories = it.fetchingCategories + category,
                expandedCategories = it.expandedCategories + category
            )
        }
        viewModelScope.launch {
            val socks = if (_state.value.engineStatus == EngineStatus.Running) repo.socksLoopback() else ""
            val res = repo.fetchSubscription(
                url = url,
                userAgent = curCat?.userAgent.orEmpty(),
                allowInsecure = curCat?.insecure == true,
                socks = socks
            )
            _state.update { it.copy(fetchingCategories = it.fetchingCategories - category) }
            if (!res.ok) {
                toast(_state.value.strings["toast_fetch_failed"] + if (res.error.isNotEmpty()) " — ${res.error}" else "", ToastKind.Error)
                return@launch
            }
            if (res.nodes.isEmpty()) {
                toast(_state.value.strings["toast_no_configs_extracted"], ToastKind.Error)
                return@launch
            }
            appendNodesToCategory(category, res.nodes, url = url, isReload = isReload, usage = res.usage)
        }
    }

    private suspend fun appendNodesToCategory(
        category: String,
        incoming: List<NodeItem>,
        url: String?,
        isReload: Boolean,
        usage: SubUsage? = null
    ) {
        val oldMap = LinkedHashMap(_state.value.profiles)
        val existingCat = oldMap[category] ?: CategoryGroup(name = category, url = url)
        val preservedFlags = existingCat.nodes.associate { it.id to (it.loc to it.locFail) }
        val baseNodes = if (isReload) existingCat.nodes.filter { it.isGroup } else existingCat.nodes
        val dedup = existingCat.dedup
        val existingKeys = if (dedup) baseNodes.map { compiler.buildNodeKey(nodeToJson(it)) }.toHashSet() else hashSetOf()
        val finalList = baseNodes.toMutableList()
        var added = 0
        for (n in incoming) {
            val key = compiler.buildNodeKey(nodeToJson(n))
            if (dedup && key in existingKeys) continue
            val fl = preservedFlags[n.id]
            val fixed = if (fl != null && fl.first.isNotEmpty()) n.copy(loc = fl.first, locFail = fl.second) else n
            finalList.add(fixed)
            if (dedup) existingKeys.add(key)
            added++
        }
        val updatedCat = existingCat.copy(
            url = url ?: existingCat.url,
            usage = usage ?: if (isReload) null else existingCat.usage,
            nodes = finalList
        )
        oldMap[category] = updatedCat
        _state.update {
            it.copy(
                profiles = oldMap,
                expandedCategories = it.expandedCategories + category
            )
        }
        repo.saveProfiles(oldMap)
        if (isReload) {
            toast(_state.value.strings.t("toast_reload_success", "count" to finalList.size, "cat" to category))
        } else {
            toast(_state.value.strings.t("toast_imported_count", "count" to added, "cat" to category))
        }
        if (_state.value.autoFlagEnabled) {
            launchCategoryFlagLookup(category, onlyMissing = true)
        }
    }

    fun deduplicateCategory(category: String) {
        viewModelScope.launch {
            val map = LinkedHashMap(_state.value.profiles)
            val cat = map[category] ?: return@launch
            val seen = HashSet<String>()
            val kept = ArrayList<NodeItem>()
            var removed = 0
            for (n in cat.nodes) {
                if (n.isGroup) {
                    kept.add(n); continue
                }
                val k = compiler.buildNodeKey(nodeToJson(n))
                if (seen.add(k)) kept.add(n) else removed++
            }
            map[category] = cat.copy(nodes = kept)
            _state.update { it.copy(profiles = map) }
            repo.saveProfiles(map)
            toast(_state.value.strings.t("toast_dedup_done", "removed" to removed, "total" to kept.size), if (removed > 0) ToastKind.Success else ToastKind.Info)
        }
    }

    fun moveCategory(category: String, delta: Int) {
        val keys = _state.value.profiles.keys.toMutableList()
        val idx = keys.indexOf(category)
        val nextIdx = idx + delta
        if (idx < 0 || nextIdx !in keys.indices) return
        keys.removeAt(idx)
        keys.add(nextIdx, category)
        val nextMap = LinkedHashMap<String, CategoryGroup>()
        for (k in keys) _state.value.profiles[k]?.let { nextMap[k] = it }
        _state.update { it.copy(profiles = nextMap) }
        viewModelScope.launch { repo.saveProfiles(nextMap) }
    }

    fun moveNodeOrder(category: String, nodeId: String, delta: Int) {
        val map = LinkedHashMap(_state.value.profiles)
        val cat = map[category] ?: return
        val list = cat.nodes.toMutableList()
        val idx = list.indexOfFirst { it.id == nodeId }
        val nextIdx = idx + delta
        if (idx < 0 || nextIdx !in list.indices) return
        val item = list.removeAt(idx)
        list.add(nextIdx, item)
        map[category] = cat.copy(customOrder = true, nodes = list)
        _state.update { it.copy(profiles = map) }
        viewModelScope.launch { repo.saveProfiles(map) }
    }

    fun createEmptyCategory(nameRaw: String) {
        val name = nameRaw.trim()
        if (name.isEmpty() || name.contains(':')) {
            toast(_state.value.strings["toast_category_bad_name"], ToastKind.Error)
            return
        }
        if (name in _state.value.profiles) {
            toast(_state.value.strings["toast_category_exists"], ToastKind.Error)
            return
        }
        val map = LinkedHashMap(_state.value.profiles)
        map[name] = CategoryGroup(name = name, url = null, custom = true)
        _state.update { it.copy(profiles = map, expandedCategories = it.expandedCategories + name) }
        viewModelScope.launch { repo.saveProfiles(map) }
        toast(_state.value.strings.t("toast_category_created", "name" to name))
    }

    fun deleteCategory(category: String) {
        val count = _state.value.profiles[category]?.nodes?.size ?: 0
        askConfirm(_state.value.strings.t("confirm_delete_category", "name" to category, "count" to count), isDestructive = true) { c ->
            if (c != "ok") return@askConfirm
            viewModelScope.launch {
                val map = LinkedHashMap(_state.value.profiles)
                map.remove(category)
                var act = _state.value.activeConfig
                if (act != null && act.startsWith("$category:")) {
                    act = null
                    repo.saveActiveConfig(null)
                }
                _state.update { it.copy(profiles = map, activeConfig = act) }
                repo.saveProfiles(map)
            }
        }
    }

    fun editSubscriptionCategory(oldName: String, newNameRaw: String, newUrl: String, userAgent: String, dedup: Boolean, insecure: Boolean, autoUpdate: Boolean) {
        val newName = newNameRaw.trim()
        if (newName.isEmpty() || newName.contains(':')) {
            toast(_state.value.strings["toast_category_bad_name"], ToastKind.Error)
            return
        }
        val map = LinkedHashMap<String, CategoryGroup>()
        val targetCat = _state.value.profiles[oldName] ?: return
        val updated = targetCat.copy(
            name = newName,
            url = newUrl.trim().ifEmpty { null },
            userAgent = userAgent.trim(),
            dedup = dedup,
            insecure = insecure,
            autoUpdate = autoUpdate
        )
        for ((k, v) in _state.value.profiles) {
            if (k == oldName) map[newName] = updated else map[k] = v
        }
        var act = _state.value.activeConfig
        if (act != null && oldName != newName && act.startsWith("$oldName:")) {
            act = "$newName:${act.substringAfter(':')}"
            viewModelScope.launch { repo.saveActiveConfig(act) }
        }
        _state.update { it.copy(profiles = map, activeConfig = act) }
        viewModelScope.launch { repo.saveProfiles(map) }
    }

    fun addProviderCategory(urlRaw: String, nameRaw: String) {
        val url = urlRaw.trim()
        if (!url.startsWith("https://", ignoreCase = true)) {
            toast(_state.value.strings["toast_provider_bad_url"], ToastKind.Error)
            return
        }
        val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("").ifEmpty { "Provider" }
        val name = nameRaw.trim().ifEmpty { host }
        val unique = freeCategoryName(name)
        val map = LinkedHashMap(_state.value.profiles)
        map[unique] = CategoryGroup(name = unique, custom = true, website = url)
        _state.update { it.copy(profiles = map, expandedCategories = it.expandedCategories + unique) }
        viewModelScope.launch { repo.saveProfiles(map) }
        toast(_state.value.strings.t("toast_provider_created", "name" to unique))
    }

    fun openProviderWebsite(activity: Activity?, category: String) {
        val cat = _state.value.profiles[category] ?: return
        if (activity == null || cat.website.isEmpty()) return
        val arr = JSONArray()
        for (n in cat.nodes.filter { !it.isGroup }) {
            arr.put(JSONObject().apply {
                put("n", n.name); put("i", n.id); put("p", n.protocol)
                put("a", "${n.address}:${n.port}")
            })
        }
        ProviderBrowserActivity.start(activity, cat.website, category, arr.toString())
    }

    fun pinProviderShortcut(activity: Activity?, category: String) {
        val cat = _state.value.profiles[category] ?: return
        if (activity == null || cat.website.isEmpty()) return
        val ok = ProviderBrowserActivity.pinShortcut(activity, cat.website, category, cat.icon)
        if (!ok) toast(_state.value.strings["toast_provider_pin_unsupported"], ToastKind.Info)
    }

    fun deleteNode(category: String, nodeId: String) {
        val node = _state.value.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        askConfirm(_state.value.strings.t("confirm_delete_node", "name" to node.name), isDestructive = true) { c ->
            if (c != "ok") return@askConfirm
            viewModelScope.launch {
                val map = LinkedHashMap(_state.value.profiles)
                val cat = map[category] ?: return@launch
                map[category] = cat.copy(nodes = cat.nodes.filterNot { it.id == nodeId })
                var act = _state.value.activeConfig
                if (act == "$category:$nodeId") {
                    act = null
                    repo.saveActiveConfig(null)
                }
                _state.update { it.copy(profiles = map, activeConfig = act) }
                repo.saveProfiles(map)
            }
        }
    }

    fun moveNodeToCategory(fromCategory: String, nodeId: String, targetCategory: String, createNewName: String? = null) {
        val dest = createNewName?.trim()?.takeIf { it.isNotEmpty() } ?: targetCategory
        if (dest.isEmpty() || dest.contains(':')) {
            toast(_state.value.strings["toast_category_bad_name"], ToastKind.Error)
            return
        }
        val map = LinkedHashMap(_state.value.profiles)
        val srcCat = map[fromCategory] ?: return
        val node = srcCat.nodes.find { it.id == nodeId } ?: return
        if (fromCategory == dest) return
        map[fromCategory] = srcCat.copy(nodes = srcCat.nodes.filterNot { it.id == nodeId })
        val dstCat = map[dest] ?: CategoryGroup(name = dest, custom = true)
        map[dest] = dstCat.copy(nodes = dstCat.nodes + node)
        var act = _state.value.activeConfig
        if (act == "$fromCategory:$nodeId") {
            act = "$dest:$nodeId"
            viewModelScope.launch { repo.saveActiveConfig(act) }
        }
        _state.update { it.copy(profiles = map, activeConfig = act, expandedCategories = it.expandedCategories + dest) }
        viewModelScope.launch { repo.saveProfiles(map) }
        toast(_state.value.strings.t("toast_node_moved", "cat" to dest))
    }

    fun copyNodeUri(category: String, nodeId: String) {
        val node = _state.value.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        repo.writeClipboard(node.rawUri)
        toast(_state.value.strings["toast_node_payload_copied"])
    }

    fun copyNodeFullConfig(category: String, nodeId: String) {
        val node = _state.value.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        viewModelScope.launch {
            val res = repo.buildAndWriteActiveConfig(null, mapOf(category to CategoryGroup(category, nodes = listOf(node))), _state.value.settingsObj, "")
            val comp = compiler.compileXray(node.rawUri, _state.value.settingsObj.toString(), "{}", repo.isNonRoot())
            if (!comp.ok) {
                toast(_state.value.strings["toast_node_config_gen_fail"], ToastKind.Error)
            } else {
                val pretty = runCatching { JSONObject(comp.config).toString(2) }.getOrDefault(comp.config)
                repo.writeClipboard(pretty)
                toast(_state.value.strings["toast_node_config_copied"])
            }
        }
    }

    // ---------------------------------------------------------------- Node Editor & Chain & Policy Groups

    fun openNodeEditor(category: String, nodeId: String) {
        val node = _state.value.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        viewModelScope.launch {
            val det = JSONObject(compiler.getFullNodeDetailsJson(nodeToJson(node)))
            _state.update {
                it.copy(nodeEditor = NodeEditorState(isNew = false, category = category, nodeId = nodeId, protocol = node.protocol, details = det))
            }
        }
    }

    fun openNewNodeEditor(protocol: String) {
        val proto = when (protocol) {
            "wg" -> "wireguard"; "hy2" -> "hysteria2"; "ss" -> "shadowsocks"; "socks5" -> "socks"; else -> protocol
        }
        val port = when (proto) {
            "wireguard" -> "51820"; "socks" -> "1080"; "http" -> "8080"; else -> "443"
        }
        val sec = if (proto == "hysteria2" || proto == "masque") "tls" else "none"
        val stub = NodeItem(id = "__new__", name = "", protocol = proto, address = "", port = port, security = sec, rawUri = "$proto://@:")
        viewModelScope.launch {
            val det = JSONObject(compiler.getFullNodeDetailsJson(nodeToJson(stub)))
            det.put("port", port)
            det.put("security", sec)
            _state.update {
                it.copy(nodeEditor = NodeEditorState(isNew = true, category = "Manual", nodeId = "__new__", protocol = proto, details = det))
            }
        }
    }

    fun generateWarpInEditor() {
        viewModelScope.launch {
            _state.update { it.copy(loadingMessage = _state.value.strings["btn_generate_warp_running"]) }
            val w = repo.generateWarpAccount()
            _state.update { it.copy(loadingMessage = null) }
            if (!w.ok) {
                toast(_state.value.strings["toast_warp_failed"], ToastKind.Error)
                return@launch
            }
            _state.update { st ->
                val ed = st.nodeEditor ?: return@update st
                val d = JSONObject(ed.details.toString()).apply {
                    put("address", w.endpointHost)
                    put("port", w.endpointPort)
                    put("wgSecretKey", w.privateKey)
                    put("wgPublicKey", w.publicKey)
                    put("wgPresharedKey", "")
                    put("wgReserved", w.reserved)
                    put("wgLocalAddress", w.localAddress)
                    put("wgMTU", w.mtu)
                    if (optString("name").isBlank()) put("name", "WARP")
                }
                st.copy(nodeEditor = ed.copy(details = d, isDirty = true))
            }
            toast(_state.value.strings["toast_warp_success"])
        }
    }

    fun saveNodeEditor(activity: Activity?, details: JSONObject, targetCategory: String) {
        val ed = _state.value.nodeEditor ?: return
        val s = _state.value.strings

        // FinalMask must be a JSON object when provided
        val rawFm = details.optString("finalMask", "").trim()
        val prepared = JSONObject(details.toString())
        if (rawFm.isNotEmpty()) {
            val validFm = runCatching { JSONObject(rawFm) }.getOrNull()
            if (validFm == null) {
                toast(s["toast_finalmask_invalid"], ToastKind.Error)
                return
            }
            prepared.put("finalMask", validFm.toString())
        }
        // MASQUE extra headers must also be a JSON object when provided
        if (ed.protocol == "masque") {
            val rawHdr = details.optString("masqueHeaders", "").trim()
            if (rawHdr.isNotEmpty()) {
                val validHdr = runCatching { JSONObject(rawHdr) }.getOrNull()
                if (validHdr == null) {
                    toast(s["toast_masque_headers_invalid"], ToastKind.Error)
                    return
                }
                prepared.put("masqueHeaders", validHdr.toString())
            }
        }

        viewModelScope.launch {
            val newUri = compiler.serializeNodeDetailsToUri(prepared.toString(), ed.protocol)
            val parsedJson = compiler.parseProxyUriJson(newUri)
            val parsedObj = parsedJson?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (parsedObj == null) {
                toast(s.t("toast_config_invalid", "reason" to "Invalid node"), ToastKind.Error)
                return@launch
            }
            val map = LinkedHashMap(_state.value.profiles)
            val dest = targetCategory.ifBlank { "Manual" }
            val prevNode = if (!ed.isNew) map[ed.category]?.nodes?.find { it.id == ed.nodeId } else null
            val storedSec = when (ed.protocol) {
                "shadowsocks" -> prepared.optString("ssMethod", "aes-256-gcm")
                "hysteria2", "masque" -> "tls"
                else -> parsedObj.optString("security", "none")
            }
            val nextAddr = parsedObj.optString("address")
            val nextPort = parsedObj.optString("port")
            val keptLoc = if (prevNode != null && prevNode.loc.isNotEmpty() && prevNode.address == nextAddr && prevNode.port == nextPort) {
                prevNode.loc
            } else ""
            val finalNode = NodeItem(
                id = if (ed.isNew) compiler.hashNodeId(parsedObj.toString(), JSONArray((map[dest]?.nodes.orEmpty()).map { it.id }).toString()) else ed.nodeId,
                name = parsedObj.optString("name"),
                protocol = parsedObj.optString("protocol"),
                address = nextAddr,
                port = nextPort,
                uuid = parsedObj.optString("uuid"),
                security = storedSec,
                rawUri = newUri,
                loc = keptLoc
            )
            if (ed.isNew) {
                val cat = map[dest] ?: CategoryGroup(name = dest, custom = dest != "Manual")
                map[dest] = cat.copy(nodes = cat.nodes + finalNode)
                toast(s["toast_new_node_saved"])
            } else {
                if (dest != ed.category) {
                    val src = map[ed.category]
                    if (src != null) map[ed.category] = src.copy(nodes = src.nodes.filterNot { it.id == ed.nodeId })
                    val dst = map[dest] ?: CategoryGroup(name = dest, custom = true)
                    map[dest] = dst.copy(nodes = dst.nodes + finalNode)
                } else {
                    val src = map[ed.category] ?: return@launch
                    map[ed.category] = src.copy(nodes = src.nodes.map { if (it.id == ed.nodeId) finalNode else it })
                }
            }
            var act = _state.value.activeConfig
            if (!ed.isNew && act == "${ed.category}:${ed.nodeId}" && dest != ed.category) {
                act = "$dest:${finalNode.id}"
                repo.saveActiveConfig(act)
            }
            _state.update {
                it.copy(
                    profiles = map,
                    activeConfig = act,
                    expandedCategories = it.expandedCategories + dest,
                    nodeEditor = null
                )
            }
            repo.saveProfiles(map)
            if (keptLoc.isEmpty()) launchCategoryFlagLookup(dest, onlyMissing = true)
            if (!ed.isNew && act == "$dest:${finalNode.id}") {
                applyConfigAndReloadIfRunning(activity)
            }
        }
    }

    fun closeNodeEditor() {
        _state.update { it.copy(nodeEditor = null) }
    }

    fun saveProxyChain(editingCategory: String?, editingNodeId: String?, nameRaw: String, hops: List<String>) {
        if (hops.size < 2) return
        viewModelScope.launch {
            val uri = compiler.buildChainUri(hops)
            val name = nameRaw.trim().ifEmpty { "Chain (${hops.size})" }
            val meta = "${hops.size} hops"
            val map = LinkedHashMap(_state.value.profiles)
            val catName = editingCategory ?: "Manual"
            val cat = map[catName] ?: CategoryGroup(name = catName, custom = catName != "Manual")
            if (editingNodeId == null) {
                val nid = "chain_${System.nanoTime()}"
                val node = NodeItem(id = nid, name = name, protocol = "chain", address = "chain", port = "${hops.size}", rawUri = uri)
                map[catName] = cat.copy(nodes = cat.nodes + node)
            } else {
                map[catName] = cat.copy(nodes = cat.nodes.map {
                    if (it.id == editingNodeId) it.copy(name = name, port = "${hops.size}", rawUri = uri) else it
                })
            }
            _state.update { it.copy(profiles = map, expandedCategories = it.expandedCategories + catName) }
            repo.saveProfiles(map)
            toast(_state.value.strings["toast_chain_saved"])
        }
    }

    fun savePolicyGroup(
        editingId: String?,
        name: String,
        type: String,
        mode: String,
        category: String,
        containerCategory: String,
        regex: String,
        members: List<String>
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            toast(_state.value.strings["toast_pg_name_required"], ToastKind.Error)
            return
        }
        val id = editingId ?: "pg_${java.lang.Long.toUnsignedString(System.nanoTime(), 36)}"
        val sObj = JSONObject(_state.value.settingsObj.toString())
        val groups = repo.parsePolicyGroups(sObj).toMutableList()
        val g = PolicyGroup(id = id, name = cleanName, type = type, mode = mode, category = category, regex = regex, nodes = members)
        val idx = groups.indexOfFirst { it.id == id }
        if (idx >= 0) groups[idx] = g else groups.add(g)
        val arr = JSONArray()
        for (item in groups) {
            arr.put(JSONObject().apply {
                put("id", item.id); put("name", item.name); put("type", item.type)
                put("mode", item.mode); put("category", item.category); put("regex", item.regex)
                put("nodes", JSONArray(item.nodes))
            })
        }
        sObj.put("policyGroups", arr)

        val map = LinkedHashMap(_state.value.profiles)
        val destCat = containerCategory.takeIf { it.isNotBlank() && it in map }
            ?: category.takeIf { it.isNotEmpty() && it in map }
            ?: "Manual"
        val cat = map[destCat] ?: CategoryGroup(name = destCat, custom = destCat != "Manual")
        val groupNode = NodeItem(id = id, name = cleanName, protocol = "group", address = type, port = mode, rawUri = "pgroup://$id", groupId = id)
        val existingIdx = cat.nodes.indexOfFirst { it.id == id }
        map[destCat] = if (existingIdx >= 0) cat.copy(nodes = cat.nodes.map { if (it.id == id) groupNode else it })
        else cat.copy(nodes = cat.nodes + groupNode)

        _state.update { it.copy(profiles = map, settingsObj = sObj, settingsRev = it.settingsRev + 1, expandedCategories = it.expandedCategories + destCat) }
        viewModelScope.launch {
            repo.saveSettingsJson(sObj.toString())
            repo.saveProfiles(map)
        }
        toast(_state.value.strings["toast_pg_saved"])
    }

    // ---------------------------------------------------------------- Probes

    fun runSingleNodeProbe(category: String, nodeId: String, mode: String) {
        val node = _state.value.profiles[category]?.nodes?.find { it.id == nodeId } ?: return
        if (node.isGroup) return
        val key = "$category:$nodeId"
        _state.update { it.copy(pings = it.pings + (key to PingResult("...", false, isMuted = true))) }
        viewModelScope.launch {
            val sObj = _state.value.settingsObj
            when (mode) {
                "tcp" -> {
                    val (res, _) = repo.probeTcpingNode(node, sObj)
                    _state.update { it.copy(pings = it.pings + (key to res)) }
                }
                "http" -> {
                    val (res, _) = repo.probeHttpNode(node, sObj, fallback = true)
                    _state.update { it.copy(pings = it.pings + (key to res)) }
                }
                "ip" -> {
                    val (ip, _) = repo.probeIpOrFlagNode(node, sObj, flagOnly = false)
                    _state.update { it.copy(pings = it.pings + (key to if (ip.isNotEmpty()) PingResult(ip, true) else PingResult("?", false))) }
                }
                "flag" -> {
                    val (loc, _) = repo.probeIpOrFlagNode(node, sObj, flagOnly = true)
                    if (loc.isNotEmpty()) updateNodeFlag(category, nodeId, loc)
                    toast(if (loc.isNotEmpty()) "${node.name}: ${loc.uppercase()}" else _state.value.strings["toast_fetch_failed"], if (loc.isNotEmpty()) ToastKind.Success else ToastKind.Error)
                }
            }
        }
    }

    fun runCategoryProbe(category: String, mode: String) {
        val nodes = _state.value.profiles[category]?.nodes?.filter { !it.isGroup }.orEmpty()
        if (nodes.isEmpty()) return
        toast("${_state.value.strings["menu_${if (mode == "tcp") "tcping" else if (mode == "http") "check_http" else "check_ip"}"]}: $category…", ToastKind.Info)
        viewModelScope.launch {
            val sem = Semaphore(8)
            val sObj = _state.value.settingsObj
            coroutineScope {
                nodes.map { node ->
                    async {
                        sem.withPermit {
                            val key = "$category:${node.id}"
                            _state.update { it.copy(pings = it.pings + (key to PingResult("...", false, isMuted = true))) }
                            val pr: PingResult = when (mode) {
                                "tcp" -> repo.probeTcpingNode(node, sObj).first
                                "http" -> repo.probeHttpNode(node, sObj).first
                                else -> {
                                    val p = repo.probeIpOrFlagNode(node, sObj, flagOnly = false)
                                    if (p.first.isNotEmpty()) PingResult(p.first, true) else PingResult("?", false)
                                }
                            }
                            _state.update { it.copy(pings = it.pings + (key to pr)) }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    fun launchCategoryFlagLookup(category: String, onlyMissing: Boolean = false) {
        val nodes = _state.value.profiles[category]?.nodes?.filter { !it.isGroup && (!onlyMissing || it.loc.isEmpty()) }.orEmpty()
        if (nodes.isEmpty()) return
        viewModelScope.launch {
            val sem = Semaphore(6)
            val sObj = _state.value.settingsObj
            coroutineScope {
                nodes.map { node ->
                    async {
                        sem.withPermit {
                            val (loc, _) = repo.probeIpOrFlagNode(node, sObj, flagOnly = true)
                            if (loc.isNotEmpty()) updateNodeFlag(category, node.id, loc)
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun updateNodeFlag(category: String, nodeId: String, loc: String) {
        val map = LinkedHashMap(_state.value.profiles)
        val cat = map[category] ?: return
        map[category] = cat.copy(nodes = cat.nodes.map { if (it.id == nodeId) it.copy(loc = loc) else it })
        _state.update { it.copy(profiles = map) }
        repo.saveProfiles(map)
    }

    // ---------------------------------------------------------------- Pro Mode

    fun setProMode(activity: Activity?, enabled: Boolean) {
        val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("proMode", enabled) }
        _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
        viewModelScope.launch {
            if (enabled && _state.value.customConfigText.isBlank()) {
                val tmpl = compiler.customConfigTemplate()
                _state.update { it.copy(customConfigText = tmpl) }
            }
            repo.saveSettingsJson(sObj.toString())
            toast(_state.value.strings[if (enabled) "toast_pro_on" else "toast_pro_off"])
            if (!enabled) applyConfigAndReloadIfRunning(activity)
        }
    }

    fun applyProConfig(activity: Activity?, text: String) {
        viewModelScope.launch {
            val (sa, sp) = repo.socksAddrPort()
            val v = compiler.validateProConfig(text, repo.isNonRoot(), sa, sp)
            if (!v.ok) {
                toast(_state.value.strings.t(v.errorKey.ifEmpty { "pro_err_json" }, "reason" to v.errorDetail), ToastKind.Error)
                return@launch
            }
            _state.update { it.copy(customConfigText = text) }
            val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("proMode", true) }
            _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
            repo.saveSettingsJson(sObj.toString())
            applyConfigAndReloadIfRunning(activity, forceRestart = true)
            toast(_state.value.strings["toast_pro_applied"])
        }
    }

    fun saveCustomConfigTextOnly(text: String) {
        _state.update { it.copy(customConfigText = text) }
        viewModelScope.launch {
            repo.writeTextAtomic(repo.configPath(), text)
            toast(_state.value.strings["toast_pro_valid"])
        }
    }

    fun validateProConfigNow(text: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val (sa, sp) = repo.socksAddrPort()
            val v = compiler.validateProConfig(text, repo.isNonRoot(), sa, sp)
            val msg = if (v.ok) _state.value.strings["toast_pro_valid"]
            else _state.value.strings.t(v.errorKey.ifEmpty { "pro_err_json" }, "reason" to v.errorDetail)
            onDone(v.ok, msg)
        }
    }

    fun loadProTemplate() {
        viewModelScope.launch {
            val tmpl = compiler.customConfigTemplate()
            _state.update { it.copy(customConfigText = tmpl) }
        }
    }

    // ---------------------------------------------------------------- Proxy Info

    fun refreshProxyInfo() {
        val st = _state.value
        if (st.engineStatus != EngineStatus.Running) {
            toast(st.strings["status_ip_not_running"], ToastKind.Error)
            return
        }
        val label = activeNodeSummary().second
        _state.update { it.copy(proxyInfo = it.proxyInfo.copy(node = label, isLoading = true, stateMessage = it.strings["pinfo_checking"], isError = false)) }
        viewModelScope.launch {
            val data = repo.fetchProxyInfo(label)
            _state.update { it.copy(proxyInfo = data.copy(isLoading = false)) }
        }
    }

    // ---------------------------------------------------------------- Traffic / Latency / Logs

    fun setTrafficDevicesMode(devices: Boolean) {
        _state.update { it.copy(trafficDevicesMode = devices) }
        prevTrafficTs = 0L
        prevTrafficTx = -1L
        prevTrafficRx = -1L
        prevTrafficSource = ""
        prevDevTs = 0L
        if (_state.value.currentTab == NavTab.Monitor && _state.value.monitorSegment == 0) {
            stopTrafficPolling()
            startTrafficPolling()
        }
    }

    fun selectTrafficHistoryPeriod(period: TrafficHistoryPeriod) {
        _state.update { it.copy(trafficHistory = readTrafficHistory(period)) }
    }

    fun clearTrafficHistory() {
        val appCtx = getApplication<Application>()
        TrafficHistoryStore.clear(appCtx)
        _state.update { st -> st.copy(trafficHistory = readTrafficHistory(st.trafficHistory.period)) }
        toast(_state.value.strings["toast_traffic_hist_cleared"], ToastKind.Info)
    }

    private fun readTrafficHistory(period: TrafficHistoryPeriod): TrafficHistorySummary {
        val snap = TrafficHistoryStore.snapshot(getApplication(), period.ordinal)
        val dayPts = snap.days.map { d ->
            TrafficDayPoint(
                dateKey = d.dateKey,
                dayLabel = d.dayLabel,
                downBytes = d.downBytes,
                upBytes = d.upBytes,
                isToday = d.isToday
            )
        }
        return TrafficHistorySummary(
            period = period,
            totalDown = snap.totalDown,
            totalUp = snap.totalUp,
            days = dayPts,
            peakBytes = snap.peakBytes,
            peakDayLabel = snap.peakDayLabel
        )
    }

    private fun isDevicesPollingActive(): Boolean {
        val s = _state.value
        return !repo.isNonRoot() && s.currentTab == NavTab.Monitor && s.monitorSegment == 0 && s.trafficDevicesMode
    }

    private fun startTrafficPolling() {
        if (trafficJob?.isActive == true) return
        _state.update { it.copy(trafficHistory = readTrafficHistory(it.trafficHistory.period)) }
        trafficJob = viewModelScope.launch {
            while (isActive) {
                pollTrafficSuspend()
                val cadenceMs = if (isDevicesPollingActive()) 2000L else 1000L
                delay(cadenceMs)
            }
        }
    }

    private fun stopTrafficPolling(clearRates: Boolean = false) {
        trafficJob?.cancel()
        trafficJob = null
        if (clearRates) {
            prevTrafficTs = 0L
            prevTrafficTx = -1L
            prevTrafficRx = -1L
            prevTrafficSource = ""
            _state.update {
                it.copy(
                    traffic = it.traffic.copy(
                        upRate = 0.0,
                        downRate = 0.0,
                        live = false
                    )
                )
            }
        }
    }

    fun pollTrafficOnce() {
        viewModelScope.launch { pollTrafficSuspend() }
    }

    private suspend fun pollTrafficSuspend() = trafficMutex.withLock {
        val now = System.currentTimeMillis()
        val s = _state.value.strings
        val pollDevices = isDevicesPollingActive()
        if (pollDevices != lastPolledDevices) {
            lastPolledDevices = pollDevices
            prevTrafficTs = 0L
            prevTrafficTx = -1L
            prevTrafficRx = -1L
            prevTrafficSource = ""
            prevDevTs = 0L
        }
        if (repo.isNonRoot()) {
            val raw = repo.pollTrafficNonRootJson()
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return@withLock
                val dt = if (prevTrafficTs > 0) (now - prevTrafficTs) / 1000.0 else 0.0
                val iface = o.optString("iface", "")
                val tx = o.optLong("tx", -1L)
                val rx = o.optLong("rx", -1L)
                val uidTx = o.optLong("uidTx", -1L)
                val uidRx = o.optLong("uidRx", -1L)
                var upRate = 0.0; var downRate = 0.0
                if (dt > 0 && tx >= 0 && prevTrafficTx >= 0 && tx >= prevTrafficTx) upRate = (tx - prevTrafficTx) / dt
                if (dt > 0 && rx >= 0 && prevTrafficRx >= 0 && rx >= prevTrafficRx) downRate = (rx - prevTrafficRx) / dt
                if (tx >= 0 && rx >= 0) {
                    prevTrafficTx = tx; prevTrafficRx = rx; prevTrafficTs = now
                    trafficHistUp.addLast(upRate); trafficHistDown.addLast(downRate)
                    while (trafficHistUp.size > 120) trafficHistUp.removeFirst()
                    while (trafficHistDown.size > 120) trafficHistDown.removeFirst()
                    if (iface.isNotEmpty()) {
                        TrafficHistoryStore.recordSample(getApplication(), "nonroot:$iface", tx, rx)
                    }
                }
                val peak = max(1.0, max(trafficHistUp.maxOrNull() ?: 0.0, trafficHistDown.maxOrNull() ?: 0.0))
                val note = if (iface.isEmpty()) s["traffic_vpn_off"]
                else if (tx < 0) s.t("traffic_unsupported", "iface" to iface)
                else s.t("traffic_note_nonroot", "iface" to iface)
                val histSnap = readTrafficHistory(_state.value.trafficHistory.period)
                _state.update {
                    it.copy(
                        trafficHistory = histSnap,
                        traffic = it.traffic.copy(
                            upTotal = max(0L, tx),
                            downTotal = max(0L, rx),
                            upRate = upRate,
                            downRate = downRate,
                            uidUpTotal = uidTx,
                            uidDownTotal = uidRx,
                            iface = iface,
                            note = note,
                            live = iface.isNotEmpty() && tx >= 0,
                            historyUp = trafficHistUp.toList(),
                            historyDown = trafficHistDown.toList(),
                            peakRate = peak,
                            devicesNote = s["traffic_ip_needs_root"]
                        )
                    )
                }
            } else if (!pollDevices) {
                val rootEngine = _state.value.settingsObj.optString("rootEngine", "tun")
                val sample = repo.pollTrafficTunnelRoot(rootEngine)
                if (sample.source != prevTrafficSource) {
                    prevTrafficTx = -1L
                    prevTrafficRx = -1L
                    prevTrafficTs = 0L
                    prevTrafficSource = sample.source
                }
                val tx = sample.tx
                val rx = sample.rx
                val haveTun = sample.live && tx >= 0L && rx >= 0L
                val dt = if (prevTrafficTs > 0) (now - prevTrafficTs) / 1000.0 else 0.0
                var upRate = 0.0; var downRate = 0.0
                if (haveTun && dt > 0 && prevTrafficTx >= 0 && tx >= prevTrafficTx) upRate = (tx - prevTrafficTx) / dt
                if (haveTun && dt > 0 && prevTrafficRx >= 0 && rx >= prevTrafficRx) downRate = (rx - prevTrafficRx) / dt
                if (haveTun) {
                    prevTrafficTx = tx; prevTrafficRx = rx; prevTrafficTs = now
                    trafficHistUp.addLast(upRate); trafficHistDown.addLast(downRate)
                    while (trafficHistUp.size > 120) trafficHistUp.removeFirst()
                    while (trafficHistDown.size > 120) trafficHistDown.removeFirst()
                    if (sample.source.isNotEmpty() && sample.source != "none") {
                        TrafficHistoryStore.recordSample(getApplication(), sample.source, tx, rx)
                    }
                }
                val peak = max(1.0, max(trafficHistUp.maxOrNull() ?: 0.0, trafficHistDown.maxOrNull() ?: 0.0))
                val note = if (haveTun) s.t("traffic_note_tun", "iface" to sample.iface)
                else s.t("traffic_iface_missing", "iface" to sample.iface)
                val histSnap = readTrafficHistory(_state.value.trafficHistory.period)
                _state.update {
                    it.copy(
                        trafficHistory = histSnap,
                        traffic = it.traffic.copy(
                            upTotal = max(0L, tx),
                            downTotal = max(0L, rx),
                            upRate = upRate,
                            downRate = downRate,
                            iface = sample.iface,
                            note = note,
                            live = haveTun,
                            historyUp = trafficHistUp.toList(),
                            historyDown = trafficHistDown.toList(),
                            peakRate = peak
                        )
                    )
                }
            } else {
                val dump = repo.pollTrafficDevicesRoot()
                if (dump.isBlank()) return@withLock
                val parsed = parseTrafficTextDump(dump, now, s)
                _state.update { st ->
                    val prevTun = st.traffic
                    val tunTx = if (parsed.tunTx >= 0L) parsed.tunTx else prevTun.upTotal
                    val tunRx = if (parsed.tunRx >= 0L) parsed.tunRx else prevTun.downTotal
                    st.copy(
                        traffic = prevTun.copy(
                            upTotal = max(0L, tunTx),
                            downTotal = max(0L, tunRx),
                            live = if (parsed.tunTx >= 0L && parsed.tunRx >= 0L) true else prevTun.live,
                            countingOn = parsed.countingOn,
                            iptError = parsed.iptError,
                            devices = parsed.devices,
                            devicesUpTotal = parsed.devicesUpTotal,
                            devicesDownTotal = parsed.devicesDownTotal,
                            devicesUpRate = parsed.devicesUpRate,
                            devicesDownRate = parsed.devicesDownRate,
                            unknownUp = parsed.otherUp,
                            unknownDown = parsed.otherDown,
                            limitAllBytes = parsed.limitAllBytes,
                            devicesNote = parsed.devicesNote
                        )
                    )
                }
            }
    }

    private data class ParsedTrafficDump(
        val tunTx: Long,
        val tunRx: Long,
        val countingOn: Boolean,
        val iptError: Boolean,
        val devices: List<TrafficDevice>,
        val devicesUpTotal: Long,
        val devicesDownTotal: Long,
        val devicesUpRate: Double,
        val devicesDownRate: Double,
        val otherUp: Long,
        val otherDown: Long,
        val limitAllBytes: Long,
        val devicesNote: String
    )

    private fun parseTrafficTextDump(raw: String, now: Long, s: MvStrings): ParsedTrafficDump {
        val macRegex = Regex("^[0-9a-f]{2}(:[0-9a-f]{2}){5}$")
        var tunTx = -1L; var tunRx = -1L
        var countingOn = true
        var iptErr = false
        var allUp = 0L; var allDown = 0L
        val ips = LinkedHashMap<String, Long>()
        val dips = LinkedHashMap<String, Long>()
        val selfSet = HashSet<String>()
        val blockedSet = HashSet<String>()
        val limitMap = HashMap<String, Long>()
        val quotaMap = HashMap<String, MutableMap<String, Long>>()

        for (rawLine in raw.lines()) {
            val p = rawLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (p.isEmpty()) continue
            when (p[0]) {
                "T" -> if (p.size >= 3) {
                    tunTx = p[1].toLongOrNull() ?: -1L
                    tunRx = p[2].toLongOrNull() ?: -1L
                }
                "O" -> if (p.size >= 2) countingOn = (p[1] == "1")
                "E" -> iptErr = true
                "R" -> if (p.size >= 4) {
                    val b = p[3].toLongOrNull()
                    if (b != null) {
                        if (p[1] == "*") allUp += b else ips[p[1]] = (ips[p[1]] ?: 0L) + b
                    }
                }
                "D" -> if (p.size >= 4) {
                    val b = p[3].toLongOrNull()
                    if (b != null) {
                        if (p[1] == "*") allDown += b else dips[p[1]] = (dips[p[1]] ?: 0L) + b
                    }
                }
                "S" -> if (p.size >= 2) selfSet.add(p[1])
                "M" -> if (p.size >= 3) {
                    macMemo[p[1]] = p[2].lowercase(Locale.ROOT)
                }
                "B" -> if (p.size >= 2) {
                    val m = p[1].lowercase(Locale.ROOT)
                    if (macRegex.matches(m)) blockedSet.add(m)
                }
                "L" -> if (p.size >= 3) {
                    val target = p[1].lowercase(Locale.ROOT)
                    val v = p[2].toLongOrNull() ?: 0L
                    if ((target == "*" || macRegex.matches(target)) && v > 0L) limitMap[target] = v
                }
                "Q" -> if (p.size >= 4) {
                    val fam = p[1]
                    val m = p[2].lowercase(Locale.ROOT)
                    val left = p[3].toLongOrNull()
                    if ((fam == "4" || fam == "6") && macRegex.matches(m) && left != null) {
                        quotaMap.getOrPut(m) { HashMap() }[fam] = left
                    }
                }
            }
        }

        val dt = if (prevDevTs > 0L) (now - prevDevTs) / 1000.0 else 0.0
        val allIps = (ips.keys + dips.keys).toCollection(LinkedHashSet())
        val groups = LinkedHashMap<String, TrafficDevice>()
        var knownUp = 0L; var knownDown = 0L
        val nextPrevMap = HashMap<String, Pair<Long, Long>>()

        for (ip in allIps) {
            val u = ips[ip] ?: 0L
            val d = dips[ip] ?: 0L
            knownUp += u
            knownDown += d
            nextPrevMap[ip] = u to d
            if (u <= 0L && d <= 0L) continue
            val isSelf = ip in selfSet
            val mac = if (isSelf) "" else macMemo[ip].orEmpty()
            val key = if (isSelf) "self" else if (mac.isNotEmpty()) "mac:$mac" else "ip:$ip"
            val prev = prevDevMap[ip]
            val ur = if (dt > 0.0 && prev != null && u >= prev.first) (u - prev.first) / dt else 0.0
            val dr = if (dt > 0.0 && prev != null && d >= prev.second) (d - prev.second) / dt else 0.0
            val cur = groups[key]
            groups[key] = if (cur == null) {
                TrafficDevice(key, isSelf, mac, listOf(ip), u, d, ur, dr)
            } else {
                cur.copy(ips = cur.ips + ip, upBytes = cur.upBytes + u, downBytes = cur.downBytes + d, upRate = cur.upRate + ur, downRate = cur.downRate + dr)
            }
        }
        val ctlMacs = (blockedSet + limitMap.keys.filter { it != "*" }).toCollection(LinkedHashSet())
        for (m in ctlMacs) {
            val key = "mac:$m"
            if (key !in groups) groups[key] = TrafficDevice(key, false, m, emptyList(), 0L, 0L, 0.0, 0.0)
        }
        prevDevMap = nextPrevMap
        prevDevTs = now

        val limitAll = limitMap["*"] ?: 0L
        val out = groups.values.map { dev ->
            val sortedIps = dev.ips.sortedWith(compareBy<String> { ':' in it }.thenBy { it })
            if (dev.mac.isEmpty()) dev.copy(ips = sortedIps)
            else {
                val own = limitMap[dev.mac] ?: 0L
                val lim = if (own > 0L) own else limitAll
                var used = 0L
                val q = quotaMap[dev.mac]
                if (lim > 0L && q != null) {
                    q.values.forEach { left -> used += max(0L, lim - left) }
                }
                dev.copy(
                    ips = sortedIps,
                    blocked = dev.mac in blockedSet,
                    limitBytes = lim,
                    limitByDefault = own == 0L && limitAll > 0L,
                    leftBytes = max(0L, lim - used)
                )
            }
        }.sortedByDescending { it.upBytes + it.downBytes }

        val otherUp = max(0L, allUp - knownUp)
        val otherDown = max(0L, allDown - knownDown)
        val totalUp = max(allUp, knownUp)
        val totalDown = max(allDown, knownDown)
        val sumUpRate = out.sumOf { it.upRate }
        val sumDownRate = out.sumOf { it.downRate }
        val note = when {
            !countingOn -> s["traffic_ip_stopped"]
            iptErr -> s["traffic_no_iptables"]
            else -> s["traffic_ip_note"]
        }
        return ParsedTrafficDump(
            tunTx = tunTx,
            tunRx = tunRx,
            countingOn = countingOn,
            iptError = iptErr,
            devices = out,
            devicesUpTotal = totalUp,
            devicesDownTotal = totalDown,
            devicesUpRate = sumUpRate,
            devicesDownRate = sumDownRate,
            otherUp = otherUp,
            otherDown = otherDown,
            limitAllBytes = limitAll,
            devicesNote = note
        )
    }

    fun runTrafficControl(verbAndArgs: String, okToastKey: String) {
        viewModelScope.launch {
            val ok = repo.trafficControlVerb(verbAndArgs)
            if (ok) {
                toast(_state.value.strings[okToastKey])
                if (verbAndArgs == "traffic_reset" || verbAndArgs.startsWith("traffic_reset_mac")) {
                    prevDevMap.clear(); prevDevTs = 0L
                }
                pollTrafficOnce()
            } else {
                toast(_state.value.strings["traffic_ctl_failed"], ToastKind.Error)
            }
        }
    }

    fun toggleLatencyMonitor(enabled: Boolean) {
        _state.update { it.copy(latencyEnabled = enabled) }
        if (enabled) syncLatencyMonitor() else stopLatencyMonitor()
    }

    private fun syncLatencyMonitor() {
        if (!_state.value.latencyEnabled) return
        if (latencyJob?.isActive == true) return
        latencyJob = viewModelScope.launch {
            if (!repo.isNonRoot()) {
                latencyMutex.withLock {
                    if (!isActive || !_state.value.latencyEnabled) return@withLock
                    repo.proxyControl(null, "start_monitor_latency")
                    rootLatencyActive = true
                }
                delay(900)
            }
            var tick = 0
            while (isActive && _state.value.latencyEnabled) {
                if (repo.isNonRoot()) {
                    val (ms, ifaces) = repo.pollLatencyNonRoot()
                    _state.update { st ->
                        val samples = (st.latencySamples + LatencySample(ms)).takeLast(60)
                        st.copy(latencySamples = samples, netIfaces = ifaces)
                    }
                } else {
                    val (hasResult, ms, ifaces) = repo.pollLatencyRoot()
                    if (hasResult || tick >= 2) {
                        _state.update { st ->
                            val samples = (st.latencySamples + LatencySample(ms)).takeLast(60)
                            st.copy(latencySamples = samples, netIfaces = ifaces)
                        }
                    } else {
                        _state.update { st -> st.copy(netIfaces = ifaces) }
                    }
                }
                tick++
                delay(2000)
            }
        }
    }

    private fun stopLatencyMonitor() {
        latencyJob?.cancel()
        latencyJob = null
        if (repo.isNonRoot()) {
            LatencyProbe.reset()
        } else if (rootLatencyActive) {
            viewModelScope.launch {
                latencyMutex.withLock {
                    if (rootLatencyActive && latencyJob?.isActive != true) {
                        repo.proxyControl(null, "stop_monitor_latency")
                        rootLatencyActive = false
                    }
                }
            }
        }
    }

    fun toggleIpHunter(enabled: Boolean, rawPrefixes: String) {
        val clean = rawPrefixes.split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(";")
        if (enabled && clean.isEmpty()) {
            _state.update { it.copy(ipHunterEnabled = false) }
            toast(_state.value.strings["toast_ip_hunter_invalid"], ToastKind.Error)
            return
        }
        _state.update { it.copy(ipHunterEnabled = enabled, ipHuntList = if (enabled) clean else it.ipHuntList) }
        viewModelScope.launch {
            if (enabled) {
                repo.saveIpHuntList(clean)
                toast(_state.value.strings["toast_ip_hunter_saved"])
                if (!repo.isNonRoot()) repo.proxyControl(null, "reset_mobile_network")
            } else {
                repo.saveIpHuntList("")
                toast(_state.value.strings["toast_ip_hunter_disabled"], ToastKind.Info)
            }
        }
    }

    fun saveIpHuntList(raw: String) {
        toggleIpHunter(_state.value.ipHunterEnabled, raw)
    }

    fun setLogFilter(filter: String) { _state.update { it.copy(logFilter = filter) } }
    fun changeLogFontSize(delta: Int) { _state.update { it.copy(logFontSizeSp = (it.logFontSizeSp + delta).coerceIn(8, 22)) } }
    fun toggleLogWrap() { _state.update { it.copy(logWrap = !it.logWrap) } }
    fun toggleLogTail() { _state.update { it.copy(logTail = !it.logTail) } }
    fun setLogAutoRefresh(on: Boolean) {
        _state.update { it.copy(logAutoRefresh = on) }
        syncMonitorJobs()
    }
    fun setLogInterval(ms: Int) {
        _state.update { it.copy(logIntervalMs = ms) }
        stopLogPolling()
        syncMonitorJobs()
    }
    fun setLogTailLimit(limit: Int) {
        _state.update { it.copy(logTailLimit = limit) }
        refreshLogsNow()
    }

    fun refreshLogsNow() {
        viewModelScope.launch {
            val lines = repo.readLogs(_state.value.logTailLimit)
            _state.update { it.copy(logs = lines) }
        }
    }

    fun clearXrayLogs() {
        viewModelScope.launch {
            if (repo.clearLogs()) {
                _state.update { it.copy(logs = emptyList()) }
                toast(_state.value.strings["toast_log_cleared"])
            }
        }
    }

    private fun startLogPolling() {
        refreshLogsNow()
        if (!_state.value.logAutoRefresh) return
        if (logJob?.isActive == true) return
        logJob = viewModelScope.launch {
            while (isActive && _state.value.logAutoRefresh) {
                delay(_state.value.logIntervalMs.toLong())
                val lines = repo.readLogs(_state.value.logTailLimit)
                _state.update { it.copy(logs = lines) }
            }
        }
    }

    private fun stopLogPolling() {
        logJob?.cancel()
        logJob = null
    }

    // ---------------------------------------------------------------- Settings Subpages

    fun saveTrafficSettings(activity: Activity?, updated: JSONObject) {
        _state.update { it.copy(settingsObj = updated, settingsRev = it.settingsRev + 1) }
        viewModelScope.launch {
            repo.saveSettingsJson(updated.toString())
            toast(_state.value.strings["toast_settings_saved"])
            applyConfigAndReloadIfRunning(activity, forceRestart = false)
        }
    }

    fun resetTrafficSettings(activity: Activity?) {
        askConfirm(_state.value.strings["confirm_reset_traffic"], isDestructive = true) { c ->
            if (c != "ok") return@askConfirm
            viewModelScope.launch {
                val def = JSONObject(compiler.defaultSettingsJson())
                val cur = JSONObject(_state.value.settingsObj.toString())
                val keys = listOf(
                    "loglevel", "sniffing", "routeOnly", "queryStrategy", "dnsViaProxy", "hijackDns",
                    "mux", "mux_connections", "fragment", "fragment_packets", "fragment_length",
                    "fragment_interval", "fragment_maxsplit", "auto_spoof_sni", "tcpFastOpen", "mtu",
                    "exposeSocks", "exposeSocksPort", "exposeSocksAuth", "exposeSocksUser", "exposeSocksPass",
                    "localDns", "fakeDnsLocal", "dnsPreset", "foreignDns", "directDns", "directDnsDomains",
                    "dnsOutboundDomain", "dnsDisableCache", "dnsServeStale", "dnsServeExpiredTTL",
                    "dnsDisableFallback", "dnsDisableFallbackIfMatch", "dnsParallelQuery",
                    "dnsUseSystemHosts", "dnsSystemResolveOutbound"
                )
                for (k in keys) if (def.has(k)) cur.put(k, def.get(k))
                cur.remove("preferIpv6")
                _state.update { it.copy(settingsObj = cur, settingsRev = it.settingsRev + 1) }
                repo.saveSettingsJson(cur.toString())
                toast(_state.value.strings["toast_settings_saved"])
                applyConfigAndReloadIfRunning(activity, forceRestart = false)
            }
        }
    }

    private fun openNetworkSettings() {
        viewModelScope.launch {
            val ifaces = repo.listUpstreamInterfacesFiltered()
            _state.update { it.copy(upstreamIfaces = ifaces) }
        }
        startHotspotPolling()
    }

    private fun startHotspotPolling() {
        if (hotspotJob?.isActive == true) return
        hotspotJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val s = parseShizukuState(ShizukuHotspot.info(app))
                _state.update { it.copy(shizukuState = s) }
                delay(3000)
            }
        }
    }

    private fun stopHotspotPolling() {
        hotspotJob?.cancel()
        hotspotJob = null
    }

    fun saveShizukuSharePrefs(usb: Boolean, auto: Boolean) {
        val next = JSONObject(_state.value.settingsObj.toString()).apply {
            put("shizukuShareWifi", true)
            put("shizukuShareUsb", usb)
            put("shizukuShareAuto", auto)
        }
        _state.update { it.copy(settingsObj = next, settingsRev = it.settingsRev + 1) }
        viewModelScope.launch { repo.saveSettingsJson(next.toString()) }
    }

    fun saveNetworkSettings(activity: Activity?, updated: JSONObject, bypassEnabled: Boolean, bypassIfacesRaw: String) {
        val bypassVpn = updated.optBoolean("bypassVpnService", true)
        val sanitizedUser = bypassIfacesRaw
            .split(Regex("[\\s,]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "tun+" }
        val effectiveUser = if (bypassEnabled) sanitizedUser.ifEmpty { listOf("tailscale0", "wt0") } else emptyList()
        val finalBypass = (if (bypassVpn) listOf("tun+") else emptyList()) + effectiveUser
        val displayUser = (if (bypassEnabled) effectiveUser else sanitizedUser).joinToString(", ")
        _state.update {
            it.copy(
                settingsObj = updated,
                settingsRev = it.settingsRev + 1,
                bypassIfaceEnabled = bypassEnabled,
                bypassIfacesRaw = displayUser
            )
        }
        viewModelScope.launch {
            repo.saveSettingsJson(updated.toString())
            if (finalBypass.isEmpty()) repo.deleteFile("${repo.dataDir()}/bypassIface.txt")
            else repo.writeTextAtomic("${repo.dataDir()}/bypassIface.txt", finalBypass.joinToString(","))
            toast(_state.value.strings["toast_settings_saved"])
            applyConfigAndReloadIfRunning(activity, forceRestart = true)
        }
    }

    fun switchRunMode(activity: Activity?, nonRootTarget: Boolean) {
        val modeStr = if (nonRootTarget) RunMode.NONROOT else RunMode.ROOT
        if (modeStr == RunMode.get(app)) return
        viewModelScope.launch {
            _state.update { it.copy(loadingMessage = _state.value.strings["toast_reload_xray"]) }
            withContext(Dispatchers.IO) {
                if (RunMode.isNonRoot(app)) VpnController.stop()
                else RootShell.run("${RootShell.sq(ModuleInstaller.HELPER)} proxy_control stop", 30_000)
                RunMode.set(app, modeStr)
            }
            _state.update { it.copy(loadingMessage = null) }
            activity?.recreate()
        }
    }

    // ---- Routing Rules & Geo Assets

    fun saveRoutingRules(activity: Activity?, rules: List<RoutingRule>, domainStrategy: String? = null) {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(JSONObject().apply {
                put("remarks", r.remarks); put("locked", r.locked); put("domain", r.domain); put("ip", r.ip)
                put("port", r.port); put("sourceIP", r.sourceIP); put("sourcePort", r.sourcePort)
                put("protocol", r.protocol); put("network", r.network)
                put("process", JSONArray(r.process))
                put("outboundTag", r.outboundTag); put("enabled", r.enabled)
                if (r.subscriptionId.isNotEmpty()) put("subscriptionId", r.subscriptionId)
                if (r.nodeId.isNotEmpty()) put("nodeId", r.nodeId)
                if (r.ext) put("ext", true)
            })
        }
        val sObj = JSONObject(_state.value.settingsObj.toString()).apply {
            put("routingRules", arr)
            if (domainStrategy != null) put("domainStrategy", domainStrategy)
        }
        _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
        viewModelScope.launch {
            repo.saveSettingsJson(sObj.toString())
            applyConfigAndReloadIfRunning(activity)
        }
    }

    fun resetRoutingPreset(activity: Activity?, preset: String) {
        viewModelScope.launch {
            val rulesJson = compiler.buildRoutingPresetJson(preset)
            val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("routingRules", JSONArray(rulesJson)) }
            _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
            repo.saveSettingsJson(sObj.toString())
            toast(_state.value.strings["toast_settings_saved"])
            applyConfigAndReloadIfRunning(activity)
        }
    }

    fun fetchRoutingPresetUrl(url: String, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loadingMessage = _state.value.strings["loading_please_wait"]) }
            val text = repo.fetchUrlText(url.trim())
            _state.update { it.copy(loadingMessage = null) }
            if (text.isNullOrBlank()) {
                toast(_state.value.strings["toast_fetch_failed"], ToastKind.Error)
            } else {
                toast(_state.value.strings["toast_rules_fetch_ok"])
                onLoaded(text)
            }
        }
    }

    fun refreshGeoAssets() {
        viewModelScope.launch {
            val items = repo.listGeoAssets()
            _state.update { it.copy(geoAssets = items) }
        }
    }

    fun removeGeoAsset(activity: Activity?, name: String) {
        askConfirm(_state.value.strings.t("geo_confirm_delete", "name" to name), isDestructive = true) { c ->
            if (c != "ok") return@askConfirm
            viewModelScope.launch {
                repo.removeGeoAsset(name)
                toast(_state.value.strings.t("geo_toast_deleted", "name" to name))
                refreshGeoAssets()
                if (_state.value.engineStatus == EngineStatus.Running) {
                    applyConfigAndReloadIfRunning(activity, forceRestart = true)
                }
            }
        }
    }

    fun renameGeoAsset(activity: Activity?, oldName: String, newName: String) {
        viewModelScope.launch {
            val (ok, msg) = repo.renameGeoAsset(oldName, newName)
            if (ok) {
                toast(_state.value.strings.t("geo_toast_renamed", "name" to msg))
                refreshGeoAssets()
                if (_state.value.engineStatus == EngineStatus.Running) applyConfigAndReloadIfRunning(activity, forceRestart = true)
            } else {
                toast(_state.value.strings["geo_$msg"], ToastKind.Error)
            }
        }
    }

    fun downloadGeoAsset(activity: Activity?, url: String, filename: String) {
        viewModelScope.launch {
            _state.update { it.copy(loadingMessage = _state.value.strings["geo_downloading"]) }
            val err = repo.downloadGeoAsset(url, filename)
            _state.update { it.copy(loadingMessage = null) }
            if (err == null) {
                toast(_state.value.strings["geo_toast_downloaded"])
                refreshGeoAssets()
                if (_state.value.engineStatus == EngineStatus.Running) applyConfigAndReloadIfRunning(activity, forceRestart = true)
            } else {
                toast(_state.value.strings.t("geo_toast_failed", "err" to err), ToastKind.Error)
            }
        }
    }

    // ---- Exclude Apps

    fun ensureInstalledAppsLoaded() {
        openExcludeApps()
    }

    private fun openExcludeApps() {
        if (_state.value.installedApps.isNotEmpty()) return
        _state.update { it.copy(appsLoading = true) }
        viewModelScope.launch {
            val apps = repo.loadInstalledApps()
            _state.update { it.copy(installedApps = apps, appsLoading = false) }
        }
    }

    fun saveExcludeAutoApply(on: Boolean) {
        val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("excludeAutoApply", on) }
        _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
        viewModelScope.launch { repo.saveSettingsJson(sObj.toString()) }
    }

    fun saveExcludeApps(activity: Activity?, enabled: Boolean, excluded: Set<String>) {
        val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("excludeApps", enabled) }
        _state.update {
            it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1, excludeList = excluded)
        }
        viewModelScope.launch {
            repo.saveSettingsJson(sObj.toString())
            val body = if (excluded.isEmpty()) "" else excluded.sorted().joinToString("\n") + "\n"
            repo.writeTextAtomic("${repo.dataDir()}/excludelist.txt", body)
            toast(_state.value.strings["toast_settings_saved"])
            applyConfigAndReloadIfRunning(activity, forceRestart = true)
        }
    }

    // ---- Custom Hosts

    fun reloadHostsFromDisk() {
        viewModelScope.launch {
            val text = repo.readTextFile("${repo.dataDir()}/hosts")
            val parsed = compiler.parseHostsEntries(text)
            _state.update { it.copy(hostsEntries = parsed, hostsText = text) }
            val pro = _state.value.settingsObj.optBoolean("proMode", false)
            val key = if (pro) "toast_hosts_reloaded_pro" else "toast_hosts_reloaded"
            toast(_state.value.strings.t(key, "count" to parsed.size))
        }
    }

    fun saveHostsEntries(activity: Activity?, entries: List<HostEntry>) {
        viewModelScope.launch {
            val text = compiler.serializeHostsEntries(entries)
            val sObj = JSONObject(_state.value.settingsObj.toString()).apply { put("customHosts", text) }
            _state.update {
                it.copy(hostsEntries = entries, hostsText = text, settingsObj = sObj, settingsRev = it.settingsRev + 1)
            }
            repo.writeTextAtomic("${repo.dataDir()}/hosts", text)
            repo.saveSettingsJson(sObj.toString())
            toast(_state.value.strings["toast_host_saved"])
            applyConfigAndReloadIfRunning(activity)
        }
    }

    fun importHostsText(activity: Activity?, rawText: String) {
        viewModelScope.launch {
            val parsed = compiler.parseHostsEntries(rawText)
            if (parsed.isEmpty()) {
                toast(_state.value.strings["toast_hosts_import_empty"], ToastKind.Error)
                return@launch
            }
            val map = _state.value.hostsEntries.associate { it.domain to it.ips.toMutableList() }.toMutableMap()
            for (e in parsed) {
                val cur = map.getOrPut(e.domain) { mutableListOf() }
                for (ip in e.ips) if (ip !in cur) cur.add(ip)
            }
            saveHostsEntries(activity, map.entries.map { HostEntry(it.key, it.value) })
        }
    }

    // ---------------------------------------------------------------- Appearance, Language & Wallpaper

    fun updateAppearance(transform: (MvAppearancePrefs) -> MvAppearancePrefs) {
        val next = transform(_state.value.appearance)
        AppPrefs.setJson(app, next.toJsonString())
        val bmp = if (next.bg && WallpaperStore.exists(app)) _state.value.wallpaperBitmap ?: WallpaperStore.loadBitmap(app) else null
        _state.update { it.copy(appearance = next, wallpaperBitmap = bmp) }
    }

    fun toggleLightDark() {
        val cur = _state.value.appearance
        val sysNight = AppPrefs.systemIsNight(app)
        val currentlyDark = cur.theme == "dark" || (cur.theme == "system" && sysNight)
        updateAppearance { it.copy(theme = if (currentlyDark) "light" else "dark") }
    }

    fun selectPresetColor(hex: String) {
        updateAppearance {
            if (hex.equals(MV_DEFAULT_SEED, ignoreCase = true)) it.copy(color = "default", seed = MV_DEFAULT_SEED)
            else it.copy(color = "custom", seed = hex.uppercase(Locale.ROOT))
        }
    }

    fun applyWallpaperFromUri(uri: Uri) {
        viewModelScope.launch {
            val bmpAndSeed = withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                    val seed = WallpaperStore.saveAndExtractSeed(app, raw)
                    raw.recycle()
                    WallpaperStore.loadBitmap(app) to seed
                }
            }
            if (bmpAndSeed == null || bmpAndSeed.first == null) {
                toast(_state.value.strings["err_bg_image"], ToastKind.Error)
                return@launch
            }
            val (bmp, seed) = bmpAndSeed
            val next = _state.value.appearance.copy(bg = true, bgSeed = seed.orEmpty())
            AppPrefs.setJson(app, next.toJsonString())
            _state.update { it.copy(appearance = next, wallpaperBitmap = bmp) }
        }
    }

    fun removeWallpaper() {
        WallpaperStore.clear(app)
        updateAppearance { it.copy(bg = false, bgTheme = false, bgSeed = "") }
    }

    fun setLanguage(langChoice: String) {
        val sObj = JSONObject(_state.value.settingsObj.toString())
        if (langChoice == "auto") sObj.remove("lang") else sObj.put("lang", langChoice)
        val strings = MvI18nStore.strings(app, if (langChoice == "auto") null else langChoice)
        _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1, strings = strings) }
        viewModelScope.launch { repo.saveSettingsJson(sObj.toString()) }
    }

    fun setAutoFlagEnabled(on: Boolean) {
        app.getSharedPreferences("mv_ui_prefs", Context.MODE_PRIVATE).edit().putBoolean("auto_flag", on).apply()
        _state.update { it.copy(autoFlagEnabled = on) }
    }

    fun setNotifTraffic(on: Boolean) {
        ProxyNotifier.setTrafficEnabled(app, on)
        _state.update { it.copy(notifTrafficEnabled = on) }
    }

    // ---------------------------------------------------------------- Remote WebUI, Shizuku, Updates & Backup

    fun refreshLocalAddresses() {
        viewModelScope.launch {
            val addrs = repo.listLocalAddresses()
            val lb = repo.socksLoopback()
            _state.update { it.copy(localAddresses = addrs, socksLoopbackSpec = lb) }
        }
    }

    fun rerollSocksLoopback(activity: Activity?) {
        askConfirm(_state.value.strings["confirm_socks_loopback_roll"]) { c ->
            if (c != "ok") return@askConfirm
            viewModelScope.launch {
                val next = repo.rerollSocksLoopback()
                val idx = next.lastIndexOf(':')
                val port = if (idx > 0) next.substring(idx + 1).toIntOrNull() else null
                if (idx <= 0 || port == null || port !in 1024..65535) {
                    toast(_state.value.strings["toast_socks_loopback_failed"], ToastKind.Error)
                    return@launch
                }
                compiler.syncSocksEndpoint(next.substring(0, idx), port)
                _state.update { it.copy(socksLoopbackSpec = next) }
                toast(_state.value.strings["toast_socks_loopback_rolled"])
                applyConfigAndReloadIfRunning(activity, forceRestart = true)
            }
        }
    }

    fun setAutoUpdateCheck(on: Boolean) {
        UpdateChecker.setAutoEnabled(app, on)
        _state.update { it.copy(updateStatus = it.updateStatus.copy(autoCheckEnabled = on)) }
    }

    fun refreshRemoteWebUi() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = RemoteWebSettings.get(app)
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return@launch
            val urls = ArrayList<String>()
            val arr = NetInfo.localAddresses(app)
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("addr")?.takeIf { it.isNotEmpty() }?.let { urls.add(it) }
            }
            _state.update {
                it.copy(
                    remoteWebUi = RemoteWebUiState(
                        available = true,
                        enabled = o.optBoolean("enabled", false),
                        bind = o.optString("bind", "0.0.0.0,::"),
                        port = o.optInt("port", 9090),
                        defaultPort = o.optInt("defaultPort", 9090),
                        user = o.optString("user", ""),
                        hasPassword = o.optBoolean("hasPassword", false),
                        mode = o.optString("mode", "nonroot"),
                        listening = o.optBoolean("listening", false),
                        log = o.optString("log", ""),
                        urls = urls
                    )
                )
            }
        }
    }

    fun saveRemoteWebUi(enabled: Boolean, bind: String, port: Int, user: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val payload = JSONObject().apply {
                put("enabled", enabled); put("bind", bind); put("port", port); put("user", user)
                if (password.isNotEmpty()) put("password", password)
            }
            val resp = JSONObject(RemoteWebSettings.apply(app, payload.toString()))
            if (resp.optBoolean("ok", false)) {
                toast(_state.value.strings["remote_saved"])
                refreshRemoteWebUi()
            } else {
                toast(resp.optString("error", "Error"), ToastKind.Error)
            }
        }
    }

    fun refreshUpdateInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            val info = runCatching { JSONObject(UpdateChecker.info(app)) }.getOrNull() ?: return@launch
            val cur = info.optJSONObject("current")
            val last = info.optJSONObject("last")
            val alwaysOn = AlwaysOn.state(app)
            val remote = runCatching { JSONObject(RemoteWebSettings.get(app)) }.getOrNull()
            _state.update {
                it.copy(
                    updateStatus = it.updateStatus.copy(
                        currentName = cur?.optString("name").orEmpty(),
                        currentCode = cur?.optInt("code", 0) ?: 0,
                        latestTag = last?.optString("version").orEmpty(),
                        latestCode = last?.optInt("versionCode", 0) ?: 0,
                        notes = last?.optString("changelogText").orEmpty(),
                        hasUpdate = last?.optBoolean("available", false) ?: false,
                        checkedAt = last?.optLong("checkedAt", 0L) ?: 0L,
                        autoCheckEnabled = UpdateChecker.autoEnabled(app)
                    ),
                    alwaysOnVpn = AlwaysOnVpnState(
                        available = repo.isNonRoot(),
                        known = alwaysOn.optBoolean("known", false),
                        alwaysOn = alwaysOn.optBoolean("alwaysOn", false),
                        lockdown = alwaysOn.optBoolean("lockdown", false)
                    ),
                    remoteWebUi = it.remoteWebUi.copy(
                        available = remote != null,
                        enabled = remote?.optBoolean("enabled", false) ?: false,
                        port = remote?.optInt("port", 9090) ?: 9090,
                        user = remote?.optString("user", "").orEmpty(),
                        hasPassword = remote?.optBoolean("hasPassword", false) ?: false,
                        listening = remote?.optBoolean("listening", false) ?: false
                    )
                )
            }
        }
    }

    fun checkForUpdatesManual() {
        _state.update { it.copy(updateStatus = it.updateStatus.copy(checking = true, error = "")) }
        viewModelScope.launch(Dispatchers.IO) {
            val res = UpdateChecker.check(app)
            _state.update { it.copy(updateStatus = it.updateStatus.copy(checking = false)) }
            if (!res.optBoolean("ok", false)) {
                val err = res.optString("error", "failed")
                _state.update { it.copy(updateStatus = it.updateStatus.copy(error = err)) }
                toast(_state.value.strings.t("update_failed", "error" to err), ToastKind.Error)
            } else {
                refreshUpdateInfo()
                if (!res.optBoolean("available", false)) {
                    toast(_state.value.strings["toast_update_uptodate"])
                }
            }
        }
    }

    fun startUpdateInstall() {
        ApkInstaller.start(app)
    }

    fun onApkEvent(json: String) {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return
        val stateStr = o.optString("state", "")
        val pct = o.optInt("percent", -1)
        _state.update {
            it.copy(
                updateStatus = it.updateStatus.copy(
                    downloading = stateStr == "downloading",
                    downloadPercent = pct,
                    apkState = stateStr,
                    error = o.optString("error", "")
                )
            )
        }
        if (stateStr == "error") toast(o.optString("error", "Update error"), ToastKind.Error)
    }

    fun openAlwaysOnSettings(activity: Activity?) {
        if (activity != null) AlwaysOn.openSettings(activity)
    }

    fun requestShizukuPermission() {
        runCatching { ShizukuHotspot.requestPermission() }
        refreshShizukuState()
    }

    fun openShizukuApp(activity: Activity?) {
        if (activity != null) runCatching { ShizukuHotspot.openShizuku(activity) }
    }

    fun refreshShizukuState() {
        viewModelScope.launch(Dispatchers.IO) {
            val s = parseShizukuState(ShizukuHotspot.info(app))
            _state.update { it.copy(shizukuState = s) }
        }
    }

    private suspend fun parseShizukuState(raw: String): ShizukuHotspotState {
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return ShizukuHotspotState()
        var off = runCatching {
            Settings.Global.getString(app.contentResolver, "tether_offload_disabled")?.trim()
        }.getOrNull().orEmpty()
        if (off.isEmpty() && !repo.isNonRoot()) {
            val r = repo.runRootShell("settings get global tether_offload_disabled 2>/dev/null", 4_000)
            off = r.out.trim().takeIf { it.isNotEmpty() && it != "null" } ?: "?"
        }
        return ShizukuHotspotState(
            supported = o.optBoolean("supported", false),
            sdk = o.optInt("sdk", 0),
            root = o.optBoolean("root", false),
            shizuku = o.optString("shizuku", "not_installed"),
            adbPaired = o.optBoolean("adbPaired", false),
            adbTcp = o.optBoolean("adbTcp", false),
            backend = o.optString("backend", ""),
            engineRunning = o.optBoolean("engineRunning", false),
            state = o.optString("state", "IDLE"),
            detail = o.optString("detail", ""),
            errorCode = o.optString("code", ""),
            iface = o.optString("interface", ""),
            clients = o.optInt("clientCount", 0),
            txBytes = o.optLong("bytesUp", 0L),
            rxBytes = o.optLong("bytesDown", 0L),
            busy = o.optBoolean("busy", false),
            tetherOffloadDisabled = off.ifEmpty { "?" }
        )
    }

    fun toggleShizukuHotspot(activity: Activity?, start: Boolean, wifi: Boolean, usb: Boolean) {
        if (activity == null) return
        if (start) {
            val opts = JSONObject().apply { put("wifi", wifi); put("usb", usb) }.toString()
            ShizukuHotspot.start(activity, opts) { code, _, err ->
                refreshShizukuState()
                if (code == 0) toast(_state.value.strings["toast_shizuku_started"])
                else {
                    val c = err.substringBefore('|', "failed").replace(Regex("[^a-z_]"), "")
                    val det = err.substringAfter('|', "")
                    val base = _state.value.strings["shizuku_err_${c.ifEmpty { "failed" }}"]
                    val msg = if (det.isNotEmpty()) "$base ($det)" else base
                    toast(msg, ToastKind.Error)
                }
            }
        } else {
            ShizukuHotspot.stop(activity) { _, _, _ ->
                refreshShizukuState()
                toast(_state.value.strings["toast_shizuku_stopped"])
            }
        }
        refreshShizukuState()
    }

    // ---- Backup & Restore + Export Logs

    fun buildBackupJson(scopes: Set<String>): String {
        val s = _state.value
        val out = JSONObject()
        out.put("format", "magic-v2ray-settings")
        out.put("version", 1)
        out.put("exported", java.time.Instant.now().toString())
        val scObj = JSONObject()
        fun advSubset(filter: (String) -> Boolean): JSONObject {
            val res = JSONObject()
            val ks = s.settingsObj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                if (filter(k)) res.put(k, s.settingsObj.get(k))
            }
            return res
        }
        if ("profiles" in scopes) {
            scObj.put("profiles", JSONObject().apply {
                put("profiles", repo.profilesToJsonObject(s.profiles))
                put("activeConfig", s.activeConfig ?: JSONObject.NULL)
            })
        }
        if ("traffic" in scopes) {
            scObj.put("traffic", JSONObject().put("adv", advSubset { k -> classifySettingKey(k) == "traffic" }))
        }
        if ("network" in scopes) {
            scObj.put("network", JSONObject().put("adv", advSubset { k -> classifySettingKey(k) == "network" }))
        }
        if ("dns" in scopes) {
            scObj.put("dns", JSONObject().put("adv", advSubset { k -> classifySettingKey(k) == "dns" }))
        }
        if ("routing" in scopes) {
            scObj.put("routing", JSONObject().put("adv", advSubset { k -> classifySettingKey(k) == "routing" }))
        }
        if ("hosts" in scopes) {
            scObj.put("hosts", JSONObject().apply {
                put("adv", advSubset { k -> classifySettingKey(k) == "hosts" })
                put("hostsText", s.hostsText)
            })
        }
        if ("exclude" in scopes) {
            scObj.put("exclude", JSONObject().apply {
                put("adv", advSubset { k -> classifySettingKey(k) == "exclude" })
                put("list", s.excludeList.joinToString("\n"))
            })
        }
        if ("appearance" in scopes) {
            scObj.put("appearance", JSONObject().apply {
                put("adv", advSubset { k -> k == "lang" })
                put("theme", JSONObject(s.appearance.toJsonString()))
            })
        }
        out.put("scopes", scObj)
        return out.toString(2)
    }

    fun applyBackupJson(activity: Activity?, rawText: String, selectedScopes: Set<String>) {
        val root = runCatching { JSONObject(rawText) }.getOrNull() ?: return
        val scObj = root.optJSONObject("scopes") ?: return
        viewModelScope.launch {
            val sObj = JSONObject(_state.value.settingsObj.toString())
            var touchedEngine = false
            for (scope in selectedScopes) {
                val d = scObj.optJSONObject(scope) ?: continue
                if (scope == "profiles") {
                    d.optJSONObject("profiles")?.let { pJson ->
                        val nextMap = LinkedHashMap<String, CategoryGroup>()
                        pJson.keys().forEachRemaining { catName ->
                            if (!catName.contains(':')) nextMap[catName] = parseCategoryFromBackup(catName, pJson.optJSONObject(catName))
                        }
                        val act = d.optString("activeConfig", "").takeIf { it.indexOf(':') > 0 }
                        _state.update { it.copy(profiles = nextMap, activeConfig = act) }
                        repo.saveProfiles(nextMap)
                        repo.saveActiveConfig(act)
                        touchedEngine = true
                    }
                } else {
                    d.optJSONObject("adv")?.let { adv ->
                        adv.keys().forEachRemaining { k ->
                            if (classifySettingKey(k) == scope) sObj.put(k, adv.get(k))
                        }
                        touchedEngine = true
                    }
                    if (scope == "hosts") {
                        d.optString("hostsText").takeIf { it.isNotEmpty() }?.let { ht ->
                            repo.writeTextAtomic("${repo.dataDir()}/hosts", ht)
                            val parsed = compiler.parseHostsEntries(ht)
                            _state.update { it.copy(hostsText = ht, hostsEntries = parsed) }
                        }
                    }
                    if (scope == "exclude") {
                        val listText = d.optString("list", "")
                        val set = listText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                        repo.writeTextAtomic("${repo.dataDir()}/excludelist.txt", if (set.isEmpty()) "" else set.joinToString("\n") + "\n")
                        _state.update { it.copy(excludeList = set) }
                    }
                    if (scope == "appearance") {
                        d.optJSONObject("theme")?.let { th ->
                            val prefs = MvAppearancePrefs.fromJsonString(th.toString())
                            AppPrefs.setJson(app, prefs.toJsonString())
                            _state.update { it.copy(appearance = prefs) }
                        }
                        _state.update { it.copy(strings = MvI18nStore.strings(app, sObj.optString("lang", ""))) }
                    }
                }
            }
            _state.update { it.copy(settingsObj = sObj, settingsRev = it.settingsRev + 1) }
            repo.saveSettingsJson(sObj.toString())
            if (touchedEngine) applyConfigAndReloadIfRunning(activity, forceRestart = true)
            toast(_state.value.strings["sio_toast_imported"])
        }
    }

    private fun parseCategoryFromBackup(name: String, o: JSONObject?): CategoryGroup {
        if (o == null) return CategoryGroup(name = name)
        val arr = o.optJSONArray("nodes") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val n = arr.optJSONObject(i) ?: return@mapNotNull null
            NodeItem(
                id = n.optString("id"), name = n.optString("name"), protocol = n.optString("protocol"),
                address = n.optString("address"), port = n.optString("port"), uuid = n.optString("uuid"),
                security = n.optString("security", "none"), rawUri = n.optString("rawUri"), loc = n.optString("loc")
            )
        }
        return CategoryGroup(
            name = name, id = o.optString("id"), url = if (o.isNull("url")) null else o.optString("url"),
            custom = o.optBoolean("custom", false), dedup = o.optBoolean("dedup", true),
            autoUpdate = o.optBoolean("autoUpdate", false), userAgent = o.optString("useragent", ""),
            insecure = o.optBoolean("insecure", false), nodes = list
        )
    }

    private fun classifySettingKey(k: String): String = when {
        k == "lang" -> "appearance"
        k == "routingRules" || k == "policyGroups" -> "routing"
        k == "customHosts" -> "hosts"
        k == "excludeApps" || k == "excludeAutoApply" -> "exclude"
        Regex("^(networkMode|allowTether|rootEngine|shizuku.*|bypass.*|upstreamIface|lanProxyCidrs|enableIPv6.*)$").matches(k) -> "network"
        Regex("^(dns.*|queryStrategy|hijackDns|localDns|fakeDnsLocal|foreignDns|directDns.*)$").matches(k) -> "dns"
        else -> "traffic"
    }

    fun exportAppLogs() {
        viewModelScope.launch {
            _state.update { it.copy(loadingMessage = _state.value.strings["toast_export_logs_busy"]) }
            val s = _state.value
            val summary = "mode=${if (s.isNonRoot) "nonroot" else "root"}\nactive=${s.activeConfig ?: "direct"}\nproMode=${s.settingsObj.optBoolean("proMode")}\n"
            val cfg = activeNodeSummary().let { "${it.first} | ${it.second} | ${it.third}" }
            val (ok, info) = repo.exportLogsZip(summary, cfg)
            _state.update { it.copy(loadingMessage = null) }
            if (ok) toast(_state.value.strings.t("toast_export_logs_ok", "path" to info))
            else toast(_state.value.strings.t("toast_export_logs_fail", "reason" to info), ToastKind.Error)
        }
    }

    fun clearAppAccessLogs(pkg: String) {
        repo.clearAppAccessLog(pkg)
        toast(_state.value.strings["applog_cleared"])
    }

    // ---------------------------------------------------------------- Access Permissions & External Sessions

    fun refreshTrustedApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = ExternalSession.trustedJson(app).toString()
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                TrustedAppItem(o.optString("pkg"), o.optString("label"), o.optLong("since", 0L), o.optBoolean("installed", true))
            }
            _state.update { it.copy(trustedApps = list) }
        }
    }

    fun revokeTrustedApp(pkg: String) {
        val displayName = _state.value.trustedApps.firstOrNull { it.pkg == pkg }?.label?.ifEmpty { pkg } ?: pkg
        viewModelScope.launch(Dispatchers.IO) {
            ExternalSession.untrust(app, pkg)
            refreshTrustedApps()
            toast(_state.value.strings.t("access_revoked", "name" to displayName))
        }
    }

    fun loadAppAccessLogs(pkg: String): List<AppLogItem> {
        val arr = ExternalAppLog.list(app, pkg)
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            AppLogItem(o.optLong("ts"), o.optString("k"), o.optString("d"))
        }
    }

    fun refreshExternalSessionState() {
        if (_state.value.stage != AppStage.Ready) return
        val o = ExternalSession.state(app)
        val ext = if (o.optBoolean("active", false)) {
            ExternalSessionState(
                active = true,
                name = o.optString("name", ""),
                uri = o.optString("uri", ""),
                caller = o.optString("caller", ""),
                callerLabel = o.optString("callerLabel", ""),
                exclude = o.optString("exclude", ""),
                wasRunning = o.optBoolean("wasRunning", false)
            )
        } else ExternalSessionState(active = false)
        _state.update { it.copy(extSession = ext) }
    }

    fun endExternalSession() {
        viewModelScope.launch(Dispatchers.IO) {
            ExternalSession.end(app)
            refreshExternalSessionState()
            refreshEngineStatus()
        }
    }

    fun respondPendingExternal(activity: Activity?, allow: Boolean, alwaysTrust: Boolean) {
        val req = _state.value.pendingExternal ?: return
        _state.update { it.copy(pendingExternal = null) }
        val rawReq = runCatching { JSONObject(req.requestJson) }.getOrElse { JSONObject() }
        val stageId = rawReq.optString("stageId", "")
        if (!allow) {
            if (stageId.isNotEmpty()) {
                viewModelScope.launch(Dispatchers.IO) { ExternalSession.discardStage(app, stageId) }
            }
            return
        }

        val silent = rawReq.optBoolean("approved", false)
        val nativeCaller = req.caller.isNotEmpty() && !req.fromBrowser
        val ov = rawReq.optJSONObject("overrides") ?: JSONObject()

        suspend fun notifyExt(text: String, isError: Boolean) {
            if (isError && nativeCaller) {
                ExternalAppLog.add(app, req.caller, ExternalAppLog.K_CONNECT_FAILED, text)
            }
            if (silent) {
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(app, text, android.widget.Toast.LENGTH_SHORT).show()
                }
            } else {
                toast(text, if (isError) ToastKind.Error else ToastKind.Success)
            }
        }

        fun isLocalAddr(address: String): Boolean {
            val a = address.trim().lowercase(Locale.ROOT).removeSurrounding("[", "]")
            if (a.isEmpty()) return false
            if (a == "localhost" || a == "::1" || a == "::" || a == "0.0.0.0" || a.startsWith("127.")) return true
            val arr = NetInfo.localAddresses(app)
            for (i in 0 until arr.length()) {
                if (arr.optJSONObject(i)?.optString("addr")?.lowercase(Locale.ROOT) == a) return true
            }
            return false
        }

        fun sanitizeOverridesForLog(src: JSONObject): JSONObject {
            val copy = JSONObject(src.toString())
            val rt = copy.optJSONObject("routing")
            val obs = rt?.optJSONArray("outbounds")
            if (obs != null) {
                val redacted = JSONArray()
                for (i in 0 until obs.length()) {
                    val ob = obs.optJSONObject(i) ?: continue
                    val u = ob.optString("uri", "").replace(Regex("^([A-Za-z][A-Za-z0-9+.-]*://).*$"), "$1***")
                    redacted.put(JSONObject().put("name", ob.optString("name")).put("uri", u))
                }
                rt.put("outbounds", redacted)
            }
            if (copy.toString().length <= 65536) return copy
            return JSONObject().apply {
                put("large", true)
                put("routingRules", rt?.optJSONArray("rules")?.length() ?: 0)
                put("hosts", copy.optJSONObject("hosts")?.optJSONObject("entries")?.length() ?: 0)
                put("assets", copy.optJSONArray("assets") ?: JSONArray())
            }
        }

        viewModelScope.launch {
            val s = _state.value.strings
            try {
                if (_state.value.settingsObj.optBoolean("proMode", false)) {
                    notifyExt(s["ext_err_promode"], true)
                    return@launch
                }
                if (alwaysTrust && req.canTrust && req.caller.isNotEmpty()) {
                    ExternalSession.trustApproved(app, rawReq)
                }

                val rawReqUri = req.uri.trim()
                val resolvedUri = if (rawReqUri.isNotEmpty() && ExternalNodes.hasNodeRefs(rawReqUri)) {
                    if (!nativeCaller) null
                    else withContext(Dispatchers.IO) { ExternalNodes.expandRefs(app, req.caller, rawReqUri) }
                } else rawReqUri

                if (resolvedUri == null) {
                    notifyExt(s["ext_err_nodeid"], true)
                    return@launch
                }

                val mergedSettingsJson = if (ov.length() > 0) {
                    compiler.mergeExternalSettings(_state.value.settingsObj.toString(), ov.toString())
                } else {
                    _state.value.settingsObj.toString()
                }
                val mergedSettingsObj = JSONObject(mergedSettingsJson)
                val mergedHosts = if (ov.optJSONObject("hosts") != null) {
                    compiler.mergeExternalHosts(_state.value.hostsText, ov.toString())
                } else {
                    _state.value.hostsText
                }

                var compileUri: String
                var rawUriForLog: String
                var extPolicyGroup: JSONObject? = null
                var entryHost = ""

                if (resolvedUri.isEmpty()) {
                    val act = _state.value.activeConfig
                    val sep = act?.indexOf(':') ?: -1
                    val node = if (sep > 0) {
                        _state.value.profiles[act!!.substring(0, sep)]?.nodes?.find { it.id == act.substring(sep + 1) }
                    } else null
                    if (node?.isGroup == true) {
                        val g = repo.parsePolicyGroups(mergedSettingsObj).find { it.id == node.id }
                        val members = g?.let { repo.resolveGroupMembers(it, _state.value.profiles) }.orEmpty()
                        if (members.isEmpty()) {
                            notifyExt(s.t("toast_config_invalid", "reason" to "policy group empty"), true)
                            return@launch
                        }
                        compileUri = members.first().rawUri
                        rawUriForLog = node.rawUri
                        extPolicyGroup = JSONObject().apply {
                            put("id", g!!.id)
                            put("type", g.type)
                            put("uris", JSONArray(members.map { it.rawUri }))
                        }
                    } else {
                        compileUri = node?.rawUri ?: "freedom://direct"
                        rawUriForLog = compileUri
                    }
                } else if (ExternalNodes.isFreedom(resolvedUri)) {
                    compileUri = "freedom://direct"
                    rawUriForLog = resolvedUri
                    entryHost = ""
                } else if (ExternalNodes.isPolicyGroup(resolvedUri)) {
                    val pgType = ExternalNodes.policyGroupType(resolvedUri)
                    val pgMembers = ExternalNodes.policyGroupMembers(resolvedUri)
                    if (pgType == null || pgMembers == null || pgMembers.isEmpty()) {
                        notifyExt(s["ext_err_bad_uri"], true)
                        return@launch
                    }
                    compileUri = pgMembers.first()
                    rawUriForLog = ExternalNodes.buildPolicyGroup(pgType, pgMembers)
                    extPolicyGroup = JSONObject().apply {
                        put("id", "mvext")
                        put("type", pgType)
                        put("uris", JSONArray(pgMembers))
                    }
                    entryHost = withContext(Dispatchers.IO) { ExternalNodes.entryHost(resolvedUri) }
                } else {
                    compileUri = resolvedUri
                    rawUriForLog = resolvedUri
                    entryHost = withContext(Dispatchers.IO) { ExternalNodes.entryHost(resolvedUri) }
                }

                val (sa, sp) = repo.socksAddrPort()
                compiler.syncSocksEndpoint(sa, sp)
                val extraGen = repo.buildExternalExtraGen(_state.value.profiles, mergedSettingsObj, extPolicyGroup, mergedHosts)
                val compiled = compiler.compileXray(compileUri, mergedSettingsJson, extraGen.toString(), repo.isNonRoot())
                if (!compiled.ok) {
                    notifyExt(s.t("toast_config_invalid", "reason" to compiled.error), true)
                    return@launch
                }
                val finalCfg = repo.finalizeConfigDns(compiled.config)

                val excludes = LinkedHashSet<String>()
                excludes.addAll(req.exclude)
                if (nativeCaller && isLocalAddr(entryHost)) excludes.add(req.caller)
                excludes.remove("com.huskydg.magicv2ray")

                val ovExcludeTxt: String? = ov.optJSONObject("exclude")?.let { exObj ->
                    val apps = ArrayList<String>()
                    val arr = exObj.optJSONArray("apps")
                    for (i in 0 until (arr?.length() ?: 0)) {
                        val p = arr!!.optString(i, "").trim()
                        if (p.isNotEmpty() && p !in apps) apps.add(p)
                    }
                    if (exObj.optString("mode") == "add") {
                        val combined = LinkedHashSet<String>(_state.value.excludeList)
                        combined.addAll(apps)
                        if (combined.isEmpty()) "" else combined.joinToString("\n") + "\n"
                    } else {
                        if (apps.isEmpty()) "" else apps.joinToString("\n") + "\n"
                    }
                }

                val ovBypassTxt: String? = ov.optJSONObject("network")?.let { netObj ->
                    if (!netObj.has("bypassIfaces") && !netObj.has("bypassVpnService")) {
                        null
                    } else {
                        val list = if (netObj.has("bypassIfaces")) {
                            val bArr = netObj.optJSONArray("bypassIfaces")
                            (0 until (bArr?.length() ?: 0)).mapNotNull { idx ->
                                bArr!!.optString(idx, "").trim().takeIf { it.isNotEmpty() && it != "tun+" }
                            }.toMutableList()
                        } else {
                            _state.value.bypassIfacesRaw.split(Regex("[\\s,]+"))
                                .map { it.trim() }
                                .filter { it.isNotEmpty() && it != "tun+" }
                                .toMutableList()
                        }
                        if (mergedSettingsObj.optBoolean("bypassVpnService", false)) {
                            list.add("tun+")
                        }
                        if (list.isEmpty()) "-" else list.joinToString(",")
                    }
                }

                val slimSettingsObj = JSONObject(mergedSettingsObj.toString()).apply { remove("extOutbounds") }
                var slimSettingsText = slimSettingsObj.toString()
                if (slimSettingsText.length > 1_000_000 && slimSettingsObj.has("routingRules")) {
                    slimSettingsObj.put("routingRulesCount", slimSettingsObj.optJSONArray("routingRules")?.length() ?: 0)
                    slimSettingsObj.remove("routingRules")
                    slimSettingsText = slimSettingsObj.toString()
                }

                val displayName = req.name.ifEmpty { req.callerLabel.ifEmpty { s["ext_unnamed"] } }.take(60)
                val sections = listOf("traffic", "network", "exclude", "routing", "hosts", "assets").filter { key ->
                    val v = ov.opt(key)
                    (v is JSONObject && v.length() > 0) || (v is JSONArray && v.length() > 0)
                }

                val sessionLogJson = JSONObject().apply {
                    put("rawUri", rawUriForLog)
                    put("nodeFromApp", rawReqUri.isNotEmpty())
                    put("name", displayName)
                    put("caller", req.caller)
                    put("callerLabel", req.callerLabel)
                    put("source", rawReq.optString("source", ""))
                    put("sections", JSONArray(sections))
                    put("overrides", sanitizeOverridesForLog(ov))
                    put("exclude", JSONArray(excludes.toList()))
                }.toString()

                val ovDir = ExternalSession.overrideDir(app)
                val prevActive = ExternalSession.isActive(app)
                val wasRunning = if (prevActive) {
                    ExternalSession.state(app).optBoolean("wasRunning", false)
                } else {
                    repo.queryEngineStatus(activeNodeSummary().second) == EngineStatus.Running
                }

                var ok = repo.prepareOverrideDir(ovDir)
                ok = ok && repo.writeTextAtomic("$ovDir/config.v3.json", finalCfg)
                ok = ok && repo.writeTextAtomic("$ovDir/settings.base64", Base64.encodeToString(slimSettingsText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                ok = ok && repo.writeTextAtomic("$ovDir/session.json", sessionLogJson)
                if (ok && excludes.isNotEmpty()) {
                    ok = repo.writeTextAtomic("$ovDir/${ExternalSession.SESSION_EXCLUDE_FILE}", excludes.joinToString("\n") + "\n")
                }
                if (ok && ovExcludeTxt != null) {
                    ok = repo.writeTextAtomic("$ovDir/excludelist.txt", ovExcludeTxt)
                }
                if (ok && ovBypassTxt != null) {
                    ok = repo.writeTextAtomic("$ovDir/bypassIface.txt", ovBypassTxt)
                }
                if (ok && (ov.optJSONArray("assets")?.length() ?: 0) > 0 && stageId.isNotEmpty()) {
                    val assetErr = withContext(Dispatchers.IO) { ExternalSession.installAssets(app, stageId) }
                    if (assetErr != null) {
                        repo.cleanOverrideDir(ovDir)
                        if (prevActive) withContext(Dispatchers.IO) { ExternalSession.end(app) }
                        notifyExt(s.t("ext_err_assets", "reason" to assetErr), true)
                        refreshExternalSessionState()
                        refreshEngineStatus()
                        return@launch
                    }
                }
                if (!ok) {
                    repo.cleanOverrideDir(ovDir)
                    if (prevActive) withContext(Dispatchers.IO) { ExternalSession.end(app) }
                    notifyExt(s["ext_err_write"], true)
                    refreshExternalSessionState()
                    refreshEngineStatus()
                    return@launch
                }

                val begun = ExternalSession.begin(app, JSONObject().apply {
                    put("name", displayName)
                    put("caller", req.caller)
                    put("callerLabel", req.callerLabel)
                    put("exclude", JSONArray(excludes.toList()))
                    put("sections", JSONArray(sections))
                    put("wasRunning", wasRunning)
                }.toString())
                if (!begun) {
                    repo.cleanOverrideDir(ovDir)
                    notifyExt(s["ext_err_write"], true)
                    return@launch
                }

                _state.update { it.copy(engineStatus = EngineStatus.Pending) }
                refreshExternalSessionState()
                val (rc, errOut) = repo.proxyControl(activity ?: MainActivity.current, "restart")
                var up = false
                if (rc == 0 || repo.isNonRoot()) {
                    delay(300)
                    for (attempt in 0 until 5) {
                        val st = repo.queryEngineStatus(displayName)
                        _state.update { it.copy(engineStatus = st) }
                        if (st == EngineStatus.Running) {
                            up = true
                            break
                        }
                        if (st == EngineStatus.Crashed && !repo.isNonRoot()) {
                            break
                        }
                        delay(800)
                    }
                }
                if (!up) {
                    withContext(Dispatchers.IO) { ExternalSession.end(app) }
                    refreshExternalSessionState()
                    refreshEngineStatus()
                    notifyExt(s.t("ext_err_start", "reason" to errOut), true)
                    return@launch
                }

                if (nativeCaller) {
                    ExternalAppLog.add(app, req.caller, ExternalAppLog.K_CONNECTED, displayName)
                }
                refreshExternalSessionState()
                syncMonitorJobs()
                notifyExt(s.t("ext_connected", "name" to displayName), false)
                if (silent && rawReq.optBoolean("cold", false)) {
                    (activity ?: MainActivity.current)?.moveTaskToBack(true)
                }
            } finally {
                if (stageId.isNotEmpty()) {
                    withContext(Dispatchers.IO) { ExternalSession.discardStage(app, stageId) }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Pending Intents / Provider Mini Browser / Donors

    private fun consumePendingSublistIfAny() {
        viewModelScope.launch {
            val pending = repo.consumePendingSublist()
            if (pending.isEmpty()) return@launch
            val grouped = LinkedHashMap<String, MutableList<NodeItem>>()
            for ((cat, body) in pending) {
                val nodes = repo.parseNodesFromText(body)
                if (nodes.isNotEmpty()) grouped.getOrPut(cat) { mutableListOf() }.addAll(nodes)
            }
            val updated = mutableListOf<String>()
            for ((cat, nodes) in grouped) {
                val existing = _state.value.profiles[cat] ?: continue
                if (existing.url.isNullOrEmpty()) continue
                appendNodesToCategory(cat, nodes, url = existing.url, isReload = true, usage = existing.usage)
                updated += cat
            }
            if (updated.isNotEmpty()) {
                toast(_state.value.strings.t("toast_sublist_updated", "cats" to updated.joinToString(", ")))
            }
        }
    }

    fun consumePendingWork() {
        if (_state.value.stage != AppStage.Ready) return
        consumePendingSublistIfAny()
        val link = MainActivity.pendingLink
        if (!link.isNullOrEmpty()) {
            MainActivity.pendingLink = null
            askConfirm(_state.value.strings.t("confirm_deeplink_sub", "url" to link)) { c ->
                if (c == "ok") importRawInput(link)
            }
        }
        val padd = MainActivity.pendingProviderAdd
        if (!padd.isNullOrEmpty()) {
            MainActivity.pendingProviderAdd = null
            runCatching {
                val o = JSONObject(padd)
                addProviderCategory(o.getString("url"), o.optString("remark", ""))
            }
        }
        val psync = MainActivity.pendingProviderSync
        if (!psync.isNullOrEmpty()) {
            MainActivity.pendingProviderSync = null
            runCatching {
                val o = JSONObject(psync)
                val cat = o.getString("category")
                val url = o.getString("url")
                toast(_state.value.strings.t("toast_provider_sync", "name" to cat), ToastKind.Info)
                fetchSubscription(cat, url, isReload = true)
            }
        }
        val pinfo = MainActivity.pendingProviderInfo
        if (!pinfo.isNullOrEmpty()) {
            MainActivity.pendingProviderInfo = null
            runCatching {
                val o = JSONObject(pinfo)
                val cat = o.getString("category")
                val map = LinkedHashMap(_state.value.profiles)
                map[cat]?.let { c ->
                    map[cat] = c.copy(icon = o.optString("icon", c.icon), siteTitle = o.optString("title", c.siteTitle))
                    _state.update { it.copy(profiles = map) }
                    viewModelScope.launch { repo.saveProfiles(map) }
                }
            }
        }
        val pconn = MainActivity.pendingProviderConnect
        if (!pconn.isNullOrEmpty()) {
            MainActivity.pendingProviderConnect = null
            runCatching {
                val o = JSONObject(pconn)
                selectNode(null, o.getString("category"), o.getString("id"))
            }
        }
        val extRaw = ExternalSession.take(app)
        if (extRaw.isNotEmpty()) {
            runCatching {
                val o = JSONObject(extRaw)
                val exList = ArrayList<String>()
                val exArr = o.optJSONArray("exclude")
                if (exArr != null) {
                    for (i in 0 until exArr.length()) {
                        val pkg = exArr.optString(i, "").trim()
                        if (pkg.isNotEmpty() && pkg !in exList) exList.add(pkg)
                    }
                } else {
                    o.optString("exclude", "").split(',').map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { if (it !in exList) exList.add(it) }
                }
                val ov = o.optJSONObject("overrides")
                val ovSummary = if (ov != null) {
                    listOf("traffic", "network", "exclude", "routing", "hosts", "assets").filter { key ->
                        val v = ov.opt(key)
                        (v is JSONObject && v.length() > 0) || (v is JSONArray && v.length() > 0)
                    }.joinToString(", ")
                } else ""
                val req = ExternalPendingRequest(
                    requestJson = extRaw,
                    action = o.optString("action", "connect"),
                    uri = o.optString("uri", ""),
                    name = o.optString("name", ""),
                    caller = o.optString("caller", ""),
                    callerLabel = o.optString("callerLabel", ""),
                    exclude = exList,
                    fromBrowser = o.optBoolean("browser", false),
                    canTrust = o.optBoolean("trustable", false),
                    overridesSummary = ovSummary,
                    warnings = emptyList()
                )
                if (o.optBoolean("approved", false)) {
                    _state.update { it.copy(pendingExternal = req) }
                    respondPendingExternal(MainActivity.current, allow = true, alwaysTrust = false)
                } else {
                    _state.update { it.copy(pendingExternal = req) }
                }
            }
        }
    }

    private fun loadAboutDonors() {
        if (_state.value.aboutDonors.isNotEmpty()) return
        _state.update { it.copy(aboutDonorsLoading = true, aboutDonorsFailed = false) }
        viewModelScope.launch(Dispatchers.IO) {
            val url = "https://github.com/vincentng295/magic-v2ray-site/raw/refs/heads/main/donation.json"
            val r = HttpBridge.request(JSONObject().apply { put("url", url); put("timeoutMs", 8000) }.toString())
            if (r.code != 0 || r.body.isBlank()) {
                _state.update { it.copy(aboutDonorsLoading = false, aboutDonorsFailed = true) }
                return@launch
            }
            val list = ArrayList<Triple<String, String, String>>()
            runCatching {
                val o = JSONObject(r.body)
                o.keys().forEachRemaining { name ->
                    val v = o.get(name)
                    if (v is JSONObject) list.add(Triple(name, v.optString("donated"), v.optString("link")))
                    else list.add(Triple(name, v.toString(), ""))
                }
            }
            _state.update { it.copy(aboutDonors = list, aboutDonorsLoading = false, aboutDonorsFailed = list.isEmpty()) }
        }
    }

    private fun nodeToJson(n: NodeItem): String = JSONObject().apply {
        put("id", n.id); put("name", n.name); put("protocol", n.protocol)
        put("address", n.address); put("port", n.port); put("uuid", n.uuid)
        put("security", n.security); put("rawUri", n.rawUri)
    }.toString()
}
