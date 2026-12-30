package com.v2ray.ang.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.v2ray.ang.AppConfig
import com.v2ray.ang.contracts.ServiceControl
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.handler.SettingsManager
import com.amurcanov.tgwsproxy.NativeProxy
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.MyContextWrapper
import com.v2ray.ang.handler.NotificationManager
import kotlinx.coroutines.Job
import java.lang.ref.SoftReference

class CoreProxyOnlyService : Service(), ServiceControl {
    private var pendingStart: Job? = null
    private var stopped = false

    /**
     * Initializes the service.
     */
    override fun onCreate() {
        super.onCreate()
        LogUtil.i(AppConfig.TAG, "StartCore-Proxy: Service created")
        CoreServiceManager.serviceControl = SoftReference(this)
    }

    /**
     * Handles the start command for the service.
     * @param intent The intent.
     * @param flags The flags.
     * @param startId The start ID.
     * @return The start mode.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LogUtil.i(AppConfig.TAG, "StartCore-Proxy: Service command received")
        if (pendingStart?.isActive == true) return START_STICKY
        stopped = false
        NotificationManager.showNotification(null)
        pendingStart = CoreServiceManager.afterCoreStop {
            if (CoreServiceManager.startCoreLoop(null)) connectUpstream() else stopService()
        }
        return START_STICKY
    }

    private fun connectUpstream() {
        // Локальный прокси-режим без VPN: TGWS-ядро ходит через SOCKS Xray,
        // поэтому его трафик уходит в VLESS-туннель, а не напрямую оператору.
        try {
            NativeProxy.setUpstreamSocks(
                "127.0.0.1",
                SettingsManager.getSocksPort(),
                SettingsManager.getSocksUsername().orEmpty(),
                SettingsManager.getSocksPassword().orEmpty()
            )
        } catch (e: Throwable) {
            LogUtil.e(AppConfig.TAG, "StartCore-Proxy: setUpstreamSocks failed", e)
        }
    }

    /**
     * Destroys the service.
     */
    override fun onDestroy() {
        stopCore()
        super.onDestroy()
    }

    private fun stopCore() {
        if (stopped) return
        stopped = true
        pendingStart?.cancel()
        try {
            NativeProxy.setUpstreamSocks("", 0, "", "")
        } catch (_: Throwable) {
        }
        CoreServiceManager.stopCoreLoop()
    }

    /**
     * Gets the service instance.
     * @return The service instance.
     */
    override fun getService(): Service {
        return this
    }

    /**
     * Starts the service.
     */
    override fun startService() {
        // do nothing
    }

    /**
     * Stops the service.
     */
    override fun stopService() {
        stopCore()
        stopSelf()
    }

    /**
     * Protects the VPN socket.
     * @param socket The socket to protect.
     * @return True if the socket is protected, false otherwise.
     */
    override fun vpnProtect(socket: Int): Boolean {
        return true
    }

    /**
     * Binds the service.
     * @param intent The intent.
     * @return The binder.
     */
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /**
     * Attaches the base context to the service.
     * @param newBase The new base context.
     */
    override fun attachBaseContext(newBase: Context?) {
        val context = newBase?.let {
            MyContextWrapper.wrap(newBase, SettingsManager.getLocale())
        }
        super.attachBaseContext(context)
    }
}
