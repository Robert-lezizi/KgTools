package com.mchx.kgtools.modules.about.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mchx.kgtools.BuildConfig
import com.mchx.kgtools.R
import com.mchx.kgtools.databinding.ActivityAboutBinding
import com.mchx.kgtools.modules.update.ui.UpdateCenter
import io.github.releasekite.ReleaseKite
import io.github.releasekite.core.UpdatePhase
import io.github.releasekite.core.UpdateUiState
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/** 关于 */

class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding
    private lateinit var updateCenter: UpdateCenter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.tvAboutVersion.text = getString(
            R.string.about_version_value,
            BuildConfig.VERSION_NAME,
            BuildConfig.VERSION_CODE
        )
        binding.tvVersionValue.text = getString(
            R.string.about_version_value,
            BuildConfig.VERSION_NAME,
            BuildConfig.VERSION_CODE
        )
        binding.tvUpdateStatus.setText(R.string.about_check_update_idle)

        updateCenter = UpdateCenter(this)
        updateCenter.attach()
        observeUpdateState()
        refreshCacheRow()

        binding.rowHomepage.setOnClickListener { openHomepage() }
        binding.rowCheckUpdate.setOnClickListener { checkUpdate() }
        binding.rowClearApk.setOnClickListener { clearCache() }
    }

    private fun openHomepage() {
        val url = getString(R.string.about_homepage)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.about_homepage_fail, Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkUpdate() {
        if (!ReleaseKite.isInitialized()) {
            Toast.makeText(this, R.string.update_not_configured, Toast.LENGTH_SHORT).show()
            return
        }
        binding.tvUpdateStatus.setText(R.string.update_checking)
        ReleaseKite.manager.checkNow()
    }

    private fun observeUpdateState() {
        if (!ReleaseKite.isInitialized()) return
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                ReleaseKite.manager.state.collect { state ->
                    binding.tvUpdateStatus.text = statusText(state)
                }
            }
        }
    }

    private fun statusText(state: UpdateUiState): String = when (val phase = state.phase) {
        is UpdatePhase.Checking -> getString(R.string.update_checking)
        is UpdatePhase.UpToDate -> getString(R.string.update_latest)
        is UpdatePhase.Available -> getString(R.string.update_found, phase.info.versionName)
        is UpdatePhase.Downloading -> getString(R.string.update_downloading)
        is UpdatePhase.Verifying -> getString(R.string.update_verifying)
        is UpdatePhase.NeedInstallPermission -> getString(R.string.update_action_grant)
        is UpdatePhase.InstallNotCompleted -> getString(R.string.update_install_incomplete_title)
        is UpdatePhase.CheckFailed -> getString(R.string.update_failed)
        is UpdatePhase.DownloadFailed -> getString(R.string.update_failed)
        else -> getString(R.string.about_check_update_idle)
    }

    /** 下载目录 */
    private fun updateDir(): File = File(cacheDir, "releasekite/updates")

    private fun refreshCacheRow() {
        val size = runCatching {
            updateDir().listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        }.getOrDefault(0L)
        binding.tvCacheValue.text = if (size <= 0L) {
            getString(R.string.about_cache_empty)
        } else {
            String.format(Locale.US, "%.1f MB", size / 1048576.0)
        }
    }

    private fun clearCache() {
        val phase = if (ReleaseKite.isInitialized()) ReleaseKite.manager.state.value.phase else null
        if (phase is UpdatePhase.Downloading || phase is UpdatePhase.Verifying) {
            Toast.makeText(this, R.string.update_busy, Toast.LENGTH_SHORT).show()
            return
        }
        val freed = runCatching {
            val files = updateDir().listFiles() ?: return@runCatching 0L
            var total = 0L
            files.forEach {
                if (it.isFile) {
                    total += it.length()
                    it.delete()
                }
            }
            total
        }.getOrDefault(0L)
        refreshCacheRow()
        Toast.makeText(
            this,
            if (freed <= 0L) getString(R.string.about_cache_empty)
            else getString(R.string.about_cache_cleared),
            Toast.LENGTH_SHORT
        ).show()
    }
}
