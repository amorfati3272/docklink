package com.example.core.network

import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Shared OkHttpClient instances with live Tailnet proxy routing support so `HomeServerClient`,
 * Sunshine/Moonlight API calls, and Tailscale Serve endpoints automatically route through
 * DockLink's embedded Tailnet proxy when active, without leaking connection pools.
 */
object DockHttpClients {

    data class ProxyConfig(
        val host: String,
        val port: Int,
        val type: Proxy.Type
    )

    private val activeTailnetProxy = AtomicReference<ProxyConfig?>(null)

    private val tailnetProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> {
            val cfg = activeTailnetProxy.get() ?: return listOf(Proxy.NO_PROXY)
            val host = uri?.host?.lowercase().orEmpty()
            if (isTailnetHost(host)) {
                return listOf(Proxy(cfg.type, InetSocketAddress.createUnresolved(cfg.host, cfg.port)))
            }
            return listOf(Proxy.NO_PROXY)
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
    }

    fun setTailnetProxy(host: String, port: Int, type: Proxy.Type = Proxy.Type.HTTP) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank() || port !in 1..65535) {
            clearTailnetProxy()
            return
        }
        activeTailnetProxy.set(ProxyConfig(cleanHost, port, type))
    }

    fun clearTailnetProxy() {
        activeTailnetProxy.set(null)
    }

    fun currentTailnetProxy(): ProxyConfig? = activeTailnetProxy.get()

    fun isTailnetHost(host: String): Boolean {
        val clean = host.trim().lowercase().removeSurrounding("[", "]")
        if (clean.isBlank()) return false
        if (clean.endsWith(".ts.net")) return true
        if (clean.startsWith("fd7a:115c:a1e0:")) return true
        if (clean.startsWith("100.")) {
            val parts = clean.split('.')
            val second = parts.getOrNull(1)?.toIntOrNull()
            if (parts.size == 4 && second != null && second in 64..127) return true
        }
        return false
    }

    val shared: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxySelector(tailnetProxySelector)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
