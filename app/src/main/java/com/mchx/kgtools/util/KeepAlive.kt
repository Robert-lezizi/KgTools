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

/** 后台保活 */

object KeepAlive {

    private const val OP_RUN_IN_BACKGROUND = "android:run_in_background"

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val manager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return manager.isIgnoringBatteryOptimizations(context.packageName)
    }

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

    @Suppress("DEPRECATION")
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

    fun openBackgroundRunSettings(context: Context): Boolean = openBackgroundManager(context)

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

            "com.miui.securitycenter/com.miui.permcenter.privacymanager.ApplicationManagerActivity"
        )

        if (startComponents(context, candidates)) return true
        return false
    }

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

        val battery = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(context, battery)) return true
        return false
    }

    fun openAppDetails(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, intent)
    }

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

            false
        }
    }
}
