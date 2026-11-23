package io.nekohasekai.sagernet.ui

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.tabs.TabLayoutMediator
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.databinding.LayoutToolsBinding
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidPageTransformer
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidTabPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidTabBar

class ToolsFragment : ToolbarFragment(R.layout.layout_tools) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        toolbar.setTitle(R.string.menu_tools)

        val tools = mutableListOf<NamedFragment>()
        tools.add(NetworkFragment())
        tools.add(BackupFragment())

        val binding = LayoutToolsBinding.bind(view)
        binding.toolsPager.adapter = ToolsAdapter(tools)
        binding.toolsPager.attachLiquidPageTransformer()

        TabLayoutMediator(binding.toolsTab, binding.toolsPager) { tab, position ->
            tab.text = tools[position].name()
            tab.view.attachJellyTouch(
                squashX = 0.89f,
                squashY = 0.84f,
                popVelocityX = 3.2f,
                popVelocityY = 3.8f,
                tiltDegrees = 1.8f,
                cornerRadiusDp = 999f
            )
            tab.view.setOnLongClickListener { // clear toast
                true
            }
        }.attach()
        binding.toolsTab.applyLiquidTabBar()
        binding.toolsTab.attachLiquidTabPop()
    }

    inner class ToolsAdapter(val tools: List<Fragment>) : FragmentStateAdapter(this) {

        override fun getItemCount() = tools.size

        override fun createFragment(position: Int) = tools[position]
    }

}