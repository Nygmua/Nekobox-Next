// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.motion

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EdgeEffect
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import io.nekohasekai.sagernet.R
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sign

/**
 * DIY Apple Liquid Glass spring-physics jelly motion engine for Nekobox-Next.
 * Provides:
 * - Touch-point-aware 3D micro-tilt + volume-preserving multi-axis jelly bounce + specular glow droplet
 * - Touch-centered radial pop-out spring morphs for dialogs, popups, menus, and sheets
 * - Progressive wave elastic overscroll & jelly item pop-in for RecyclerViews
 * - Fluid depth ViewPager2 & pill TabLayout animations
 */
object LiquidMotion {

    private val TAG_SPRING_X = R.id.liquid_tag_spring_x
    private val TAG_SPRING_Y = R.id.liquid_tag_spring_y
    private val TAG_SPRING_TX = R.id.liquid_tag_spring_tx
    private val TAG_SPRING_TY = R.id.liquid_tag_spring_ty
    private val TAG_SPRING_RX = R.id.liquid_tag_spring_rx
    private val TAG_SPRING_RY = R.id.liquid_tag_spring_ry
    private val TAG_TOUCH_GLOW = R.id.liquid_tag_touch_glow
    private val TAG_JELLY_ATTACHED = R.id.liquid_tag_jelly_attached
    private val TAG_SCROLL_ATTACHED = R.id.liquid_tag_scroll_attached

