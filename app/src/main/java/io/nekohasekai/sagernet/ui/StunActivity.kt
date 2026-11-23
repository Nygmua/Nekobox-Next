package io.nekohasekai.sagernet.ui

import android.os.Bundle
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.databinding.LayoutStunBinding
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillButton
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import libcore.Libcore

class StunActivity : ThemedActivity() {

    private lateinit var binding: LayoutStunBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = LayoutStunBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.apply {
            setTitle(R.string.stun_test)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.baseline_arrow_back_24)
        }
        binding.stunServerCard.applyLiquidGlassCard(cornerRadiusDp = 22f)
        binding.stunResultCard.applyLiquidGlassCard(cornerRadiusDp = 22f)
        binding.natStunServer.background = LiquidGlass.createLiquidInputDrawable(this, cornerRadiusDp = 14f)
        binding.stunTest.applyLiquidPillButton(primary = true)
        binding.stunTest.setOnClickListener {
            it.playJellyPop(0.85f)
            doTest()
        }
    }

    fun doTest() {
        binding.waitLayout.isVisible = true
        runOnDefaultDispatcher {
            val result = try {
                val _result = Libcore.stunTest(binding.natStunServer.text.toString())
                if (_result!!.success) {
                    _result.text
                } else {
                    throw Exception(_result.text)
                }
            } catch (e: Exception) {
                onMainDispatcher {
                    binding.waitLayout.isVisible = false
                    runCatching {
                        MaterialAlertDialogBuilder(this@StunActivity)
                            .setTitle(R.string.error_title)
                            .setMessage(e.readableMessage)
                            .setPositiveButton(android.R.string.ok) { _, _ ->
                                finish()
                            }
                            .setOnCancelListener {
                                finish()
                            }
                            .showLiquid()
                    }
                }
                return@runOnDefaultDispatcher
            }
            onMainDispatcher {
                binding.waitLayout.isVisible = false
                binding.natResult.text = result
            }
        }
    }

}
