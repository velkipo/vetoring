package dev.velkipo.vetoring.core.locale

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import dev.velkipo.vetoring.R
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

data class AppLocaleOption(
    val languageTag: String,
    val nativeLabel: String
)

/**
 * Manages per-app language selection across Android 11+ (SharedPreferences + Configuration)
 * and Android 13+ (native system [LocaleManager]), reading available locales from R.xml.locales_config.
 */
object AppLocaleManager {

    private const val PREFS_NAME = "vetoring_locale_prefs"
    private const val KEY_LOCALE_TAG = "app_locale_tag"
    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun getAvailableLocales(context: Context): List<AppLocaleOption> {
        val tags = mutableListOf<String>()
        runCatching {
            context.resources.getXml(R.xml.locales_config).use { parser ->
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "locale") {
                        val tag = parser.getAttributeValue(ANDROID_NS, "name")?.trim()
                        if (!tag.isNullOrEmpty() && !tags.contains(tag)) {
                            tags.add(tag)
                        }
                    }
                    event = parser.next()
                }
            }
        }
        val effectiveTags = tags.ifEmpty { listOf("en", "es-ES") }
        return effectiveTags.map { tag ->
            AppLocaleOption(
                languageTag = tag,
                nativeLabel = formatNativeDisplayName(Locale.forLanguageTag(tag))
            )
        }
    }

    fun getSelectedLocaleTag(context: Context): String? {
        val availableTags = getAvailableLocales(context).map { it.languageTag }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            val appLocales = lm?.applicationLocales
            if (appLocales == null || appLocales.isEmpty) {
                return null
            }
            val currentTag = appLocales.get(0)?.toLanguageTag()
            return matchTag(currentTag, availableTags)
        }
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCALE_TAG, null)
            ?.trim()
            ?.ifEmpty { null }
        return matchTag(stored, availableTags)
    }

    /**
     * Updates the per-app locale (`null` = system default).
     * Returns `true` when the caller should manually recreate the Activity (Android 11-12).
     */
    fun setSelectedLocaleTag(context: Context, tag: String?): Boolean {
        val cleanTag = tag?.trim()?.ifEmpty { null }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            lm?.applicationLocales = if (cleanTag == null) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(cleanTag)
            }
            return false
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = prefs.getString(KEY_LOCALE_TAG, null)?.trim()?.ifEmpty { null }
        if (previous == cleanTag) return false
        prefs.edit().apply {
            if (cleanTag == null) remove(KEY_LOCALE_TAG) else putString(KEY_LOCALE_TAG, cleanTag)
        }.commit()
        return true
    }

    fun wrapContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val stored = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCALE_TAG, null)
            ?.trim()
            ?.ifEmpty { null }
            ?: return base

        val targetLocale = Locale.forLanguageTag(stored)
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        return base.createConfigurationContext(config)
    }

    internal fun matchTag(rawTag: String?, availableTags: List<String>): String? {
        val clean = rawTag?.trim()?.ifEmpty { null } ?: return null
        availableTags.firstOrNull { it.equals(clean, ignoreCase = true) }?.let { return it }
        val baseLang = clean.substringBefore('-').substringBefore('_')
        return availableTags.firstOrNull {
            it.substringBefore('-').substringBefore('_').equals(baseLang, ignoreCase = true)
        }
    }

    internal fun formatNativeDisplayName(locale: Locale): String {
        val raw = locale.getDisplayName(locale).trim().ifEmpty { locale.toLanguageTag() }
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }
}