    fun areAnimationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    }

    private fun View.springFor(
        tagId: Int,
        property: DynamicAnimation.ViewProperty,
        finalPos: Float,
        dampingRatio: Float,
        stiffness: Float,
    ): SpringAnimation {
        val existing = getTag(tagId) as? SpringAnimation
        if (existing != null) {
            existing.spring.finalPosition = finalPos
            existing.spring.dampingRatio = dampingRatio
            existing.spring.stiffness = stiffness
            return existing
        }
        return SpringAnimation(this, property, finalPos).apply {
            spring = SpringForce(finalPos).apply {
                this.dampingRatio = dampingRatio
                this.stiffness = stiffness
            }
            setTag(tagId, this)
        }
    }

    /**
     * Lightweight radial Liquid Glass specular droplet drawn on ViewOverlay directly
     * around the user's touch coordinate (never interferes with background/foreground).
     */
    private class LiquidTouchGlowDrawable(private val cornerRadiusPx: Float) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val clipPath = Path()
        private val rectF = RectF()
        private var cx = 0f
        private var cy = 0f
        private var radius = 0f
        private var glowAlpha = 0f
        private var activeAnimator: ValueAnimator? = null

        fun onPress(x: Float, y: Float, viewW: Int, viewH: Int) {
            setBounds(0, 0, viewW, viewH)
            cx = x
            cy = y
            val targetR = max(viewW, viewH) * 0.62f
            activeAnimator?.cancel()
            activeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 190L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    val t = anim.animatedValue as Float
                    radius = targetR * (0.35f + 0.65f * t)
                    glowAlpha = 0.42f * t
                    invalidateSelf()
                }
                start()
            }
        }

        fun onMove(x: Float, y: Float) {
            cx = x
            cy = y
            invalidateSelf()
        }

        fun onRelease(expand: Boolean) {
            activeAnimator?.cancel()
            val startR = radius.coerceAtLeast(bounds.width() * 0.25f)
            val endR = if (expand) max(bounds.width(), bounds.height()) * 1.15f else startR * 0.9f
            val startA = glowAlpha
            activeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (expand) 280L else 170L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    val t = anim.animatedValue as Float
                    radius = startR + (endR - startR) * t
                    glowAlpha = startA * (1f - t)
                    invalidateSelf()
                }
                start()
            }
        }

        fun reset() {
            activeAnimator?.cancel()
            glowAlpha = 0f
            radius = 0f
            invalidateSelf()
        }

        override fun draw(canvas: Canvas) {
            if (glowAlpha <= 0.005f || radius <= 1f || bounds.isEmpty) return
            rectF.set(bounds)
            val r = cornerRadiusPx.coerceAtMost(minOf(rectF.width(), rectF.height()) * 0.5f)
            clipPath.reset()
            clipPath.addRoundRect(rectF, r, r, Path.Direction.CW)
            val saved = canvas.save()
            canvas.clipPath(clipPath)
            val centerAlpha = (glowAlpha * 255f).toInt().coerceIn(0, 255)
            val midAlpha = (glowAlpha * 95f).toInt().coerceIn(0, 255)
            paint.shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    Color.argb(centerAlpha, 255, 255, 255),
                    Color.argb(midAlpha, 255, 255, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius, paint)
            canvas.restoreToCount(saved)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Suppress("DEPRECATION")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Attaches touch-point-aware 3D micro-tilt, specular liquid glow droplet, and
     * noticeable volume-preserving multi-axis jelly bounce. Safe alongside click & swipe.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun View.attachJellyTouch(
        squashX: Float = 0.91f,
        squashY: Float = 0.87f,
        popVelocityX: Float = 3.4f,
        popVelocityY: Float = 4.2f,
        tiltDegrees: Float = 2.6f,
        cornerRadiusDp: Float = 22f,
        enableGlow: Boolean = true,
    ) {
        if (getTag(TAG_JELLY_ATTACHED) == true) return
        setTag(TAG_JELLY_ATTACHED, true)

        val density = resources.displayMetrics.density
        val glow = if (enableGlow) {
            LiquidTouchGlowDrawable(cornerRadiusDp * density).also {
                setTag(TAG_TOUCH_GLOW, it)
                overlay.add(it)
            }
        } else null

        setOnTouchListener { v, event ->
            if (!areAnimationsEnabled() || !v.isEnabled) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    LiquidOrigin.capturePoint(event.rawX, event.rawY)
                    if (v.width > 0 && v.height > 0) {
                        v.cameraDistance = 8000f * density
                        v.pivotX = v.width * 0.5f
                        v.pivotY = v.height * 0.5f
                        val nx = ((event.x / v.width) - 0.5f) * 2f
                        val ny = ((event.y / v.height) - 0.5f) * 2f
                        if (tiltDegrees > 0f) {
                            v.springFor(TAG_SPRING_RY, DynamicAnimation.ROTATION_Y, 0f, 0.62f, 520f)
                                .animateToFinalPosition((nx * tiltDegrees).coerceIn(-tiltDegrees, tiltDegrees))
                            v.springFor(TAG_SPRING_RX, DynamicAnimation.ROTATION_X, 0f, 0.62f, 520f)
                                .animateToFinalPosition((-ny * tiltDegrees).coerceIn(-tiltDegrees, tiltDegrees))
                        }
                        glow?.onPress(event.x, event.y, v.width, v.height)
                    }
                    v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.62f, 600f)
                        .animateToFinalPosition(squashX)
                    v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.58f, 560f)
                        .animateToFinalPosition(squashY)
                }

                MotionEvent.ACTION_MOVE -> {
                    if (v.width > 0 && v.height > 0) {
                        val nx = ((event.x / v.width) - 0.5f) * 2f
                        val ny = ((event.y / v.height) - 0.5f) * 2f
                        if (tiltDegrees > 0f) {
                            v.springFor(TAG_SPRING_RY, DynamicAnimation.ROTATION_Y, 0f, 0.68f, 480f)
                                .animateToFinalPosition((nx * tiltDegrees).coerceIn(-tiltDegrees, tiltDegrees))
                            v.springFor(TAG_SPRING_RX, DynamicAnimation.ROTATION_X, 0f, 0.68f, 480f)
                                .animateToFinalPosition((-ny * tiltDegrees).coerceIn(-tiltDegrees, tiltDegrees))
                        }
                        glow?.onMove(event.x, event.y)
                    }
                }

                MotionEvent.ACTION_UP -> {
                    LiquidOrigin.capturePoint(event.rawX, event.rawY)
                    glow?.onRelease(expand = true)
                    if (tiltDegrees > 0f) {
                        v.springFor(TAG_SPRING_RY, DynamicAnimation.ROTATION_Y, 0f, 0.34f, 360f)
                            .animateToFinalPosition(0f)
                        v.springFor(TAG_SPRING_RX, DynamicAnimation.ROTATION_X, 0f, 0.34f, 360f)
                            .animateToFinalPosition(0f)
                    }
                    // Volume-preserving phase-offset harmonic jelly wobble
                    v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.29f, 330f)
                        .setStartVelocity(popVelocityX)
                        .animateToFinalPosition(1f)
                    v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.25f, 265f)
                        .setStartVelocity(popVelocityY)
                        .animateToFinalPosition(1f)
                }

                MotionEvent.ACTION_CANCEL -> {
                    glow?.onRelease(expand = false)
                    if (tiltDegrees > 0f) {
                        v.springFor(TAG_SPRING_RY, DynamicAnimation.ROTATION_Y, 0f, 0.55f, 380f)
                            .animateToFinalPosition(0f)
                        v.springFor(TAG_SPRING_RX, DynamicAnimation.ROTATION_X, 0f, 0.55f, 380f)
                            .animateToFinalPosition(0f)
                    }
                    v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.45f, 380f)
                        .animateToFinalPosition(1f)
                    v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.45f, 380f)
                        .animateToFinalPosition(1f)
                }
            }
            false
        }
    }

    /** Plays a juicy, volume-preserving asymmetric jelly wobble pulse. */
    fun View.playJellyPop(intensity: Float = 1f) {
        if (!areAnimationsEnabled()) return
        val k = intensity.coerceIn(0.4f, 1.4f)
        scaleX = (1f - 0.10f * k).coerceAtLeast(0.82f)
        scaleY = (1f + 0.09f * k).coerceAtMost(1.14f)
        springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.27f, 330f)
            .setStartVelocity(3.6f * k)
            .animateToFinalPosition(1f)
        springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.24f, 265f)
            .setStartVelocity(-2.4f * k)
            .animateToFinalPosition(1f)
    }

    /**
     * Animates a dialog / popup / sheet expanding directly out of the user's exact
     * tap point (or anchor view) with elastic jelly overshoot, rather than global screen center.
     */
    fun View.animatePopFromOrigin(anchor: View? = null) {
        if (!areAnimationsEnabled()) return
        if (anchor != null) LiquidOrigin.capture(anchor)
        val origin = LiquidOrigin.peekRecentPoint()

        doOnPreDraw {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 1f || h <= 1f) return@doOnPreDraw

            val loc = IntArray(2)
            getLocationOnScreen(loc)
            val cx = loc[0] + w * 0.5f
            val cy = loc[1] + h * 0.5f

            if (origin != null) {
                pivotX = (origin.x - loc[0]).coerceIn(w * 0.08f, w * 0.92f)
                pivotY = (origin.y - loc[1]).coerceIn(h * 0.08f, h * 0.92f)
                val dx = (origin.x - cx).coerceIn(-w * 0.85f, w * 0.85f)
                val dy = (origin.y - cy).coerceIn(-h * 0.85f, h * 0.85f)
                val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                val travelFactor = if (dist > 12f) 0.56f else 0f
                translationX = dx * travelFactor
                translationY = dy * travelFactor
            } else {
                pivotX = w * 0.5f
                pivotY = h * 0.5f
                translationX = 0f
                translationY = resources.displayMetrics.density * 18f
            }

            scaleX = 0.24f
            scaleY = 0.18f
            alpha = 0f

            animate().alpha(1f).setDuration(145L).start()
            springFor(TAG_SPRING_TX, DynamicAnimation.TRANSLATION_X, 0f, 0.62f, 360f)
                .animateToFinalPosition(0f)
            springFor(TAG_SPRING_TY, DynamicAnimation.TRANSLATION_Y, 0f, 0.58f, 340f)
                .animateToFinalPosition(0f)
            springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.40f, 325f)
                .setStartVelocity(1.8f)
                .animateToFinalPosition(1f)
            springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.34f, 275f)
                .setStartVelocity(2.2f)
                .animateToFinalPosition(1f)
        }
    }

    /** Soft jelly entrance animation for newly opened page content. */
    fun View.animateLiquidPageEntrance() {
        if (!areAnimationsEnabled()) return
        alpha = 0f
        scaleX = 0.95f
        scaleY = 0.93f
        translationY = resources.displayMetrics.density * 22f
        animate().alpha(1f).setDuration(200L).start()
        springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.44f, 320f).animateToFinalPosition(1f)
        springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.40f, 290f).animateToFinalPosition(1f)
        springFor(TAG_SPRING_TY, DynamicAnimation.TRANSLATION_Y, 0f, 0.55f, 300f).animateToFinalPosition(0f)
    }

    /**
     * Adds springy pop-in entrance animation for scrolling items AND a progressive-wave
     * elastic jelly overscroll EdgeEffectFactory to any RecyclerView.
     */
    fun RecyclerView.attachLiquidJellyScroll() {
        if (getTag(TAG_SCROLL_ATTACHED) == true) return
        setTag(TAG_SCROLL_ATTACHED, true)
        clipToPadding = false
        clipChildren = false

        var lastScrollDy = 0
        var isUserScrolling = false

        addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                isUserScrolling = newState != RecyclerView.SCROLL_STATE_IDLE
            }

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy != 0) lastScrollDy = dy
            }
        })

        addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) {
                if (!areAnimationsEnabled()) return
                if (!isUserScrolling && lastScrollDy == 0) return
                val density = view.resources.displayMetrics.density
                val dir = if (lastScrollDy >= 0) 1f else -1f
                view.translationY = dir * density * 30f
                view.scaleX = 0.89f
                view.scaleY = 0.92f
                view.alpha = 0.65f
                view.animate().alpha(1f).setDuration(170L).start()
                view.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.40f, 340f)
                    .setStartVelocity(2.0f).animateToFinalPosition(1f)
                view.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.36f, 300f)
                    .setStartVelocity(2.2f).animateToFinalPosition(1f)
                view.springFor(TAG_SPRING_TY, DynamicAnimation.TRANSLATION_Y, 0f, 0.50f, 310f)
                    .animateToFinalPosition(0f)
            }

            override fun onChildViewDetachedFromWindow(view: View) {
                view.animate().cancel()
                (view.getTag(TAG_SPRING_X) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_Y) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_TX) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_TY) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_RX) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_RY) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_TOUCH_GLOW) as? LiquidTouchGlowDrawable)?.reset()
                view.translationX = 0f
                view.translationY = 0f
                view.scaleX = 1f
                view.scaleY = 1f
                view.rotationX = 0f
                view.rotationY = 0f
                view.alpha = 1f
            }
        })

        edgeEffectFactory = JellyEdgeEffectFactory()
    }

    /** Progressive-wave elastic jelly overscroll & fling bounce for vertical RecyclerViews. */
    private class JellyEdgeEffectFactory : RecyclerView.EdgeEffectFactory() {
        override fun createEdgeEffect(recyclerView: RecyclerView, direction: Int): EdgeEffect {
            return object : EdgeEffect(recyclerView.context) {
                override fun onPull(deltaDistance: Float) {
                    super.onPull(deltaDistance)
                    handlePull(deltaDistance)
                }

                override fun onPull(deltaDistance: Float, displacement: Float) {
                    super.onPull(deltaDistance, displacement)
                    handlePull(deltaDistance)
                }

                private fun handlePull(deltaDistance: Float) {
                    if (!areAnimationsEnabled()) return
                    if (direction != DIRECTION_TOP && direction != DIRECTION_BOTTOM) return
                    val h = recyclerView.height.toFloat().coerceAtLeast(1f)
                    val sign = if (direction == DIRECTION_BOTTOM) -1f else 1f
                    val maxShift = h * 0.16f
                    val baseDelta = sign * h * deltaDistance * 0.44f
                    val count = recyclerView.childCount
                    for (i in 0 until count) {
                        val child = recyclerView.getChildAt(i)
                        val distRatio = if (direction == DIRECTION_TOP) {
                            (child.top / h).coerceIn(0f, 1f)
                        } else {
                            ((h - child.bottom) / h).coerceIn(0f, 1f)
                        }
                        // Progressive wave: items closer to the edge stretch & shift more
                        val waveWeight = 1.15f - distRatio * 0.62f
                        val nextY = (child.translationY + baseDelta * waveWeight).coerceIn(-maxShift, maxShift)
                        child.translationY = nextY
                        val stretch = (abs(nextY) / maxShift) * 0.065f * waveWeight
                        child.scaleY = 1f + stretch
                        child.scaleX = 1f - stretch * 0.42f
                    }
                }

                override fun onRelease() {
                    super.onRelease()
                    springBack()
                }

                override fun onAbsorb(velocity: Int) {
                    super.onAbsorb(velocity)
                    if (!areAnimationsEnabled()) return
                    if (direction != DIRECTION_TOP && direction != DIRECTION_BOTTOM) return
                    val sign = if (direction == DIRECTION_BOTTOM) -1f else 1f
                    val impulse = sign * (velocity * 0.42f).coerceIn(-2100f, 2100f)
                    val count = recyclerView.childCount
                    for (i in 0 until count) {
                        val child = recyclerView.getChildAt(i)
                        val rank = if (direction == DIRECTION_TOP) i else (count - 1 - i)
                        val waveStiffness = (275f - rank * 12f).coerceAtLeast(180f)
                        child.springFor(TAG_SPRING_TY, DynamicAnimation.TRANSLATION_Y, 0f, 0.38f, waveStiffness)
                            .setStartVelocity(impulse * (1f - rank * 0.06f).coerceAtLeast(0.45f))
                            .animateToFinalPosition(0f)
                        child.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.34f, waveStiffness + 20f)
                            .setStartVelocity(sign(impulse) * 1.1f)
                            .animateToFinalPosition(1f)
                        child.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.38f, waveStiffness + 30f)
                            .animateToFinalPosition(1f)
                    }
                }

                private fun springBack() {
                    if (!areAnimationsEnabled()) return
                    val count = recyclerView.childCount
                    for (i in 0 until count) {
                        val child = recyclerView.getChildAt(i)
                        val rank = if (direction == DIRECTION_TOP) i else (count - 1 - i)
                        val waveStiffness = (300f - rank * 14f).coerceAtLeast(190f)
                        child.springFor(TAG_SPRING_TY, DynamicAnimation.TRANSLATION_Y, 0f, 0.40f, waveStiffness)
                            .animateToFinalPosition(0f)
                        child.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 1f, 0.34f, waveStiffness + 15f)
                            .animateToFinalPosition(1f)
                        child.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 1f, 0.36f, waveStiffness + 25f)
                            .animateToFinalPosition(1f)
                    }
                }

                override fun draw(canvas: Canvas?): Boolean = false
            }
        }
    }

    /** Fluid elastic depth & scale page transformer for ViewPager2. */
    fun ViewPager2.attachLiquidPageTransformer() {
        setPageTransformer { page, position ->
            if (!areAnimationsEnabled()) {
                page.alpha = 1f
                page.scaleX = 1f
                page.scaleY = 1f
                page.translationX = 0f
                return@setPageTransformer
            }
            val absPos = abs(position).coerceAtMost(1f)
            page.scaleX = 1f - absPos * 0.07f
            page.scaleY = 1f - absPos * 0.05f
            page.alpha = 1f - absPos * 0.32f
            page.translationX = -position * page.width * 0.06f
        }
    }

    /** Attaches juicy jelly tap & selection pop animations to every tab in a TabLayout. */
    fun TabLayout.attachLiquidTabPop() {
        val strip = getChildAt(0) as? ViewGroup ?: return
        for (i in 0 until strip.childCount) {
            strip.getChildAt(i).attachJellyTouch(
                squashX = 0.89f,
                squashY = 0.84f,
                popVelocityX = 3.2f,
                popVelocityY = 3.8f,
                tiltDegrees = 1.8f,
                cornerRadiusDp = 999f
            )
        }
        addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                tab.view.attachJellyTouch(
                    squashX = 0.89f,
                    squashY = 0.84f,
                    popVelocityX = 3.2f,
                    popVelocityY = 3.8f,
                    tiltDegrees = 1.8f,
                    cornerRadiusDp = 999f
                )
                tab.view.playJellyPop(0.95f)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) {
                tab.view.playJellyPop(0.85f)
            }
        })
    }
}
