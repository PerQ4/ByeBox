package com.v2ray.ang.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.StrictMode
import androidx.annotation.RequiresApi
import com.v2ray.ang.AppConfig
import com.v2ray.ang.AppConfig.LOOPBACK
import com.perqa.byebox.BuildConfig
import com.v2ray.ang.contracts.ServiceControl
import com.v2ray.ang.contracts.Tun2SocksControl
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.NotificationManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.MyContextWrapper
import com.v2ray.ang.util.MessageUtil
import kotlinx.coroutines.Job
import java.lang.ref.SoftReference

@SuppressLint("VpnServicePolicy")
class CoreVpnService : VpnService(), ServiceControl {
    private lateinit var mInterface: ParcelFileDescriptor
    private var isRunning = false
    private var pendingStart: Job? = null
    private var tun2SocksService: Tun2SocksControl? = null

    /**destroy
     * Unfortunately registerDefaultNetworkCallback is going to return our VPN interface: https://android.googlesource.com/platform/frameworks/base/+/dda156ab0c5d66ad82bdcf76cda07cbc0a9c8a2e
     *
     * This makes doing a requestNetwork with REQUEST necessary so that we don't get ALL possible networks that
     * satisfies default network capabilities but only THE default network. Unfortunately we need to have
     * android.permission.CHANGE_NETWORK_STATE to be able to call requestNetwork.
     *
     * Source: https://android.googlesource.com/platform/frameworks/base/+/2df4c7d/services/core/java/com/android/server/ConnectivityService.java#887
     */
    @delegate:RequiresApi(Build.VERSION_CODES.P)
    private val defaultNetworkRequest by lazy {
        NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .build()
    }

    private val connectivity by lazy { getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager }

    private val reconnectHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val reconnectRunnable = Runnable { doNetworkReconnect() }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun watchNetwork() {
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            private val handoff = NetworkHandoff<Network>()

            override fun onAvailable(network: Network) {
                if (networkCallback !== this) return
                val change = handoff.available(network)
                if (change == NetworkHandoff.Change.UNCHANGED) return
                setUnderlyingNetworks(arrayOf(network))
                reconnectHandler.removeCallbacks(reconnectRunnable)
                if (change == NetworkHandoff.Change.REPLACED &&
                    MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_RECONNECT_NETWORK, false)
                ) {
                    reconnectHandler.postDelayed(reconnectRunnable, 1500L)
                }
            }

