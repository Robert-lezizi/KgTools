package com.mchx.kgtools.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

/** 本地配置 */

class Prefs(context: Context) {

    private val app = context.applicationContext

    private val sp: SharedPreferences = holder(app)

    var account: String
        get() = sp.getString(KEY_ACCOUNT, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ACCOUNT, value).apply()

    var password: String
        get() = sp.getString(KEY_PASSWORD, "").orEmpty()
        set(value) = sp.edit().putString(KEY_PASSWORD, value).apply()

    var token: String
        get() = sp.getString(KEY_TOKEN, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TOKEN, value).apply()

    var tokenExp: Long
        get() = sp.getLong(KEY_TOKEN_EXP, 0L)
        set(value) = sp.edit().putLong(KEY_TOKEN_EXP, value).apply()

    var userId: String
        get() = sp.getString(KEY_USER_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_USER_ID, value).apply()

    var realName: String
        get() = sp.getString(KEY_REAL_NAME, "").orEmpty()
        set(value) = sp.edit().putString(KEY_REAL_NAME, value).apply()

    var telephone: String
        get() = sp.getString(KEY_TELEPHONE, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TELEPHONE, value).apply()

    var classId: String
        get() = sp.getString(KEY_CLASS_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_CLASS_ID, value).apply()

    var className: String
        get() = sp.getString(KEY_CLASS_NAME, "").orEmpty()
        set(value) = sp.edit().putString(KEY_CLASS_NAME, value).apply()

    var buildingName: String
        get() = sp.getString(KEY_BUILDING, "").orEmpty()
        set(value) = sp.edit().putString(KEY_BUILDING, value).apply()

    var roomId: String
        get() = sp.getString(KEY_ROOM_ID, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ROOM_ID, value).apply()

    var roomName: String
        get() = sp.getString(KEY_ROOM_NAME, "").orEmpty()
        set(value) = sp.edit().putString(KEY_ROOM_NAME, value).apply()

    var floor: String
        get() = sp.getString(KEY_FLOOR, "").orEmpty()
        set(value) = sp.edit().putString(KEY_FLOOR, value).apply()

    var setupDone: Boolean
        get() = sp.getBoolean(KEY_SETUP_DONE, false)
        set(value) = sp.edit().putBoolean(KEY_SETUP_DONE, value).apply()

    var notifyMorning: Boolean
        get() = sp.getBoolean(KEY_NOTIFY_MORNING, true)
        set(value) = sp.edit().putBoolean(KEY_NOTIFY_MORNING, value).apply()

    var notifyAfternoon: Boolean
        get() = sp.getBoolean(KEY_NOTIFY_AFTERNOON, true)
        set(value) = sp.edit().putBoolean(KEY_NOTIFY_AFTERNOON, value).apply()

    var morningHour: Int
        get() = sp.getInt(KEY_MORNING_HOUR, DEFAULT_MORNING_HOUR)
        set(value) = sp.edit().putInt(KEY_MORNING_HOUR, value).apply()

    var morningMinute: Int
        get() = sp.getInt(KEY_MORNING_MINUTE, DEFAULT_MORNING_MINUTE)
        set(value) = sp.edit().putInt(KEY_MORNING_MINUTE, value).apply()

    var afternoonHour: Int
        get() = sp.getInt(KEY_AFTERNOON_HOUR, DEFAULT_AFTERNOON_HOUR)
        set(value) = sp.edit().putInt(KEY_AFTERNOON_HOUR, value).apply()

    var afternoonMinute: Int
        get() = sp.getInt(KEY_AFTERNOON_MINUTE, DEFAULT_AFTERNOON_MINUTE)
        set(value) = sp.edit().putInt(KEY_AFTERNOON_MINUTE, value).apply()

    var lastCheck: String
        get() = sp.getString(KEY_LAST_CHECK, "").orEmpty()
        set(value) = sp.edit().putString(KEY_LAST_CHECK, value).apply()

    var exactAlarmPrompted: Boolean
        get() = sp.getBoolean(KEY_EXACT_ALARM_PROMPTED, false)
        set(value) = sp.edit().putBoolean(KEY_EXACT_ALARM_PROMPTED, value).apply()

    var notifyDeniedPrompted: Boolean
        get() = sp.getBoolean(KEY_NOTIFY_DENIED_PROMPTED, false)
        set(value) = sp.edit().putBoolean(KEY_NOTIFY_DENIED_PROMPTED, value).apply()

    var lastUpdateCheckAt: Long
        get() = sp.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    var skippedUpdateVersion: String
        get() = sp.getString(KEY_SKIPPED_UPDATE, "").orEmpty()
        set(value) = sp.edit().putString(KEY_SKIPPED_UPDATE, value).apply()

    fun shouldCheckUpdate(now: Long = System.currentTimeMillis()): Boolean =
        now - lastUpdateCheckAt > UPDATE_CHECK_INTERVAL

