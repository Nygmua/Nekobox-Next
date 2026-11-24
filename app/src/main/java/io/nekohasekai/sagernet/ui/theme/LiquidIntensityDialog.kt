// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.theme

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.ColorUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid

/**
 * Interactive 5-bar intensity picker dialog (Off + Levels 1..5) with live preview support
 * for Liquid Glass visual & motion settings (jelly bounce, backdrop blur, ambient glow, elastic scroll).
 */
object LiquidIntensityDialog {

    fun formatSummary(context: Context, level: Int, subtitle: String? = null): String {
        val clamped = level.coerceIn(0, 5)
        val labels = context.resources.getStringArray(R.array.liquid_intensity_levels)
        val label = labels.getOrElse(clamped) { labels[0] }
        if (clamped == 0) {
            return if (subtitle.isNullOrBlank()) label else "$label · $subtitle"
        }
        val bars = buildString(5) {
            for (i in 1..5) append(if (i <= clamped) '▮' else '▯')
        }
        return "$bars  $label"
    }

    fun show(
        context: Context,
        title: CharSequence,
        subtitle: CharSequence,
        currentLevel: Int,
        recommendedLevel: Int,
        anchor: View? = null,
        onPreview: ((level: Int, dialog: AlertDialog) -> Unit)? = null,
        onConfirm: (level: Int) -> Unit,
    ) {
        val accent = LiquidGlass.accentColor(context)
        val dark = LiquidGlass.isDark(context)
        val inkPrimary = LiquidGlass.inkPrimary(context)
        val inkSecondary = LiquidGlass.inkSecondary(context)
        val labels = context.resources.getStringArray(R.array.liquid_intensity_levels)
        val shortLabels = context.resources.getStringArray(R.array.liquid_intensity_short_labels)

        var selected = currentLevel.coerceIn(0, 5)
        var confirmed = false
        var dialogRef: AlertDialog? = null

        val dp = { v: Float -> LiquidGlass.dpPx(context, v) }
        val dpF = { v: Float -> LiquidGlass.dp(context, v) }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(10f), dp(20f), dp(8f))
        }

        val subtitleView = TextView(context).apply {
            text = subtitle
            textSize = 13f
            setTextColor(inkSecondary)
            setPadding(0, 0, 0, dp(14f))
        }
        root.addView(subtitleView)

        val statusView = TextView(context).apply {
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(accent)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 0, 0, dp(12f))
        }
        root.addView(statusView)

        // 5 rising interactive intensity bars in a clean frosted tray
        val barRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            setPadding(dp(10f), dp(14f), dp(10f), dp(12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(18f)
                setColor(if (dark) Color.argb(90, 15, 23, 42) else Color.argb(140, 226, 236, 250))
                setStroke(
                    dp(1f).coerceAtLeast(1),
                    if (dark) Color.argb(56, 255, 255, 255) else Color.argb(38, 15, 23, 42)
                )
            }
        }

        val barViews = ArrayList<View>(5)
        val barLabels = ArrayList<TextView>(5)
        val offPill = TextView(context)

        fun updateVisuals(triggerPreview: Boolean) {
            val labelText = labels.getOrElse(selected) { labels[0] }
            val recSuffix = if (selected == recommendedLevel) {
                " · " + context.getString(R.string.liquid_intensity_recommended_tag)
            } else ""
            statusView.text = labelText + recSuffix
            statusView.setTextColor(if (selected == 0) inkSecondary else accent)

            val inactiveFill = if (dark) Color.argb(72, 255, 255, 255) else Color.argb(56, 15, 23, 42)
            for (i in 0 until 5) {
                val lvl = i + 1
                val active = selected >= lvl
                val isExact = selected == lvl
                val fillColor = when {
                    isExact -> accent
                    active -> ColorUtils.setAlphaComponent(accent, if (dark) 185 else 165)
                    else -> inactiveFill
                }
                val strokeColor = when {
                    isExact -> Color.argb(if (dark) 180 else 140, 255, 255, 255)
                    active -> ColorUtils.setAlphaComponent(accent, 210)
                    else -> Color.TRANSPARENT
                }
                barViews[i].background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpF(10f)
                    setColor(fillColor)
                    if (strokeColor != Color.TRANSPARENT) {
                        setStroke(dp(1.2f).coerceAtLeast(1), strokeColor)
                    }
                }
                barLabels[i].setTextColor(if (isExact) accent else if (active) inkPrimary else inkSecondary)
                barLabels[i].setTypeface(null, if (isExact) Typeface.BOLD else Typeface.NORMAL)
            }

            val offSelected = selected == 0
            offPill.setTextColor(if (offSelected) Color.WHITE else inkSecondary)
            offPill.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpF(999f)
                setColor(
                    if (offSelected) accent
                    else if (dark) Color.argb(80, 255, 255, 255) else Color.argb(28, 15, 23, 42)
                )
            }

            if (triggerPreview) {
                dialogRef?.let { dlg -> onPreview?.invoke(selected, dlg) }
            }
        }

        val heightsDp = floatArrayOf(26f, 38f, 50f, 62f, 74f)
        for (i in 0 until 5) {
            val lvl = i + 1
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                isClickable = true
                isFocusable = true
                setPadding(dp(4f), dp(4f), dp(4f), dp(2f))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val bar = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(28f), dp(heightsDp[i])).apply {
                    bottomMargin = dp(8f)
                }
            }
            val caption = TextView(context).apply {
                text = shortLabels.getOrElse(lvl) { lvl.toString() }
                textSize = 11f
                gravity = Gravity.CENTER
                maxLines = 1
            }
            col.addView(bar)
            col.addView(caption)
            col.setOnClickListener {
                selected = lvl
                bar.playJellyPop(0.85f, levelOverride = lvl)
                updateVisuals(triggerPreview = true)
            }
            barViews.add(bar)
            barLabels.add(caption)
            barRow.addView(col)
        }
        root.addView(barRow)

        offPill.apply {
            text = context.getString(R.string.liquid_intensity_turn_off)
            textSize = 12.5f
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(12f)
            }
            setOnClickListener {
                selected = 0
                updateVisuals(triggerPreview = true)
            }
        }
        root.addView(offPill)

        updateVisuals(triggerPreview = false)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                confirmed = true
                onConfirm(selected)
            }
            .showLiquid(anchor)
        dialogRef = dialog
        dialog.setOnDismissListener {
            if (!confirmed && selected != currentLevel) {
                onPreview?.invoke(currentLevel, dialog)
            }
        }
    }
}
