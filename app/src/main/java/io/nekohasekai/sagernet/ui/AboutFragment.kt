package io.nekohasekai.sagernet.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.component1
import androidx.activity.result.component2
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.BuildConfig
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutAboutBinding
import io.nekohasekai.sagernet.ktx.*
import io.nekohasekai.sagernet.plugin.PluginManager.loadString
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.motion.LiquidOrigin
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillBadge
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.utils.PackageCache
import io.nekohasekai.sagernet.widget.ListListener
import libcore.Libcore
import moe.matsuri.nb4a.plugin.Plugins
import moe.matsuri.nb4a.utils.Util
import org.json.JSONArray
import org.json.JSONObject

class AboutFragment : ToolbarFragment(R.layout.layout_about) {

    companion object {
        private const val REPO_URL = "https://github.com/shixiaoheia/Nekobox-Next"
        private const val SOURCE_URL = "https://github.com/shixiaoheia/Nekobox-Next/tree/main"
        private const val RELEASES_URL = "https://github.com/shixiaoheia/Nekobox-Next/releases"
        private const val API_RELEASES = "https://api.github.com/repos/shixiaoheia/Nekobox-Next/releases"
        private const val API_LATEST = "https://api.github.com/repos/shixiaoheia/Nekobox-Next/releases/latest"
    }

    private var bindingRef: LayoutAboutBinding? = null

    private val requestIgnoreBatteryOptimizations = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { (resultCode, _) ->
        if (resultCode == Activity.RESULT_OK) {
            bindingRef?.let { populateActions(it) }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val binding = LayoutAboutBinding.bind(view)
        bindingRef = binding

        ViewCompat.setOnApplyWindowInsetsListener(view, ListListener)
        toolbar.setTitle(R.string.menu_about)

        val ctx = view.context
        val accent = LiquidGlass.accentColor(ctx)

        binding.titleCard.applyLiquidGlassCard(selected = false)
        binding.titleCard.attachJellyTouch(squashX = 0.94f, squashY = 0.91f)
        binding.titleCard.setOnClickListener {
            it.playJellyPop(0.85f)
            ctx.launchCustomTab(REPO_URL)
        }

        binding.actionsCard.applyLiquidGlassCard(selected = false)
        binding.licenseCard.applyLiquidGlassCard(selected = false)
        binding.licenseCard.attachJellyTouch(squashX = 0.95f, squashY = 0.92f)
        binding.licenseCard.setOnClickListener {
            it.playJellyPop(0.8f)
            ctx.launchCustomTab(SOURCE_URL)
        }

        binding.aboutVersionPill.text = SagerNet.appVersionNameForDisplay
        binding.aboutVersionPill.setTextColor(accent)
        binding.aboutVersionPill.applyLiquidPillBadge(accent)
        binding.aboutCoreVersions.text = Libcore.versionBox()
        binding.license.text = buildString {
            appendLine("NekoBox-Next · GNU General Public License v3.0")
            appendLine()
            appendLine("Repository & Source Code:")
            append(REPO_URL)
        }

        populateActions(binding)
    }

    override fun onDestroyView() {
        bindingRef = null
        super.onDestroyView()
    }

    private fun populateActions(binding: LayoutAboutBinding) {
        val ctx = binding.root.context
        val container = binding.aboutActionsContainer
        container.removeAllViews()

        fun addActionRow(
            @DrawableRes iconRes: Int,
            titleText: CharSequence,
            subtitleText: CharSequence? = null,
            onClick: (View) -> Unit
        ) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                val hPad = LiquidGlass.dpPx(ctx, 14f)
                val vPad = LiquidGlass.dpPx(ctx, 13f)
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    val m = LiquidGlass.dpPx(ctx, 2f)
                    setMargins(m, m, m, m)
                }
                background = ContextCompat.getDrawable(ctx, R.drawable.bg_liquid_squircle_btn)
                attachJellyTouch(
                    squashX = 0.93f,
                    squashY = 0.89f,
                    popVelocityX = 3.2f,
                    popVelocityY = 3.8f,
                    cornerRadiusDp = 16f
                )
                setOnClickListener { v ->
                    LiquidOrigin.capture(v)
                    v.playJellyPop(0.85f)
                    onClick(v)
                }
            }

