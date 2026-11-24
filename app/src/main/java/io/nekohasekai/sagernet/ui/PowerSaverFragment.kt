package io.nekohasekai.sagernet.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.TunImplementation
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutPowerSaverBinding
import io.nekohasekai.sagernet.ktx.needReload
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.polishLiquidInteractiveTree

internal data class PowerSaverSnapshot(
    val kernelTunEnabled: Boolean,
    val smartFindProcess: Boolean,
    val pauseTrafficScreenOff: Boolean,
    val dozeCoreSleep: Boolean,
) {
    val activeCount: Int
        get() = listOf(
            kernelTunEnabled,
            smartFindProcess,
            pauseTrafficScreenOff,
            dozeCoreSleep,
        ).count { it }

    val totalCount: Int get() = 4
    val isAnyEnabled: Boolean get() = activeCount > 0
    val isAllEnabled: Boolean get() = activeCount == totalCount

    companion object {
        fun isKernelTun(implementation: Int): Boolean =
            implementation != TunImplementation.GVISOR

        fun tunForToggle(enabled: Boolean, currentImplementation: Int): Int =
            if (enabled) {
                if (currentImplementation == TunImplementation.SYSTEM) TunImplementation.SYSTEM
                else TunImplementation.MIXED
            } else {
                TunImplementation.GVISOR
            }
    }
}

class PowerSaverFragment : ToolbarFragment(R.layout.layout_power_saver) {

    private var _binding: LayoutPowerSaverBinding? = null
    private val binding get() = _binding!!
    private var updatingUi = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        toolbar.setTitle(R.string.menu_power_saver)
        val b = LayoutPowerSaverBinding.bind(view)
        _binding = b

        val baseBottomPad = b.powerScroll.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(b.powerScroll) { scroll, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            scroll.updatePadding(bottom = baseBottomPad + nav.bottom)
            insets
        }

        styleStaticSurfaces(b)
        bindControls(b)
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            refreshUi()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun styleStaticSurfaces(b: LayoutPowerSaverBinding) {
        val ctx = requireContext()
        val classic = LiquidGlass.isClassic()
        val dark = LiquidGlass.isDark(ctx)
        val accent = LiquidGlass.accentColor(ctx)
        val emerald = if (dark) Color.parseColor("#34D399") else Color.parseColor("#059669")

        b.powerControlsCard.applyLiquidGlassCard(cornerRadiusDp = 24f)
        b.powerBuiltinCard.applyLiquidGlassCard(cornerRadiusDp = 24f)

        val dividerColor = if (dark) ColorUtils.setAlphaComponent(Color.WHITE, 22)
        else ColorUtils.setAlphaComponent(Color.BLACK, 18)
        b.powerDivider1.setBackgroundColor(dividerColor)
        b.powerDivider2.setBackgroundColor(dividerColor)
        b.powerDivider3.setBackgroundColor(dividerColor)

        b.powerBuiltinBadge.apply {
            setTextColor(emerald)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = LiquidGlass.dp(ctx, 999f)
                setColor(ColorUtils.setAlphaComponent(emerald, if (dark) 38 else 24))
                setStroke(
                    LiquidGlass.dpPx(ctx, 0.8f).coerceAtLeast(1),
                    ColorUtils.setAlphaComponent(emerald, if (dark) 95 else 65)
                )
            }
        }

        val checkTint = ColorStateList.valueOf(if (classic) accent else emerald)
        b.powerCheck1.imageTintList = checkTint
        b.powerCheck2.imageTintList = checkTint
        b.powerCheck3.imageTintList = checkTint
        b.powerCheck4.imageTintList = checkTint