    fun notifyHour(session: Int): Int = if (session == 1) morningHour else afternoonHour

    fun notifyMinute(session: Int): Int = if (session == 1) morningMinute else afternoonMinute

    fun setNotifyTime(session: Int, hour: Int, minute: Int) {
        val editor = sp.edit()
        if (session == 1) {
            editor.putInt(KEY_MORNING_HOUR, hour).putInt(KEY_MORNING_MINUTE, minute)

            editor.putString(KEY_NOTIFIED_MORNING, "")
            editor.putLong(KEY_SCHEDULED_MORNING, 0L)
        } else {
            editor.putInt(KEY_AFTERNOON_HOUR, hour).putInt(KEY_AFTERNOON_MINUTE, minute)
            editor.putString(KEY_NOTIFIED_AFTERNOON, "")
            editor.putLong(KEY_SCHEDULED_AFTERNOON, 0L)
        }
        editor.commit()
    }

    fun setScheduledAt(session: Int, at: Long) {
        sp.edit()
            .putLong(if (session == 1) KEY_SCHEDULED_MORNING else KEY_SCHEDULED_AFTERNOON, at)
            .apply()
    }

    fun notifyTimeText(session: Int): String =
        String.format("%02d:%02d", notifyHour(session), notifyMinute(session))

    val hasLogin: Boolean
        get() = account.isNotBlank() && password.isNotBlank()

    fun saveUser(user: User) {
        userId = user.userId
        if (user.account.isNotBlank()) account = user.account
        realName = user.realName
        telephone = user.telephone.orEmpty()
    }

    fun notifyEnabled(session: Int): Boolean = if (session == 1) notifyMorning else notifyAfternoon

    fun lastNotified(session: Int): String =
        sp.getString(if (session == 1) KEY_NOTIFIED_MORNING else KEY_NOTIFIED_AFTERNOON, "").orEmpty()

    fun setLastNotified(session: Int, date: String) {
        sp.edit()
            .putString(if (session == 1) KEY_NOTIFIED_MORNING else KEY_NOTIFIED_AFTERNOON, date)
            .commit()
    }

    fun flush() {
        try {
            sp.edit().commit()
        } catch (_: Throwable) {
        }
    }

    fun clear() {
        sp.edit().clear().commit()
    }

    private companion object {
        @Volatile
        private var cached: SharedPreferences? = null

        fun holder(app: Context): SharedPreferences {
            cached?.let { return it }
            return synchronized(this) {
                cached ?: create(app).also { cached = it }
            }
        }

        fun create(app: Context): SharedPreferences = try {
            val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "kg_secure_prefs",
                masterKeyAlias,
                app,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            app.getSharedPreferences("kg_prefs_plain", Context.MODE_PRIVATE)
        }

        const val KEY_ACCOUNT = "account"
        const val KEY_PASSWORD = "password"
        const val KEY_TOKEN = "token"
        const val KEY_TOKEN_EXP = "token_exp"
        const val KEY_USER_ID = "user_id"
        const val KEY_REAL_NAME = "real_name"
        const val KEY_TELEPHONE = "telephone"
        const val KEY_CLASS_ID = "class_id"
        const val KEY_CLASS_NAME = "class_name"
        const val KEY_BUILDING = "building_name"
        const val KEY_ROOM_ID = "room_id"
        const val KEY_ROOM_NAME = "room_name"
        const val KEY_FLOOR = "floor"
        const val KEY_SETUP_DONE = "setup_done"
        const val KEY_NOTIFY_MORNING = "notify_morning"
        const val KEY_NOTIFY_AFTERNOON = "notify_afternoon"
        const val KEY_NOTIFIED_MORNING = "notified_morning"
        const val KEY_NOTIFIED_AFTERNOON = "notified_afternoon"
        const val KEY_MORNING_HOUR = "morning_hour"
        const val KEY_MORNING_MINUTE = "morning_minute"
        const val KEY_AFTERNOON_HOUR = "afternoon_hour"
        const val KEY_AFTERNOON_MINUTE = "afternoon_minute"
        const val KEY_LAST_CHECK = "last_check"
        const val KEY_SCHEDULED_MORNING = "scheduled_morning"
        const val KEY_SCHEDULED_AFTERNOON = "scheduled_afternoon"
        const val KEY_EXACT_ALARM_PROMPTED = "exact_alarm_prompted"
        const val KEY_NOTIFY_DENIED_PROMPTED = "notify_denied_prompted"
        const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        const val KEY_SKIPPED_UPDATE = "skipped_update"

        const val UPDATE_CHECK_INTERVAL = 24L * 60 * 60 * 1000

        const val DEFAULT_MORNING_HOUR = 10
        const val DEFAULT_MORNING_MINUTE = 10
        const val DEFAULT_AFTERNOON_HOUR = 16
        const val DEFAULT_AFTERNOON_MINUTE = 10
    }
}
