package com.mchx.kgtools

import android.app.Application
import com.mchx.kgtools.work.Notifier
import io.github.releasekite.ReleaseKite
import io.github.releasekite.core.ReleaseKiteConfig

/** 应用入口 */

class KgApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.ensureChannels(this)
        initUpdater()
    }

    /** 初始化 ReleaseKite：仓库、资产命名与大陆可用下载节点 */
    private fun initUpdater() {
        runCatching {
            ReleaseKite.initialize(
                context = this,
                config = ReleaseKiteConfig(
                    repository = "Robert-lezizi/KgTools",
                    apkAssetPattern = Regex(""".*\.apk$""", RegexOption.IGNORE_CASE),
                    metadataAssetSuffix = "-update.json",
                    downloadFilePrefix = "kgtools",
                    betaChannelEnabled = false,
                ),
            )
        }
    }
}
