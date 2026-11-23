package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.AppBarLayout
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.motion.LiquidOrigin
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidHeader
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidToolbarPolish

open class ToolbarFragment : Fragment {

    constructor() : super()
    constructor(contentLayoutId: Int) : super(contentLayoutId)

    lateinit var toolbar: Toolbar

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        toolbar = view.findViewById(R.id.toolbar)
        toolbar.setNavigationIcon(R.drawable.ic_navigation_menu)
        toolbar.setNavigationOnClickListener { navView ->
            LiquidOrigin.capture(navView)
            navView.playJellyPop(0.9f)
            (activity as MainActivity).binding.drawerLayout.openDrawer(GravityCompat.START)
        }
        view.findViewById<AppBarLayout>(R.id.appbar)?.applyLiquidHeader()
        toolbar.applyLiquidToolbarPolish()
    }

    open fun onKeyDown(ketCode: Int, event: KeyEvent) = false
    open fun onBackPressed(): Boolean = false
}
