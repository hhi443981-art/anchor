package com.developer.anchor.domain

/**
 * The languages Anchor can show. An empty stored tag follows the phone
 * when that locale is one of these two; a saved tag stays put.
 */
enum class AppLanguage(val tag: String) {
    English("en"),
    TraditionalChinese("zh-Hant"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage? = when (tag?.trim()) {
            English.tag, "en-US", "en-GB" -> English
            TraditionalChinese.tag, "zh-TW", "zh-HK", "zh-MO" -> TraditionalChinese
            else -> null
        }

        fun fromLocale(language: String, script: String, country: String): AppLanguage {
            if (!language.equals("zh", ignoreCase = true)) return English
            if (script.equals("Hant", ignoreCase = true)) return TraditionalChinese
            if (script.equals("Hans", ignoreCase = true)) return English
            return when (country.uppercase()) {
                "TW", "HK", "MO" -> TraditionalChinese
                else -> English
            }
        }

        fun resolve(storedTag: String?, language: String, script: String, country: String): AppLanguage {
            return fromTag(storedTag) ?: fromLocale(language, script, country)
        }
    }
}
