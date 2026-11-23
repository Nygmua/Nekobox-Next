package io.nekohasekai.sagernet.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Outline
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.bindLiquidLeftIcon
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playIconSpring
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.motion.LiquidOrigin
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidIconBadge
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

        val iconRadius = LiquidGlass.dp(ctx, 15f)
        binding.aboutAppIcon.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, iconRadius)
            }
        }
        binding.aboutAppIcon.clipToOutline = true

        binding.titleCard.applyLiquidGlassCard(selected = false)
        binding.titleCard.bindLiquidLeftIcon(binding.aboutAppIcon)
        binding.titleCard.attachJellyTouch(
            squashX = 0.95f,
            squashY = 0.92f,
            leftIcon = binding.aboutAppIcon
        )
        binding.titleCard.setOnClickListener {
            binding.aboutAppIcon.playIconSpring(1.1f)
            val fullVersion = Libcore.versionBox()
            if (SagerNet.trySetPrimaryClip(fullVersion)) {
                snackbar(getString(R.string.about_versions_copied)).show()
            }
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

        populateCorePills(binding, accent)

        binding.license.text = buildString {
            appendLine("Nekobox-Next · GNU General Public License v3.0")
            append("GitHub: ")
            append(REPO_URL)
        }

        populateActions(binding)
    }

    override fun onDestroyView() {
        bindingRef = null
        super.onDestroyView()
    }

    private fun populateCorePills(binding: LayoutAboutBinding, accent: Int) {
        val ctx = binding.root.context
        val container = binding.aboutCorePills
        container.removeAllViews()

        val rawLines = Libcore.versionBox()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotBlank)
            .toList()

        // Display clean structured core pills (omit long raw build-tag dump line)
        val badges = rawLines.filter { !it.startsWith("with_") && !it.contains(",with_") }
        val rowGap = LiquidGlass.dpPx(ctx, 6f)
        val colGap = LiquidGlass.dpPx(ctx, 6f)

        badges.chunked(2).forEachIndexed { rowIdx, pair ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIdx > 0) topMargin = rowGap
                }
            }
            pair.forEachIndexed { colIdx, text ->
                val badge = TextView(ctx).apply {
                    this.text = text
                    textSize = 11.5f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(LiquidGlass.inkPrimary(ctx))
                    gravity = Gravity.CENTER
                    setSingleLine(true)
                    val hPad = LiquidGlass.dpPx(ctx, 10f)
                    val vPad = LiquidGlass.dpPx(ctx, 5f)
                    setPadding(hPad, vPad, hPad, vPad)
                    applyLiquidPillBadge(accent)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx > 0) marginStart = colGap
                    }
                }
                row.addView(badge)
            }
            container.addView(row)
        }
    }

    private fun populateActions(binding: LayoutAboutBinding) {
        val ctx = binding.root.context
        val container = binding.aboutActionsContainer
        container.removeAllViews()

        val rippleAttr = TypedValue()
        ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, rippleAttr, true)
        val dividerColor = ContextCompat.getColor(ctx, R.color.liquid_divider)
        val chevronTint = LiquidGlass.inkSecondary(ctx)
        var rowCount = 0

        fun addActionRow(
            @DrawableRes iconRes: Int,
            titleText: CharSequence,
            subtitleText: CharSequence? = null,
            badgeTint: Int = LiquidGlass.accentColor(ctx),
            onClick: (View) -> Unit
        ) {
            if (rowCount > 0) {
                val divider = View(ctx).apply {
                    setBackgroundColor(dividerColor)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        LiquidGlass.dpPx(ctx, 0.75f).coerceAtLeast(1)
                    ).apply {
                        marginStart = LiquidGlass.dpPx(ctx, 64f)
                        marginEnd = LiquidGlass.dpPx(ctx, 16f)
                    }
                }
                container.addView(divider)
            }
            rowCount++

            val iconView = ImageView(ctx).apply {
                setImageResource(iconRes)
                applyLiquidIconBadge(tintColor = badgeTint, sizeDp = 36f, paddingDp = 7.5f, cornerRadiusDp = 11f)
                layoutParams = LinearLayout.LayoutParams(
                    LiquidGlass.dpPx(ctx, 36f),
                    LiquidGlass.dpPx(ctx, 36f)
                ).apply {
                    marginEnd = LiquidGlass.dpPx(ctx, 14f)
                }
            }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                val hPad = LiquidGlass.dpPx(ctx, 16f)
                val vPad = LiquidGlass.dpPx(ctx, 12f)
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setBackgroundResource(rippleAttr.resourceId)
                bindLiquidLeftIcon(iconView)
                attachJellyTouch(
                    squashX = 0.96f,
                    squashY = 0.93f,
                    popVelocityX = 2.6f,
                    popVelocityY = 3.2f,
                    tiltDegrees = 1.4f,
                    cornerRadiusDp = 16f,
                    leftIcon = iconView
                )
                setOnClickListener { v ->
                    LiquidOrigin.capture(v)
                    iconView.playIconSpring(1.05f)
                    onClick(v)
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

            val chevronSize = LiquidGlass.dpPx(ctx, 18f)
            row.addView(ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(chevronSize, chevronSize).apply {
                    marginStart = LiquidGlass.dpPx(ctx, 8f)
                }
                ContextCompat.getDrawable(ctx, R.drawable.ic_liquid_chevron_right_24)?.let { d ->
                    val wrapped = DrawableCompat.wrap(d).mutate()
                    DrawableCompat.setTint(wrapped, chevronTint)
                    setImageDrawable(wrapped)
                }
                alpha = 0.65f
            })

            container.addView(row)
        }

        val accent = LiquidGlass.accentColor(ctx)
        addActionRow(
            R.drawable.ic_liquid_code_24,
            getString(R.string.about_repo_title),
            "github.com/shixiaoheia/Nekobox-Next",
            accent
        ) {
            ctx.launchCustomTab(REPO_URL)
        }

        addActionRow(
            R.drawable.ic_baseline_layers_24,
            getString(R.string.about_releases_title),
            "github.com/shixiaoheia/Nekobox-Next/releases",
            accent
        ) {
            ctx.launchCustomTab(RELEASES_URL)
        }

        addActionRow(
            R.drawable.ic_baseline_update_24,
            getString(R.string.check_update_release),
            "shixiaoheia/Nekobox-Next",
            accent
        ) { anchor ->
            checkUpdate(false, anchor)
        }

        addActionRow(
            R.drawable.ic_baseline_update_24,
            getString(R.string.check_update_preview),
            "shixiaoheia/Nekobox-Next",
            accent
        ) { anchor ->
            checkUpdate(true, anchor)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(app.packageName)) {
                addActionRow(
                    R.drawable.ic_baseline_running_with_errors_24,
                    getString(R.string.ignore_battery_optimizations),
                    getString(R.string.ignore_battery_optimizations_sum),
                    accent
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
                    "v" + pkg.versionName,
                    accent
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
                    val arr = JSONArray(body)
                    if (arr.length() == 0) {
                        runOnMainDispatcher {
                            Toast.makeText(app, R.string.check_update_no, Toast.LENGTH_SHORT).show()
                        }
                        return@runOnIoDispatcher
                    }
                    arr.getJSONObject(0)
                } else {
                    JSONObject(body)
                }
                val releaseTag = release.optString("tag_name")
                val releaseName = release.optString("name").ifBlank { releaseTag }
                val releaseUrl = release.optString("html_url")
                if (releaseUrl.isBlank()) {
                    runOnMainDispatcher {
                        Toast.makeText(app, R.string.check_update_no, Toast.LENGTH_SHORT).show()
                    }
                    return@runOnIoDispatcher
                }
                var haveUpdate = releaseName.isNotBlank()
                haveUpdate = when {
                    checkPreview -> {
                        val currentRef = BuildConfig.PRE_VERSION_NAME.ifBlank { BuildConfig.VERSION_NAME }
                        haveUpdate && releaseName != currentRef && releaseTag != currentRef
                    }
                    isPreview -> haveUpdate && releaseName != BuildConfig.VERSION_NAME
                    else -> haveUpdate && !releaseName.contains(BuildConfig.VERSION_NAME)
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
                val msg = e.readableMessage
                runOnMainDispatcher {
                    val context = context
                    if (!checkPreview && (msg.contains("404") || msg.contains("Not Found", ignoreCase = true)) && context != null) {
                        MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.about_no_stable_release_title)
                            .setMessage(R.string.about_no_stable_release_message)
                            .setPositiveButton(R.string.about_check_preview_action) { _, _ ->
                                checkUpdate(true, anchor)
                            }
                            .setNegativeButton(android.R.string.cancel, null)
                            .showLiquid(anchor)
                    } else {
                        Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}
