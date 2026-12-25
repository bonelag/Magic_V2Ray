package com.huskydg.magicv2ray.ui.i18n

import android.content.Context
import android.os.LocaleList
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import org.json.JSONObject
import java.util.Locale

@Immutable
class MvStrings(
    val lang: String,
    private val current: Map<String, String>,
    private val fallback: Map<String, String>
) {
    val isRtl: Boolean get() = lang == "fa"

    operator fun get(key: String): String = decodeHtmlText(current[key] ?: fallback[key] ?: key)

    fun t(key: String, vararg args: Pair<String, Any?>): String {
        var out = this[key]
        for ((k, v) in args) {
            out = out.replace("{$k}", v?.toString() ?: "")
        }
        return decodeHtmlText(out)
    }

    fun raw(key: String, vararg args: Pair<String, Any?>): String {
        var out = this[key]
        for ((k, v) in args) {
            out = out.replace("{$k}", v?.toString() ?: "")
        }
        return out
    }
}

val LocalStrings = staticCompositionLocalOf {
    MvStrings("en", emptyMap(), emptyMap())
}

object MvI18nStore {
    @Volatile
    private var langs: Map<String, Map<String, String>>? = null

    fun supportedLanguages(): List<String> = listOf("en", "vi", "zh", "zh-tw", "ru", "fa")

    @Synchronized
    private fun ensureLoaded(context: Context): Map<String, Map<String, String>> {
        langs?.let { return it }
        val jsonStr = context.assets.open("native/i18n.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(jsonStr)
        val out = LinkedHashMap<String, Map<String, String>>()
        val langKeys = root.keys()
        while (langKeys.hasNext()) {
            val l = langKeys.next()
            val obj = root.optJSONObject(l) ?: continue
            val map = HashMap<String, String>(obj.length() * 2)
            val ks = obj.keys()
            while (ks.hasNext()) {
                val k = ks.next()
                map[k] = obj.optString(k, "")
            }
            out[l] = map
        }
        langs = out
        return out
    }

    fun resolveLanguage(explicit: String?): String {
        val clean = explicit?.trim()?.lowercase(Locale.ROOT)
        if (!clean.isNullOrEmpty() && clean != "auto" && clean in supportedLanguages()) {
            return clean
        }
        val list = LocaleList.getDefault()
        for (i in 0 until list.size()) {
            val loc = list[i] ?: continue
            val lang = loc.language.lowercase(Locale.ROOT)
            if (lang == "zh") {
                val country = loc.country.uppercase(Locale.ROOT)
                val script = loc.script
                return if (country in setOf("TW", "HK", "MO") || script.equals("Hant", ignoreCase = true)) {
                    "zh-tw"
                } else {
                    "zh"
                }
            }
            if (lang in supportedLanguages()) return lang
        }
        return "en"
    }

    fun strings(context: Context, explicitLang: String?): MvStrings {
        val all = ensureLoaded(context)
        val code = resolveLanguage(explicitLang)
        val enMap = all["en"].orEmpty()
        return MvStrings(code, all[code] ?: enMap, enMap)
    }
}

fun decodeHtmlText(input: String): String {
    if ('<' !in input && '&' !in input) return input
    return input
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("</?(?:b|strong|code|em|i|u|small)>", RegexOption.IGNORE_CASE), "")
        .replace("&ldquo;", "\"")
        .replace("&rdquo;", "\"")
        .replace("&lsquo;", "'")
        .replace("&rsquo;", "'")
        .replace("&ndash;", "-")
        .replace("&mdash;", "—")
        .replace("&rarr;", "→")
        .replace("&middot;", "·")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
}
