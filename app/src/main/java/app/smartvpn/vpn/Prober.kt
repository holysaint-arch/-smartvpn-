package app.smartvpn.vpn

import android.os.SystemClock
import app.smartvpn.core.LocalProxy
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * Checks that a profile really carries traffic: sends a tiny HTTPS request
 * through the local proxy that sing-box opens on 127.0.0.1.
 */
object Prober {
    /** An HTTP client that sends everything through the local proxy (so it goes through the VPN server). */
    fun clientThrough(local: LocalProxy?, timeoutMs: Long): OkHttpClient =
        OkHttpClient.Builder()
            .apply {
                // null = no local proxy: the app's own traffic already goes through the tunnel (OpenVPN mode)
                if (local != null) {
                    proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", local.port)))
                    proxyAuthenticator { _, response ->
                        response.request.newBuilder()
                            .header("Proxy-Authorization", Credentials.basic(local.user, local.pass))
                            .build()
                    }
                }
            }
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()

    private val urls = listOf(
        "https://www.gstatic.com/generate_204",
        "https://cp.cloudflare.com/generate_204",
    )

    /** Returns the round-trip time in milliseconds, or null if nothing got through. */
    fun probe(local: LocalProxy?, timeoutMs: Long = 7000): Long? {
        val client = clientThrough(local, timeoutMs)

        for (url in urls) {
            val started = SystemClock.elapsedRealtime()
            try {
                val request = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
                client.newCall(request).execute().use { response ->
                    if (response.code == 204) {
                        return SystemClock.elapsedRealtime() - started
                    }
                }
            } catch (e: Exception) {
                val site = url.substringAfter("://").substringBefore('/')
                VpnStatus.log("probe failed ($site): ${e.javaClass.simpleName}")
            }
        }
        return null
    }
}
