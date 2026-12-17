package com.mchx.kgtools.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.BuildConfig
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.data.UpdateChecker
import com.mchx.kgtools.databinding.ActivityAboutBinding
import kotlinx.coroutines.launch

/** 关于页：版本号、作者、作者主页与手动检查更新。 */
class AboutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAboutBinding
    private lateinit var prefs: Prefs

    /** 防止连点重复发起请求。 */
    private var checking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_back)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val version = "v" + BuildConfig.VERSION_NAME
        binding.tvAboutVersion.text = version
        binding.tvVersionValue.text = version
        binding.tvUpdateStatus.setText(R.string.about_check_update_idle)

        binding.rowHomepage.setOnClickListener { openHomepage() }
        binding.rowCheckUpdate.setOnClickListener { checkUpdate() }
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

    /**
     * 手动检查更新：不受 24 小时节流限制，每次都真的去请求一次，
     * 并把结果直接显示在右侧，让用户知道「到底查没查」。
     */
    private fun checkUpdate() {
        if (checking) return
        checking = true
        binding.tvUpdateStatus.setText(R.string.update_checking)
        lifecycleScope.launch {
            val result = UpdateChecker.check()
            checking = false
            prefs.lastUpdateCheckAt = System.currentTimeMillis()
            when (result) {
                is UpdateChecker.Result.Found -> {
                    binding.tvUpdateStatus.text = getString(R.string.update_found, result.info.version)
                    UpdatePrompt.show(this@AboutActivity, result.info)
                }
                UpdateChecker.Result.UpToDate ->
                    binding.tvUpdateStatus.setText(R.string.update_latest)
                UpdateChecker.Result.NotPublished ->
                    binding.tvUpdateStatus.setText(R.string.update_not_published)
                UpdateChecker.Result.NotConfigured ->
                    binding.tvUpdateStatus.setText(R.string.update_not_configured)
                UpdateChecker.Result.Failed ->
                    binding.tvUpdateStatus.setText(R.string.update_failed)
            }
        }
    }
}