            override fun onLost(network: Network) {
                if (networkCallback !== this || !handoff.lost(network)) return
                reconnectHandler.removeCallbacks(reconnectRunnable)
                setUnderlyingNetworks(null)
            }
        }
        networkCallback = callback
        try {
            connectivity.requestNetwork(defaultNetworkRequest, callback, reconnectHandler)
        } catch (e: Exception) {
            networkCallback = null
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to request network", e)
        }
    }

    private fun stopWatchingNetwork() {
        reconnectHandler.removeCallbacks(reconnectRunnable)
        val callback = networkCallback ?: return
        networkCallback = null
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (e: Exception) {
            LogUtil.w(AppConfig.TAG, "StartCore-VPN: Failed to unregister callback", e)
        }
    }

    private fun doNetworkReconnect() {
        if (!isRunning) return
        if (!MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_RECONNECT_NETWORK, false)) return
        LogUtil.i(AppConfig.TAG, "StartCore-VPN: Network changed, restarting tunnel")
        val restartIntent = Intent(AppConfig.BROADCAST_ACTION_SERVICE)
        restartIntent.setPackage(AppConfig.ANG_PACKAGE)
        restartIntent.putExtra("key", AppConfig.MSG_STATE_RESTART)
        sendBroadcast(restartIntent)
    }

    override fun onCreate() {
        super.onCreate()
        LogUtil.i(AppConfig.TAG, "StartCore-VPN: Service created")
        val policy = StrictMode.ThreadPolicy.Builder().permitAll().build()
        StrictMode.setThreadPolicy(policy)
        CoreServiceManager.serviceControl = SoftReference(this)
    }

    override fun onRevoke() {
        LogUtil.w(AppConfig.TAG, "StartCore-VPN: Permission revoked")
        // Android may call onRevoke from a binder thread.
        reconnectHandler.post { stopAllService() }
    }

    override fun onDestroy() {
        pendingStart?.cancel()
        if (isRunning) stopAllService(stopService = false)
        stopWatchingNetwork()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A second start must never swap out the fd of a running core.
        if (isRunning || pendingStart?.isActive == true) return START_STICKY
        NotificationManager.showNotification(null)
        pendingStart = CoreServiceManager.afterCoreStop {
            try {
                check(prepare(this) == null) { "VPN permission required" }
                configureVpnService()
                runTun2socks()
                startService()
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "VPN setup failed", e)
                MessageUtil.sendMsg2UI(this, AppConfig.MSG_STATE_START_FAILURE, "VPN setup failed")
                stopAllService()
            }
        }
        return START_STICKY
    }

    override fun getService(): Service {
        return this
    }

    override fun startService() {
        if (!::mInterface.isInitialized) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Interface not initialized")
            return
        }
        if (!CoreServiceManager.startCoreLoop(mInterface)) {
            LogUtil.e(AppConfig.TAG, "StartCore-VPN: Failed to start core loop")
            stopAllService()
            return
        }
    }

    override fun stopService() {
        stopAllService(true)
    }

    override fun vpnProtect(socket: Int): Boolean {
        return protect(socket)
    }

    override fun attachBaseContext(newBase: Context?) {
        val context = newBase?.let {
            MyContextWrapper.wrap(newBase, SettingsManager.getLocale())
        }
        super.attachBaseContext(context)
    }

    private fun configureVpnService() {
        val builder = Builder()

        // Configure network settings (addresses, routing and DNS)
        configureNetworkSettings(builder)

        // Configure app-specific settings (session name and per-app proxy)
        configurePerAppProxy(builder)

        configurePlatformFeatures(builder)
        mInterface = checkNotNull(builder.establish()) { "VPN permission revoked" }
        isRunning = true
    }

    /**
     * Configures the basic network settings for the VPN.
     * This includes IP addresses, routing rules, and DNS servers.
     *
     * @param builder The VPN Builder to configure
     */
    private fun configureNetworkSettings(builder: Builder) {
        val vpnConfig = SettingsManager.getCurrentVpnInterfaceAddressConfig()
        val bypassLan = SettingsManager.routingRulesetsBypassLan()

        // Configure IPv4 settings
        builder.setMtu(SettingsManager.getVpnMtu())
        builder.addAddress(vpnConfig.ipv4Client, 30)

        // Configure routing rules
        if (bypassLan) {
            AppConfig.ROUTED_IP_LIST.forEach {
                val addr = it.split('/')
                builder.addRoute(addr[0], addr[1].toInt())
            }
        } else {
            builder.addRoute("0.0.0.0", 0)
        }

        // Configure IPv6 if enabled
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_IPV6_ENABLED) == true) {
            builder.addAddress(vpnConfig.ipv6Client, 126)
            if (bypassLan) {
                builder.addRoute("2000::", 3) // Currently only 1/8 of total IPv6 is in use
                builder.addRoute("fc00::", 18) // Xray-core default FakeIPv6 Pool
            } else {
                builder.addRoute("::", 0)
            }
        }

        SettingsManager.getVpnDnsServers().forEach { builder.addDnsServer(it) }
    }

    /**
     * Configures platform-specific VPN features for different Android versions.
     *
     * @param builder The VPN Builder to configure
     */
    private fun configurePlatformFeatures(builder: Builder) {
        // Android P (API 28) and above: Configure network callbacks
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            watchNetwork()
        }

        // Android Q (API 29) and above: Configure metering, HTTP proxy, and blocking
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_APPEND_HTTP_PROXY)) {
                builder.setHttpProxy(ProxyInfo.buildDirectProxy(LOOPBACK, SettingsManager.getHttpPort()))
            }
            if (MmkvManager.decodeSettingsBool("pref_blocking", false)) {
                builder.setBlocking(true)
            }
        }
    }

    /**
     * Configures per-app proxy rules for the VPN builder.
     *
     * - If per-app proxy is not enabled, disallow the VPN service's own package.
     * - If no apps are selected, disallow the VPN service's own package.
     * - If bypass mode is enabled, disallow all selected apps (including self).
     * - If proxy mode is enabled, only allow the selected apps (excluding self).
     *
     * @param builder The VPN Builder to configure.
     */
    private fun configurePerAppProxy(builder: Builder) {
        val selfPackageName = BuildConfig.APPLICATION_ID

        // The upstream Android binding relies on the VPN app staying outside
        // its own tunnel. Builder forbids mixing allow and deny lists.
        val enabled = MmkvManager.decodeSettingsBool(AppConfig.PREF_PER_APP_PROXY)
        val selected = if (enabled) MmkvManager.decodeSettingsStringSet(AppConfig.PREF_PER_APP_PROXY_SET)
            .orEmpty() else emptySet()
        val bypass = selected.isEmpty() || MmkvManager.decodeSettingsBool(AppConfig.PREF_BYPASS_APPS)
        if (bypass) builder.addDisallowedApplication(selfPackageName)
        var added = 0
        for (name in selected - selfPackageName) {
            try {
                if (bypass) builder.addDisallowedApplication(name) else builder.addAllowedApplication(name)
                added++
            } catch (_: PackageManager.NameNotFoundException) {
                LogUtil.w(AppConfig.TAG, "Skipping an uninstalled VPN application")
            }
        }
        // An empty allow list silently routes every app, including Xray itself.
        check(bypass || added > 0) { "No selected VPN applications are installed" }
    }

    /**
     * Runs the tun2socks process.
     * Starts the tun2socks process with the appropriate parameters.
     */
    private fun runTun2socks() {
        if (SettingsManager.isUsingHevTun()) {
            tun2SocksService = TProxyService(
                context = applicationContext,
                vpnInterface = mInterface,
                isRunningProvider = { isRunning },
                restartCallback = { runTun2socks() }
            )
        } else {
            tun2SocksService = null
        }

        tun2SocksService?.startTun2Socks()
    }

    private fun stopAllService(stopService: Boolean = true) {
        pendingStart?.cancel()
        val descriptor = if (isRunning) mInterface else null
        isRunning = false
        stopWatchingNetwork()
        tun2SocksService?.stopTun2Socks()
        tun2SocksService = null
        CoreServiceManager.stopCoreLoop(descriptor)
        if (stopService) stopSelf()
    }
}
