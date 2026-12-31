package com.huskydg.magicv2ray

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModelProvider
import com.huskydg.magicv2ray.ui.screens.MagicAppRoot
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets

/**
 * Pure native Android UI host using Jetpack Compose + Material 3 + Kyant0 Liquid Glass.
 * Zero WebView instances are created here (Remote WebUI remains strictly in assets/webroot for browser clients).
 */
class MainActivity : ComponentActivity() {

    private var vm: MainViewModel? = null
    private var bg: Int = Color.parseColor("#080E1A")
    private var lightBars: Boolean = false

    private var pendingSaveText: String? = null
    private var pendingSaveDone: ((Boolean) -> Unit)? = null
    private var pendingImportCallback: ((String) -> Unit)? = null
    private var pendingGeoTarget: String? = null
    private var pendingGeoDone: (() -> Unit)? = null
    private var pendingZip: File? = null
    private var askedPostSetupPermissions = false

    companion object {
        private const val REQ_IMPORT_TEXT = 12
        private const val REQ_PICK_WALLPAPER = 13
        private const val REQ_SAVE = 3
        private const val REQ_SAVE_ZIP = 4
        private const val REQ_GEO = 11

        @JvmField
        var current: MainActivity? = null

        @JvmField
        @Volatile
        var resumed: Boolean = false

        @JvmField
        @Volatile
        var pendingLink: String? = null

        @JvmField
        @Volatile
        var pendingProviderSync: String? = null

        @JvmField
        @Volatile
        var pendingProviderAdd: String? = null

        @JvmField
        @Volatile
        var pendingProviderInfo: String? = null

        @JvmField
        @Volatile
        var pendingProviderConnect: String? = null

        @JvmStatic
        fun updateChanged() {
            val a = current ?: return
            a.runOnUiThread { a.vm?.refreshUpdateInfo() }
        }

        @JvmStatic
        fun askDownloadsPermission(): Boolean {
            val a = current ?: return false
            if (Build.VERSION.SDK_INT >= 30) return false
            val p = android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            if (a.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return false
            a.runOnUiThread { a.requestPermissions(arrayOf(p), 38) }
            return true
        }

        @JvmStatic
        fun apkEvent(json: String) {
            val a = current ?: return
            a.runOnUiThread { a.vm?.onApkEvent(json) }
        }

        private fun providerAdd(i: Intent?): String? {
            val u = i?.data ?: return null
            if (Intent.ACTION_VIEW != i.action) return null
            val host = u.host
            if ("magicv2ray" != u.scheme || ("add-provider" != host && "add-privider" != host)) return null
            val url = u.getQueryParameter("url")
            if (url == null || url.trim().isEmpty() || url.length > 2048) return null
            val remark = u.getQueryParameter("remark") ?: u.getQueryParameter("name")
            return try {
                JSONObject().put("url", url.trim()).put("remark", remark?.trim().orEmpty()).toString()
            } catch (_: JSONException) {
                null
            }
        }

        private fun linkUrl(i: Intent?): String? {
            val u = i?.data ?: return null
            if (Intent.ACTION_VIEW != i.action) return null
            val sch = u.scheme
            if ("v2rayng" != sch && "magicv2ray" != sch) return null
            val url = u.getQueryParameter("url")?.trim() ?: return null
            return if (url.matches(Regex("(?i)^https?://\\S+$"))) url else null
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppPrefs.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val lightInit = !AppPrefs.isNight(this)
        bg = if (AppPrefs.hasChrome(this)) AppPrefs.chromeBg(this, getColor(R.color.mv_bg)) else getColor(R.color.mv_bg)
        lightBars = if (AppPrefs.hasChrome(this)) AppPrefs.chromeLight(this) else lightInit

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !lightBars },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { !lightBars }
        )
        super.onCreate(savedInstanceState)

        ExternalHeadless.releaseForUi()
        ExternalSession.sweepStale(this)
        UpdateChecker.maybeAutoCheck(this)
        SubUpdateJobService.syncJob(this)
        ApkInstaller.cleanupAsync(this)
        HttpBridge.useCurl(this)
        RemoteWebService.ensure(this)
        current = this

        if (savedInstanceState == null) handleExternal(intent)
        if (pendingLink == null) pendingLink = linkUrl(intent)
        if (pendingProviderAdd == null) pendingProviderAdd = providerAdd(intent)

        val viewModel = ViewModelProvider(this)[MainViewModel::class.java]
        vm = viewModel
        paintChrome()

        setContent {
            val uiState by viewModel.state.collectAsState()
            LaunchedEffect(uiState.stage) {
                if (uiState.stage == AppStage.Ready && !askedPostSetupPermissions) {
                    askedPostSetupPermissions = true
                    if (!ProxyNotifier.askPermissionOnce(this@MainActivity) && !askLocalNetworkOnce()) {
                        BatteryOpt.askOnce(this@MainActivity)
                    }
                    viewModel.consumePendingWork()
                }
            }
            MagicAppRoot(
                vm = viewModel,
                activity = this,
                onChromeChanged = { color, isLight -> applyChrome(color, isLight) },
                onPickWallpaper = { launchPickWallpaper() },
                onImportTextFile = { onRead -> launchPickTextFile(onRead) },
                onSaveTextFile = { name, content -> saveTextFile(name, content, "") },
                onImportGeoFile = { pickGeoFile("", "") },
                onExitApp = { finishAffinity() }
            )
        }
    }

