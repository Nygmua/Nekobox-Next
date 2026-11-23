// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.theme

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.ImageButton
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.children
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ktx.getColorAttr
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidJellyScroll
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.utils.Theme

/**
 * Dynamic Apple-inspired Liquid Glass styling helpers.
 * Adapts to Light/Dark mode and all 21 user-selected accent themes on API 24-35.
 */
object LiquidGlass {

    fun dp(context: Context, value: Float): Float = value * context.resources.displayMetrics.density
    fun dpPx(context: Context, value: Float): Int = dp(context, value).toInt()

    fun isDark(context: Context): Boolean = Theme.usingNightMode() ||
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

    /** Resolves theme highlight color cleanly, including AMOLED Black theme. */
    fun accentColor(context: Context): Int {
        return runCatching { context.getColorAttr(R.attr.selectedColorPrimary) }
            .getOrElse { context.getColorAttr(R.attr.colorPrimary) }
    }

    /** Creates a multi-layer frosted Liquid Glass drawable with specular top sheen & luminous rim. */
    fun createGlassDrawable(
        context: Context,
        cornerRadiusDp: Float = 22f,
        accentTintRatio: Float = 0.06f,
        selected: Boolean = false,
        strong: Boolean = false,
    ): LayerDrawable {
        val dark = isDark(context)
        val accent = accentColor(context)
        val radius = dp(context, cornerRadiusDp)

        val baseFill = when {
            strong && dark -> Color.argb(226, 24, 32, 48)
            strong -> Color.argb(226, 255, 255, 255)
            dark -> Color.argb(196, 24, 33, 50)
            else -> Color.argb(214, 255, 255, 255)
        }
        val blendedFill = ColorUtils.blendARGB(
            baseFill,
            ColorUtils.setAlphaComponent(accent, Color.alpha(baseFill)),
            if (selected) (accentTintRatio + 0.09f).coerceAtMost(0.24f) else accentTintRatio
        )

        val strokeColor = when {
            selected -> ColorUtils.setAlphaComponent(accent, if (dark) 210 else 185)
            dark -> Color.argb(72, 255, 255, 255)
            else -> Color.argb(225, 255, 255, 255)
        }

        val body = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(blendedFill)
            setStroke(dpPx(context, if (selected) 1.6f else 1.1f).coerceAtLeast(1), strokeColor)
        }

