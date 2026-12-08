package com.nova.studio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Interface language. The UI direction follows it: Arabic is RTL, English is LTR. */
enum class Lang { Ar, En }

/** One colour set. Two of these: a dark and a light studio. */
class Palette(
    val bg: Color,
    val panel: Color,
    val card: Color,
    val accent: Color,
    val textMain: Color,
    val textDim: Color,
    val danger: Color,
    val isDark: Boolean
)

/**
 * App-wide interface settings: theme and language. Both persist in shared
 * preferences and both are read through composable properties, so switching either
 * one recomposes the whole app.
 */
object Ui {

    private const val PREFS = "nova_ui"
    private const val KEY_DARK = "dark"
    private const val KEY_LANG = "lang"

    val darkPalette = Palette(
        bg = Color(0xFF101014),
        panel = Color(0xFF17171D),
        card = Color(0xFF23232B),
        accent = Color(0xFF4C8DFF),
        textMain = Color(0xFFEDEDF2),
        textDim = Color(0xFF9A9AA6),
        danger = Color(0xFFFF6B6B),
        isDark = true
    )

    val lightPalette = Palette(
        bg = Color(0xFFF6F6F9),
        panel = Color(0xFFFFFFFF),
        card = Color(0xFFE9E9F0),
        accent = Color(0xFF2F6FE0),
        textMain = Color(0xFF16161C),
        textDim = Color(0xFF5E5E6B),
        danger = Color(0xFFC62828),
        isDark = false
    )

    var dark by mutableStateOf(true)
        private set
    var lang by mutableStateOf(Lang.Ar)
        private set

    val colors: Palette
        @Composable get() = if (dark) darkPalette else lightPalette

    /** Same palette for code that is not a composable, such as a Canvas draw block. */
    val paletteNow: Palette get() = if (dark) darkPalette else lightPalette

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        dark = p.getBoolean(KEY_DARK, true)
        lang = if (p.getString(KEY_LANG, "ar") == "en") Lang.En else Lang.Ar
    }

    fun setDark(ctx: Context, value: Boolean) {
        dark = value
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DARK, value).apply()
    }

    fun setLang(ctx: Context, value: Lang) {
        lang = value
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LANG, if (value == Lang.En) "en" else "ar").apply()
    }

    /** Arabic text for the Arabic interface, English for the English one. */
    fun t(ar: String, en: String): String = if (lang == Lang.Ar) ar else en
}
