package com.perqa.byebox

import android.app.Application
import android.app.ActivityManager
import android.os.Build
import android.os.Process
import com.perqa.byebox.controls.QuickControls
import android.content.Context
import androidx.work.Configuration
import com.perqa.byebox.data.PreferenceKeys
import com.perqa.byebox.data.TunStackMapping
import com.tencent.mmkv.MMKV
import com.v2ray.ang.AppConfig
import com.v2ray.ang.enums.NotificationChannelType
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.util.LogUtil

class ByeBoxApplication : Application(), Configuration.Provider {
    companion object {
        lateinit var instance: ByeBoxApplication
    }

    /**
     * WorkManagerInitializer is removed from the manifest (multiprocess
     * WorkManager setup, see AndroidManifest.xml), so the app must provide
     * its own configuration. Without this, any WorkManager / RemoteWorkManager
     * call in the main process throws IllegalStateException at startup.
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    private var widgetUiMode: Int? = null

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (widgetUiMode != null && widgetUiMode != newConfig.uiMode) {
            widgetUiMode = newConfig.uiMode
            QuickControls.refresh(this, force = true)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Каналы уведомлений берут имена из строковых ресурсов; Application
        // отдаёт контекст для их резолва (см. NotificationChannelType).
        NotificationChannelType.init(this)
        MMKV.initialize(this)
        SettingsManager.initApp(this)

        // AndroidLibXrayLite receives the VPN descriptor directly.
        MmkvManager.encodeSettings(AppConfig.PREF_USE_HEV_TUNNEL, false)

        migrateTunStackOnce()

        // Применяем выбранный язык к строковым ресурсам TGWS-сервиса
        // (уведомление и плитка быстрых настроек).
        com.perqa.byebox.core.TgwsLang.sync(this)
        val process = if (Build.VERSION.SDK_INT >= 28) getProcessName() else {
            getSystemService(ActivityManager::class.java)?.runningAppProcesses
                ?.find { it.pid == Process.myPid() }?.processName
        }
        if (process == packageName || process == null) {
            widgetUiMode = resources.configuration.uiMode
            QuickControls.initialize(this)
        }
    }

    // Retain legacy stack choices for backup compatibility with older builds.
    private fun migrateTunStackOnce() {
        val key = AppConfig.PREF_TUN_STACK
        if (MmkvManager.decodeSettingsString(key).isNullOrBlank()) {
            val legacy = getSharedPreferences(
                PreferenceKeys.BYEBOX_SETTINGS,
                Context.MODE_PRIVATE
            ).getString(PreferenceKeys.BASE_TUN_STACK, null)
            // Явный выбор пользователя уважаем; если выбора не было (null),
            // toXrayValue вернёт system — фактическое поведение до 1.5.4.
            val value = TunStackMapping.toXrayValue(legacy.orEmpty())
            MmkvManager.encodeSettings(key, value)
            LogUtil.i(AppConfig.TAG, "Migrated TUN stack setting to MMKV: $value")
        }
    }
}
