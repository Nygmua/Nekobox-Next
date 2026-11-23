package io.nekohasekai.sagernet.ui

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ui.motion.LiquidMotion
import io.nekohasekai.sagernet.ui.motion.LiquidOrigin
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidDialogWindow
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidHeader
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidSnackbar
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidToolbarPolish
import io.nekohasekai.sagernet.utils.Theme

abstract class ThemedActivity : AppCompatActivity {
    constructor() : super()
    constructor(contentLayoutId: Int) : super(contentLayoutId)

    var themeResId = 0
    var uiMode = 0
    open val isDialog = false

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        LiquidOrigin.recordTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (!isDialog) {
            Theme.apply(this)
        } else {
            Theme.applyDialog(this)
        }
        Theme.applyNightTheme()

        super.onCreate(savedInstanceState)

        uiMode = resources.configuration.uiMode

        if (!isDialog) {
            applySeamlessEdgeToEdge()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && LiquidGlass.isDialogBlurEnabled()) {
            runCatching {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 40 }
                window.setBackgroundBlurRadius(30)
            }
        }

        if (LiquidMotion.areAnimationsEnabled() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_OPEN,
                R.anim.liquid_activity_enter,
                R.anim.liquid_activity_exit
            )
            overrideActivityTransition(
                Activity.OVERRIDE_TRANSITION_CLOSE,
                R.anim.liquid_activity_close_enter,
                R.anim.liquid_activity_close_exit
            )
        }

        supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentStarted(fm: FragmentManager, f: Fragment) {
                    if (f is DialogFragment) {
                        f.dialog?.applyLiquidDialogWindow()
                    }
                }
            },
            true
        )
    }

    @Suppress("DEPRECATION")
    private fun applySeamlessEdgeToEdge() {
        val classic = LiquidGlass.isClassic()
        val dark = LiquidGlass.isDark(this) || themeResId == R.style.Theme_SagerNet_Black
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (classic) {
            val primary = runCatching {
                val tv = android.util.TypedValue()
                theme.resolveAttribute(R.attr.colorPrimary, tv, true)
                if (tv.type in android.util.TypedValue.TYPE_FIRST_COLOR_INT..android.util.TypedValue.TYPE_LAST_COLOR_INT) tv.data
                else androidx.core.content.ContextCompat.getColor(this, tv.resourceId)
            }.getOrDefault(Color.BLACK)
            val primaryDark = runCatching {
                val tv = android.util.TypedValue()
                theme.resolveAttribute(R.attr.colorPrimaryDark, tv, true)
                if (tv.type in android.util.TypedValue.TYPE_FIRST_COLOR_INT..android.util.TypedValue.TYPE_LAST_COLOR_INT) tv.data
                else androidx.core.content.ContextCompat.getColor(this, tv.resourceId)
            }.getOrDefault(primary)
            window.statusBarColor = if (Build.VERSION.SDK_INT >= 35) Color.TRANSPARENT else primaryDark
            window.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = LiquidGlass.isColorLight(if (Build.VERSION.SDK_INT >= 35) primary else primaryDark)
                isAppearanceLightNavigationBars = !dark
            }
        } else {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        window.setBackgroundDrawable(LiquidGlass.createAmbientCanvas(this))
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        findViewById<AppBarLayout>(R.id.appbar)?.applyLiquidHeader()
        findViewById<Toolbar>(R.id.toolbar)?.applyLiquidToolbarPolish()
    }

    @Suppress("DEPRECATION")
    override fun startActivity(intent: Intent?, options: Bundle?) {
        super.startActivity(intent, options)
        if (LiquidMotion.areAnimationsEnabled() && options == null && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overridePendingTransition(R.anim.liquid_activity_enter, R.anim.liquid_activity_exit)
        }
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        if (LiquidMotion.areAnimationsEnabled() && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overridePendingTransition(R.anim.liquid_activity_close_enter, R.anim.liquid_activity_close_exit)
        }
    }

    override fun setTheme(resId: Int) {
        super.setTheme(resId)
        themeResId = resId
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.uiMode != uiMode) {
            uiMode = newConfig.uiMode
            ActivityCompat.recreate(this)
        }
    }

    fun snackbar(@StringRes resId: Int): Snackbar = snackbar("").setText(resId)
    fun snackbar(text: CharSequence): Snackbar = snackbarInternal(text).apply {
        applyLiquidSnackbar()
        view.findViewById<TextView>(com.google.android.material.R.id.snackbar_text).apply {
            maxLines = 10
        }
    }

    internal open fun snackbarInternal(text: CharSequence): Snackbar = throw NotImplementedError()

}
