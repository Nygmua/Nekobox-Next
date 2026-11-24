package io.nekohasekai.sagernet.ui

import android.content.Intent
import android.os.SystemClock
import android.text.format.Formatter
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.utils.AppReleaseInfo
import io.nekohasekai.sagernet.utils.AppUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Fragment-scoped in-app APK update presenter supporting both Liquid Glass 3.0
 * and Classic UI dialogs, with live download progress, SHA-256 verification,
 * and automatic installer resume after granting unknown-sources permission.
 */
class AppUpdateController(private val fragment: Fragment) {

    private var pendingApkFile: File? = null
    private var downloadJob: Job? = null

    private val requestUnknownSources: ActivityResultLauncher<Intent> =
        fragment.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val context = fragment.context ?: return@registerForActivityResult
            val apk = pendingApkFile ?: return@registerForActivityResult
            if (!apk.exists()) {
                pendingApkFile = null
                return@registerForActivityResult
            }
            if (AppUpdater.canRequestPackageInstalls(context)) {
                pendingApkFile = null
                launchInstaller(apk)
            } else {
                Toast.makeText(
                    context,
                    R.string.update_install_permission_denied,
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    fun presentUpdate(info: AppReleaseInfo, anchor: View? = null) {
        val context = fragment.context ?: return
        val sizeText = if (info.apkSize > 0L) {
            Formatter.formatFileSize(context, info.apkSize)
        } else {
            ""
        }
        val message = buildString {
            append(
                context.getString(
                    R.string.update_dialog_message,
                    SagerNet.appVersionNameForDisplay,
                    info.displayName
                )
            )
            if (!info.apkName.isNullOrBlank()) {
                append("\n\n")
                append(info.apkName)
                if (sizeText.isNotEmpty()) {
                    append(" (").append(sizeText).append(")")
                }
            }
            if (info.releaseNotes.isNotBlank()) {
                append("\n\n")
                append(info.releaseNotes)
            }
            if (info.apkUrl != null && !info.canInstallInApp) {
                append("\n\n")
                append(context.getString(R.string.update_checksum_unavailable))
            }
        }

        val builder = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.update_dialog_title)
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)

        if (info.canInstallInApp) {
            builder.setPositiveButton(R.string.update_download_and_install) { _, _ ->
                startInAppDownload(info, anchor)
            }
            builder.setNeutralButton(R.string.update_open_in_browser) { _, _ ->
                openInBrowser(info.htmlUrl)
            }
        } else {
            builder.setPositiveButton(R.string.update_open_in_browser) { _, _ ->
                openInBrowser(info.htmlUrl)
            }
        }
        builder.showLiquid(anchor)
    }

    fun startInAppDownload(info: AppReleaseInfo, anchor: View? = null) {
        val context = fragment.context ?: return
        if (!info.canInstallInApp) {
            openInBrowser(info.htmlUrl)
            return
        }

        downloadJob?.cancel()

        val hPad = LiquidGlass.dpPx(context, 24f)
        val vPad = LiquidGlass.dpPx(context, 14f)
        val gap = LiquidGlass.dpPx(context, 10f)

        val fileText = TextView(context).apply {
            text = info.apkName ?: info.displayName
            textSize = 13f
            setTextColor(LiquidGlass.inkSecondary(context))
        }
        val progressBar = ProgressBar(
            context,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
            isIndeterminate = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = gap
            }
        }
        val statusText = TextView(context).apply {
            text = context.getString(R.string.update_downloading_connecting)
            textSize = 13f
            setTextColor(LiquidGlass.inkPrimary(context))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = gap
            }
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(hPad, vPad, hPad, vPad / 2)
            addView(fileText)
            addView(progressBar)
            addView(statusText)
        }

        var progressDialog: AlertDialog? = null
        progressDialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.update_downloading_title)
            .setView(container)
            .setCancelable(false)
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                downloadJob?.cancel()
            }
            .showLiquid(anchor)

        var lastUiUpdateMs = 0L
        downloadJob = fragment.viewLifecycleOwner.lifecycleScope.launch {
            try {
                val apkFile = withContext(Dispatchers.IO) {
                    AppUpdater.downloadAndVerifyApk(
                        context = context.applicationContext,
                        info = info,
                        onProgress = { downloaded, total ->
                            val now = SystemClock.elapsedRealtime()
                            if (downloaded > 0 && downloaded < total && now - lastUiUpdateMs < 65L) {
                                return@downloadAndVerifyApk
                            }
                            lastUiUpdateMs = now
                            fragment.activity?.runOnUiThread {
                                if (!fragment.isAdded) return@runOnUiThread
                                if (total > 0L) {
                                    val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                                    progressBar.isIndeterminate = false
                                    progressBar.progress = percent
                                    statusText.text = context.getString(
                                        R.string.update_downloading_progress,
                                        Formatter.formatFileSize(context, downloaded),
                                        Formatter.formatFileSize(context, total),
                                        percent
                                    )
                                } else {
                                    progressBar.isIndeterminate = true
                                    statusText.text = Formatter.formatFileSize(context, downloaded)
                                }
                            }
                        },
                        onVerifying = {
                            fragment.activity?.runOnUiThread {
                                if (!fragment.isAdded) return@runOnUiThread
                                progressBar.isIndeterminate = true
                                statusText.text = context.getString(R.string.update_verifying_package)
                            }
                        }
                    )
                }

                runCatching { progressDialog?.dismiss() }
                if (!fragment.isAdded) return@launch
                installOrRequestPermission(apkFile, anchor)
            } catch (_: CancellationException) {
                runCatching { progressDialog?.dismiss() }
            } catch (e: Exception) {
                Logs.w(e)
                runCatching { progressDialog?.dismiss() }
                val ctx = fragment.context ?: return@launch
                MaterialAlertDialogBuilder(ctx)
                    .setTitle(R.string.update_download_failed_title)
                    .setMessage(e.readableMessage)
                    .setPositiveButton(R.string.update_retry) { _, _ ->
                        startInAppDownload(info, anchor)
                    }
                    .setNeutralButton(R.string.update_open_in_browser) { _, _ ->
                        openInBrowser(info.htmlUrl)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .showLiquid(anchor)
            } finally {
                downloadJob = null
            }
        }
    }

    private fun installOrRequestPermission(apkFile: File, anchor: View?) {
        val context = fragment.context ?: return
        if (AppUpdater.canRequestPackageInstalls(context)) {
            launchInstaller(apkFile)
            return
        }
        pendingApkFile = apkFile
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.update_install_permission_title)
            .setMessage(R.string.update_install_permission_message)
            .setPositiveButton(R.string.update_go_to_settings) { _, _ ->
                runCatching {
                    requestUnknownSources.launch(AppUpdater.buildUnknownSourcesIntent(context))
                }.onFailure {
                    Logs.w(it)
                    Toast.makeText(
                        context,
                        R.string.update_install_launch_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                pendingApkFile = null
            }
            .showLiquid(anchor)
    }

    private fun launchInstaller(apkFile: File) {
        val context = fragment.context ?: return
        runCatching {
            val intent = AppUpdater.buildInstallIntent(context, apkFile)
            context.startActivity(intent)
        }.onFailure {
            Logs.w(it)
            Toast.makeText(
                context,
                R.string.update_install_launch_failed,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openInBrowser(url: String) {
        val context = fragment.context ?: return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }.onFailure {
            Logs.w(it)
            Toast.makeText(context, R.string.core_updates_open_failed, Toast.LENGTH_SHORT).show()
        }
    }
}
