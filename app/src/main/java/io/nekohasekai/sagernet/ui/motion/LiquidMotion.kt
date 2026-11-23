// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.ui.motion

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EdgeEffect
import androidx.core.view.children
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import io.nekohasekai.sagernet.R
import kotlin.math.abs
import kotlin.math.sign

/**
 * Spring-physics jelly motion toolkit for Nekobox-Next's Liquid Glass UI.
 * All animations use AndroidX DynamicAnimation springs and respect system animator settings.
 */
object LiquidMotion {

    private val TAG_SPRING_X = R.id.liquid_tag_spring_x
    private val TAG_SPRING_Y = R.id.liquid_tag_spring_y
    private val TAG_SPRING_TY = R.id.liquid_tag_spring_ty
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
        dampingRatio: Float,
        stiffness: Float,
    ): SpringAnimation {
        val existing = getTag(tagId) as? SpringAnimation
        if (existing != null) {
            existing.spring.dampingRatio = dampingRatio
            existing.spring.stiffness = stiffness
            return existing
        }
        return SpringAnimation(this, property, 1f).apply {
            spring = SpringForce(1f).apply {
                this.dampingRatio = dampingRatio
                this.stiffness = stiffness
            }
            setTag(tagId, this)
        }
    }

    /**
     * Attaches a non-consuming touch listener that squishes on press and pops out
     * with an elastic jelly bounce on release. Safe alongside OnClickListener and RecyclerView swipe.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun View.attachJellyTouch(
        squashX: Float = 0.94f,
        squashY: Float = 0.91f,
        popVelocityX: Float = 2.0f,
        popVelocityY: Float = 2.6f,
    ) {
        if (getTag(TAG_JELLY_ATTACHED) == true) return
        setTag(TAG_JELLY_ATTACHED, true)
        setOnTouchListener { v, event ->
            if (!areAnimationsEnabled() || !v.isEnabled) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val sx = v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.65f, 520f)
                    val sy = v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.65f, 520f)
                    sx.animateToFinalPosition(squashX)
                    sy.animateToFinalPosition(squashY)
                }

                MotionEvent.ACTION_UP -> {
                    val sx = v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.36f, 360f)
                    val sy = v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.34f, 340f)
                    sx.setStartVelocity(popVelocityX).animateToFinalPosition(1f)
                    sy.setStartVelocity(popVelocityY).animateToFinalPosition(1f)
                }

                MotionEvent.ACTION_CANCEL -> {
                    val sx = v.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.50f, 380f)
                    val sy = v.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.50f, 380f)
                    sx.animateToFinalPosition(1f)
                    sy.animateToFinalPosition(1f)
                }
            }
            false
        }
    }

    /** Plays a crisp pop-out jelly pulse (asymmetric squash-and-stretch overshoot). */
    fun View.playJellyPop(intensity: Float = 1f) {
        if (!areAnimationsEnabled()) return
        val dx = 0.08f * intensity
        val dy = 0.11f * intensity
        scaleX = (1f - dx).coerceAtLeast(0.84f)
        scaleY = (1f + dy * 0.65f).coerceAtMost(1.12f)
        val sx = springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.35f, 360f)
        val sy = springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.32f, 340f)
        sx.setStartVelocity(2.5f * intensity).animateToFinalPosition(1f)
        sy.setStartVelocity(-1.6f * intensity).animateToFinalPosition(1f)
    }

    /** Soft jelly pop-in entrance animation for newly opened page content. */
    fun View.animateLiquidPageEntrance() {
        if (!areAnimationsEnabled()) return
        alpha = 0f
        scaleX = 0.96f
        scaleY = 0.95f
        translationY = resources.displayMetrics.density * 18f
        animate().alpha(1f).setDuration(220L).start()
        springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.48f, 320f).animateToFinalPosition(1f)
        springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.45f, 300f).animateToFinalPosition(1f)
        val ty = (getTag(TAG_SPRING_TY) as? SpringAnimation)
            ?: SpringAnimation(this, DynamicAnimation.TRANSLATION_Y, 0f).also {
                it.spring = SpringForce(0f).setDampingRatio(0.58f).setStiffness(300f)
                setTag(TAG_SPRING_TY, it)
            }
        ty.animateToFinalPosition(0f)
    }

    /**
     * Adds pop-out jelly entrance animation for scrolling items AND an elastic
     * spring overscroll bounce EdgeEffectFactory to any RecyclerView.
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
                view.translationY = dir * density * 24f
                view.scaleX = 0.92f
                view.scaleY = 0.94f
                view.alpha = 0.72f
                view.animate().alpha(1f).setDuration(180L).start()
                view.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.44f, 350f)
                    .setStartVelocity(1.4f).animateToFinalPosition(1f)
                view.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.42f, 330f)
                    .setStartVelocity(1.6f).animateToFinalPosition(1f)
                val ty = (view.getTag(TAG_SPRING_TY) as? SpringAnimation)
                    ?: SpringAnimation(view, DynamicAnimation.TRANSLATION_Y, 0f).also {
                        it.spring = SpringForce(0f).setDampingRatio(0.55f).setStiffness(320f)
                        view.setTag(TAG_SPRING_TY, it)
                    }
                ty.animateToFinalPosition(0f)
            }

            override fun onChildViewDetachedFromWindow(view: View) {
                view.animate().cancel()
                (view.getTag(TAG_SPRING_X) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_Y) as? SpringAnimation)?.cancel()
                (view.getTag(TAG_SPRING_TY) as? SpringAnimation)?.cancel()
                view.translationY = 0f
                view.scaleX = 1f
                view.scaleY = 1f
                view.alpha = 1f
            }
        })

        edgeEffectFactory = JellyEdgeEffectFactory()
    }

    /** Elastic jelly overscroll & fling bounce for RecyclerViews. */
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
                    val sign = if (direction == DIRECTION_BOTTOM) -1f else 1f
                    val maxShift = recyclerView.height * 0.14f
                    val shiftDelta = sign * recyclerView.height * deltaDistance * 0.38f
                    for (child in recyclerView.children) {
                        val nextY = (child.translationY + shiftDelta).coerceIn(-maxShift, maxShift)
                        child.translationY = nextY
                        val stretch = (abs(nextY) / maxShift.coerceAtLeast(1f)) * 0.045f
                        child.scaleY = 1f + stretch
                        child.scaleX = 1f - stretch * 0.45f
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
                    val impulse = sign * (velocity * 0.35f).coerceIn(-1600f, 1600f)
                    for (child in recyclerView.children) {
                        val ty = (child.getTag(TAG_SPRING_TY) as? SpringAnimation)
                            ?: SpringAnimation(child, DynamicAnimation.TRANSLATION_Y, 0f).also {
                                it.spring = SpringForce(0f).setDampingRatio(0.42f).setStiffness(260f)
                                child.setTag(TAG_SPRING_TY, it)
                            }
                        ty.spring.dampingRatio = 0.42f
                        ty.spring.stiffness = 260f
                        ty.setStartVelocity(impulse).animateToFinalPosition(0f)
                        child.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.38f, 300f)
                            .setStartVelocity(sign(impulse) * 0.8f).animateToFinalPosition(1f)
                        child.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.42f, 300f)
                            .animateToFinalPosition(1f)
                    }
                }

                private fun springBack() {
                    if (!areAnimationsEnabled()) return
                    for (child in recyclerView.children) {
                        val ty = (child.getTag(TAG_SPRING_TY) as? SpringAnimation)
                            ?: SpringAnimation(child, DynamicAnimation.TRANSLATION_Y, 0f).also {
                                it.spring = SpringForce(0f).setDampingRatio(0.44f).setStiffness(280f)
                                child.setTag(TAG_SPRING_TY, it)
                            }
                        ty.spring.dampingRatio = 0.44f
                        ty.spring.stiffness = 280f
                        ty.animateToFinalPosition(0f)
                        child.springFor(TAG_SPRING_Y, DynamicAnimation.SCALE_Y, 0.40f, 320f)
                            .animateToFinalPosition(1f)
                        child.springFor(TAG_SPRING_X, DynamicAnimation.SCALE_X, 0.40f, 320f)
                            .animateToFinalPosition(1f)
                    }
                }

                override fun draw(canvas: android.graphics.Canvas?): Boolean = false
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
            val scale = 1f - absPos * 0.06f
            page.scaleX = scale
            page.scaleY = 1f - absPos * 0.04f
            page.alpha = 1f - absPos * 0.28f
            page.translationX = -position * page.width * 0.05f
        }
    }

    /** Attaches jelly tap & selection pop animations to every tab in a TabLayout. */
    fun TabLayout.attachLiquidTabPop() {
        val strip = getChildAt(0) as? ViewGroup ?: return
        for (i in 0 until strip.childCount) {
            strip.getChildAt(i).attachJellyTouch(squashX = 0.92f, squashY = 0.88f)
        }
        addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                tab.view.attachJellyTouch(squashX = 0.92f, squashY = 0.88f)
                tab.view.playJellyPop(0.85f)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) {
                tab.view.playJellyPop(0.75f)
            }
        })
    }
}