        val specularTop = if (dark) Color.argb(46, 255, 255, 255) else Color.argb(128, 255, 255, 255)
        val specularMid = if (dark) Color.argb(10, 255, 255, 255) else Color.argb(24, 255, 255, 255)
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(specularTop, specularMid, Color.TRANSPARENT)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
        }

        return LayerDrawable(arrayOf(body, sheen))
    }

    /** Styles a MaterialCardView as a continuous-corner Apple Liquid Glass card. */
    fun MaterialCardView.applyLiquidGlassCard(selected: Boolean = false, cornerRadiusDp: Float = 22f) {
        radius = dp(context, cornerRadiusDp)
        cardElevation = dp(context, if (selected) 6f else 2f)
        maxCardElevation = dp(context, 8f)
        strokeWidth = 0
        setCardBackgroundColor(Color.TRANSPARENT)
        background = createGlassDrawable(context, cornerRadiusDp = cornerRadiusDp, selected = selected)
        clipToOutline = true
    }

    /** Styles a compact pill badge (protocol type, latency tag, etc.) in translucent oval glass. */
    fun View.applyLiquidPillBadge(tintColor: Int) {
        val dark = isDark(context)
        val fill = ColorUtils.setAlphaComponent(tintColor, if (dark) 48 else 26)
        val stroke = ColorUtils.setAlphaComponent(tintColor, if (dark) 115 else 72)
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 999f)
            setColor(fill)
            setStroke(dpPx(context, 1f).coerceAtLeast(1), stroke)
        }
    }

    /** Styles the floating Liquid Glass capsule StatsBar. */
    fun View.applyLiquidFloatingBar() {
        val dark = isDark(context)
        val accent = accentColor(context)
        val radius = dp(context, 28f)
        val base = if (dark) Color.argb(220, 20, 29, 46) else Color.argb(228, 248, 251, 255)
        val tinted = ColorUtils.blendARGB(base, ColorUtils.setAlphaComponent(accent, Color.alpha(base)), 0.16f)
        val border = if (dark) Color.argb(90, 255, 255, 255) else Color.argb(235, 255, 255, 255)

        val body = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(tinted)
            setStroke(dpPx(context, 1.25f).coerceAtLeast(1), border)
        }
        val sheen = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                if (dark) Color.argb(56, 255, 255, 255) else Color.argb(150, 255, 255, 255),
                Color.TRANSPARENT
            )
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
        }
        background = LayerDrawable(arrayOf(body, sheen))
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        clipToOutline = true
        elevation = dp(context, 10f)
    }

    /** Styles the AppBar container as a softly curved translucent Liquid Glass header. */
    fun View.applyLiquidHeader() {
        val accent = context.getColorAttr(R.attr.colorPrimary)
        val dark = isDark(context)
        val bottomRadius = dp(context, 26f)
        val radii = floatArrayOf(0f, 0f, 0f, 0f, bottomRadius, bottomRadius, bottomRadius, bottomRadius)
        val topColor = ColorUtils.setAlphaComponent(accent, if (dark) 224 else 232)
        val bottomColor = ColorUtils.blendARGB(
            topColor,
            if (dark) Color.argb(224, 16, 24, 38) else Color.argb(232, 255, 255, 255),
            if (dark) 0.25f else 0.14f
        )
        val body = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(topColor, bottomColor)).apply {
            cornerRadii = radii
            setStroke(dpPx(context, 1f).coerceAtLeast(1), Color.argb(if (dark) 64 else 115, 255, 255, 255))
        }
        background = body
        elevation = dp(context, 6f)
    }

    /** Gives the main DrawerLayout iOS-like spatial depth scaling and rounded corners on slide. */
    fun DrawerLayout.attachLiquidDrawerMotion(contentView: View, drawerView: View) {
        drawerView.background = ContextCompat.getDrawable(context, R.drawable.bg_liquid_drawer)
        setScrimColor(Color.argb(if (isDark(context)) 110 else 65, 10, 16, 28))
        val maxRadius = dp(context, 28f)
        val outline = object : ViewOutlineProvider() {
            var currentRadius = 0f
            override fun getOutline(view: View, out: Outline) {
                out.setRoundRect(0, 0, view.width, view.height, currentRadius)
            }
        }
        contentView.outlineProvider = outline
        addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerSlide(drawer: View, slideOffset: Float) {
                val scale = 1f - slideOffset * 0.055f
                contentView.scaleX = scale
                contentView.scaleY = scale
                contentView.translationX = drawer.width * slideOffset * 0.12f
                outline.currentRadius = maxRadius * slideOffset
                contentView.clipToOutline = slideOffset > 0.01f
                contentView.invalidateOutline()
            }
        })
    }

    /** Creates an oval/squircle translucent tint color list for subtle icon pills. */
    fun pillTint(context: Context): ColorStateList {
        val accent = accentColor(context)
        return ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, if (isDark(context)) 62 else 32))
    }

    /** Applies Liquid Glass backdrop blur (API 31+), smooth pop-out window animation, and jelly buttons. */
    fun Dialog.applyLiquidDialogWindow(applyGlassBackground: Boolean = false) {
        val win = window ?: return
        val decor = win.decorView
        val alreadyPolished = decor.getTag(R.id.liquid_tag_dialog_polished) == true
        decor.setTag(R.id.liquid_tag_dialog_polished, true)
        win.setWindowAnimations(R.style.Animation_SagerNet_LiquidDialog)
        win.setDimAmount(if (isDark(context)) 0.42f else 0.24f)
        if (applyGlassBackground) {
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                win.attributes = win.attributes.apply {
                    blurBehindRadius = 36
                }
                win.setBackgroundBlurRadius(28)
            }
        }
        if (!alreadyPolished) {
            decor.post {
                if (this is androidx.appcompat.app.AlertDialog) {
                    listOf(
                        android.content.DialogInterface.BUTTON_POSITIVE,
                        android.content.DialogInterface.BUTTON_NEGATIVE,
                        android.content.DialogInterface.BUTTON_NEUTRAL
                    ).forEach { which ->
                        getButton(which)?.attachJellyTouch(squashX = 0.90f, squashY = 0.87f)
                    }
                }
                decor.polishLiquidInteractiveTree()
            }
        }
    }

    /** Styles a Snackbar as a floating Liquid Glass capsule with jelly pop-in. */
    fun Snackbar.applyLiquidSnackbar(): Snackbar {
        val snackView = view
        snackView.background = ContextCompat.getDrawable(context, R.drawable.bg_liquid_snackbar)
        val lp = snackView.layoutParams as? ViewGroup.MarginLayoutParams
        if (lp != null) {
            val hMargin = dpPx(context, 14f)
            val vMargin = dpPx(context, 10f)
            lp.setMargins(hMargin, vMargin, hMargin, vMargin)
            snackView.layoutParams = lp
        }
        snackView.elevation = dp(context, 10f)
        addCallback(object : Snackbar.Callback() {
            override fun onShown(sb: Snackbar?) {
                snackView.playJellyPop(0.75f)
            }
        })
        return this
    }

    /** Attaches jelly touch feedback to Toolbar navigation & action buttons. */
    fun Toolbar.applyLiquidToolbarPolish() {
        post {
            for (child in children) {
                if (child is ImageButton) {
                    child.attachJellyTouch(squashX = 0.88f, squashY = 0.86f)
                } else if (child is ViewGroup) {
                    for (grandChild in child.children) {
                        grandChild.attachJellyTouch(squashX = 0.88f, squashY = 0.86f)
                    }
                }
            }
        }
    }

    /** Recursively attaches jelly scroll & touch feedback across settings/forms/lists. */
    fun View.polishLiquidInteractiveTree() {
        when (this) {
            is RecyclerView -> {
                attachLiquidJellyScroll()
                addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
                    override fun onChildViewAttachedToWindow(view: View) {
                        view.attachJellyTouch(squashX = 0.96f, squashY = 0.94f, popVelocityX = 1.4f, popVelocityY = 1.8f)
                    }

                    override fun onChildViewDetachedFromWindow(view: View) = Unit
                })
            }

            is MaterialCardView -> attachJellyTouch()
            is MaterialButton -> attachJellyTouch(squashX = 0.92f, squashY = 0.89f)
            is SwitchCompat -> attachJellyTouch(squashX = 0.90f, squashY = 0.88f)
        }
        if (this is ViewGroup && this !is RecyclerView) {
            for (child in children) {
                child.polishLiquidInteractiveTree()
            }
        }
    }
}
