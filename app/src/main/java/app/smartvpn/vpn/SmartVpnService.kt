package app.smartvpn.vpn

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.OsConstants
import androidx.core.app.NotificationCompat
import app.smartvpn.MainActivity
import app.smartvpn.R
import app.smartvpn.core.ConfigBuilder
import app.smartvpn.core.LocalProxy
import app.smartvpn.data.NetworkMemory
import app.smartvpn.data.Profile
import app.smartvpn.data.ProfileStore
import io.nekohasekai.libbox.BoxService
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.security.SecureRandom
import io.nekohasekai.libbox.NetworkInterface as BoxNetworkInterface
import io.nekohasekai.libbox.Notification as BoxNotification

/**
 * The VPN. Runs sing-box (through libbox) and implements the Android side
 * that libbox needs (PlatformInterface).
 *
 * Smart Connect = try profiles one after another; each attempt starts the full
 * tunnel and checks that real traffic gets through before it is accepted.
 */
class SmartVpnService : VpnService(), PlatformInterface {

    companion object {
        const val ACTION_CONNECT = "app.smartvpn.CONNECT"
        const val ACTION_DISCONNECT = "app.smartvpn.DISCONNECT"

        /** Leave out (or empty) for Smart Connect; set to a profile id to use only that profile. */
        const val EXTRA_PROFILE_ID = "profile_id"

        private const val CHANNEL_ID = "vpn_status"
        private const val NOTIFICATION_ID = 1
        private const val PROBE_TIMEOUT_MS = 6000L
        private val ANSI = Regex("\u001B\\[[0-9;]*m")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mainJob: Job? = null

    private val boxLock = Any()
    private var box: BoxService? = null
    private var tunPfd: ParcelFileDescriptor? = null
    @Volatile
    private var local: LocalProxy? = null

    private lateinit var connectivity: ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastInterfaceName: String? = null

    /** Signals "the phone's network changed, re-check the connection soon". */
    private val recheck = Channel<Unit>(Channel.CONFLATED)

    // ---------------------------------------------------------------- Service

    override fun onCreate() {
        super.onCreate()
        connectivity = getSystemService(ConnectivityManager::class.java)
        ProfileStore.init(this)
        NetworkMemory.init(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                goForeground("Connecting...")
                connect(intent.getStringExtra(EXTRA_PROFILE_ID)?.takeIf { it.isNotEmpty() })
            }
            ACTION_DISCONNECT -> disconnect()
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        // The user turned the VPN off in Android settings, or another VPN took over.
        VpnStatus.log("VPN permission revoked by the system")
        disconnect()
    }

    override fun onDestroy() {
        scope.coroutineContext[Job]?.cancel()
        stopBox()
        if (VpnStatus.state.value !is VpnState.Failed) {
            VpnStatus.set(VpnState.Disconnected)
        }
        super.onDestroy()
    }

    // ------------------------------------------------------- Connect / session

    private fun connect(selectedId: String?) {
        val previous = mainJob
        mainJob = scope.launch {
            previous?.cancelAndJoin()
            withContext(Dispatchers.IO) { stopBox() }
            runSession(selectedId)
        }
    }

    private fun disconnect() {
        val previous = mainJob
        mainJob = scope.launch {
            previous?.cancelAndJoin()
            withContext(Dispatchers.IO) { stopBox() }
            VpnStatus.log("Disconnected")
            VpnStatus.set(VpnState.Disconnected)
            leaveForeground()
        }
    }

    private suspend fun runSession(selectedId: String?) {
        val smart = selectedId == null
        val all = ProfileStore.profiles.value
        if (all.isEmpty()) {
            fail("Add a profile first")
            return
        }
        var networkKey = NetworkKey.current(this)
        var order: List<Profile> = if (smart) {
            NetworkMemory.order(networkKey, all)
        } else {
            all.filter { it.id == selectedId }
        }
        if (order.isEmpty()) {
            fail("Profile not found")
            return
        }
        VpnStatus.log("Network: $networkKey, ${order.size} profile(s) to try")

        while (true) {
            val connected = connectLoop(order, networkKey)
            if (connected == null) {
                withContext(Dispatchers.IO) { stopBox() }
                fail(
                    if (order.size == 1) "Could not connect with this profile"
                    else "None of the ${order.size} profiles worked on this network",
                )
                return
            }

            watchConnection(connected)

            // The connection stopped carrying traffic.
            networkKey = NetworkKey.current(this)
            NetworkMemory.record(networkKey, connected.id, false)
            withContext(Dispatchers.IO) { stopBox() }
            if (!smart) {
                fail("Connection lost")
                return
            }
            VpnStatus.log("Connection lost on ${connected.name}, trying the others")
            val ranked = NetworkMemory.order(networkKey, ProfileStore.profiles.value)
            order = ranked.filter { it.id != connected.id } + ranked.filter { it.id == connected.id }
        }
    }

    /** Tries each profile in order. Returns the one that works, or null. */
    private suspend fun connectLoop(candidates: List<Profile>, networkKey: String): Profile? {
        val failedBefore = mutableListOf<Profile>()
        for ((index, profile) in candidates.withIndex()) {
            currentCoroutineContext().ensureActive()
            VpnStatus.set(VpnState.Connecting(profile.name, index + 1, candidates.size))
            updateNotification("Trying ${profile.name} (${index + 1}/${candidates.size})")

            val latency = withContext(Dispatchers.IO) { tryProfile(profile) }
            currentCoroutineContext().ensureActive()

            if (latency != null) {
                failedBefore.forEach { NetworkMemory.record(networkKey, it.id, false) }
                NetworkMemory.record(networkKey, profile.id, true)
                VpnStatus.log("Connected via ${profile.name} (${latency} ms)")
                VpnStatus.set(VpnState.Connected(profile.id, profile.name, latency))
                updateNotification("Connected: ${profile.name}")
                return profile
            }
            failedBefore.add(profile)
            withContext(Dispatchers.IO) { stopBox() }
        }
        return null
    }

    /** Starts the tunnel with this profile and checks traffic. Returns latency in ms, or null. */
    private fun tryProfile(profile: Profile): Long? {
        VpnStatus.log("Trying ${profile.name} [${profile.protocol}]")
        val proxy = LocalProxy(freePort(), randomToken(8), randomToken(20))
        try {
            LibboxSetup.ensure(this)
            val config = ConfigBuilder.build(profile.outbound, proxy, withTun = true, logLevel = "warn")
            val service = Libbox.newService(config, this)
            synchronized(boxLock) { box = service }
            local = proxy
            service.start()
        } catch (e: Throwable) {
            VpnStatus.log("Start failed: ${e.message ?: e.javaClass.simpleName}")
            stopBox()
            return null
        }
        val latency = Prober.probe(proxy, PROBE_TIMEOUT_MS)
        if (latency == null) VpnStatus.log("No traffic through ${profile.name}")
        return latency
    }

    /** Returns when the connection stops working (two failed checks in a row). */
    private suspend fun watchConnection(profile: Profile) {
        var failures = 0
        recheck.tryReceive()
        while (true) {
            val wait = if (failures > 0) 4_000L else 25_000L
            withTimeoutOrNull(wait) { recheck.receive() }
            val proxy = local ?: return
            val latency = withContext(Dispatchers.IO) { Prober.probe(proxy, PROBE_TIMEOUT_MS) }
            if (latency != null) {
                failures = 0
                VpnStatus.set(VpnState.Connected(profile.id, profile.name, latency))
            } else {
                failures++
                VpnStatus.log("Health check failed ($failures/2)")
                if (failures >= 2) return
            }
        }
    }

    private fun stopBox() {
        val (service, pfd) = synchronized(boxLock) {
            val pair = Pair(box, tunPfd)
            box = null
            tunPfd = null
            pair
        }
        local = null
        try {
            service?.close()
        } catch (e: Throwable) {
            VpnStatus.log("Stop error: ${e.message}")
        }
        try {
            pfd?.close()
        } catch (e: Exception) {
            // already closed
        }
    }

    private fun fail(message: String) {
        VpnStatus.log(message)
        VpnStatus.set(VpnState.Failed(message))
        leaveForeground()
    }

    // ----------------------------------------------------------- Notification

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "VPN status", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, SmartVpnService::class.java).setAction(ACTION_DISCONNECT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Smart VPN")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Disconnect", stop)
            .build()
    }

    private fun goForeground(text: String) {
        val notification = buildNotification(text)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun leaveForeground() {
        mainHandler.post {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    // ------------------------------------------------- PlatformInterface (libbox)

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun autoDetectInterfaceControl(fd: Int) {
        // Keeps sing-box's own connections to the server outside the VPN (no loop).
        protect(fd)
    }

    override fun openTun(options: TunOptions): Int {
        if (prepare(this) != null) throw Exception("android: VPN permission is missing")

        val builder = Builder()
            .setSession("Smart VPN")
            .setMtu(options.getMTU())

        var hasV4 = false
        var hasV6 = false
        val addresses4 = options.getInet4Address()
        while (addresses4.hasNext()) {
            val p = addresses4.next()
            builder.addAddress(p.address(), p.prefix())
            hasV4 = true
        }
        val addresses6 = options.getInet6Address()
        while (addresses6.hasNext()) {
            val p = addresses6.next()
            builder.addAddress(p.address(), p.prefix())
            hasV6 = true
        }

        if (options.getAutoRoute()) {
            builder.addDnsServer(options.getDNSServerAddress().getValue())

            val routes4 = options.getInet4RouteAddress()
            if (routes4.hasNext()) {
                while (routes4.hasNext()) {
                    val p = routes4.next()
                    builder.addRoute(p.address(), p.prefix())
                }
            } else if (hasV4) {
                builder.addRoute("0.0.0.0", 0)
            }
            val routes6 = options.getInet6RouteAddress()
            if (routes6.hasNext()) {
                while (routes6.hasNext()) {
                    val p = routes6.next()
                    builder.addRoute(p.address(), p.prefix())
                }
            } else if (hasV6) {
                builder.addRoute("::", 0)
            }

            if (Build.VERSION.SDK_INT >= 33) {
                val exclude4 = options.getInet4RouteExcludeAddress()
                while (exclude4.hasNext()) {
                    val p = exclude4.next()
                    builder.excludeRoute(IpPrefix(InetAddress.getByName(p.address()), p.prefix()))
                }
                val exclude6 = options.getInet6RouteExcludeAddress()
                while (exclude6.hasNext()) {
                    val p = exclude6.next()
                    builder.excludeRoute(IpPrefix(InetAddress.getByName(p.address()), p.prefix()))
                }
            }
        }

        // The app's own traffic (profile checks, subscription downloads) stays outside the tunnel.
        try {
            builder.addDisallowedApplication(packageName)
        } catch (e: Exception) {
            VpnStatus.log("Could not exclude the app from the VPN: ${e.message}")
        }

        val pfd = builder.establish()
            ?: throw Exception("android: VPN was not established (permission revoked?)")
        synchronized(boxLock) { tunPfd = pfd }
        return pfd.fd
    }

    override fun writeLog(message: String) {
        val clean = message.replace(ANSI, "").trim()
        if (clean.isNotEmpty()) VpnStatus.log(clean)
    }

    override fun useProcFS(): Boolean = Build.VERSION.SDK_INT < 29

    override fun findConnectionOwner(
        ipProtocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int,
    ): Int {
        if (Build.VERSION.SDK_INT < 29) throw Exception("android: not supported on this version")
        val uid = connectivity.getConnectionOwnerUid(
            ipProtocol,
            InetSocketAddress(sourceAddress, sourcePort),
            InetSocketAddress(destinationAddress, destinationPort),
        )
        if (uid == Process.INVALID_UID) throw Exception("android: connection owner not found")
        return uid
    }

    override fun packageNameByUid(uid: Int): String {
        val packages = packageManager.getPackagesForUid(uid)
        return packages?.firstOrNull() ?: throw Exception("android: package not found")
    }

    override fun uidByPackageName(packageName: String): Int {
        return try {
            packageManager.getApplicationInfo(packageName, 0).uid
        } catch (e: Exception) {
            throw Exception("android: package not found")
        }
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        closeDefaultInterfaceMonitor(listener)

        // Tell sing-box right away which network is the real one (not the VPN).
        pickBestNetwork()?.let { notifyDefaultInterface(listener, it) }

        // NetworkRequest.Builder() excludes VPN networks by default.
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                notifyDefaultInterface(listener, network)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                notifyDefaultInterface(listener, network)
            }

            override fun onLost(network: Network) {
                val best = pickBestNetwork()
                if (best == null) {
                    lastInterfaceName = null
                    listener.updateDefaultInterface("", -1, false, false)
                } else {
                    notifyDefaultInterface(listener, best)
                }
            }
        }
        networkCallback = callback
        if (Build.VERSION.SDK_INT >= 31) {
            connectivity.registerBestMatchingNetworkCallback(request, callback, mainHandler)
        } else {
            connectivity.requestNetwork(request, callback, mainHandler)
        }
    }

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        networkCallback?.let {
            try {
                connectivity.unregisterNetworkCallback(it)
            } catch (e: Exception) {
                // not registered
            }
        }
        networkCallback = null
    }

    @Suppress("DEPRECATION")
    private fun pickBestNetwork(): Network? {
        val usable = connectivity.allNetworks.filter { network ->
            val caps = connectivity.getNetworkCapabilities(network)
            caps != null &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        return usable.firstOrNull {
            connectivity.getNetworkCapabilities(it)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        } ?: usable.firstOrNull()
    }

    private fun notifyDefaultInterface(listener: InterfaceUpdateListener, network: Network) {
        val properties = connectivity.getLinkProperties(network) ?: return
        val name = properties.interfaceName ?: return
        val index = try {
            NetworkInterface.getByName(name)?.index
        } catch (e: Exception) {
            null
        } ?: return
        val caps = connectivity.getNetworkCapabilities(network)
        val expensive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false
        listener.updateDefaultInterface(name, index, expensive, false)
        if (lastInterfaceName != null && lastInterfaceName != name) {
            recheck.trySend(Unit)
        }
        lastInterfaceName = name
    }

    @Suppress("DEPRECATION")
    override fun getInterfaces(): NetworkInterfaceIterator {
        val javaInterfaces = try {
            NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        val result = mutableListOf<BoxNetworkInterface>()
        for (network in connectivity.allNetworks) {
            val properties = connectivity.getLinkProperties(network) ?: continue
            val caps = connectivity.getNetworkCapabilities(network) ?: continue
            val name = properties.interfaceName ?: continue
            val javaIf = javaInterfaces.firstOrNull { it.name == name } ?: continue

            val item = BoxNetworkInterface()
            item.setName(name)
            item.setIndex(javaIf.index)
            try {
                item.setMTU(javaIf.mtu)
            } catch (e: Exception) {
                // keep default
            }
            item.setDNSServer(
                StringArray(properties.dnsServers.mapNotNull { it.hostAddress?.substringBefore('%') }),
            )
            item.setType(
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Libbox.InterfaceTypeCellular
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Libbox.InterfaceTypeEthernet
                    else -> Libbox.InterfaceTypeOther
                },
            )
            item.setAddresses(
                StringArray(
                    javaIf.interfaceAddresses.mapNotNull { address ->
                        val host = address.address.hostAddress?.substringBefore('%') ?: return@mapNotNull null
                        "$host/${address.networkPrefixLength}"
                    },
                ),
            )
            var flags = 0
            try {
                if (javaIf.isUp) flags = flags or OsConstants.IFF_UP or OsConstants.IFF_RUNNING
                if (javaIf.isLoopback) flags = flags or OsConstants.IFF_LOOPBACK
                if (javaIf.isPointToPoint) flags = flags or OsConstants.IFF_POINTOPOINT
                if (javaIf.supportsMulticast()) flags = flags or OsConstants.IFF_MULTICAST
            } catch (e: Exception) {
                // keep what we have
            }
            item.setFlags(flags)
            item.setMetered(!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
            result.add(item)
        }
        return InterfaceArray(result)
    }

    override fun underNetworkExtension(): Boolean = false

    override fun includeAllNetworks(): Boolean = false

    override fun readWIFIState(): WIFIState? = null

    override fun clearDNSCache() {
        // Nothing to do on Android.
    }

    override fun sendNotification(notification: BoxNotification) {
        // Not used.
    }

    // ---------------------------------------------------------------- Helpers

    private class StringArray(items: List<String>) : StringIterator {
        private val size = items.size
        private val iterator = items.iterator()
        override fun len(): Int = size
        override fun hasNext(): Boolean = iterator.hasNext()
        override fun next(): String = iterator.next()
    }

    private class InterfaceArray(items: List<BoxNetworkInterface>) : NetworkInterfaceIterator {
        private val iterator = items.iterator()
        override fun hasNext(): Boolean = iterator.hasNext()
        override fun next(): BoxNetworkInterface = iterator.next()
    }

    private fun freePort(): Int =
        ServerSocket(0, 0, InetAddress.getByName("127.0.0.1")).use { it.localPort }

    private fun randomToken(length: Int): String {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        val random = SecureRandom()
        return buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }

    private object LibboxSetup {
        private var done = false

        @Synchronized
        fun ensure(context: Context) {
            if (done) return
            val base = File(context.filesDir, "singbox").apply { mkdirs() }
            val work = File(base, "work").apply { mkdirs() }
            val temp = File(context.cacheDir, "singbox").apply { mkdirs() }
            val options = SetupOptions()
            options.setBasePath(base.path)
            options.setWorkingPath(work.path)
            options.setTempPath(temp.path)
            // Works around a Go runtime bug on Android 7.x-8.x
            options.setFixAndroidStack(Build.VERSION.SDK_INT in 24..27)
            Libbox.setup(options)
            done = true
        }
    }
}
