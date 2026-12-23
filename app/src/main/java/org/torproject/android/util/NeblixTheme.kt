package org.torproject.android.util

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.View
import org.torproject.android.R

/**
 * NeblixVPN themes (1.1.8): Oscuro (approved palette, default), Claro
 * and Liquid Glass. The choice is stored in Prefs and applied in
 * BaseActivity before the content view is created; changing it
 * recreates the activity, which does not touch the Tor/VPN service
 * running in its own process.
 */
object NeblixTheme {
    const val DARK = "oscuro"
    const val LIGHT = "claro"
    const val GLASS = "cristal"

    val all = listOf(DARK, LIGHT, GLASS)

    fun current(): String =
        Prefs.neblixTheme.takeIf { it in all } ?: DARK

    fun isGlass(): Boolean = current() == GLASS
    fun isLight(): Boolean = current() == LIGHT

    /** Call before setContentView. */
    fun apply(activity: Activity) {
        Prefs.setContext(activity.applicationContext)
        activity.setTheme(
            when (current()) {
                LIGHT -> R.style.NeblixThemeLight
                GLASS -> R.style.NeblixThemeGlass
                else -> R.style.DefaultTheme
            }
        )
    }

    /** Resolves a Neblix theme color attribute in this context. */
    fun color(context: Context, attr: Int): Int {
        val value = TypedValue()
        return if (context.theme.resolveAttribute(attr, value, true)) {
            if (value.resourceId != 0) {
                try {
                    context.getColor(value.resourceId)
                } catch (_: Throwable) {
                    value.data
                }
            } else {
                value.data
            }
        } else {
            0
        }
    }

    fun colorStateList(context: Context, attr: Int): ColorStateList =
        ColorStateList.valueOf(color(context, attr))

    /**
     * Liquid Glass blur: the dedicated background layer behind the
     * content (soft mint/teal glows) gets a real RenderEffect blur on
     * API 31+, so the translucent cards above it look like frosted
     * glass while text stays sharp. On older versions the layer keeps
     * its soft gradient and the cards keep their translucency.
     */
    fun applyGlassBlur(backgroundLayer: View?) {
        if (backgroundLayer == null) return
        if (!isGlass()) {
            backgroundLayer.visibility = View.GONE
            return
        }
        backgroundLayer.visibility = View.VISIBLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                backgroundLayer.setRenderEffect(
                    RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP)
                )
            } catch (_: Throwable) {
            }
        }
    }
}