            val accent = LiquidGlass.accentColor(ctx)
            val iconSize = LiquidGlass.dpPx(ctx, 22f)
            val iconView = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    marginEnd = LiquidGlass.dpPx(ctx, 14f)
                }
                ContextCompat.getDrawable(ctx, iconRes)?.let { d ->
                    val wrapped = DrawableCompat.wrap(d).mutate()
                    DrawableCompat.setTint(wrapped, accent)
                    setImageDrawable(wrapped)
                }
            }
            row.addView(iconView)

            val textBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textBox.addView(TextView(ctx).apply {
                text = titleText
                textSize = 14.5f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(LiquidGlass.inkPrimary(ctx))
            })
            if (!subtitleText.isNullOrBlank()) {
                textBox.addView(TextView(ctx).apply {
                    text = subtitleText
                    textSize = 12f
                    setTextColor(LiquidGlass.inkSecondary(ctx))
                })
            }
            row.addView(textBox)
            container.addView(row)
        }

        addActionRow(
            R.drawable.ic_baseline_sanitizer_24,
            getString(R.string.github),
            "github.com/shixiaoheia/Nekobox-Next"
        ) {
            ctx.launchCustomTab(REPO_URL)
        }

        addActionRow(
            R.drawable.ic_action_description,
            "Source Code",
            "github.com/shixiaoheia/Nekobox-Next/tree/main"
        ) {
            ctx.launchCustomTab(SOURCE_URL)
        }

        addActionRow(
            R.drawable.ic_baseline_layers_24,
            "Releases",
            "github.com/shixiaoheia/Nekobox-Next/releases"
        ) {
            ctx.launchCustomTab(RELEASES_URL)
        }

        addActionRow(
            R.drawable.ic_baseline_update_24,
            getString(R.string.check_update_release),
            "shixiaoheia/Nekobox-Next"
        ) { anchor ->
            checkUpdate(false, anchor)
        }

        addActionRow(
            R.drawable.ic_baseline_update_24,
            getString(R.string.check_update_preview),
            "shixiaoheia/Nekobox-Next"
        ) { anchor ->
            checkUpdate(true, anchor)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(app.packageName)) {
                addActionRow(
                    R.drawable.ic_baseline_running_with_errors_24,
                    getString(R.string.ignore_battery_optimizations),
                    getString(R.string.ignore_battery_optimizations_sum)
                ) {
                    requestIgnoreBatteryOptimizations.launch(
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            "package:${app.packageName}".toUri()
                        )
                    )
                }
            }
        }

        PackageCache.awaitLoadSync()
        for ((_, pkg) in PackageCache.installedPluginPackages) {
            try {
                val pluginId = pkg.providers?.get(0)?.loadString(Plugins.METADATA_KEY_ID)
                if (pluginId.isNullOrBlank()) continue
                addActionRow(
                    R.drawable.ic_baseline_nfc_24,
                    getString(R.string.version_x, pluginId) + " (${Plugins.displayExeProvider(pkg.packageName)})",
                    "v" + pkg.versionName
                ) {
                    startActivity(Intent().apply {
                        action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        data = Uri.fromParts("package", pkg.packageName, null)
                    })
                }
            } catch (e: Exception) {
                Logs.w(e)
            }
        }
    }

    private fun checkUpdate(checkPreview: Boolean, anchor: View) {
        runOnIoDispatcher {
            try {
                val client = Libcore.newHttpClient().apply {
                    modernTLS()
                    trySocks5(DataStore.mixedPort)
                }
                val response = client.newRequest().apply {
                    setURL(if (checkPreview) API_RELEASES else API_LATEST)
                }.execute()
                val body = Util.getStringBox(response.contentString).trim()
                val release = if (body.startsWith("[")) {
                    JSONArray(body).getJSONObject(0)
                } else {
                    JSONObject(body)
                }
                val releaseName = release.optString("name").ifBlank { release.optString("tag_name") }
                val releaseUrl = release.getString("html_url")
                var haveUpdate = releaseName.isNotBlank()
                haveUpdate = if (isPreview) {
                    if (checkPreview) {
                        haveUpdate && releaseName != BuildConfig.PRE_VERSION_NAME
                    } else {
                        haveUpdate && releaseName != BuildConfig.VERSION_NAME
                    }
                } else {
                    haveUpdate && !releaseName.contains(BuildConfig.VERSION_NAME)
                }
                runOnMainDispatcher {
                    val context = context ?: return@runOnMainDispatcher
                    if (haveUpdate) {
                        MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.update_dialog_title)
                            .setMessage(
                                context.getString(
                                    R.string.update_dialog_message,
                                    SagerNet.appVersionNameForDisplay,
                                    releaseName
                                )
                            )
                            .setPositiveButton(R.string.yes) { _, _ ->
                                context.startActivity(Intent(Intent.ACTION_VIEW, releaseUrl.toUri()))
                            }
                            .setNegativeButton(R.string.no, null)
                            .showLiquid(anchor)
                    } else {
                        Toast.makeText(app, R.string.check_update_no, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Logs.w(e)
                runOnMainDispatcher {
                    Toast.makeText(app, e.readableMessage, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