    fun pokeWeb(@Suppress("UNUSED_PARAMETER") js: String?) {
        val viewModel = vm ?: return
        runOnUiThread {
            viewModel.consumePendingWork()
            viewModel.refreshExternalSessionState()
            viewModel.refreshEngineStatus()
        }
    }

    fun applyChrome(color: Int, light: Boolean) {
        bg = color
        lightBars = light
        AppPrefs.saveChrome(this, color, light)
        paintChrome()
    }

    private fun paintChrome() {
        window.decorView.setBackgroundColor(bg)
        val ctrl = WindowInsetsControllerCompat(window, window.decorView)
        ctrl.isAppearanceLightStatusBars = lightBars
        ctrl.isAppearanceLightNavigationBars = lightBars
    }

    private fun launchPickWallpaper() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        runCatching { startActivityForResult(i, REQ_PICK_WALLPAPER) }
    }

    private fun launchPickTextFile(onRead: (String) -> Unit) {
        pendingImportCallback = onRead
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        try {
            startActivityForResult(i, REQ_IMPORT_TEXT)
        } catch (_: ActivityNotFoundException) {
            pendingImportCallback = null
        }
    }

    fun saveTextFile(name: String, text: String, @Suppress("UNUSED_PARAMETER") callback: String?) {
        pendingSaveText = text
        pendingSaveDone = { ok ->
            val strings = vm?.state?.value?.strings
            if (ok && strings != null) vm?.toast(strings["sio_toast_saved"])
        }
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TITLE, name)
        try {
            startActivityForResult(i, REQ_SAVE)
        } catch (_: ActivityNotFoundException) {
            finishSave(null)
        }
    }

    private fun finishSave(uri: Uri?) {
        val text = pendingSaveText
        val cb = pendingSaveDone
        pendingSaveText = null
        pendingSaveDone = null
        var ok = false
        if (uri != null && text != null) {
            try {
                contentResolver.openOutputStream(uri, "wt")?.use { o ->
                    o.write(text.toByteArray(StandardCharsets.UTF_8))
                    ok = true
                }
            } catch (_: Throwable) {
            }
        }
        cb?.invoke(ok)
    }

    fun pickGeoFile(target: String, @Suppress("UNUSED_PARAMETER") callback: String?) {
        pendingGeoTarget = target
        pendingGeoDone = { vm?.refreshGeoAssets() }
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        try {
            startActivityForResult(i, REQ_GEO)
        } catch (_: ActivityNotFoundException) {
            finishGeoImport(null)
        }
    }

    private fun finishGeoImport(uri: Uri?) {
        val target = pendingGeoTarget.orEmpty()
        val done = pendingGeoDone
        pendingGeoTarget = null
        pendingGeoDone = null
        if (uri == null) return
        val app = applicationContext
        val viewModel = vm
        Thread({
            var name = target
            if (name.isEmpty()) {
                try {
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { q: Cursor ->
                        if (q.moveToFirst()) name = GeoAssets.sanitize(q.getString(0))
                    }
                } catch (_: RuntimeException) {
                }
                if (name.isEmpty()) name = GeoAssets.sanitize(uri.lastPathSegment)
            }
            var err: String?
            try {
                contentResolver.openInputStream(uri).use { inp ->
                    err = if (inp == null) "cannot open file" else GeoAssets.install(app, inp, name)
                }
            } catch (e: Throwable) {
                err = e.message ?: "read error"
            }
            runOnUiThread {
                done?.invoke()
                val s = viewModel?.state?.value?.strings
                if (err == null) {
                    if (s != null) viewModel.toast(s["geo_toast_imported"])
                } else {
                    if (s != null) viewModel.toast(s.t("geo_toast_failed", "err" to err), ToastKind.Error)
                }
            }
        }, "geo-import").start()
    }

    fun saveZipFile(zip: File, @Suppress("UNUSED_PARAMETER") callback: String?) {
        pendingZip = zip
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/zip")
            .putExtra(Intent.EXTRA_TITLE, zip.name)
        try {
            startActivityForResult(i, REQ_SAVE_ZIP)
        } catch (_: ActivityNotFoundException) {
            finishSaveZip(null)
        }
    }

    private fun finishSaveZip(uri: Uri?) {
        val zip = pendingZip
        pendingZip = null
        if (uri != null && zip != null) {
            try {
                contentResolver.openOutputStream(uri, "wt")?.use { o ->
                    LogExporter.copy(zip, o)
                }
            } catch (_: Throwable) {
            }
        }
        zip?.delete()
    }

    private fun handleExternal(intent: Intent?): Boolean {
        if (intent == null) return false
        if (ExternalSession.ACTION_REVIEW == intent.action) {
            vm?.consumePendingWork()
            return true
        }
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return false
        if (ExternalSession.hasFileParts(intent)) {
            val app = applicationContext
            val who = ExternalSession.callerOf(this, intent)
            val inIntent = intent
            Thread({
                val r = ExternalSession.request(app, inIntent, who, false)
                runOnUiThread {
                    if (r == null) {
                        val why = ExternalSession.takeError()
                        if (why.isNotEmpty()) Toast.makeText(this, getString(R.string.ext_err_files, why), Toast.LENGTH_LONG).show()
                        return@runOnUiThread
                    }
                    ExternalSession.queue(app, r)
                    vm?.consumePendingWork()
                }
            }, "mv-ext-req").start()
            return true
        }
        val req = ExternalSession.request(this, intent, ExternalSession.callerOf(this, intent), false) ?: return false
        if ("disconnect" == req.optString("action")) {
            val app = applicationContext
            Thread({
                val had = ExternalSession.isActive(app)
                ExternalSession.end(app)
                runOnUiThread {
                    Toast.makeText(this, if (had) R.string.ext_ended else R.string.ext_no_session, Toast.LENGTH_SHORT).show()
                    vm?.refreshExternalSessionState()
                    vm?.refreshEngineStatus()
                }
            }, "mv-ext-end").start()
            return true
        }
        ExternalSession.queue(this, req)
        vm?.consumePendingWork()
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (handleExternal(intent)) return
        val add = providerAdd(intent)
        if (add != null) {
            pendingProviderAdd = add
            vm?.consumePendingWork()
            return
        }
        val url = linkUrl(intent)
        if (url != null) {
            pendingLink = url
            vm?.consumePendingWork()
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        ApkInstaller.resumeAfterPermission(this)
        ExternalSession.clearPendingNotification(this)
        UpdateChecker.clearNotification(this)
        vm?.setUiForeground(true)
        vm?.consumePendingWork()
        vm?.refreshExternalSessionState()
        vm?.refreshEngineStatus()
    }

    override fun onPause() {
        resumed = false
        vm?.setUiForeground(false)
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == VpnController.REQ_VPN) {
            VpnController.onPermissionResult(resultCode == RESULT_OK)
            return
        }
        if (requestCode == REQ_SAVE) {
            finishSave(if (resultCode == RESULT_OK && data != null) data.data else null)
            return
        }
        if (requestCode == REQ_SAVE_ZIP) {
            finishSaveZip(if (resultCode == RESULT_OK && data != null) data.data else null)
            return
        }
        if (requestCode == REQ_GEO) {
            finishGeoImport(if (resultCode == RESULT_OK && data != null) data.data else null)
            return
        }
        if (requestCode == REQ_PICK_WALLPAPER) {
            val uri = if (resultCode == RESULT_OK && data != null) data.data else null
            if (uri != null) vm?.applyWallpaperFromUri(uri)
            return
        }
        if (requestCode == REQ_IMPORT_TEXT) {
            val cb = pendingImportCallback
            pendingImportCallback = null
            val uri = if (resultCode == RESULT_OK && data != null) data.data else null
            if (uri != null && cb != null) {
                runCatching {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()?.let { txt -> cb(txt) }
            }
            return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (!askLocalNetworkOnce()) BatteryOpt.askOnce(this)
    }

    private fun askLocalNetworkOnce(): Boolean {
        val permission = "android.permission.ACCESS_LOCAL_NETWORK"
        if (Build.VERSION.SDK_INT < 37 || RunMode.NONROOT != RunMode.get(this)
            || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
        ) return false
        val sp = getSharedPreferences("local_network", MODE_PRIVATE)
        if (sp.getBoolean("asked", false)) return false
        sp.edit().putBoolean("asked", true).apply()
        requestPermissions(arrayOf(permission), 37)
        return true
    }

    override fun onDestroy() {
        if (current == this) current = null
        super.onDestroy()
    }
}
