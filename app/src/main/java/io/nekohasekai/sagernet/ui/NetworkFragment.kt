package io.nekohasekai.sagernet.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.databinding.LayoutNetworkBinding
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.bindLiquidLeftIcon
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playIconSpring
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidIconBadge
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillButton

class NetworkFragment : NamedFragment(R.layout.layout_network) {

    override fun name0() = app.getString(R.string.tools_network)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val binding = LayoutNetworkBinding.bind(view)
        val ctx = requireContext()
        binding.stunCard.applyLiquidGlassCard(cornerRadiusDp = 22f)
        binding.stunIcon.applyLiquidIconBadge(LiquidGlass.accentColor(ctx))
        binding.stunCard.bindLiquidLeftIcon(binding.stunIcon)
        binding.stunCard.attachJellyTouch(leftIcon = binding.stunIcon)
        binding.stunTest.applyLiquidPillButton(primary = true)

        val openStun = View.OnClickListener {
            binding.stunIcon.playIconSpring(1.05f)
            startActivity(Intent(ctx, StunActivity::class.java))
        }
        binding.stunCard.setOnClickListener(openStun)
        binding.stunTest.setOnClickListener(openStun)
    }

}
