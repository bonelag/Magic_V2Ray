package com.huskydg.magicv2ray

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Base64
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.FunctionBinding
import com.dokar.quickjs.binding.define
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.TimeZone
import java.util.concurrent.Executors

data class CompileResult(
    val ok: Boolean,
    val config: String = "",
    val error: String = ""
)

data class ProbeTarget(
    val host: String,
    val port: Int,
    val udp: Boolean
)

data class ProConfigValidation(
    val ok: Boolean,
    val formattedConfig: String = "",
    val errorKey: String = "",
    val errorDetail: String = "",
    val warnings: List<Pair<String, String>> = emptyList()
)

class QuickJsCompiler(context: Context) {
    private val app = context.applicationContext
    private val dispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "mv-quickjs").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    @Volatile
    private var qjs: QuickJs? = null

    private suspend fun engine(): QuickJs = withContext(dispatcher) {
        qjs?.let { return@withContext it }
        val instance = QuickJs.create(dispatcher)
        instance.define("mvHost") {
            function("b64Encode", FunctionBinding { args ->
                val s = args.firstOrNull()?.toString() ?: ""
                val bytes = ByteArray(s.length) { i -> s[i].code.toByte() }
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            })
            function("b64Decode", FunctionBinding { args ->
                val raw = (args.firstOrNull()?.toString() ?: "").replace('-', '+').replace('_', '/').trim()
                val mod = raw.length % 4
                val padded = if (mod == 2) "$raw==" else if (mod == 3) "$raw=" else raw
                val bytes = Base64.decode(padded, Base64.DEFAULT)
                val chars = CharArray(bytes.size) { i -> (bytes[i].toInt() and 0xFF).toChar() }
                String(chars)
            })
            function("timeZone", FunctionBinding { _ ->
                TimeZone.getDefault().id ?: "UTC"
            })
            function("mode", FunctionBinding { _ ->
                if (RunMode.isNonRoot(app)) RunMode.NONROOT else RunMode.ROOT
            })
            function("moddir", FunctionBinding { _ ->
                NonRootEnv.moddir(app).path
            })
            function("datadir", FunctionBinding { _ ->
                NonRootEnv.datadir(app).path
            })
            function("stubdir", FunctionBinding { _ ->
                NonRootEnv.stubdir(app).path
            })
            function("socksLoopback", FunctionBinding { _ ->
                if (RunMode.isNonRoot(app)) NonRootEnv.socksLoopback(app) else "127.17.1.3:808"
            })
            function("getSystemDnsServers", FunctionBinding { _ ->
                NetInfo.systemDnsServers(app).toString()
            })
            function("localAddresses", FunctionBinding { _ ->
                NetInfo.localAddresses(app).toString()
            })
            function("getPackagesInfo", FunctionBinding { args ->
                packagesInfoJson(args.firstOrNull()?.toString() ?: "[]")
            })
        }

        val scripts = listOf(
            "native/mv_shim.js",
            "webroot/helper.js",
            "webroot/vars.js",
            "native/mv_api.js"
        )
        for (path in scripts) {
            val code = app.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            instance.evaluate<Any?>(code, path, false)
        }
        qjs = instance
        instance
    }

    private fun packagesInfoJson(namesJson: String): String {
        val pm = app.packageManager
        val out = JSONArray()
        try {
            val arr = JSONArray(namesJson)
            for (i in 0 until arr.length()) {
                val pkg = arr.optString(i, "")
                if (pkg.isEmpty()) continue
                try {
                    val pi = pm.getPackageInfo(pkg, 0)
                    val ai = pi.applicationInfo ?: continue
                    out.put(JSONObject().apply {
                        put("packageName", pkg)
                        put("appLabel", pm.getApplicationLabel(ai).toString())
                        put("versionName", pi.versionName ?: "")
                        put("isSystem", (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
                        put("uid", ai.uid)
                    })
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
        return out.toString()
    }

    suspend fun syncSocksEndpoint(addr: String, port: Int) = withContext(dispatcher) {
        engine().evaluate<Any?>("setSocksEndpointNative(${JSONObject.quote(addr)}, $port)")
    }

    suspend fun defaultSettingsJson(): String = withContext(dispatcher) {
        engine().evaluate<String>("mvDefaultSettingsJson()")
    }

    suspend fun customConfigTemplate(): String = withContext(dispatcher) {
        engine().evaluate<String>("mvCustomConfigTemplate()")
    }

    suspend fun lanBypassCidrsJson(): String = withContext(dispatcher) {
        engine().evaluate<String>("mvLanBypassCidrs()")
    }

    suspend fun buildRoutingPresetJson(name: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvBuildRoutingPreset(${JSONObject.quote(name)})")
    }

    suspend fun parseUriBatchJson(text: String, takenIdsJson: String = "[]"): String = withContext(dispatcher) {
        engine().evaluate<String>("mvParseUriBatch(${JSONObject.quote(text)}, ${JSONObject.quote(takenIdsJson)})")
    }

    suspend fun parseProxyUriJson(uri: String): String? = withContext(dispatcher) {
        val res = engine().evaluate<String?>("JSON.stringify(mvParseProxyUri(${JSONObject.quote(uri)}))")
        if (res == null || res == "null") null else res
    }

    suspend fun buildNodeKey(nodeJson: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvBuildNodeKey(JSON.parse(${JSONObject.quote(nodeJson)}))")
    }

    suspend fun hashNodeId(nodeJson: String, takenIdsJson: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvHashNodeId(${JSONObject.quote(nodeJson)}, ${JSONObject.quote(takenIdsJson)})")
    }

    suspend fun getFullNodeDetailsJson(nodeJson: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvGetFullNodeDetails(${JSONObject.quote(nodeJson)})")
    }

    suspend fun serializeNodeDetailsToUri(detailsJson: String, protocol: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvSerializeNodeDetails(${JSONObject.quote(detailsJson)}, ${JSONObject.quote(protocol)})")
    }

    suspend fun compileXray(
        rawUri: String,
        settingsJson: String,
        extraGenJson: String = "{}",
        isNonRoot: Boolean
    ): CompileResult = withContext(dispatcher) {
        val raw = engine().evaluate<String>(
            "mvCompileXray(${JSONObject.quote(rawUri)}, ${JSONObject.quote(settingsJson)}, ${JSONObject.quote(extraGenJson)}, $isNonRoot)"
        )
        val obj = JSONObject(raw)
        CompileResult(
            ok = obj.optBoolean("ok", false),
            config = obj.optString("config", ""),
            error = obj.optString("error", "")
        )
    }

    suspend fun mergeExternalSettings(baseSettingsJson: String, overridesJson: String): String = withContext(dispatcher) {
        engine().evaluate<String>(
            "mvMergeExternalSettings(${JSONObject.quote(baseSettingsJson)}, ${JSONObject.quote(overridesJson)})"
        )
    }

    suspend fun mergeExternalHosts(baseHostsText: String, overridesJson: String): String? = withContext(dispatcher) {
        val raw = engine().evaluate<String>(
            "mvMergeExternalHosts(${JSONObject.quote(baseHostsText)}, ${JSONObject.quote(overridesJson)})"
        )
        if (raw == "null") null else JSONArray("[$raw]").optString(0, "")
    }

    suspend fun buildProbeConfigJson(
        baseCfgStr: String,
        slot: Int,
        mode: String,
        probeUrl: String,
        isNonRoot: Boolean
    ): CompileResult = withContext(dispatcher) {
        val raw = engine().evaluate<String>(
            "mvBuildProbeConfig(${JSONObject.quote(baseCfgStr)}, $slot, ${JSONObject.quote(mode)}, ${JSONObject.quote(probeUrl)}, $isNonRoot, true)"
        )
        val obj = JSONObject(raw)
        CompileResult(
            ok = obj.optBoolean("ok", false),
            config = obj.optString("config", ""),
            error = obj.optString("error", "")
        )
    }

    suspend fun probeTarget(baseCfgStr: String): ProbeTarget? = withContext(dispatcher) {
        val raw = engine().evaluate<String>("mvProbeTarget(${JSONObject.quote(baseCfgStr)})")
        if (raw == "null" || raw.isBlank()) return@withContext null
        val o = JSONObject(raw)
        ProbeTarget(o.getString("host"), o.getInt("port"), o.optBoolean("udp", false))
    }

    suspend fun isPlainUriWarnings(rawUri: String): Pair<Boolean, Boolean> = withContext(dispatcher) {
        val raw = engine().evaluate<String>("mvIsPlainUri(${JSONObject.quote(rawUri)})")
        val o = JSONObject(raw)
        o.optBoolean("plainVless", false) to o.optBoolean("plainTrojan", false)
    }

    suspend fun dropMark255Text(text: String): String = withContext(dispatcher) {
        engine().evaluate<String>("mvDropMark255Text(${JSONObject.quote(text)})")
    }

    suspend fun validateProConfig(text: String, isNonRoot: Boolean, socksAddr: String, socksPort: Int): ProConfigValidation =
        withContext(dispatcher) {
            val raw = engine().evaluate<String>(
                "mvValidateProConfig(${JSONObject.quote(text)}, $isNonRoot, ${JSONObject.quote(socksAddr)}, $socksPort)"
            )
            val o = JSONObject(raw)
            val warns = ArrayList<Pair<String, String>>()
            val wArr = o.optJSONArray("warnings")
            if (wArr != null) {
                for (i in 0 until wArr.length()) {
                    val item = wArr.optJSONObject(i) ?: continue
                    warns.add(item.optString("key") to item.optString("tag"))
                }
            }
            ProConfigValidation(
                ok = o.optBoolean("ok", false),
                formattedConfig = o.optString("config", ""),
                errorKey = o.optString("errorKey", ""),
                errorDetail = o.optString("error", ""),
                warnings = warns
            )
        }

    suspend fun parseHostsEntries(text: String): List<HostEntry> = withContext(dispatcher) {
        val raw = engine().evaluate<String>("mvParseHostsEntries(${JSONObject.quote(text)})")
        val arr = JSONArray(raw)
        val out = ArrayList<HostEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val ipsArr = o.optJSONArray("ips") ?: JSONArray()
            val ips = ArrayList<String>(ipsArr.length())
            for (j in 0 until ipsArr.length()) ips.add(ipsArr.optString(j))
            out.add(HostEntry(o.optString("domain"), ips))
        }
        out
    }

    suspend fun serializeHostsEntries(entries: List<HostEntry>): String = withContext(dispatcher) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(JSONObject().apply {
                put("domain", e.domain)
                put("ips", JSONArray(e.ips))
            })
        }
        engine().evaluate<String>("mvSerializeHostsEntries(${JSONObject.quote(arr.toString())})")
    }

    suspend fun buildChainUri(hops: List<String>): String = withContext(dispatcher) {
        val arr = JSONArray(hops)
        engine().evaluate<String>("mvBuildChainUri(${JSONObject.quote(arr.toString())})")
    }

    suspend fun parseChainHops(uri: String): List<String> = withContext(dispatcher) {
        val raw = engine().evaluate<String>("mvParseChainHops(${JSONObject.quote(uri)})")
        val arr = JSONArray(raw)
        List(arr.length()) { i -> arr.optString(i) }
    }
}
