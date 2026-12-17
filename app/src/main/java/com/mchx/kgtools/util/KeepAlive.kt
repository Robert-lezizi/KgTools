package com.mchx.kgtools.util

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings

/**
 * 后台保活相关的系统设置跳转。
 *
 * 国产 ROM 没有统一的「自启动 / 后台管理」API，只能按厂商逐个尝试 Activity。
 * 所有方法都返回是否成功发起跳转，调用方在返回 false 时给出兜底提示。
 */
object KeepAlive {

    /** AppOps 的「允许在后台运行」操作名（框架未公开为公共常量）。 */
    private const val OP_RUN_IN_BACKGROUND = "android:run_in_background"

    /** 是否已在电池优化白名单中（不限制耗电）。 */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return manager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * 申请加入电池优化白名单。
     * 优先弹出系统「是否允许忽略电池优化」对话框，部分 ROM 不支持时退回到电池优化列表页。
     */
    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        if (isIgnoringBatteryOptimizations(context)) return false
        val request = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(context, request)) return true

        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(context, list)) return true

        return false
    }

    /**
     * 是否允许在后台运行（AppOps 的 run_in_background 权限）。
     *
     * 返回 null 表示当前 ROM 不暴露该开关，无法检测，只能让用户自己去设置页确认。
     */
    fun isBackgroundRunAllowed(context: Context): Boolean? {
        val manager = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return null
        return try {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                manager.unsafeCheckOpNoThrow(
                    OP_RUN_IN_BACKGROUND,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                manager.checkOpNoThrow(
                    OP_RUN_IN_BACKGROUND,
                    Process.myUid(),
                    context.packageName
                )
            }
            when (mode) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> false
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 打开厂商的「后台运行 / 耗电管理」页，让用户放开后台运行限制。 */
    fun openBackgroundRunSettings(context: Context): Boolean = openBackgroundManager(context)

    /** 打开厂商的「自启动 / 后台活动」管理页。 */
    fun openAutoStart(context: Context): Boolean {
        val candidates = when (manufacturer()) {
            "xiaomi", "redmi", "poco" -> listOf(
                "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            "huawei", "honor" -> listOf(
                "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                "com.hihonor.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                "com.huawei.systemmanager/.optimize.process.ProtectActivity"
            )
            "oppo", "realme", "oneplus", "oplus" -> listOf(
                "com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity",
                "com.oppo.safe/com.oppo.safe.permission.startup.StartupAppListActivity",
                "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"
            )
            "vivo", "iqoo" -> listOf(
                "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
            )
            "samsung" -> listOf(
                "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity"
            )
            "meizu" -> listOf(
                "com.meizu.safe/com.meizu.safe.permission.SmartBGActivity",
                "com.meizu.safe/com.meizu.safe.security.PermissionActivity"
            )
            "lenovo", "zuk", "motorola" -> listOf(
                "com.lenovo.security/com.lenovo.security.firewall.activity.FirewallActivity"
            )
            "asus" -> listOf("com.asus.mobilemanager/com.asus.mobilemanager.MainActivity")
            "letv" -> listOf(
                "com.letv.android.letvsafe/com.letv.android.letvsafe.AutobootManageActivity"
            )
            "gionee" -> listOf(
                "com.gionee.amisetcenter/com.gionee.amisetcenter.OptimizeActivity"
            )
            "nubia" -> listOf(
                "cn.nubia.security2/cn.nubia.security2.activity.PermissionManageActivity"
            )
            "sony" -> listOf(
                "com.sonymobile.cta/com.sonymobile.cta.SomcCTAMainActivity"
            )
            "lg" -> listOf("com.lge.gcuv/com.lge.gcuv.GcuveActivity")
            "htc" -> listOf(
                "com.htc.pitroad/com.htc.pitroad.landingpage.activity.LandingPageActivity"
            )
            else -> emptyList()
        } + listOf(
            // 通用兜底：部分 ROM 直接把自启动放在应用详情页
            "com.miui.securitycenter/com.miui.permcenter.privacymanager.ApplicationManagerActivity"
        )

        if (startComponents(context, candidates)) return true
        return false
    }

    /** 打开厂商的「耗电 / 后台运行管理」页，便于锁定后台任务。 */
    fun openBackgroundManager(context: Context): Boolean {
        val candidates = when (manufacturer()) {
            "xiaomi", "redmi", "poco" -> listOf(
                "com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
                "com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsContainerManagementActivity"
            )
            "huawei", "honor" -> listOf(
                "com.huawei.systemmanager/com.huawei.systemmanager.optimize.process.ProtectActivity",
                "com.hihonor.systemmanager/com.hihonor.systemmanager.optimize.process.ProtectActivity"
            )
            "oppo", "realme", "oneplus", "oplus" -> listOf(
                "com.coloros.oppoguardelf/com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
                "com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity"
            )
            "vivo", "iqoo" -> listOf(
                "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.PurviewTabActivity",
                "com.iqoo.secure/com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
            )
            "samsung" -> listOf(
                "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity"
            )
            "meizu" -> listOf("com.meizu.safe/com.meizu.safe.security.PermissionActivity")
            else -> emptyList()
        }

        if (startComponents(context, candidates)) return true
        // 兜底：系统的应用电池用量页
        val battery = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(context, battery)) return true
        return false
    }

    /** 打开本应用的系统详情页。 */
    fun openAppDetails(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent)
    }

    /** 当前手机厂商是否属于国产 ROM（用于提示文案）。 */
    fun isDomesticRom(): Boolean = manufacturer() in setOf(
        "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus", "oplus",
        "vivo", "iqoo", "meizu", "lenovo", "zuk", "motorola", "asus", "letv", "gionee",
        "nubia", "zte", "smartisan", "hisense", "coolpad"
    )

    private fun manufacturer(): String = (Build.MANUFACTURER ?: "").lowercase().trim()

    private fun startComponents(context: Context, components: List<String>): Boolean {
        components.forEach { flat ->
            val component = ComponentName.unflattenFromString(flat) ?: return@forEach
            val intent = Intent().apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (start(context, intent)) return true
        }
        return false
    }

    private fun start(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            // ActivityNotFoundException / SecurityException：当前机型没有这个设置页
            false
        }
    }
}
