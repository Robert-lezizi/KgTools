package com.mchx.kgtools.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mchx.kgtools.BuildConfig
import com.mchx.kgtools.R
import com.mchx.kgtools.databinding.DialogUpdateBinding
import io.github.releasekite.ReleaseKite
import io.github.releasekite.core.UpdateFailure
import io.github.releasekite.core.UpdateInfo
import io.github.releasekite.core.UpdatePhase
import io.github.releasekite.core.UpdateTrigger
import io.github.releasekite.core.UpdateUiState
import kotlinx.coroutines.launch
import java.util.Locale

class UpdateCenter(private val activity: AppCompatActivity) {

    private var dialog: Dialog? = null
    private var binding: DialogUpdateBinding? = null
    private var dialogVersion: String = ""
    private var promptedVersion: String = ""
    private var lastResult: UpdatePhase? = null
    private var hiddenKind: kotlin.reflect.KClass<*>? = null

    /** 状态绑定 */
    fun attach() {
        if (!ReleaseKite.isInitialized()) return
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                ReleaseKite.manager.state.collect { render(it) }
            }
        }
    }

    private fun render(state: UpdateUiState) {
        val phase = state.phase
        if (phase is UpdatePhase.Checking) lastResult = null
        if (hiddenKind != null) {
            if (hiddenKind == phase::class) return
            hiddenKind = null
        }
        when (phase) {
            is UpdatePhase.Available -> {
                val manual = phase.trigger == UpdateTrigger.MANUAL
                if (!phase.forced && !manual && phase.info.versionName == promptedVersion) return
                promptedVersion = phase.info.versionName
                showAvailable(phase.info, phase.forced)
            }
            is UpdatePhase.Downloading -> showDownloading(phase)
            is UpdatePhase.Verifying -> showVerifying(phase.info)
            is UpdatePhase.NeedInstallPermission -> showNeedPermission(phase.info)
            is UpdatePhase.InstallNotCompleted -> showInstallIncomplete(phase.info)
            is UpdatePhase.DownloadFailed -> showFailed(phase)
            is UpdatePhase.UpToDate -> {
                close()
                if (phase.trigger == UpdateTrigger.MANUAL && phase != lastResult) {
                    lastResult = phase
                    toast(R.string.update_latest)
                }
            }
            is UpdatePhase.CheckFailed -> {
                close()
                if (phase.trigger == UpdateTrigger.MANUAL && phase != lastResult) {
                    lastResult = phase
                    toast(failureText(phase.failure))
                }
            }
            else -> close()
        }
    }

    private fun showAvailable(info: UpdateInfo, forced: Boolean) {
        val b = ensure(info, forced) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.GONE
        val laterAction: (() -> Unit)? = if (forced) null else ({
            ReleaseKite.manager.dismiss()
            close()
        })
        applyButtons(
            b, d,
            actionText = R.string.update_action_download,
            onAction = { ReleaseKite.manager.startDownload() },
            laterText = if (forced) null else R.string.update_later,
            onLater = laterAction,
            cancelable = !forced,
        )
        showDialog()
    }

    private fun showDownloading(phase: UpdatePhase.Downloading) {
        val b = ensure(phase.info, false) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.VISIBLE
        val total = phase.totalBytes
        val percent = if (total > 0L) ((phase.downloadedBytes * 100L) / total).toInt() else 0
        b.progressBar.progress = percent.coerceIn(0, 100)
        b.tvProgress.text = if (total > 0L) {
            activity.getString(
                R.string.update_progress_detail,
                percent,
                mb(phase.downloadedBytes),
                mb(total),
            )
        } else {
            activity.getString(R.string.update_downloading)
        }
        applyButtons(
            b, d,
            actionText = null,
            onAction = null,
            laterText = R.string.update_action_hide,
            onLater = { hide(UpdatePhase.Downloading::class) },
            cancelable = true,
        )
        showDialog()
    }

    private fun showVerifying(info: UpdateInfo) {
        val b = ensure(info, false) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.VISIBLE
        b.progressBar.progress = 100
        b.tvProgress.setText(R.string.update_verifying)
        applyButtons(
            b, d,
            actionText = null,
            onAction = null,
            laterText = R.string.update_action_hide,
            onLater = { hide(UpdatePhase.Verifying::class) },
            cancelable = true,
        )
        showDialog()
    }

    private fun showNeedPermission(info: UpdateInfo) {
        val b = ensure(info, false) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.VISIBLE
        b.progressBar.progress = 100
        b.tvProgress.setText(R.string.update_need_install_permission)
        applyButtons(
            b, d,
            actionText = R.string.update_action_grant,
            onAction = { ReleaseKite.manager.openInstallPermissionSettings() },
            laterText = R.string.update_later,
            onLater = {
                ReleaseKite.manager.dismiss()
                close()
            },
            cancelable = true,
        )
        showDialog()
    }

    private fun showInstallIncomplete(info: UpdateInfo) {
        val b = ensure(info, false) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.VISIBLE
        b.progressBar.progress = 100
        b.tvProgress.setText(R.string.update_install_incomplete_body)
        applyButtons(
            b, d,
            actionText = R.string.update_action_reinstall,
            onAction = { ReleaseKite.manager.installDownloadedIfReady() },
            laterText = R.string.update_action_got,
            onLater = {
                ReleaseKite.manager.dismiss()
                close()
            },
            cancelable = true,
        )
        showDialog()
    }

    private fun showFailed(phase: UpdatePhase.DownloadFailed) {
        val b = ensure(phase.info, phase.forced) ?: return
        val d = dialog ?: return
        b.progressBox.visibility = View.VISIBLE
        b.progressBar.progress = 0
        b.tvProgress.text = failureText(phase.failure)
        val canLeave = !phase.forced || phase.escapeAllowed
        val laterAction: (() -> Unit)? = if (canLeave) ({
            ReleaseKite.manager.dismiss()
            close()
        }) else null
        applyButtons(
            b, d,
            actionText = R.string.update_action_retry,
            onAction = { ReleaseKite.manager.retry() },
            laterText = if (canLeave) R.string.update_later else null,
            onLater = laterAction,
            cancelable = canLeave,
        )
        showDialog()
    }

    private fun ensure(info: UpdateInfo, forced: Boolean): DialogUpdateBinding? {
        if (activity.isFinishing || activity.isDestroyed) return null
        val current = binding
        if (current != null && dialog != null && dialogVersion == info.versionName) {
            current.tvBadge.visibility = if (forced) View.VISIBLE else View.GONE
            return current
        }
        close()

        val b = DialogUpdateBinding.inflate(LayoutInflater.from(activity))
        val d = Dialog(activity)
        d.setContentView(b.root)
        d.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (activity.resources.displayMetrics.widthPixels * 0.9f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        b.tvTitle.text = activity.getString(R.string.update_dialog_title, info.versionName)
        b.tvSubtitle.text = activity.getString(
            R.string.update_dialog_from,
            BuildConfig.VERSION_NAME,
            info.versionName,
        )
        b.tvBadge.visibility = if (forced) View.VISIBLE else View.GONE

        val notes = pretty(info.notes)
        b.tvNotes.text = notes.ifBlank { activity.getString(R.string.update_notes_empty) }
        if (notes.length > 260) {
            b.notesScroll.layoutParams = b.notesScroll.layoutParams.also { it.height = dp(176) }
        }
        b.tvMeta.text = metaText(info)

        dialog = d
        binding = b
        dialogVersion = info.versionName
        return b
    }

    private fun applyButtons(
        b: DialogUpdateBinding,
        d: Dialog,
        actionText: Int?,
        onAction: (() -> Unit)?,
        laterText: Int?,
        onLater: (() -> Unit)?,
        cancelable: Boolean,
    ) {
        if (actionText != null && onAction != null) {
            b.btnAction.visibility = View.VISIBLE
            b.btnAction.setText(actionText)
            b.btnAction.setOnClickListener { onAction.invoke() }
        } else {
            b.btnAction.visibility = View.GONE
        }

        if (laterText != null && onLater != null) {
            b.btnLater.visibility = View.VISIBLE
            b.btnLater.setText(laterText)
            b.btnLater.setOnClickListener { onLater.invoke() }
        } else {
            b.btnLater.visibility = View.GONE
        }

        d.setCancelable(cancelable)
        d.setCanceledOnTouchOutside(cancelable)
    }

    private fun showDialog() {
        val d = dialog ?: return
        if (activity.isFinishing || activity.isDestroyed) return
        if (!d.isShowing) runCatching { d.show() }
    }

    private fun hide(kind: kotlin.reflect.KClass<*>) {
        hiddenKind = kind
        close()
    }

    private fun close() {
        val d = dialog
        dialog = null
        binding = null
        dialogVersion = ""
        if (d != null && d.isShowing) runCatching { d.dismiss() }
    }

    private fun failureText(failure: UpdateFailure): String = activity.getString(
        when (failure) {
            is UpdateFailure.Network -> R.string.update_fail_network
            is UpdateFailure.Timeout -> R.string.update_fail_timeout
            is UpdateFailure.Http ->
                if (failure.rateLimited) R.string.update_fail_rate_limit else R.string.update_fail_http
            is UpdateFailure.Parse -> R.string.update_fail_parse
            is UpdateFailure.NoRelease -> R.string.update_fail_no_release
            is UpdateFailure.IncompleteRelease -> R.string.update_fail_incomplete
            is UpdateFailure.NoChecksum -> R.string.update_fail_checksum
            is UpdateFailure.ChecksumMismatch -> R.string.update_fail_checksum
            is UpdateFailure.ApkInvalid -> R.string.update_fail_apk
            is UpdateFailure.InsufficientSpace -> R.string.update_fail_space
            is UpdateFailure.InstallPermission -> R.string.update_need_install_permission
            is UpdateFailure.InstallFailed -> R.string.update_fail_install
            is UpdateFailure.FileUnavailable -> R.string.update_fail_file
            is UpdateFailure.Cancelled -> R.string.update_fail_cancelled
            is UpdateFailure.ReleaseUnavailable -> R.string.update_fail_no_release
            else -> R.string.update_fail_unknown
        },
    )

    private fun metaText(info: UpdateInfo): String {
        val parts = mutableListOf<String>()
        if (info.apkSizeBytes > 0L) parts.add(mb(info.apkSizeBytes) + " MB")
        parts.add(activity.getString(R.string.update_meta_accel))
        if (!info.sha256.isNullOrBlank() || info.sha256Url != null) {
            parts.add(activity.getString(R.string.update_meta_verified))
        }
        return parts.joinToString(" · ")
    }

    private fun toast(res: Int) {
        runCatching { Toast.makeText(activity, res, Toast.LENGTH_SHORT).show() }
    }

    private fun toast(text: String) {
        runCatching { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show() }
    }

    private fun mb(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / 1048576.0)

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density).toInt()

    /** 文案整理 */
    private fun pretty(text: String): String = text
        .replace("\r\n", "\n")
        .replace(Regex("(?m)^#{1,6}\\s*"), "")
        .replace(Regex("(?m)^\\s*[-*]\\s+"), "· ")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}
