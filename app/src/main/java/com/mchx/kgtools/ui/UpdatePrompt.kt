package com.mchx.kgtools.ui

import android.content.Context
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.mchx.kgtools.BuildConfig
import com.mchx.kgtools.R
import com.mchx.kgtools.data.UpdateChecker

/** 更新提示 */

object UpdatePrompt {

    private const val NOTES_LIMIT = 600

    fun show(context: Context, info: UpdateChecker.UpdateInfo, onSkip: (() -> Unit)? = null) {
        val message = buildString {
            append(
                context.getString(
                    R.string.update_new_message,
                    BuildConfig.VERSION_NAME,
                    info.version
                )
            )
            if (info.notes.isNotBlank()) {
                append("\n\n")
                append(context.getString(R.string.update_notes_label))
                append('\n')
                append(
                    if (info.notes.length > NOTES_LIMIT) {
                        info.notes.take(NOTES_LIMIT) + "…"
                    } else {
                        info.notes
                    }
                )
            }
        }
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.update_new_title, info.version))
            .setMessage(message)
            .setNegativeButton(R.string.update_later) { _, _ -> onSkip?.invoke() }
            .setPositiveButton(R.string.update_go) { _, _ ->
                if (!UpdateChecker.openReleasePage(context, info)) {
                    Toast.makeText(context, R.string.update_no_browser, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }
}
