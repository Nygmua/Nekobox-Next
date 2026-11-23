// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.motion

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.doOnPreDraw
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidJellyScroll
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.performSubtleHaptic
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playGlassSheenSweep
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillBadge

data class LiquidMenuItem(
    val id: Int = 0,
    val title: CharSequence,
    val badge: String? = null,
    val dotColor: Int? = null,
    val checked: Boolean = false,
    val children: List<LiquidMenuItem>? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * Anchored two-level Apple Liquid Glass floating menu.
 * - Level 1 stays compact, crisp, and calm (no unnecessary scrolling on the whole menu).
 * - Level 2 (submenus such as 23-protocol Manual Settings or Share / Order options) gets its own
 *   dedicated smooth scrollable RecyclerView with half-height pill scrollbar, fading edges,
 *   staggered wave entry, and sticky Back header inside the anchored glass frame.
 */
object LiquidMenuPopup {

    fun show(
        context: Context,
        anchor: View,
        items: List<LiquidMenuItem>,
        widthDp: Float = 232f,
    ): PopupWindow? {
        if (!anchor.isAttachedToWindow || items.isEmpty()) return null
        if (LiquidGlass.isClassic()) {
            fun addItems(menu: Menu, rows: List<LiquidMenuItem>) {
                for (row in rows) {
                    val children = row.children
                    if (children.isNullOrEmpty()) {
                        menu.add(row.title).apply {
                            isCheckable = row.checked
                            isChecked = row.checked
                            setOnMenuItemClickListener {
                                row.onClick?.invoke()
                                true
                            }
                        }
                    } else {
                        addItems(menu.addSubMenu(row.title), children)
                    }
                }
            }
            PopupMenu(context, anchor, Gravity.END).apply {
                addItems(menu, items)
                show()
            }
            return null
        }
        LiquidOrigin.capture(anchor)
        anchor.playJellyPop(0.88f)
        anchor.performSubtleHaptic()

        val dm = context.resources.displayMetrics
        val popupW = LiquidGlass.dpPx(context, widthDp).coerceAtMost((dm.widthPixels * 0.78f).toInt())
        val radius = LiquidGlass.dp(context, 22f)
        val pad = LiquidGlass.dpPx(context, 6f)

        val card = FrameLayout(context).apply {
            background = LiquidGlass.createGlassDrawable(
                context,
                cornerRadiusDp = 22f,
                accentTintRatio = 0.04f,
                strong = true
            )
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, radius)
                }
            }
            clipToOutline = true
            elevation = LiquidGlass.dp(context, 12f)
            setPadding(pad, pad, pad, pad)
        }

        // Outer wrapper gives room for elevation shadow without clipping
        val shadowPad = LiquidGlass.dpPx(context, 10f)
        val root = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            setPadding(shadowPad, shadowPad, shadowPad, shadowPad)
            addView(
                card,
                FrameLayout.LayoutParams(popupW, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }

        val popup = PopupWindow(
            root,
            popupW + shadowPad * 2,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 0f
            animationStyle = 0
        }

        val maxSubmenuListHeight = (dm.heightPixels * 0.44f).toInt()
        val anchorLoc = IntArray(2)
        anchor.getLocationOnScreen(anchorLoc)
        val margin = LiquidGlass.dpPx(context, 6f)
        val anchorCenterX = anchorLoc[0] + anchor.width * 0.5f
        val preferRightAlign = anchorCenterX > dm.widthPixels * 0.5f

        fun computePosition(estimatedContentHeight: Int? = null): Triple<Int, Int, Boolean> {
            root.measure(
                View.MeasureSpec.makeMeasureSpec(popupW + shadowPad * 2, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.AT_MOST)
            )
            val measuredW = root.measuredWidth
            val measuredH = maxOf(root.measuredHeight, estimatedContentHeight ?: 0)
            val rawX = if (preferRightAlign) {
                anchorLoc[0] + anchor.width - measuredW + shadowPad
            } else {
                anchorLoc[0] - shadowPad
            }
            val x = rawX.coerceIn(margin - shadowPad, dm.widthPixels - measuredW - margin + shadowPad)
            val spaceBelow = dm.heightPixels - (anchorLoc[1] + anchor.height)
            val openUpward = spaceBelow < measuredH + LiquidGlass.dpPx(context, 36f) && anchorLoc[1] > spaceBelow
            val rawY = if (openUpward) {
                anchorLoc[1] - measuredH + shadowPad
            } else {
                anchorLoc[1] + anchor.height - shadowPad + LiquidGlass.dpPx(context, 4f)
            }
            val topMin = LiquidGlass.dpPx(context, 28f)
            val bottomMax = (dm.heightPixels - measuredH - margin).coerceAtLeast(topMin)
            val y = rawY.coerceIn(topMin, bottomMax)
            return Triple(x, y, openUpward)
        }

        fun repositionIfShowing(estimatedContentHeight: Int? = null) {
            if (!popup.isShowing) return
            val (nx, ny, _) = computePosition(estimatedContentHeight)
            popup.update(nx, ny, popupW + shadowPad * 2, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        lateinit var showLevel1: (animateBack: Boolean) -> Unit
        lateinit var showLevel2: (parentItem: LiquidMenuItem) -> Unit

        fun buildRowView(item: LiquidMenuItem, onRowClick: (View) -> Unit): LinearLayout {
            val hPad = LiquidGlass.dpPx(context, 12f)
            val vPad = LiquidGlass.dpPx(context, 11f)
            val accent = LiquidGlass.accentColor(context)
            val dark = LiquidGlass.isDark(context)

            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    val m = LiquidGlass.dpPx(context, 1.5f)
                    setMargins(0, m, 0, m)
                }

                if (item.checked) {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = LiquidGlass.dp(context, 14f)
                        setColor(ColorUtils.setAlphaComponent(accent, if (dark) 64 else 30))
                        setStroke(
                            LiquidGlass.dpPx(context, 1f).coerceAtLeast(1),
                            ColorUtils.setAlphaComponent(accent, if (dark) 130 else 86)
                        )
                    }
                } else {
                    setBackgroundColor(Color.TRANSPARENT)
                }

                if (item.dotColor != null) {
                    val dotSize = LiquidGlass.dpPx(context, 8f)
                    addView(View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(dotSize, dotSize).apply {
                            marginEnd = LiquidGlass.dpPx(context, 10f)
                        }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(item.dotColor)
                        }
                    })
                }

                addView(TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    text = item.title
                    textSize = 14f
                    setTextColor(if (item.checked) accent else LiquidGlass.inkPrimary(context))
                    if (item.checked) setTypeface(typeface, Typeface.BOLD)
                    maxLines = 1
                })

                if (!item.badge.isNullOrBlank()) {
                    addView(TextView(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = LiquidGlass.dpPx(context, 6f)
                        }
                        text = item.badge
                        textSize = 10f
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(accent)
                        val bpH = LiquidGlass.dpPx(context, 6f)
                        val bpV = LiquidGlass.dpPx(context, 2f)
                        setPadding(bpH, bpV, bpH, bpV)
                        applyLiquidPillBadge(accent)
                    })
                }

                if (item.checked) {
                    addView(TextView(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = LiquidGlass.dpPx(context, 6f)
                        }
                        text = "✓"
                        textSize = 14f
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(accent)
                    })
                } else if (!item.children.isNullOrEmpty()) {
                    addView(TextView(context).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = LiquidGlass.dpPx(context, 6f)
                        }
                        text = "›"
                        textSize = 18f
                        setTextColor(LiquidGlass.inkSecondary(context))
                    })
                }

                attachJellyTouch(
                    squashX = 0.93f,
                    squashY = 0.88f,
                    popVelocityX = 3.0f,
                    popVelocityY = 3.6f,
                    tiltDegrees = 1.6f,
                    cornerRadiusDp = 14f
                )
                setOnClickListener(onRowClick)
            }
        }

        showLevel1 = { animateBack ->
            card.removeAllViews()
            val listBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            for (item in items) {
                listBox.addView(buildRowView(item) { clickedView ->
                    LiquidOrigin.capture(clickedView)
                    if (!item.children.isNullOrEmpty()) {
                        clickedView.performSubtleHaptic()
                        showLevel2(item)
                    } else {
                        popup.dismiss()
                        item.onClick?.invoke()
                    }
                })
            }
            card.addView(listBox)
            repositionIfShowing()
            if (animateBack && LiquidMotion.areAnimationsEnabled()) {
                val shift = -LiquidGlass.dp(context, 22f)
                listBox.translationX = shift
                listBox.alpha = 0.25f
                listBox.animate().alpha(1f).setDuration(150L).start()
                SpringAnimation(listBox, DynamicAnimation.TRANSLATION_X, 0f).apply {
                    spring = SpringForce(0f).setDampingRatio(0.68f).setStiffness(420f)
                    start()
                }
            }
        }

        showLevel2 = { parentItem ->
            val subItems = parentItem.children.orEmpty()
            card.removeAllViews()

            val subRoot = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            // Sticky non-scrolling Back + Title header
            val accent = LiquidGlass.accentColor(context)
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                val hp = LiquidGlass.dpPx(context, 10f)
                val vp = LiquidGlass.dpPx(context, 9f)
                setPadding(hp, vp, hp, vp)
                addView(TextView(context).apply {
                    text = "‹"
                    textSize = 19f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(accent)
                    setPadding(0, 0, LiquidGlass.dpPx(context, 8f), 0)
                })
                addView(TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    text = parentItem.title
                    textSize = 13.5f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(LiquidGlass.inkPrimary(context))
                    maxLines = 1
                })
                if (subItems.size > 5) {
                    addView(TextView(context).apply {
                        text = subItems.size.toString()
                        textSize = 10.5f
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(accent)
                        val pH = LiquidGlass.dpPx(context, 7f)
                        val pV = LiquidGlass.dpPx(context, 2f)
                        setPadding(pH, pV, pH, pV)
                        applyLiquidPillBadge(accent)
                    })
                }
                attachJellyTouch(squashX = 0.94f, squashY = 0.90f, cornerRadiusDp = 14f)
                setOnClickListener {
                    it.performSubtleHaptic()
                    showLevel1(true)
                }
            }
            subRoot.addView(headerRow)

            // Subtle glass hairline separator
            subRoot.addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    LiquidGlass.dpPx(context, 1f).coerceAtLeast(1)
                ).apply {
                    val m = LiquidGlass.dpPx(context, 8f)
                    setMargins(m, 0, m, LiquidGlass.dpPx(context, 4f))
                }
                setBackgroundColor(
                    ColorUtils.setAlphaComponent(
                        LiquidGlass.inkSecondary(context),
                        if (LiquidGlass.isDark(context)) 50 else 32
                    )
                )
            })

            // ONLY the second-level menu gets dedicated smooth jelly scrolling + fading glass edges!
            val subRecycler = object : RecyclerView(context) {
                override fun onMeasure(widthSpec: Int, heightSpec: Int) {
                    val cappedSpec = MeasureSpec.makeMeasureSpec(maxSubmenuListHeight, MeasureSpec.AT_MOST)
                    super.onMeasure(widthSpec, cappedSpec)
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                layoutManager = LinearLayoutManager(context)
                isVerticalScrollBarEnabled = true
                isVerticalFadingEdgeEnabled = true
                setFadingEdgeLength(LiquidGlass.dpPx(context, 20f))
                clipToPadding = false
                setPadding(0, LiquidGlass.dpPx(context, 2f), 0, LiquidGlass.dpPx(context, 4f))
                adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                        val container = FrameLayout(context).apply {
                            layoutParams = RecyclerView.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                        }
                        return object : RecyclerView.ViewHolder(container) {}
                    }

                    override fun getItemCount(): Int = subItems.size

                    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                        val container = holder.itemView as FrameLayout
                        container.removeAllViews()
                        val subItem = subItems[position]
                        val row = buildRowView(subItem) { clickedView ->
                            LiquidOrigin.capture(clickedView)
                            popup.dismiss()
                            subItem.onClick?.invoke()
                        }
                        container.addView(row)
                    }
                }
                attachLiquidJellyScroll()
            }
            subRoot.addView(subRecycler)
            card.addView(subRoot)
            val estHeaderH = LiquidGlass.dpPx(context, 54f) + pad * 2 + shadowPad * 2
            val estListH = (subItems.size * LiquidGlass.dpPx(context, 44f)).coerceAtMost(maxSubmenuListHeight)
            repositionIfShowing(estHeaderH + estListH)
            card.post {
                if (popup.isShowing && card.height > 0) {
                    repositionIfShowing(card.height + shadowPad * 2)
                }
            }

            if (LiquidMotion.areAnimationsEnabled()) {
                val slideStart = LiquidGlass.dp(context, 28f)
                subRoot.translationX = slideStart
                subRoot.alpha = 0.25f
                subRoot.animate().alpha(1f).setDuration(155L).start()
                SpringAnimation(subRoot, DynamicAnimation.TRANSLATION_X, 0f).apply {
                    spring = SpringForce(0f).setDampingRatio(0.62f).setStiffness(380f)
                    start()
                }
                card.playGlassSheenSweep(cornerRadiusDp = 22f, durationMs = 360L)
                // Stagger visible submenu rows smoothly
                subRecycler.doOnPreDraw {
                    val d = LiquidGlass.dp(context, 10f)
                    for (i in 0 until subRecycler.childCount.coerceAtMost(10)) {
                        val child = subRecycler.getChildAt(i)
                        child.alpha = 0.2f
                        child.translationY = d
                        child.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setStartDelay(i * 18L)
                            .setDuration(190L)
                            .setInterpolator(DecelerateInterpolator(1.5f))
                            .start()
                    }
                }
            }
        }

        showLevel1(false)

        val (x, y, openUpward) = computePosition()
        val detachGuard = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (popup.isShowing) runCatching { popup.dismiss() }
            }
        }
        anchor.addOnAttachStateChangeListener(detachGuard)
        popup.setOnDismissListener {
            anchor.removeOnAttachStateChangeListener(detachGuard)
        }
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)

        if (LiquidMotion.areAnimationsEnabled()) {
            card.doOnPreDraw {
                card.pivotX = if (preferRightAlign) card.width * 0.88f else card.width * 0.12f
                card.pivotY = if (openUpward) card.height * 0.92f else card.height * 0.08f
                card.scaleX = 0.72f
                card.scaleY = 0.62f
                card.alpha = 0f
                card.animate().alpha(1f).setDuration(130L).start()
                SpringAnimation(card, DynamicAnimation.SCALE_X, 1f).apply {
                    spring = SpringForce(1f).setDampingRatio(0.50f).setStiffness(390f)
                    setStartVelocity(1.5f)
                    start()
                }
                SpringAnimation(card, DynamicAnimation.SCALE_Y, 1f).apply {
                    spring = SpringForce(1f).setDampingRatio(0.45f).setStiffness(340f)
                    setStartVelocity(1.8f)
                    start()
                }
                card.playGlassSheenSweep(cornerRadiusDp = 22f, durationMs = 380L)
            }
        }
        return popup
    }
}
