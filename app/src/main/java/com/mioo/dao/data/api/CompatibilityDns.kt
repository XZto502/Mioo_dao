package com.mioo.dao.data.api

import okhttp3.Dns
import java.net.InetAddress
import java.net.UnknownHostException

/** 仅改变官方 API 的解析结果；请求域名、SNI 和证书验证均保持原样。 */
class CompatibilityDns(
    private val enabled: () -> Boolean,
    private val secureResolversProvider: () -> List<Dns>,
    private val system: Dns = Dns.SYSTEM,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 }
) : Dns {
    constructor(
        enabled: () -> Boolean,
        secureResolvers: List<Dns>,
        system: Dns = Dns.SYSTEM,
        now: () -> Long = { System.nanoTime() / 1_000_000 }
    ) : this(enabled, { secureResolvers }, system, now)

    @Volatile
    private var cached: Pair<Long, List<InetAddress>>? = null
    private val dohLock = Any()
    private val lazyResolvers: List<Dns> by lazy(LazyThreadSafetyMode.NONE) { secureResolversProvider() }

    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname != API_HOST || !enabled()) return system.lookup(hostname)
        cached?.let { if (now() - it.first < 60_000) return it.second }
        synchronized(dohLock) {
            if (!enabled()) return system.lookup(hostname)
            cached?.let { if (now() - it.first < 60_000) return it.second }
            for (resolver in lazyResolvers) {
                if (!enabled()) return system.lookup(hostname)
                try {
                    val result = resolver.lookup(hostname)
                    if (result.isNotEmpty()) {
                        val addresses = result.distinct()
                        cached = now() to addresses
                        return addresses
                    }
                } catch (_: UnknownHostException) {
                    // 一个加密解析服务不可达时尝试另一个，最后回退系统解析。
                }
            }
        }
        return system.lookup(hostname)
    }

    companion object { const val API_HOST = "api.nmb.best" }
}