        b.root.polishLiquidInteractiveTree()
        if (!classic) {
            listOf(
                b.rowMixedTun,
                b.rowSmartFindProcess,
                b.rowPauseTraffic,
                b.rowDozeSleep,
            ).forEach { row ->
                row.attachJellyTouch(squashX = 0.985f, squashY = 0.975f, cornerRadiusDp = 16f)
            }
        }
    }

    private fun bindControls(b: LayoutPowerSaverBinding) {
        b.powerHeroRow.setOnClickListener {
            b.powerMasterSwitch.toggle()
        }
        b.rowMixedTun.setOnClickListener {
            b.switchMixedTun.toggle()
        }
        b.rowSmartFindProcess.setOnClickListener {
            b.switchSmartFindProcess.toggle()
        }
        b.rowPauseTraffic.setOnClickListener {
            b.switchPauseTraffic.toggle()
        }
        b.rowDozeSleep.setOnClickListener {
            b.switchDozeSleep.toggle()
        }

        b.powerMasterSwitch.setOnCheckedChangeListener { button, isChecked ->
            if (updatingUi) return@setOnCheckedChangeListener
            button.playJellyPop(0.9f)
            val prevTun = DataStore.tunImplementation
            val prevSmart = DataStore.powerSmartFindProcess
            val nextTun = PowerSaverSnapshot.tunForToggle(isChecked, prevTun)

            DataStore.tunImplementation = nextTun
            DataStore.powerSmartFindProcess = isChecked
            DataStore.powerPauseTrafficScreenOff = isChecked
            DataStore.powerDozeCoreSleep = isChecked

            refreshUi()
            if (prevTun != nextTun || prevSmart != isChecked) {
                needReload()
            }
        }

        b.switchMixedTun.setOnCheckedChangeListener { button, isChecked ->
            if (updatingUi) return@setOnCheckedChangeListener
            button.playJellyPop(0.9f)
            val prev = DataStore.tunImplementation
            val next = PowerSaverSnapshot.tunForToggle(isChecked, prev)
            DataStore.tunImplementation = next
            refreshUi()
            if (prev != next) {
                needReload()
            }
        }

        b.switchSmartFindProcess.setOnCheckedChangeListener { button, isChecked ->
            if (updatingUi) return@setOnCheckedChangeListener
            button.playJellyPop(0.9f)
            val prev = DataStore.powerSmartFindProcess
            DataStore.powerSmartFindProcess = isChecked
            refreshUi()
            if (prev != isChecked) {
                needReload()
            }
        }

        b.switchPauseTraffic.setOnCheckedChangeListener { button, isChecked ->
            if (updatingUi) return@setOnCheckedChangeListener
            button.playJellyPop(0.9f)
            DataStore.powerPauseTrafficScreenOff = isChecked
            refreshUi()
        }

        b.switchDozeSleep.setOnCheckedChangeListener { button, isChecked ->
            if (updatingUi) return@setOnCheckedChangeListener
            button.playJellyPop(0.9f)
            DataStore.powerDozeCoreSleep = isChecked
            refreshUi()
        }
    }

    private fun readSnapshot(): PowerSaverSnapshot = PowerSaverSnapshot(
        kernelTunEnabled = PowerSaverSnapshot.isKernelTun(DataStore.tunImplementation),
        smartFindProcess = DataStore.powerSmartFindProcess,
        pauseTrafficScreenOff = DataStore.powerPauseTrafficScreenOff,
        dozeCoreSleep = DataStore.powerDozeCoreSleep,
    )

    private fun refreshUi() {
        val b = _binding ?: return
        val ctx = context ?: return
        val snap = readSnapshot()
        val dark = LiquidGlass.isDark(ctx)
        val accent = LiquidGlass.accentColor(ctx)
        val emerald = if (dark) Color.parseColor("#34D399") else Color.parseColor("#059669")
        val amber = if (dark) Color.parseColor("#FBBF24") else Color.parseColor("#D97706")
        val muted = if (dark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")

        updatingUi = true
        try {
            b.powerMasterSwitch.isChecked = snap.isAnyEnabled
            b.switchMixedTun.isChecked = snap.kernelTunEnabled
            b.switchSmartFindProcess.isChecked = snap.smartFindProcess
            b.switchPauseTraffic.isChecked = snap.pauseTrafficScreenOff
            b.switchDozeSleep.isChecked = snap.dozeCoreSleep
        } finally {
            updatingUi = false
        }

        val statusColor = when {
            snap.isAllEnabled -> emerald
            snap.isAnyEnabled -> amber
            else -> muted
        }

        b.powerHeroCard.applyLiquidGlassCard(
            selected = snap.isAnyEnabled,
            cornerRadiusDp = 24f,
        )

        val badgeTint = if (snap.isAnyEnabled) statusColor else muted
        b.powerHeroIconBox.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = LiquidGlass.dp(ctx, 15f)
            setColor(ColorUtils.setAlphaComponent(badgeTint, if (dark) 44 else 28))
            setStroke(
                LiquidGlass.dpPx(ctx, 1f).coerceAtLeast(1),
                ColorUtils.setAlphaComponent(badgeTint, if (dark) 110 else 72)
            )
        }
        b.powerHeroIcon.imageTintList = ColorStateList.valueOf(
            if (snap.isAllEnabled) emerald else if (snap.isAnyEnabled) accent else muted
        )

        b.powerStatusPill.apply {
            text = when {
                snap.isAllEnabled -> getString(R.string.power_status_all_on, snap.activeCount, snap.totalCount)
                snap.isAnyEnabled -> getString(R.string.power_status_partial, snap.activeCount, snap.totalCount)
                else -> getString(R.string.power_status_all_off)
            }
            setTextColor(statusColor)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = LiquidGlass.dp(ctx, 999f)
                setColor(ColorUtils.setAlphaComponent(statusColor, if (dark) 38 else 24))
                setStroke(
                    LiquidGlass.dpPx(ctx, 0.8f).coerceAtLeast(1),
                    ColorUtils.setAlphaComponent(statusColor, if (dark) 95 else 65)
                )
            }
        }
    }
}
