package com.huskydg.magicv2ray

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class LoadedState(
    val profiles: LinkedHashMap<String, CategoryGroup>,
    val activeConfig: String?,
    val settingsJson: String,
    val customConfigText: String,
    val hostsFileText: String,
    val hostsEntries: List<HostEntry>,
    val ipHuntList: String,
    val bypassIfaceEnabled: Boolean,
    val bypassIfacesRaw: String,
    val excludeList: Set<String>
)

class MagicRepository(
    context: Context,
    val compiler: QuickJsCompiler
) {
    val app: Context = context.applicationContext
    private val probeSlots = Semaphore(16)
    private val slotMutex = Mutex()
    private val freeSlots = ArrayDeque<Int>((0 until 16).toList())
    private val sysDnsProbeCache = ConcurrentHashMap<String, Pair<Long, List<String>>>()
    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    init {
        RootShell.init(app)
    }

    fun isNonRoot(): Boolean = RunMode.isNonRoot(app)
    fun modDir(): String = if (isNonRoot()) NonRootEnv.moddir(app).path else ModuleInstaller.MODDIR
    fun dataDir(): String = if (isNonRoot()) NonRootEnv.datadir(app).path else ModuleInstaller.DATADIR
    fun stubDir(): String = if (isNonRoot()) NonRootEnv.stubdir(app).path else ModuleInstaller.STUB_DIR
    fun socksLoopback(): String = if (isNonRoot()) NonRootEnv.socksLoopback(app) else "127.17.1.3:808"

    fun socksAddrPort(): Pair<String, Int> {
        val spec = socksLoopback().trim()
        val idx = spec.lastIndexOf(':')
        if (idx > 0) {
            val port = spec.substring(idx + 1).toIntOrNull()
            if (port != null && port in 1024..65535) return spec.substring(0, idx) to port
        }
        return (if (isNonRoot()) "127.17.1.3" to 50808 else "127.17.1.3" to 808)
    }

    private fun profilesPath() = "${dataDir()}/profiles.base64"
    private fun settingsPath() = "${dataDir()}/settings.base64"
    private fun activePath() = "${dataDir()}/active_config.txt"
    internal fun configPath() = "${dataDir()}/config.v3.json"
    private fun legacyConfigPath() = "${dataDir()}/config.v2.json"
    private fun hostsPath() = "${dataDir()}/hosts"
    private fun excludePath() = "${dataDir()}/excludelist.txt"
    private fun bypassIfacePath() = "${dataDir()}/bypassIface.txt"
    private fun autocheckPath() = "${dataDir()}/autocheck_sublist.txt"
    private fun pendingSubPath() = "${dataDir()}/pending_sublist.txt"
    private fun ipHuntPath() = "${dataDir()}/ip_hunt.list"
    private fun geoDirPath() = "${dataDir()}/location_assets"
    private fun logFilePath() = "${stubDir()}/logs/xray.log"
    private fun timeResPath() = "${stubDir()}/run/time_res"
    private fun addrInfoPath() = "${stubDir()}/run/addr_info"
    private fun latencyHbPath() = "${stubDir()}/run/latency.hb"

    // ---------------------------------------------------------------- File I/O

    suspend fun readTextFile(path: String): String = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            val f = File(path)
            if (!f.isFile) return@withContext ""
            return@withContext runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
        }
        val r = RootShell.run("cat ${RootShell.sq(path)} 2>/dev/null || true", 15_000)
        r.out
    }

    suspend fun writeTextAtomic(path: String, content: String): Boolean = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            val dst = File(path)
            dst.parentFile?.mkdirs()
            val tmp = File(dst.parentFile, dst.name + ".tmp." + System.nanoTime())
            return@withContext try {
                FileOutputStream(tmp).use { it.write(content.toByteArray(Charsets.UTF_8)) }
                if (!tmp.renameTo(dst)) {
                    dst.writeText(content, Charsets.UTF_8)
                    tmp.delete()
                }
                true
            } catch (_: Throwable) {
                tmp.delete()
                false
            }
        }
        val dir = path.substringBeforeLast('/')
        val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val stage = "$dir/.stage_${System.nanoTime()}"
        val cmd = if (b64.length <= 24000) {
            "umask 077; mkdir -p ${RootShell.sq(dir)} && chmod 700 ${RootShell.sq(dir)} 2>/dev/null; " +
                "printf '%s' ${RootShell.sq(b64)} | base64 -d > ${RootShell.sq(stage)} && mv -f ${RootShell.sq(stage)} ${RootShell.sq(path)}"
        } else {
            val sb = StringBuilder("umask 077\nmkdir -p ${RootShell.sq(dir)}\n: > ${RootShell.sq(stage)}\n")
            var pos = 0
            while (pos < b64.length) {
                val end = minOf(pos + 24000, b64.length)
                sb.append("printf '%s' ").append(RootShell.sq(b64.substring(pos, end))).append(" >> ").append(RootShell.sq(stage)).append('\n')
                pos = end
            }
            sb.append("base64 -d ${RootShell.sq(stage)} > ${RootShell.sq(stage)}.dec && mv -f ${RootShell.sq(stage)}.dec ${RootShell.sq(path)}; rm -f ${RootShell.sq(stage)}")
            sb.toString()
        }
        RootShell.run(cmd, 45_000).ok()
    }

    suspend fun deleteFile(path: String): Boolean = withContext(Dispatchers.IO) {
        if (isNonRoot()) return@withContext runCatching { File(path).delete() }.getOrDefault(true)
        RootShell.run("rm -f ${RootShell.sq(path)}", 10_000).ok()
    }

    internal suspend fun runRootShell(script: String, timeoutMs: Long = 30_000L): RootShell.Result = withContext(Dispatchers.IO) {
        RootShell.run(script, timeoutMs)
    }

    private fun decodeB64Utf8(raw: String): String {
        val clean = raw.trim().replace('-', '+').replace('_', '/')
        if (clean.isEmpty()) return ""
        val mod = clean.length % 4
        val padded = if (mod == 2) "$clean==" else if (mod == 3) "$clean=" else clean
        return String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
    }

    private fun encodeB64Utf8(text: String): String =
        Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    // ---------------------------------------------------------------- Load & Persist State

    suspend fun loadAllState(): LoadedState = withContext(Dispatchers.IO) {
        val (sa, sp) = socksAddrPort()
        compiler.syncSocksEndpoint(sa, sp)

        val defaultSettings = compiler.defaultSettingsJson()
        val settingsB64 = readTextFile(settingsPath()).trim()
        val mergedSettingsObj = JSONObject(defaultSettings)
        if (settingsB64.isNotEmpty()) {
            runCatching {
                val saved = JSONObject(decodeB64Utf8(settingsB64))
                val ks = saved.keys()
                while (ks.hasNext()) {
                    val k = ks.next()
                    mergedSettingsObj.put(k, saved.get(k))
                }
            }
        }
        if (mergedSettingsObj.isNull("routingRules")) {
            mergedSettingsObj.put("routingRules", JSONArray(compiler.buildRoutingPresetJson("auto")))
        }

        val profilesB64 = readTextFile(profilesPath()).trim()
        val parsedProfiles = LinkedHashMap<String, CategoryGroup>()
        if (profilesB64.isNotEmpty()) {
            runCatching {
                val obj = JSONObject(decodeB64Utf8(profilesB64))
                val cats = obj.keys()
                while (cats.hasNext()) {
                    val catName = cats.next()
                    val v = obj.get(catName)
                    val group = parseCategoryGroup(catName, v)
                    parsedProfiles[catName] = group
                }
            }
        }

        val activeCfg = readTextFile(activePath()).trim().ifEmpty { null }
        var proConfig = readTextFile(configPath()).trim()
        if (proConfig.isEmpty()) {
            val legacy = readTextFile(legacyConfigPath()).trim()
            if (legacy.isNotEmpty()) {
                proConfig = compiler.dropMark255Text(legacy)
                writeTextAtomic(configPath(), proConfig)
            }
        }

        var hostsText = readTextFile(hostsPath())
        if (hostsText.isBlank()) {
            hostsText = compiler.serializeHostsEntries(emptyList())
            writeTextAtomic(hostsPath(), hostsText)
        }
        val parsedHosts = compiler.parseHostsEntries(hostsText)
        val ipHunt = readTextFile(ipHuntPath()).trim()
        val bypassRawFile = readTextFile(bypassIfacePath())
        val userBypassTokens = bypassRawFile
            .split(Regex("[,\\s]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "tun+" }
        val bypassIfaces = userBypassTokens.joinToString(", ")
        val excludeRaw = readTextFile(excludePath())
        val excludeSet = excludeRaw.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toCollection(LinkedHashSet())

        LoadedState(
            profiles = parsedProfiles,
            activeConfig = activeCfg,
            settingsJson = mergedSettingsObj.toString(),
            customConfigText = proConfig,
            hostsFileText = hostsText,
            hostsEntries = parsedHosts,
            ipHuntList = ipHunt,
            bypassIfaceEnabled = userBypassTokens.isNotEmpty(),
            bypassIfacesRaw = bypassIfaces,
            excludeList = excludeSet
        )
    }

    private fun parseCategoryGroup(name: String, raw: Any): CategoryGroup {
        if (raw is JSONArray) {
            return CategoryGroup(name = name, url = if (name == "Manual") null else name, nodes = parseNodeList(raw))
        }
        val obj = raw as? JSONObject ?: return CategoryGroup(name = name)
        val usageObj = obj.optJSONObject("usage")
        val usage = usageObj?.let {
            SubUsage(
                up = it.optLong("up", 0L),
                down = it.optLong("down", 0L),
                total = it.optLong("total", 0L),
                expire = it.optLong("expire", 0L)
            )
        }
        val urlVal = if (obj.isNull("url")) null else obj.optString("url", "").ifEmpty { null }
        return CategoryGroup(
            name = name,
            id = obj.optString("id", ""),
            url = urlVal,
            custom = obj.optBoolean("custom", false),
            customOrder = obj.optBoolean("customOrder", false),
            dedup = obj.optBoolean("dedup", true),
            autoUpdate = obj.optBoolean("autoUpdate", false),
            userAgent = obj.optString("useragent", ""),
            insecure = obj.optBoolean("insecure", false),
            website = obj.optString("website", ""),
            icon = obj.optString("icon", ""),
            siteTitle = obj.optString("siteTitle", ""),
            usage = usage,
            nodes = parseNodeList(obj.optJSONArray("nodes"))
        )
    }

    private fun parseNodeList(arr: JSONArray?): List<NodeItem> {
        if (arr == null) return emptyList()
        val list = ArrayList<NodeItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                NodeItem(
                    id = o.optString("id", "n_$i"),
                    name = o.optString("name", "Unnamed"),
                    protocol = o.optString("protocol", ""),
                    address = o.optString("address", ""),
                    port = o.optString("port", ""),
                    uuid = o.optString("uuid", ""),
                    security = o.optString("security", "none"),
                    rawUri = o.optString("rawUri", ""),
                    loc = o.optString("loc", ""),
                    locFail = o.optLong("locFail", 0L),
                    groupId = o.optString("groupId", "")
                )
            )
        }
        return list
    }

    fun profilesToJsonObject(profiles: Map<String, CategoryGroup>): JSONObject {
        val root = JSONObject()
        val usedIds = HashSet<String>()
        for ((name, cat) in profiles) {
            var catId = cat.id
            if (catId.isEmpty() || !usedIds.add(catId)) {
                catId = "s_" + java.lang.Long.toUnsignedString(System.nanoTime(), 36)
                usedIds.add(catId)
            }
            val cObj = JSONObject()
            cObj.put("id", catId)
            if (cat.url != null) cObj.put("url", cat.url) else cObj.put("url", JSONObject.NULL)
            if (cat.custom) cObj.put("custom", true)
            if (cat.customOrder) cObj.put("customOrder", true)
            if (!cat.dedup) cObj.put("dedup", false)
            if (cat.autoUpdate) cObj.put("autoUpdate", true)
            if (cat.userAgent.isNotEmpty()) cObj.put("useragent", cat.userAgent)
            if (cat.insecure) cObj.put("insecure", true)
            if (cat.website.isNotEmpty()) cObj.put("website", cat.website)
            if (cat.icon.isNotEmpty()) cObj.put("icon", cat.icon)
            if (cat.siteTitle.isNotEmpty()) cObj.put("siteTitle", cat.siteTitle)
            cat.usage?.let { u ->
                cObj.put("usage", JSONObject().apply {
                    put("up", u.up); put("down", u.down); put("total", u.total); put("expire", u.expire)
                })
            }
            val nodesArr = JSONArray()
            for (n in cat.nodes) {
                nodesArr.put(JSONObject().apply {
                    put("id", n.id)
                    put("name", n.name)
                    put("protocol", n.protocol)
                    put("address", n.address)
                    put("port", n.port)
                    put("uuid", n.uuid)
                    put("security", n.security)
                    put("rawUri", n.rawUri)
                    if (n.loc.isNotEmpty()) put("loc", n.loc)
                    if (n.locFail > 0L) put("locFail", n.locFail)
                    if (n.groupId.isNotEmpty()) put("groupId", n.groupId)
                })
            }
            cObj.put("nodes", nodesArr)
            root.put(name, cObj)
        }
        return root
    }

    suspend fun saveProfiles(profiles: Map<String, CategoryGroup>) {
        val obj = profilesToJsonObject(profiles)
        writeTextAtomic(profilesPath(), encodeB64Utf8(obj.toString()))
        syncAutocheckList(profiles)
        syncProviderNodes(profiles)
    }

    private suspend fun syncAutocheckList(profiles: Map<String, CategoryGroup>) {
        val lines = profiles.entries.mapNotNull { (name, cat) ->
            val u = cat.url ?: return@mapNotNull null
            if (!cat.autoUpdate || !u.startsWith("http", ignoreCase = true) || name.contains(':')) null
            else "$u#$name"
        }
        if (lines.isEmpty()) deleteFile(autocheckPath())
        else writeTextAtomic(autocheckPath(), lines.joinToString("\n") + "\n")
    }

    private fun syncProviderNodes(profiles: Map<String, CategoryGroup>) {
        for ((name, cat) in profiles) {
            if (cat.website.isNotEmpty()) {
                val arr = JSONArray()
                for (n in cat.nodes.filter { !it.isGroup }) {
                    arr.put(JSONObject().apply {
                        put("n", n.name)
                        put("i", n.id)
                        put("p", n.protocol)
                        put("a", if (n.address.isNotEmpty()) "${n.address}${if (n.port.isNotEmpty()) ":${n.port}" else ""}" else "")
                    })
                }
                ProviderBrowserActivity.storeNodes(app, name, arr.toString())
            }
        }
    }

    suspend fun saveActiveConfig(activeConfig: String?) {
        if (activeConfig.isNullOrBlank()) deleteFile(activePath())
        else writeTextAtomic(activePath(), activeConfig)
    }

    suspend fun saveSettingsJson(settingsJson: String) {
        writeTextAtomic(settingsPath(), encodeB64Utf8(settingsJson))
    }

    // ---------------------------------------------------------------- Engine Control

    suspend fun proxyControl(activity: Activity?, verb: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            val r = VpnController.handle(app, activity, verb)
            r.code to (r.out.ifBlank { r.err }).trim()
        } else {
            val r = RootShell.run("${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} proxy_control $verb", 40_000)
            r.code to (r.out.ifBlank { r.err }).trim()
        }
    }

    suspend fun queryEngineStatus(activeNodeLabel: String): EngineStatus {
        val (code, out) = proxyControl(null, "status")
        val status = when {
            code == 0 || out == "running" -> EngineStatus.Running
            code == 2 || out == "crashed" -> EngineStatus.Crashed
            else -> EngineStatus.Stopped
        }
        val running = status == EngineStatus.Running
        ProxyNotifier.setNode(app, activeNodeLabel)
        if (isNonRoot()) {
            VpnController.svc?.updateNode()
        } else {
            ProxyNotifier.showRoot(app, running)
        }
        return status
    }

    suspend fun buildAndWriteActiveConfig(
        activeConfig: String?,
        profiles: Map<String, CategoryGroup>,
        settingsObj: JSONObject,
        customConfigText: String
    ): CompileResult = withContext(Dispatchers.IO) {
        if (settingsObj.optBoolean("proMode", false)) {
            val (sa, sp) = socksAddrPort()
            val v = compiler.validateProConfig(customConfigText, isNonRoot(), sa, sp)
            if (!v.ok) return@withContext CompileResult(false, error = v.errorDetail.ifEmpty { v.errorKey })
            val finalCfg = finalizeConfigDns(v.formattedConfig)
            writeTextAtomic(configPath(), finalCfg)
            return@withContext CompileResult(true, config = finalCfg)
        }

        val (sa, sp) = socksAddrPort()
        compiler.syncSocksEndpoint(sa, sp)

        val rawUri: String
        var extraGen = JSONObject()
        val (resolvedRules, routeUris) = resolveRouteTargets(profiles, settingsObj)
        val policyGroups = collectPolicyGroups(profiles, settingsObj, activeConfig)
        extraGen.put("routingRules", resolvedRules)
        extraGen.put("routeNodeUris", routeUris)
        extraGen.put("policyGroupsResolved", policyGroups)

        if (activeConfig == null) {
            rawUri = "freedom://direct"
        } else {
            val sep = activeConfig.indexOf(':')
            if (sep <= 0) return@withContext CompileResult(false, error = "invalid selection")
            val cat = activeConfig.substring(0, sep)
            val id = activeConfig.substring(sep + 1)
            val node = profiles[cat]?.nodes?.find { it.id == id }
                ?: return@withContext CompileResult(false, error = "selected node missing")
            if (node.isGroup) {
                val g = parsePolicyGroups(settingsObj).find { it.id == id }
                val members = g?.let { resolveGroupMembers(it, profiles) }.orEmpty()
                if (members.isEmpty()) return@withContext CompileResult(false, error = "policy group empty")
                extraGen.put("activeGroupId", id)
                rawUri = members.first().rawUri
            } else {
                rawUri = node.rawUri
            }
        }

        val compiled = compiler.compileXray(rawUri, settingsObj.toString(), extraGen.toString(), isNonRoot())
        if (!compiled.ok) return@withContext compiled
        val finalCfg = finalizeConfigDns(compiled.config)
        writeTextAtomic(configPath(), finalCfg)
        CompileResult(true, config = finalCfg)
    }

    internal fun finalizeConfigDns(configStr: String): String {
        return try {
            val cfg = JSONObject(configStr)
            val dns = cfg.optJSONObject("dns") ?: return configStr
            val hosts = dns.optJSONObject("hosts") ?: JSONObject().also { dns.put("hosts", it) }
            val addrs = ArrayList<String>()
            val arr = NetInfo.localAddresses(app)
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("addr")?.takeIf { it.isNotEmpty() }?.let { addrs.add(it) }
            }
            var addedGw = false
            if (addrs.isNotEmpty() && !hosts.has("gateway.local")) {
                hosts.put("gateway.local", JSONArray(addrs))
                addedGw = true
            }
            if (addedGw) {
                cfg.put("_mv2r_dyn", JSONObject().apply {
                    put("v", 1)
                    put("gateway", JSONArray(listOf("gateway.local")))
                })
            }
            cfg.toString()
        } catch (_: Throwable) {
            configStr
        }
    }

    fun parsePolicyGroups(settingsObj: JSONObject): List<PolicyGroup> {
        val arr = settingsObj.optJSONArray("policyGroups") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val nodesArr = o.optJSONArray("nodes") ?: JSONArray()
            val ns = (0 until nodesArr.length()).map { nodesArr.optString(it) }
            PolicyGroup(
                id = o.optString("id"),
                name = o.optString("name"),
                type = o.optString("type", "random"),
                mode = o.optString("mode", "manual"),
                category = o.optString("category", ""),
                regex = o.optString("regex", ""),
                nodes = ns
            )
        }
    }

    fun resolveGroupMembers(g: PolicyGroup, profiles: Map<String, CategoryGroup>): List<NodeItem> {
        if (g.mode == "manual") {
            return g.nodes.mapNotNull { ref ->
                val idx = ref.indexOf(':')
                if (idx <= 0) null else profiles[ref.substring(0, idx)]?.nodes?.find { it.id == ref.substring(idx + 1) && !it.isGroup }
            }
        }
        val cats = if (g.category.isNotEmpty()) listOfNotNull(g.category.takeIf { profiles.containsKey(it) }) else profiles.keys.toList()
        val rx = if (g.mode == "regex" && g.regex.isNotEmpty()) runCatching { Regex(g.regex, RegexOption.IGNORE_CASE) }.getOrNull() else null
        val out = ArrayList<NodeItem>()
        for (c in cats) {
            for (n in profiles[c]?.nodes.orEmpty()) {
                if (n.isGroup || n.rawUri.isEmpty()) continue
                if (rx != null && !rx.containsMatchIn(n.name)) continue
                out.add(n)
            }
        }
        return out
    }

    private fun resolveRouteTargets(profiles: Map<String, CategoryGroup>, settingsObj: JSONObject): Pair<JSONArray, JSONObject> {
        val outRules = JSONArray()
        val urisObj = JSONObject()
        val rulesArr = settingsObj.optJSONArray("routingRules") ?: return outRules to urisObj
        val builtin = setOf("proxy", "direct", "block", "drop")
        for (i in 0 until rulesArr.length()) {
            val r = rulesArr.optJSONObject(i) ?: continue
            val enabled = r.optBoolean("enabled", true)
            val ext = r.optBoolean("ext", false)
            val tag = r.optString("outboundTag", "direct")
            if (!enabled || ext || tag in builtin || tag.startsWith("group:")) {
                outRules.put(r)
                continue
            }
            val subId = r.optString("subscriptionId", "")
            val nodeId = r.optString("nodeId", "")
            var matchedNode: NodeItem? = null
            if (subId.isNotEmpty() && nodeId.isNotEmpty()) {
                val cat = profiles.values.find { it.id == subId }
                matchedNode = cat?.nodes?.find { it.id == nodeId }
            }
            if (matchedNode == null) {
                for (cat in profiles.values) {
                    matchedNode = cat.nodes.find { it.name == tag }
                    if (matchedNode != null) break
                }
            }
            val uri = matchedNode?.rawUri
            if (!uri.isNullOrEmpty() && matchedNode != null) {
                val key = if (subId.isNotEmpty()) "ref:id:$subId:${matchedNode.id}"
                else if (tag.startsWith("ref:")) "ref:name:$tag" else tag
                urisObj.put(key, uri)
                val copy = JSONObject(r.toString())
                copy.put("outboundTag", key)
                outRules.put(copy)
            }
        }
        return outRules to urisObj
    }

    private fun collectPolicyGroups(profiles: Map<String, CategoryGroup>, settingsObj: JSONObject, activeConfig: String?): JSONArray {
        val wanted = HashSet<String>()
        activeConfig?.let {
            val sep = it.indexOf(':')
            if (sep > 0) {
                val node = profiles[it.substring(0, sep)]?.nodes?.find { n -> n.id == it.substring(sep + 1) }
                if (node?.isGroup == true) wanted.add(node.id)
            }
        }
        val rules = settingsObj.optJSONArray("routingRules")
        if (rules != null) {
            for (i in 0 until rules.length()) {
                val r = rules.optJSONObject(i) ?: continue
                if (!r.optBoolean("enabled", true)) continue
                val tag = r.optString("outboundTag", "")
                if (tag.startsWith("group:")) wanted.add(tag.removePrefix("group:"))
            }
        }
        val out = JSONArray()
        for (g in parsePolicyGroups(settingsObj)) {
            if (g.id !in wanted) continue
            val uris = resolveGroupMembers(g, profiles).map { it.rawUri }
            out.put(JSONObject().apply {
                put("id", g.id)
                put("type", g.type)
                put("uris", JSONArray(uris))
            })
        }
        return out
    }

    internal fun buildExternalExtraGen(
        profiles: Map<String, CategoryGroup>,
        settingsObj: JSONObject,
        extPolicyGroup: JSONObject? = null,
        hostsTextOverride: String? = null
    ): JSONObject {
        val (resolvedRules, routeUris) = resolveRouteTargets(profiles, settingsObj)
        val policyGroups = collectPolicyGroups(profiles, settingsObj, null)
        val extraGen = JSONObject().apply {
            put("routingRules", resolvedRules)
            put("routeNodeUris", routeUris)
        }
        if (extPolicyGroup != null) {
            policyGroups.put(extPolicyGroup)
            extraGen.put("activeGroupId", extPolicyGroup.getString("id"))
        }
        extraGen.put("policyGroupsResolved", policyGroups)
        if (hostsTextOverride != null) {
            extraGen.put("_hostsText", hostsTextOverride)
        }
        return extraGen
    }

    suspend fun prepareOverrideDir(ovDir: String): Boolean = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            val d = File(ovDir)
            ExternalAssets.deleteTree(d)
            return@withContext d.mkdirs() || d.isDirectory
        }
        val q = RootShell.sq(ovDir)
        RootShell.run("umask 077; rm -rf $q; mkdir -p $q && chmod 700 $q", 15_000).ok()
    }

    suspend fun cleanOverrideDir(ovDir: String): Unit = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            ExternalAssets.deleteTree(File(ovDir))
        } else {
            RootShell.run("rm -rf ${RootShell.sq(ovDir)}", 15_000)
        }
    }

    // ---------------------------------------------------------------- Import & Subscriptions

    suspend fun parseNodesFromText(text: String, takenIds: Set<String> = emptySet()): List<NodeItem> {
        val takenJson = JSONArray(takenIds.toList()).toString()
        val arr = JSONArray(compiler.parseUriBatchJson(text, takenJson))
        return parseNodeList(arr)
    }

    data class SubFetchResult(
        val ok: Boolean,
        val nodes: List<NodeItem> = emptyList(),
        val usage: SubUsage? = null,
        val error: String = ""
    )

    suspend fun fetchSubscription(
        url: String,
        userAgent: String,
        allowInsecure: Boolean,
        socks: String
    ): SubFetchResult = withContext(Dispatchers.IO) {
        val opts = JSONObject().apply {
            put("url", url)
            if (socks.isNotEmpty()) put("socks", socks)
            put("headers", JSONObject().apply {
                put("User-Agent", userAgent.ifBlank { "v2rayNG/2.2.3" })
            })
            put("schemes", "http,https")
            put("maxRedirects", 3)
            put("timeoutMs", 15000)
            put("maxBytes", 16 * 1024 * 1024)
            put("allowInsecureTls", allowInsecure)
        }
        val reply = HttpBridge.request(opts.toString())
        val meta = runCatching { JSONObject(reply.meta) }.getOrNull()
        if (reply.code != 0 || reply.body.isBlank()) {
            val err = meta?.optString("error", "") ?: reply.meta
            return@withContext SubFetchResult(ok = false, error = err)
        }
        var content = reply.body.trim()
        val compact = content.replace(Regex("[\\s\\r\\n]+"), "")
        if (Regex("^[A-Za-z0-9+/=_-]+$").matches(compact)) {
            val decoded = runCatching { decodeB64Utf8(compact) }.getOrNull()
            if (!decoded.isNullOrEmpty() && decoded.contains("://")) content = decoded
        }
        val nodes = parseNodesFromText(content)
        val usage = parseSubUserinfo(meta?.optString("userinfo", ""))
        SubFetchResult(ok = true, nodes = nodes, usage = usage)
    }

    private fun parseSubUserinfo(header: String?): SubUsage? {
        if (header.isNullOrBlank()) return null
        val map = HashMap<String, Long>()
        for (part in header.split(';')) {
            val eq = part.indexOf('=')
            if (eq > 0) {
                val k = part.substring(0, eq).trim().lowercase(Locale.ROOT)
                val v = part.substring(eq + 1).trim().toLongOrNull()
                if (v != null && v >= 0L) map[k] = v
            }
        }
        if (map.isEmpty()) return null
        return SubUsage(
            up = map["upload"] ?: 0L,
            down = map["download"] ?: 0L,
            total = map["total"] ?: 0L,
            expire = map["expire"] ?: 0L
        )
    }

    suspend fun consumePendingSublist(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val txt = readTextFile(pendingSubPath()).trim()
        if (txt.isEmpty()) return@withContext emptyList()
        deleteFile(pendingSubPath())
        txt.lines().mapNotNull { line ->
            val sep = line.indexOf(':')
            if (sep <= 0) null
            else line.substring(0, sep) to runCatching { decodeB64Utf8(line.substring(sep + 1)) }.getOrDefault("")
        }.filter { it.second.isNotEmpty() }
    }

    // ---------------------------------------------------------------- Probes (TCPing, HTTP Delay, Check IP, Flag)

    private val sysDnsDomainRe = Regex(
        "^(?=.{1,253}$)[A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9_])?(?:\\.[A-Za-z0-9_](?:[A-Za-z0-9_-]{0,61}[A-Za-z0-9_])?)*$"
    )
    private val reservedLocalNames = setOf("localhost", "localdns", "gateway.local", "dns-gateway.local")
    private val reservedLocalSuffixRe = Regex("\\.(?:local|localhost|localdomain)$", RegexOption.IGNORE_CASE)
    private val ipv4LiteralRe = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )
    private val ipCheckValidRe = Regex("^[0-9a-fA-F:.]{3,45}$")

    private suspend fun <T> withProbeSlot(block: suspend (Int) -> T): T {
        probeSlots.acquire()
        val slot = slotMutex.withLock { freeSlots.removeFirst() }
        return try {
            block(slot)
        } finally {
            slotMutex.withLock { freeSlots.addLast(slot) }
            probeSlots.release()
        }
    }

    private fun isReservedLocalName(name: String): Boolean {
        val h = name.trim().lowercase(Locale.ROOT).trimEnd('.')
        if (h.isEmpty()) return false
        return h in reservedLocalNames || reservedLocalSuffixRe.containsMatchIn(h)
    }

    private fun unwrapHostBrackets(host: String): String {
        val t = host.trim()
        return if (t.startsWith("[") && t.endsWith("]") && t.length > 2) t.substring(1, t.length - 1) else t
    }

    private fun isIpLiteral(host: String): Boolean {
        val bare = unwrapHostBrackets(host).substringBefore('%')
        if (bare.isEmpty()) return false
        if (ipv4LiteralRe.matches(bare)) return true
        if (':' !in bare) return false
        return runCatching { InetAddress.getByName(bare) }.isSuccess
    }

    private fun hostOf(value: String): String {
        var h = value.trim()
        if (h.isEmpty()) return ""
        h = h.replace(Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[/?#].*$"), "")
        if (h.startsWith("[")) {
            val idx = h.indexOf(']')
            return if (idx > 0) h.substring(1, idx) else ""
        }
        val firstColon = h.indexOf(':')
        if (firstColon >= 0 && h.indexOf(':', firstColon + 1) < 0) {
            h = h.substring(0, firstColon)
        }
        return h
    }

    private fun systemDnsServersList(): List<String> {
        val arr = NetInfo.systemDnsServers(app)
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val ip = unwrapHostBrackets(arr.optString(i, "")).substringBefore('%').trim()
            if (ip.isEmpty() || ip == "0.0.0.0" || ip == "::") continue
            if (isIpLiteral(ip)) out.add(ip)
        }
        return out.toList()
    }

    private fun outboundResolverServers(settingsObj: JSONObject): List<String> {
        if (settingsObj.optBoolean("dnsSystemResolveOutbound", true)) {
            return systemDnsServersList()
        }
        val raw = settingsObj.optString("dnsOutboundDomain", "")
        val entries = raw.split(Regex("[\\s,;]+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (entries.isEmpty()) return systemDnsServersList()
        val out = LinkedHashSet<String>()
        for (entry in entries) {
            val h = hostOf(entry).substringBefore('%')
            if (h.equals("localdns", ignoreCase = true)) {
                out.addAll(systemDnsServersList())
            } else if (h.isNotEmpty() && h != "0.0.0.0" && h != "::" && isIpLiteral(h)) {
                out.add(unwrapHostBrackets(h))
            }
        }
        return if (out.isEmpty()) systemDnsServersList() else out.toList()
    }

    private fun dnsjsonQuery(domain: String, server: String): List<String> {
        if (isReservedLocalName(domain)) return emptyList()
        val outText = if (!isNonRoot()) {
            RootShell.run(
                "${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} dnsjson ${RootShell.sq(domain)} ${RootShell.sq(server)} 2>/dev/null",
                4_500L
            ).out
        } else {
            val helper = NonRootEnv.bin(app, "xhuskydg_helper")
            if (!helper.canExecute()) return emptyList()
            var proc: Process? = null
            try {
                proc = ProcessBuilder(helper.path, "dnsjson", domain, server)
                    .redirectErrorStream(false)
                    .start()
                proc.outputStream.close()
                val text = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                proc.waitFor(4, TimeUnit.SECONDS)
                text
            } catch (_: Throwable) {
                ""
            } finally {
                proc?.destroyForcibly()
            }
        }
        val j = runCatching { JSONObject(outText.trim()) }.getOrNull() ?: return emptyList()
        if (j.optBoolean("error", true)) return emptyList()
        val ips = LinkedHashSet<String>()
        for (key in arrayOf("ipv4", "ipv6")) {
            val arr = j.optJSONArray(key) ?: continue
            for (i in 0 until arr.length()) {
                val ip = arr.optString(i, "").trim()
                if (ip.isNotEmpty()) ips.add(ip)
            }
        }
        return ips.toList()
    }

    private fun resolveDomainCached(domain: String, servers: List<String>): List<String> {
        if (isReservedLocalName(domain) || servers.isEmpty()) return emptyList()
        val tried = servers.take(3)
        val cacheKey = "$domain|${tried.joinToString(",")}"
        val now = System.currentTimeMillis()
        val cached = sysDnsProbeCache[cacheKey]
        if (cached != null && now - cached.first < 30_000L && cached.second.isNotEmpty()) {
            return cached.second
        }
        for (srv in tried) {
            val ips = dnsjsonQuery(domain, srv)
            if (ips.isNotEmpty()) {
                sysDnsProbeCache[cacheKey] = System.currentTimeMillis() to ips
                return ips
            }
        }
        return emptyList()
    }

    private fun collectOutboundAndDnsDomains(cfg: JSONObject): List<String> {
        val found = LinkedHashSet<String>()
        val skipProto = setOf("freedom", "blackhole", "dns", "loopback")
        val keys = setOf("address", "endpoint", "server", "host")
        fun walk(node: Any?, depth: Int) {
            if (node == null || depth > 6) return
            when (node) {
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i), depth + 1)
                is JSONObject -> {
                    val it = node.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        val v = node.opt(k)
                        if (v is String && k in keys) {
                            val h = hostOf(v).lowercase(Locale.ROOT)
                            if (h.isNotEmpty() && sysDnsDomainRe.matches(h) && !isIpLiteral(h) &&
                                '.' in h && !isReservedLocalName(h)
                            ) {
                                found.add(h)
                            }
                        } else if (v is JSONObject || v is JSONArray) {
                            walk(v, depth + 1)
                        }
                    }
                }
            }
        }
        val outbounds = cfg.optJSONArray("outbounds")
        if (outbounds != null) {
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                if (ob.optString("protocol") in skipProto) continue
                walk(ob.opt("settings"), 0)
            }
        }
        val dnsServers = cfg.optJSONObject("dns")?.optJSONArray("servers")
        if (dnsServers != null) {
            for (i in 0 until dnsServers.length()) {
                val item = dnsServers.opt(i)
                val addr = when (item) {
                    is String -> item
                    is JSONObject -> item.optString("address", "")
                    else -> ""
                }
                if (addr.isEmpty()) continue
                val h = hostOf(addr).lowercase(Locale.ROOT)
                if (h.isNotEmpty() && sysDnsDomainRe.matches(h) && !isIpLiteral(h) &&
                    h != "localhost" && h != "fakedns" && '.' in h && !isReservedLocalName(h)
                ) {
                    found.add(h)
                }
            }
        }
        return found.toList()
    }

    private suspend fun pinProbeDns(configStr: String, settingsObj: JSONObject): String {
        return try {
            val cfg = JSONObject(configStr)
            val dns = cfg.optJSONObject("dns") ?: JSONObject().also { cfg.put("dns", it) }
            val hosts = dns.optJSONObject("hosts") ?: JSONObject().also { dns.put("hosts", it) }

            if (settingsObj.optBoolean("dnsSystemResolveOutbound", true)) {
                val domains = collectOutboundAndDnsDomains(cfg)
                val servers = outboundResolverServers(settingsObj)
                if (domains.isNotEmpty() && servers.isNotEmpty()) {
                    val resolved = coroutineScope {
                        domains.map { d ->
                            async(Dispatchers.IO) {
                                d to (withTimeoutOrNull(4_000L) { resolveDomainCached(d, servers) }.orEmpty())
                            }
                        }.awaitAll()
                    }
                    for ((d, ips) in resolved) {
                        if (ips.isNotEmpty() && !hosts.has(d)) {
                            hosts.put(d, JSONArray(ips))
                        }
                    }
                }
            }

            val sysDns = systemDnsServersList()
            val localList = if (sysDns.isNotEmpty()) sysDns else listOf("#3")
            for (localName in arrayOf("localdns", "dns-gateway.local")) {
                if (!hosts.has(localName)) {
                    hosts.put(localName, JSONArray(localList))
                }
            }
            cfg.toString()
        } catch (_: Throwable) {
            configStr
        }
    }

    private fun hostStringsFromJson(hosts: JSONObject?, key: String): List<String> {
        if (hosts == null) return emptyList()
        val v = hosts.opt(key) ?: hosts.opt(key.lowercase(Locale.ROOT)) ?: return emptyList()
        val out = ArrayList<String>()
        when (v) {
            is String -> if (v.isNotBlank()) out.add(v.trim())
            is JSONArray -> for (i in 0 until v.length()) {
                val item = v.optString(i, "").trim()
                if (item.isNotEmpty()) out.add(item)
            }
        }
        return out
    }

    private suspend fun resolveDialHosts(baseCfgStr: String, targetHost: String, settingsObj: JSONObject): String {
        val cfg = runCatching { JSONObject(baseCfgStr) }.getOrNull()
        val hosts = cfg?.optJSONObject("dns")?.optJSONObject("hosts")
        if (isReservedLocalName(targetHost)) {
            val name = targetHost.trim().lowercase(Locale.ROOT)
            var ips = hostStringsFromJson(hosts, name).filter { isIpLiteral(it) }
            if (ips.isEmpty() && (name == "localdns" || name == "dns-gateway.local")) {
                ips = systemDnsServersList()
            }
            if (ips.isEmpty()) {
                val localArr = NetInfo.localAddresses(app)
                val addrs = ArrayList<String>()
                for (i in 0 until localArr.length()) {
                    localArr.optJSONObject(i)?.optString("addr")?.takeIf { it.isNotEmpty() }?.let { addrs.add(it) }
                }
                ips = addrs
            }
            return (if (ips.isNotEmpty()) ips else listOf("127.0.0.1")).joinToString(",")
        }
        val cleanTarget = unwrapHostBrackets(targetHost)
        if (isIpLiteral(cleanTarget)) return cleanTarget

        var lookupName = cleanTarget
        val mapped = hostStringsFromJson(hosts, cleanTarget)
        val mappedIps = mapped.filter { isIpLiteral(it) }
        if (mappedIps.isNotEmpty()) return mappedIps.take(8).joinToString(",")
        val firstAlias = mapped.firstOrNull()
        if (firstAlias != null && '.' in firstAlias && !isReservedLocalName(firstAlias)) {
            lookupName = firstAlias
        }

        val servers = outboundResolverServers(settingsObj).ifEmpty { systemDnsServersList() }
        if (servers.isEmpty()) return ""
        val ips = withTimeoutOrNull(4_000L) { resolveDomainCached(lookupName, servers) }.orEmpty()
        return ips.take(8).joinToString(",")
    }

    suspend fun tcpPing(hostCsv: String, port: Int, timeoutMs: Int = 1000): Long = withContext(Dispatchers.IO) {
        if (!isNonRoot()) {
            val r = RootShell.run(
                "timeout ${(timeoutMs / 1000) + 4} ${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} tcping ${RootShell.sq(hostCsv)} $port $timeoutMs 2>/dev/null",
                timeoutMs + 5000L
            )
            return@withContext r.out.trim().lines().lastOrNull()?.toLongOrNull() ?: -1L
        }
        val helper = NonRootEnv.bin(app, "xhuskydg_helper")
        if (helper.canExecute()) {
            var proc: Process? = null
            try {
                proc = ProcessBuilder(helper.path, "tcping", hostCsv, port.toString(), timeoutMs.toString())
                    .redirectErrorStream(false)
                    .start()
                proc.outputStream.close()
                val text = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                proc.waitFor((timeoutMs + 2000L), TimeUnit.MILLISECONDS)
                val ms = text.trim().lines().lastOrNull()?.toLongOrNull()
                if (ms != null) return@withContext ms
            } catch (_: Throwable) {
            } finally {
                proc?.destroyForcibly()
            }
        }
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        for (rawIp in hostCsv.split(',')) {
            val ip = unwrapHostBrackets(rawIp.trim())
            if (ip.isEmpty()) continue
            val leftMs = ((deadline - System.nanoTime()) / 1_000_000L).toInt()
            if (leftMs <= 0) break
            val t0 = System.nanoTime()
            val ok = try {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(ip, port), leftMs)
                }
                true
            } catch (_: Throwable) {
                false
            }
            if (ok) return@withContext ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        }
        -1L
    }

    suspend fun probeTcpingNode(node: NodeItem, settingsObj: JSONObject): Pair<PingResult, String> = withContext(Dispatchers.IO) {
        val compiled = compiler.compileXray(node.rawUri, settingsObj.toString(), "{}", isNonRoot())
        if (!compiled.ok) return@withContext PingResult("?", false) to "${node.name}: compile error"
        val target = compiler.probeTarget(compiled.config) ?: return@withContext PingResult("?", false) to "${node.name}: invalid target"
        if (target.udp) return@withContext PingResult("N/A", false, isMuted = true) to "${node.name}: UDP skipped"
        val dialHosts = resolveDialHosts(compiled.config, target.host, settingsObj)
        if (dialHosts.isEmpty()) {
            return@withContext PingResult("?", false) to "${node.name} (${target.host}:${target.port}): resolve failed"
        }
        val ms = tcpPing(dialHosts, target.port, 1000)
        if (ms >= 0) PingResult("${ms}ms", true) to "${node.name} ($dialHosts:${target.port}): ${ms}ms"
        else PingResult("?", false) to "${node.name} ($dialHosts:${target.port}): timeout"
    }

    suspend fun probeHttpNode(
        node: NodeItem,
        settingsObj: JSONObject,
        fallback: Boolean = false
    ): Pair<PingResult, String> = withContext(Dispatchers.IO) {
        val compiled = compiler.compileXray(node.rawUri, settingsObj.toString(), "{}", isNonRoot())
        if (!compiled.ok) return@withContext PingResult("?", false) to "${node.name}: compile error"
        val urls = if (fallback) {
            listOf("https://www.gstatic.com/generate_204", "https://www.google.com/generate_204")
        } else {
            listOf("https://www.gstatic.com/generate_204")
        }
        var ms = -1L
        for (probeUrl in urls) {
            ms = withProbeSlot { slot ->
                val built = compiler.buildProbeConfigJson(compiled.config, slot, "obs", probeUrl, isNonRoot())
                if (!built.ok) return@withProbeSlot -1L
                val finalCfg = pinProbeDns(built.config, settingsObj)
                val ip = "127.17.1.${10 + slot}"
                val port = 21000 + slot
                runObsProbeProcess(slot, ip, port, finalCfg)
            }
            if (ms >= 0L) break
        }
        if (ms >= 0L) PingResult("${ms}ms", true) to "${node.name}: HTTP ${ms}ms"
        else PingResult("?", false) to "${node.name}: HTTP failed"
    }

    private suspend fun runObsProbeProcess(slot: Int, ip: String, port: Int, cfgJson: String): Long {
        if (!isNonRoot()) {
            val probeDir = "${stubDir()}/run/nodetest"
            val tmpFile = "$probeDir/$slot.json"
            val cfgB64 = encodeB64Utf8(cfgJson)
            val script = """
                umask 077
                mkdir -p ${RootShell.sq(probeDir)} 2>/dev/null
                chmod 700 ${RootShell.sq(probeDir)} 2>/dev/null
                XPID=""
                cleanup() { [ -n "${"$"}XPID" ] && kill -9 "${"$"}XPID" 2>/dev/null; rm -f ${RootShell.sq(tmpFile)}; }
                trap cleanup EXIT HUP INT TERM
                printf '%s' ${RootShell.sq(cfgB64)} | base64 -d > ${RootShell.sq(tmpFile)}
                if [ -s ${RootShell.sq("${geoDirPath()}/geoip.dat")} ] && [ -s ${RootShell.sq("${geoDirPath()}/geosite.dat")} ]; then
                    export XRAY_LOCATION_ASSET=${RootShell.sq(geoDirPath())}
                else
                    export XRAY_LOCATION_ASSET=${RootShell.sq("${modDir()}/bin")}
                fi
                ${modDir()}/bin/xhuskydg_helper runas ${modDir()}/bin/xray run -c ${RootShell.sq(tmpFile)} >/dev/null 2>&1 &
                XPID=${"$"}!
                RES=${"$"}('${modDir()}/bin/xhuskydg_helper' obsprobe $ip:$port 12000 proxy 2>/dev/null)
                cleanup
                trap - EXIT
                printf '%s' "${"$"}RES"
            """.trimIndent()
            val r = RootShell.run("timeout 15 sh -c ${RootShell.sq(script)}", 18_000)
            for (line in r.out.lines()) {
                val f = line.trim().split('\t')
                if (f.size >= 3 && f[0] == "proxy" && f[1] == "1") {
                    val ms = f[2].toLongOrNull()
                    if (ms != null && ms >= 0) return ms.coerceAtLeast(1L)
                }
            }
            return -1L
        }
        val dir = File(app.cacheDir, "nodetest").apply { mkdirs() }
        val cfgFile = File(dir, "$slot.json")
        val xray = NonRootEnv.bin(app, "xray")
        val helper = NonRootEnv.bin(app, "xhuskydg_helper")
        val assets = NonRootEnv.runtimeAssets(app)
        if (!xray.canExecute() || !helper.canExecute()) return -1L
        var xrayProc: Process? = null
        var helperProc: Process? = null
        return try {
            cfgFile.writeText(cfgJson, Charsets.UTF_8)
            val pb = ProcessBuilder(xray.path, "run", "-c", cfgFile.path)
            pb.environment()["XRAY_LOCATION_ASSET"] = assets.path
            pb.redirectInput(ProcessBuilder.Redirect.from(File("/dev/null")))
            pb.redirectOutput(ProcessBuilder.Redirect.to(File("/dev/null")))
            pb.redirectError(ProcessBuilder.Redirect.to(File("/dev/null")))
            xrayProc = pb.start()
            helperProc = ProcessBuilder(helper.path, "obsprobe", "$ip:$port", "12000", "proxy")
                .redirectErrorStream(false)
                .start()
            helperProc.outputStream.close()
            val out = helperProc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            helperProc.waitFor(15, TimeUnit.SECONDS)
            var found = -1L
            for (line in out.lines()) {
                val f = line.trim().split('\t')
                if (f.size >= 3 && f[0] == "proxy" && f[1] == "1") {
                    val ms = f[2].toLongOrNull()
                    if (ms != null && ms >= 0) {
                        found = ms.coerceAtLeast(1L)
                        break
                    }
                }
            }
            found
        } catch (_: Throwable) {
            -1L
        } finally {
            helperProc?.destroyForcibly()
            xrayProc?.destroyForcibly()
            cfgFile.delete()
        }
    }

    private suspend fun <T> probeWithTempSocks(slot: Int, cfgJson: String, block: suspend (String) -> T): T {
        val dir = File(app.cacheDir, "nodetest").apply { mkdirs() }
        val cfgFile = File(dir, "$slot.json")
        val xray = NonRootEnv.bin(app, "xray")
        val assets = NonRootEnv.runtimeAssets(app)
        var proc: Process? = null
        return try {
            cfgFile.writeText(cfgJson, Charsets.UTF_8)
            val pb = ProcessBuilder(xray.path, "run", "-c", cfgFile.path)
            pb.environment()["XRAY_LOCATION_ASSET"] = assets.path
            pb.redirectInput(ProcessBuilder.Redirect.from(File("/dev/null")))
            pb.redirectOutput(ProcessBuilder.Redirect.to(File("/dev/null")))
            pb.redirectError(ProcessBuilder.Redirect.to(File("/dev/null")))
            proc = pb.start()
            val addr = "127.17.1.${10 + slot}:${21000 + slot}"
            delay(380)
            block(addr)
        } finally {
            proc?.destroyForcibly()
            cfgFile.delete()
        }
    }

    suspend fun probeIpOrFlagNode(node: NodeItem, settingsObj: JSONObject, flagOnly: Boolean): Pair<String, String> =
        withProbeSlot { slot ->
            withContext(Dispatchers.IO) {
                val compiled = compiler.compileXray(node.rawUri, settingsObj.toString(), "{}", isNonRoot())
                if (!compiled.ok) return@withContext "" to "${node.name}: compile error"
                val built = compiler.buildProbeConfigJson(compiled.config, slot, "socks", "", isNonRoot())
                if (!built.ok) return@withContext "" to "${node.name}: probe build error"
                val finalCfg = pinProbeDns(built.config, settingsObj)
                val urls = if (flagOnly) {
                    listOf("https://cloudflare.com/cdn-cgi/trace")
                } else {
                    listOf("https://icanhazip.com", "https://api.ip.sb/ip")
                }
                if (!isNonRoot()) {
                    val probeDir = "${stubDir()}/run/nodetest"
                    val tmpFile = "$probeDir/$slot.json"
                    val cfgB64 = encodeB64Utf8(finalCfg)
                    val startCmd = """
                        umask 077
                        mkdir -p ${RootShell.sq(probeDir)} 2>/dev/null
                        chmod 700 ${RootShell.sq(probeDir)} 2>/dev/null
                        printf '%s' ${RootShell.sq(cfgB64)} | base64 -d > ${RootShell.sq(tmpFile)}
                        if [ -s ${RootShell.sq("${geoDirPath()}/geoip.dat")} ] && [ -s ${RootShell.sq("${geoDirPath()}/geosite.dat")} ]; then
                            export XRAY_LOCATION_ASSET=${RootShell.sq(geoDirPath())}
                        else
                            export XRAY_LOCATION_ASSET=${RootShell.sq("${modDir()}/bin")}
                        fi
                        ${modDir()}/bin/xhuskydg_helper runas ${modDir()}/bin/xray run -c ${RootShell.sq(tmpFile)} >/dev/null 2>&1 &
                        XPID=${"$"}!
                        ( sleep 40
                          grep -qa ${RootShell.sq(tmpFile)} /proc/${"$"}XPID/cmdline 2>/dev/null && kill -9 ${"$"}XPID 2>/dev/null
                          rm -f ${RootShell.sq(tmpFile)} ) >/dev/null 2>&1 &
                        printf '%s %s' "${"$"}XPID" "${"$"}!"
                    """.trimIndent()
                    val handle = RootShell.run(startCmd, 10_000).out.trim()
                    val parts = handle.split(Regex("\\s+")).filter { it.isNotEmpty() && it.all { c -> c.isDigit() } }
                    val xpid = parts.getOrNull(0).orEmpty()
                    val wpid = parts.getOrNull(1).orEmpty()
                    try {
                        var answer = ""
                        val socks = "127.17.1.${10 + slot}:${21000 + slot}"
                        for (attempt in 0 until 4) {
                            delay(if (attempt == 0) 450L else 500L)
                            val url = urls[attempt % urls.size]
                            val r = HttpBridge.request(JSONObject().apply {
                                put("url", url); put("socks", socks); put("timeoutMs", 4000)
                            }.toString())
                            if (r.code == 0 && r.body.isNotBlank()) {
                                val cand = if (flagOnly) parseTraceLoc(r.body) else r.body.trim().takeIf { ipCheckValidRe.matches(it) }.orEmpty()
                                if (cand.isNotEmpty()) {
                                    answer = cand
                                    break
                                }
                            }
                        }
                        answer to "${node.name}: ${answer.ifEmpty { "failed" }}"
                    } finally {
                        if (xpid.isNotEmpty() || wpid.isNotEmpty()) {
                            val killWatchdog = if (wpid.isNotEmpty()) "kill -9 $wpid 2>/dev/null; " else ""
                            val killXray = if (xpid.isNotEmpty()) "grep -qa ${RootShell.sq(tmpFile)} /proc/$xpid/cmdline 2>/dev/null && kill -9 $xpid 2>/dev/null; " else ""
                            RootShell.run("$killXray${killWatchdog}rm -f ${RootShell.sq(tmpFile)}", 5_000)
                        }
                    }
                } else {
                    var answer = ""
                    probeWithTempSocks(slot, finalCfg) { socks ->
                        for (attempt in 0 until 4) {
                            delay(if (attempt == 0) 400L else 500L)
                            val url = urls[attempt % urls.size]
                            val r = HttpBridge.request(JSONObject().apply {
                                put("url", url); put("socks", socks); put("timeoutMs", 4000)
                            }.toString())
                            if (r.code == 0 && r.body.isNotBlank()) {
                                val cand = if (flagOnly) parseTraceLoc(r.body) else r.body.trim().takeIf { ipCheckValidRe.matches(it) }.orEmpty()
                                if (cand.isNotEmpty()) {
                                    answer = cand
                                    break
                                }
                            }
                        }
                    }
                    answer to "${node.name}: ${answer.ifEmpty { "failed" }}"
                }
            }
        }

    private fun parseTraceLoc(text: String): String {
        val m = Regex("^loc=([A-Za-z]{2})\\s*$", RegexOption.MULTILINE).find(text) ?: return ""
        val code = m.groupValues[1].lowercase(Locale.ROOT)
        return if (code == "xx" || code == "t1") "" else code
    }

    // ---------------------------------------------------------------- WARP Generator

    data class WarpGenResult(
        val ok: Boolean,
        val endpointHost: String = "",
        val endpointPort: String = "2408",
        val privateKey: String = "",
        val publicKey: String = "",
        val reserved: String = "",
        val localAddress: String = "172.16.0.2/32",
        val mtu: String = "1280"
    )

    suspend fun generateWarpAccount(): WarpGenResult = withContext(Dispatchers.IO) {
        val genOut = if (isNonRoot()) {
            val pb = ProcessBuilder(NonRootEnv.bin(app, "xray").path, "wg", "genkey")
            pb.start().inputStream.bufferedReader().readText()
        } else {
            RootShell.run("${RootShell.sq(modDir() + "/bin/xray")} wg genkey", 10_000).out
        }
        var priv = ""
        var pub = ""
        for (line in genOut.lines()) {
            val tr = line.trim()
            if (tr.startsWith("PrivateKey:")) priv = tr.removePrefix("PrivateKey:").trim()
            else if (tr.startsWith("Password (PublicKey):")) pub = tr.removePrefix("Password (PublicKey):").trim()
        }
        if (priv.isEmpty() || pub.isEmpty()) return@withContext WarpGenResult(false)

        val regReply = HttpBridge.request(JSONObject().apply {
            put("url", "https://api.cloudflareclient.com/v0a2158/reg")
            put("method", "POST")
            put("headers", JSONObject().apply {
                put("CF-Client-Version", "a-7.21-0721")
                put("User-Agent", "okhttp/0.7.21")
                put("Content-Type", "application/json; charset=UTF-8")
            })
            put("body", JSONObject().apply {
                put("key", pub); put("type", "Android"); put("model", "Android"); put("locale", "en_US")
            }.toString())
            put("timeoutMs", 15000)
        }.toString())
        if (regReply.code != 0) return@withContext WarpGenResult(false)
        val reg = runCatching { JSONObject(regReply.body) }.getOrNull() ?: return@withContext WarpGenResult(false)
        val cfg = reg.optJSONObject("config") ?: return@withContext WarpGenResult(false)
        val peer = cfg.optJSONArray("peers")?.optJSONObject(0) ?: return@withContext WarpGenResult(false)
        val peerPub = peer.optString("public_key", "")
        if (peerPub.isEmpty()) return@withContext WarpGenResult(false)
        val ep = peer.optJSONObject("endpoint")?.let { it.optString("host").ifEmpty { it.optString("v4") } }.orEmpty()
            .ifEmpty { "engage.cloudflareclient.com:2408" }
        val hostPart = ep.substringBefore(':')
        val portPart = ep.substringAfter(':', "2408")
        val clientId = cfg.optString("client_id", "")
        val reserved = if (clientId.isNotEmpty()) {
            runCatching {
                val b = Base64.decode(clientId, Base64.DEFAULT)
                b.joinToString(",") { (it.toInt() and 0xFF).toString() }
            }.getOrDefault("")
        } else ""
        val ifAddrs = cfg.optJSONObject("interface")?.optJSONObject("addresses")
        val addrList = ArrayList<String>()
        ifAddrs?.optString("v4")?.takeIf { it.isNotEmpty() }?.let { addrList.add("$it/32") }
        ifAddrs?.optString("v6")?.takeIf { it.isNotEmpty() }?.let { addrList.add("$it/128") }
        WarpGenResult(
            ok = true,
            endpointHost = hostPart,
            endpointPort = portPart,
            privateKey = priv,
            publicKey = peerPub,
            reserved = reserved,
            localAddress = if (addrList.isEmpty()) "172.16.0.2/32" else addrList.joinToString(",")
        )
    }

    // ---------------------------------------------------------------- Proxy Info

    suspend fun fetchProxyInfo(nodeLabel: String): ProxyInfoData = coroutineScope {
        val socks = socksLoopback()
        val (sa, sp) = socksAddrPort()
        LatencyProbe.reset()

        val geoJob = async(Dispatchers.IO) {
            val res1 = async { queryGeoSource("https://api.ip.sb/geoip", socks, isIpSb = true) }
            val res2 = async { queryGeoSource("https://ipwho.is/", socks, isIpSb = false) }
            val a = res1.await()
            val b = res2.await()
            listOfNotNull(a, b).maxByOrNull { it.completeness }
        }
        val pingJob = async(Dispatchers.IO) {
            LatencyProbe.probe(sa, sp)
        }
        val geo = geoJob.await()
        val pingMs = pingJob.await()
        val serverTxt = if (pingMs > 0) "${pingMs}ms" else "failed"
        if (geo == null) {
            ProxyInfoData(
                node = nodeLabel,
                serverText = serverTxt,
                serverOk = pingMs > 0,
                stateMessage = "Lookup failed",
                isError = true
            )
        } else {
            geo.data.copy(
                node = nodeLabel,
                serverText = serverTxt,
                serverOk = pingMs > 0,
                stateMessage = if (pingMs > 0) "OK · ${pingMs}ms" else "",
                isError = false
            )
        }
    }

    private data class GeoReply(val data: ProxyInfoData, val completeness: Int)

    private fun queryGeoSource(url: String, socks: String, isIpSb: Boolean): GeoReply? {
        val r = HttpBridge.request(JSONObject().apply {
            put("url", url); put("socks", socks); put("timeoutMs", 8000); put("failOnError", false)
        }.toString())
        if (r.code != 0 || r.body.isBlank()) return null
        val o = runCatching { JSONObject(r.body.trim()) }.getOrNull() ?: return null
        val ip = o.optString("ip", "")
        if (ip.isBlank()) return null
        val meta = runCatching { JSONObject(r.meta) }.getOrNull()
        val totalMs = meta?.optLong("totalMs", -1L) ?: -1L
        val latText = if (totalMs > 0) "${totalMs}ms" else "-"
        val data = if (isIpSb) {
            ProxyInfoData(
                ip = ip,
                isp = o.optString("isp", "-").ifEmpty { "-" },
                org = o.optString("organization", o.optString("asn_organization", "-")).ifEmpty { "-" },
                asn = o.optString("asn", "-").ifEmpty { "-" },
                latencyText = latText,
                country = o.optString("country", "-").ifEmpty { "-" },
                region = o.optString("region", "-").ifEmpty { "-" },
                city = o.optString("city", "-").ifEmpty { "-" },
                timezone = o.optString("timezone", "-").ifEmpty { "-" },
                postal = o.optString("postal_code", "-").ifEmpty { "-" },
                continent = o.optString("continent_code", "-").ifEmpty { "-" },
                lat = if (o.has("latitude")) o.optDouble("latitude").toString() else "-",
                lon = if (o.has("longitude")) o.optDouble("longitude").toString() else "-"
            )
        } else {
            if (!o.optBoolean("success", true)) return null
            val c = o.optJSONObject("connection")
            val tz = o.optJSONObject("timezone")
            ProxyInfoData(
                ip = ip,
                isp = c?.optString("isp", "-")?.ifEmpty { "-" } ?: "-",
                org = c?.optString("org", "-")?.ifEmpty { "-" } ?: "-",
                asn = c?.optString("asn", "-")?.ifEmpty { "-" } ?: "-",
                latencyText = latText,
                country = o.optString("country", "-").ifEmpty { "-" },
                region = o.optString("region", "-").ifEmpty { "-" },
                city = o.optString("city", "-").ifEmpty { "-" },
                timezone = tz?.optString("id", "-")?.ifEmpty { "-" } ?: "-",
                postal = o.optString("postal", "-").ifEmpty { "-" },
                continent = o.optString("continent_code", "-").ifEmpty { "-" },
                lat = if (o.has("latitude")) o.optDouble("latitude").toString() else "-",
                lon = if (o.has("longitude")) o.optDouble("longitude").toString() else "-"
            )
        }
        val score = listOf(data.isp, data.asn, data.country, data.city, data.lat).count { it != "-" }
        return GeoReply(data, score)
    }

    // ---------------------------------------------------------------- Monitors (Traffic / Latency / Logs)

    suspend fun pollTrafficNonRootJson(): String = withContext(Dispatchers.IO) {
        val iface = TrafficMeter.vpnInterfaceName(app)
        var tx = -1L; var rx = -1L; var src = ""
        if (iface != null) {
            tx = TrafficMeter.ifaceStat(iface, true)
            rx = TrafficMeter.ifaceStat(iface, false)
            if (tx >= 0 && rx >= 0) src = "TrafficStats"
            else {
                val stx = TrafficMeter.sysfsStat(iface, "tx_bytes")
                val srx = TrafficMeter.sysfsStat(iface, "rx_bytes")
                if (stx >= 0 && srx >= 0) { tx = stx; rx = srx; src = "sysfs" }
            }
        }
        JSONObject().apply {
            put("nonroot", true)
            put("iface", iface ?: "")
            put("tx", tx)
            put("rx", rx)
            put("src", src)
            put("uidTx", android.net.TrafficStats.getUidTxBytes(android.os.Process.myUid()))
            put("uidRx", android.net.TrafficStats.getUidRxBytes(android.os.Process.myUid()))
        }.toString()
    }

    data class RootTunnelSample(
        val tx: Long,
        val rx: Long,
        val iface: String,
        val source: String,
        val live: Boolean
    )

    suspend fun pollTrafficTunnelRoot(rootEngine: String = "tun"): RootTunnelSample = withContext(Dispatchers.IO) {
        if (rootEngine != "tun") {
            val stats = XrayStatsClient.queryInboundTraffic(XrayStatsClient.STATS_HOST, XrayStatsClient.STATS_PORT)
            if (stats != null) {
                val lbl = when (rootEngine) {
                    "tproxy" -> "tproxy (:810)"
                    "bpf2socks" -> "bpf2socks (:809)"
                    else -> "xray-stats"
                }
                return@withContext RootTunnelSample(stats[0], stats[1], lbl, "root:xray_stats", true)
            }
        }
        val r = RootShell.run(
            "cat /sys/class/net/${TrafficMeter.ROOT_IFACE}/statistics/tx_bytes /sys/class/net/${TrafficMeter.ROOT_IFACE}/statistics/rx_bytes 2>/dev/null",
            5_000
        )
        val nums = r.out.trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
        if (nums.size >= 2 && nums[0] >= 0L && nums[1] >= 0L) {
            return@withContext RootTunnelSample(nums[0], nums[1], TrafficMeter.ROOT_IFACE, "root:tun", true)
        }
        val stats = XrayStatsClient.queryInboundTraffic(XrayStatsClient.STATS_HOST, XrayStatsClient.STATS_PORT)
        if (stats != null) {
            val lbl = when (rootEngine) {
                "tproxy" -> "tproxy (:810)"
                "bpf2socks" -> "bpf2socks (:809)"
                else -> "xray-stats"
            }
            return@withContext RootTunnelSample(stats[0], stats[1], lbl, "root:xray_stats", true)
        }
        val ipt = RootShell.run(
            "iptables -t mangle -L XRAY_TP_PRE -v -n -x 2>/dev/null; echo '---HS---'; " +
                "iptables -t mangle -L XRAY_TP_HS -v -n -x 2>/dev/null; echo '---V6PRE---'; " +
                "ip6tables -t mangle -L XRAY_TP_PRE -v -n -x 2>/dev/null; echo '---V6HS---'; " +
                "ip6tables -t mangle -L XRAY_TP_HS -v -n -x 2>/dev/null",
            5_000
        )
        val tp = XrayStatsClient.parseTproxyIptablesCounters(ipt.out)
        if (tp != null) {
            return@withContext RootTunnelSample(tp[0], tp[1], "tproxy (:810)", "root:tproxy_ipt", true)
        }
        val idleIface = when (rootEngine) {
            "tproxy" -> "tproxy"
            "bpf2socks" -> "bpf2socks"
            else -> TrafficMeter.ROOT_IFACE
        }
        RootTunnelSample(-1L, -1L, idleIface, "none", false)
    }

    suspend fun pollTrafficDevicesRoot(): String = withContext(Dispatchers.IO) {
        val helper = RootShell.sq("${modDir()}/bin/xhuskydg_helper")
        val file = RootShell.sq("${stubDir()}/run/traffic")
        val r = RootShell.run("$helper proxy_control traffic_poll >/dev/null 2>&1 && cat $file 2>/dev/null", 8_000)
        if (r.ok()) r.out else ""
    }

    suspend fun trafficControlVerb(verbAndArgs: String): Boolean = withContext(Dispatchers.IO) {
        if (isNonRoot()) return@withContext false
        val valid = Regex(
            "^(traffic_start|traffic_stop|traffic_reset|traffic_limit_all \\d+|traffic_(block|unblock|reset_mac) [0-9a-f]{2}(:[0-9a-f]{2}){5}|traffic_limit [0-9a-f]{2}(:[0-9a-f]{2}){5} \\d+)$"
        ).matches(verbAndArgs)
        if (!valid) return@withContext false
        val r = RootShell.run("${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} proxy_control $verbAndArgs", 10_000)
        r.ok()
    }

    suspend fun pollLatencyNonRoot(): Pair<Long?, List<NetIfaceInfo>> = withContext(Dispatchers.IO) {
        val (sa, sp) = socksAddrPort()
        val ms = LatencyProbe.probe(sa, sp).let { if (it > 0) it else null }
        val dump = runCatching {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            if (cm == null) "" else buildNonRootNetDump(cm)
        }.getOrDefault("")
        ms to parseAddrInfoDump(dump)
    }

    private fun buildNonRootNetDump(cm: android.net.ConnectivityManager): String {
        val networks = buildList {
            cm.activeNetwork?.let { add(it) }
            addAll(cm.allNetworks.toList())
        }
        for (n in networks) {
            val caps = cm.getNetworkCapabilities(n) ?: continue
            if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) continue
            if (!caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
            val lp = cm.getLinkProperties(n) ?: continue
            val ifn = lp.interfaceName ?: continue
            val sb = StringBuilder("1: $ifn: <UP>\n")
            for (la in lp.linkAddresses) {
                val a = la.address
                if (a.isLoopbackAddress || a.isLinkLocalAddress) continue
                val host = a.hostAddress?.substringBefore('%') ?: continue
                if (a is java.net.Inet4Address) sb.append("    inet $host/${la.prefixLength}\n")
                else sb.append("    inet6 $host/${la.prefixLength} scope global\n")
            }
            return sb.toString()
        }
        return ""
    }

    suspend fun pollLatencyRoot(): Triple<Boolean, Long?, List<NetIfaceInfo>> = withContext(Dispatchers.IO) {
        val marker = "___ADDR_SPLIT___"
        val cmd = "[ -f ${RootShell.sq(latencyHbPath())} ] && date +%s > ${RootShell.sq(latencyHbPath())}; " +
            "cat ${RootShell.sq(timeResPath())} 2>/dev/null; echo '$marker'; cat ${RootShell.sq(addrInfoPath())} 2>/dev/null"
        val r = RootShell.run(cmd, 8_000)
        val parts = r.out.split(marker)
        val timeRaw = parts.getOrNull(0)?.trim().orEmpty()
        val addrRaw = parts.getOrNull(1)?.trim().orEmpty()
        val hasResult = timeRaw.isNotEmpty()
        val ms = parseTimeResMs(timeRaw)
        Triple(hasResult, ms, parseAddrInfoDump(addrRaw))
    }

    private fun parseTimeResMs(raw: String): Long? {
        val tr = raw.trim()
        if (tr.isEmpty()) return null
        val v = tr.toDoubleOrNull() ?: return null
        if (!v.isFinite() || v <= 0.0) return null
        return Math.round(v * 1000.0).coerceAtLeast(1L)
    }

    private fun parseAddrInfoDump(raw: String): List<NetIfaceInfo> {
        if (raw.isBlank()) return emptyList()
        val out = ArrayList<NetIfaceInfo>()
        var curIface = ""
        var v4 = ArrayList<String>()
        var v6 = ArrayList<String>()
        fun flush() {
            if (curIface.isNotEmpty() && curIface != "lo" && curIface != "xraytun0") {
                out.add(NetIfaceInfo(curIface, v4.joinToString(", ").ifEmpty { "-" }, v6.joinToString(", ").ifEmpty { "-" }))
            }
            v4 = ArrayList()
            v6 = ArrayList()
        }
        for (line in raw.lines()) {
            val hdr = Regex("^\\d+:\\s+([^:@\\s]+)").find(line)
            if (hdr != null) {
                flush()
                curIface = hdr.groupValues[1]
            } else {
                val m4 = Regex("\\binet\\s+([^/\\s]+)").find(line)
                if (m4 != null) v4.add(m4.groupValues[1])
                val m6 = Regex("\\binet6\\s+([^/\\s]+)").find(line)
                if (m6 != null) v6.add(m6.groupValues[1])
            }
        }
        flush()
        return out
    }

    suspend fun saveIpHuntList(raw: String) {
        if (raw.isBlank()) deleteFile(ipHuntPath())
        else writeTextAtomic(ipHuntPath(), raw.trim() + "\n")
    }

    suspend fun readLogs(maxLines: Int): List<LogLine> = withContext(Dispatchers.IO) {
        val raw = if (isNonRoot()) {
            val f = File(logFilePath())
            if (!f.isFile) "" else f.readLines(Charsets.UTF_8).takeLast(maxLines).joinToString("\n")
        } else {
            RootShell.run("${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} proxy_control log_read $maxLines", 12_000).out
        }
        raw.lines().filter { it.isNotEmpty() }.mapIndexed { idx, line ->
            val low = line.lowercase(Locale.ROOT)
            val lvl = when {
                "[error]" in low || " error " in low || low.contains("failed") -> "error"
                "[warning]" in low || "[warn]" in low || " warning " in low -> "warning"
                "[debug]" in low -> "debug"
                "[info]" in low || "[service]" in low -> "info"
                else -> "other"
            }
            LogLine(idx + 1, line, lvl)
        }
    }

    suspend fun clearLogs(): Boolean = withContext(Dispatchers.IO) {
        if (isNonRoot()) {
            val f = File(logFilePath())
            runCatching { if (f.exists()) f.writeText("") }.isSuccess
        } else {
            RootShell.run("${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} proxy_control log_flush", 10_000).ok()
        }
    }

    // ---------------------------------------------------------------- Upstream Interfaces, Loopback, URL Fetch, Geo & Exclude Apps

    suspend fun listUpstreamInterfacesFiltered(): List<String> = withContext(Dispatchers.IO) {
        val skipRegex = Regex("^(lo|xraytun0|dummy.*|ifb.*|sit.*|ip6tnl.*|ip_vti.*|ip6_vti.*|ip6gre.*|gre.*|erspan.*|bond.*|tunl.*)$")
        val nameRegex = Regex("^[A-Za-z0-9_.-]{1,15}$")
        val found = LinkedHashSet<String>()
        if (isNonRoot()) {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            cm?.allNetworks?.forEach { n ->
                val caps = cm.getNetworkCapabilities(n)
                if (caps != null && !caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) {
                    cm.getLinkProperties(n)?.interfaceName?.let {
                        if (nameRegex.matches(it) && !skipRegex.matches(it)) found.add(it)
                    }
                }
            }
        } else {
            val r = RootShell.run("ls /sys/class/net 2>/dev/null", 8_000)
            r.out.lines().map { it.trim() }
                .filter { nameRegex.matches(it) && !skipRegex.matches(it) }
                .forEach { found.add(it) }
        }
        found.toList()
    }

    suspend fun listLocalAddresses(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val out = ArrayList<Pair<String, String>>()
        out.add("gateway.local" to "gateway")
        val arr = NetInfo.localAddresses(app)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val addr = o.optString("addr").trim()
            val iface = o.optString("iface").trim()
            if (addr.isNotEmpty()) out.add(addr to iface)
        }
        out
    }

    suspend fun rerollSocksLoopback(): String = withContext(Dispatchers.IO) {
        if (!isNonRoot()) socksLoopback()
        else NonRootEnv.rerollSocksLoopback(app)
    }

    suspend fun fetchUrlText(url: String): String? = withContext(Dispatchers.IO) {
        val socks = socksLoopback().takeIf { queryStatusFast() } ?: ""
        val r = HttpBridge.request(JSONObject().apply {
            put("url", url)
            if (socks.isNotEmpty()) put("socks", socks)
            put("schemes", "http,https")
            put("maxRedirects", 3)
            put("timeoutMs", 15000)
            put("failOnError", true)
        }.toString())
        if (r.code == 0 && r.body.isNotBlank()) r.body else null
    }

    fun clearAppAccessLog(pkg: String) {
        ExternalAppLog.clear(app, pkg)
    }

    suspend fun listGeoAssets(): List<GeoAssetItem> = withContext(Dispatchers.IO) {
        val out = ArrayList<GeoAssetItem>()
        if (isNonRoot()) {
            val dir = NonRootEnv.prepareAssets(app)
            val binDir = File(modDir(), "bin")
            dir.listFiles()?.filter { it.name.endsWith(".dat") }?.sortedBy { it.name }?.forEach { f ->
                val bundledFile = File(binDir, f.name)
                val same = bundledFile.isFile && bundledFile.length() == f.length() && bundledFile.readBytes().contentEquals(f.readBytes())
                out.add(GeoAssetItem(f.name, f.length(), f.lastModified() / 1000L, same))
            }
        } else {
            val script = """
                cd ${RootShell.sq(geoDirPath())} 2>/dev/null || exit 0
                for f in *.dat; do
                  [ -e "${"$"}f" ] || continue
                  b=0; [ -f ${RootShell.sq("${modDir()}/bin/")}"${"$"}f" ] && cmp -s "${"$"}f" ${RootShell.sq("${modDir()}/bin/")}"${"$"}f" && b=1
                  s=${"$"}(stat -L -c %s "${"$"}f" 2>/dev/null); m=${"$"}(stat -L -c %Y "${"$"}f" 2>/dev/null)
                  echo "${"$"}f|${"$"}s|${"$"}m|${"$"}b"
                done
            """.trimIndent()
            val r = RootShell.run(script, 15_000)
            for (line in r.out.lines()) {
                val p = line.trim().split('|')
                if (p.size == 4 && GeoAssets.NAME_RE.matcher(p[0]).matches()) {
                    out.add(GeoAssetItem(p[0], p[1].toLongOrNull() ?: 0L, p[2].toLongOrNull() ?: 0L, p[3] == "1"))
                }
            }
        }
        out
    }

    suspend fun removeGeoAsset(name: String): Boolean = withContext(Dispatchers.IO) {
        if (!GeoAssets.NAME_RE.matcher(name).matches()) return@withContext false
        if (isNonRoot()) {
            val f = File(NonRootEnv.assetsDir(app), name)
            val ok = runCatching { f.delete() }.getOrDefault(false)
            if (name == "geoip.dat" || name == "geosite.dat") NonRootEnv.prepareAssets(app)
            ok
        } else {
            val reseed = if (name == "geoip.dat" || name == "geosite.dat") {
                "cp ${RootShell.sq("${modDir()}/bin/$name")} ${RootShell.sq("${geoDirPath()}/$name")} && chmod 644 ${RootShell.sq("${geoDirPath()}/$name")}\n"
            } else ""
            RootShell.run("rm -f ${RootShell.sq("${geoDirPath()}/$name")}\n$reseed", 15_000).ok()
        }
    }

    suspend fun renameGeoAsset(oldName: String, rawNewName: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        var newName = rawNewName.trim()
        if (newName.isNotEmpty() && !newName.lowercase(Locale.ROOT).endsWith(".dat")) newName += ".dat"
        if (!GeoAssets.NAME_RE.matcher(newName).matches()) return@withContext false to "err_name"
        if (newName == oldName) return@withContext true to newName
        if (isNonRoot()) {
            val dir = NonRootEnv.assetsDir(app)
            val src = File(dir, oldName)
            val dst = File(dir, newName)
            if (dst.exists()) return@withContext false to "err_exists"
            val ok = src.renameTo(dst)
            if (ok && (oldName == "geoip.dat" || oldName == "geosite.dat")) NonRootEnv.prepareAssets(app)
            ok to (if (ok) newName else "rename")
        } else {
            val reseed = if (oldName == "geoip.dat" || oldName == "geosite.dat") {
                "cp ${RootShell.sq("${modDir()}/bin/$oldName")} ${RootShell.sq("${geoDirPath()}/$oldName")} && chmod 644 ${RootShell.sq("${geoDirPath()}/$oldName")}\n"
            } else ""
            val script = """
                cd ${RootShell.sq(geoDirPath())} 2>/dev/null || { echo FAIL; exit 0; }
                [ -e ${RootShell.sq(newName)} ] && { echo EXISTS; exit 0; }
                mv ${RootShell.sq(oldName)} ${RootShell.sq(newName)} && echo OK || echo FAIL
                $reseed
            """.trimIndent()
            val out = RootShell.run(script, 15_000).out
            when {
                "EXISTS" in out -> false to "err_exists"
                "OK" in out -> true to newName
                else -> false to "rename"
            }
        }
    }

    suspend fun downloadGeoAsset(url: String, fileNameRaw: String): String? = withContext(Dispatchers.IO) {
        var name = fileNameRaw.trim()
        if (name.isEmpty()) name = url.substringAfterLast('/').substringBefore('?').trim()
        if (name.isNotEmpty() && !name.lowercase(Locale.ROOT).endsWith(".dat")) name += ".dat"
        if (!GeoAssets.NAME_RE.matcher(name).matches()) return@withContext "Invalid .dat name"
        val socks = socksLoopback().takeIf { queryStatusFast() } ?: ""
        val reply = HttpBridge.download(app, JSONObject().apply {
            put("url", url); if (socks.isNotEmpty()) put("socks", socks); put("timeoutMs", 60000)
        }.toString())
        if (reply.code != 0) return@withContext reply.meta
        val downloaded = File(reply.body)
        return@withContext try {
            downloaded.inputStream().use { GeoAssets.install(app, it, name) }
        } finally {
            downloaded.delete()
        }
    }

    private fun queryStatusFast(): Boolean {
        return if (isNonRoot()) VpnController.isRunning()
        else RootShell.run("${RootShell.sq(modDir() + "/bin/xhuskydg_helper")} proxy_control status", 3_000).ok()
    }

    suspend fun loadInstalledApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = app.packageManager
        val apps = pm.getInstalledApplications(0)
        val out = ArrayList<AppEntry>(apps.size + 16)
        for (ai in apps) {
            val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(ai.packageName)
            val isSys = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            out.add(
                AppEntry(
                    packageName = ai.packageName,
                    appLabel = label,
                    isSystem = isSys,
                    uid = ai.uid,
                    userId = 0,
                    ownerOnly = true,
                    key = ai.packageName
                )
            )
        }
        // In root mode, also discover secondary Android users (Xiaomi Dual Apps, Work Profiles, Secure Folder)
        if (!isNonRoot()) {
            val cmd = "CLASSPATH=${RootShell.sq("${modDir()}/app.apk")} app_process /system/bin com.huskydg.magicv2ray.UsersMain 2>/dev/null || true"
            val r = RootShell.run(cmd, 10_000)
            val line = r.out.lines().map { it.trim() }.firstOrNull { it.startsWith("{\"users\"") }
            if (!line.isNullOrEmpty()) {
                runCatching {
                    val j = JSONObject(line)
                    val userNames = HashMap<Int, String>()
                    val uArr = j.optJSONArray("users") ?: JSONArray()
                    for (i in 0 until uArr.length()) {
                        val uo = uArr.optJSONObject(i) ?: continue
                        userNames[uo.optInt("id")] = uo.optString("name", "")
                    }
                    val aArr = j.optJSONArray("apps") ?: JSONArray()
                    for (i in 0 until aArr.length()) {
                        val ao = aArr.optJSONObject(i) ?: continue
                        val pkg = ao.optString("p")
                        val u = ao.optInt("u", 0)
                        if (pkg.isEmpty() || u == 0) continue
                        out.add(
                            AppEntry(
                                packageName = pkg,
                                appLabel = ao.optString("l", pkg),
                                isSystem = ao.optBoolean("s", false),
                                uid = ao.optInt("uid", 0),
                                userId = u,
                                userName = userNames[u].orEmpty(),
                                ownerOnly = false,
                                key = "$pkg@$u"
                            )
                        )
                    }
                }
            }
        }
        out.sortedWith(compareBy({ it.appLabel.lowercase(Locale.ROOT) }, { it.userId }))
    }

    fun getAppIcon(pkg: String): Bitmap? {
        iconCache[pkg]?.let { return it }
        return try {
            val d = app.packageManager.getApplicationIcon(pkg)
            val bmp = if (d is BitmapDrawable && d.bitmap != null) {
                d.bitmap
            } else {
                Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888).also { b ->
                    val c = Canvas(b)
                    d.setBounds(0, 0, 72, 72)
                    d.draw(c)
                }
            }
            iconCache[pkg] = bmp
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    // ---------------------------------------------------------------- Misc helpers

    fun readClipboard(): String {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(app)?.toString() ?: ""
    }

    fun writeClipboard(text: String) {
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Magic V2Ray", text))
    }

    suspend fun exportLogsZip(settingsSummary: String, configSummary: String): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val filesJson = JSONObject().apply {
                put("settings.txt", settingsSummary)
                put("config.txt", configSummary)
            }.toString()
            var zip: File? = null
            try {
                zip = LogExporter.build(app, filesJson)
                val where = LogExporter.saveToDownloads(app, zip)
                if (where != null) {
                    zip = null
                    true to where
                } else {
                    false to (zip?.absolutePath ?: "needs_picker")
                }
            } catch (e: Throwable) {
                false to (e.message ?: "error")
            } finally {
                zip?.delete()
            }
        }
}
