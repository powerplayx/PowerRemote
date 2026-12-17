package com.powerremote.app.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.powerremote.app.data.DiscoveredTv
import java.net.Inet4Address
import java.util.Collections
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Finds Android TV / Google TV boxes that advertise the remote service via
 * mDNS as `_androidtvremote2._tcp`. Manual IP entry remains available for
 * networks where multicast is blocked (guest Wi-Fi, VLANs, repeaters).
 */
class TvDiscovery(private val context: Context) {
    suspend fun discover(timeoutMs: Long = 6_000): List<DiscoveredTv> = withContext(Dispatchers.IO) {
        val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return@withContext emptyList()
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifi?.createMulticastLock("PowerRemoteDiscovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        val queue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val seen = Collections.synchronizedSet(HashSet<String>())
        val found = LinkedHashMap<String, DiscoveredTv>()
        var listener: NsdManager.DiscoveryListener? = null

        val worker = launch {
            for (service in queue) {
                try {
                    val resolved = withTimeoutOrNull(2_000) { resolve(nsd, service) } ?: continue
                    val address = resolved.host as? Inet4Address ?: continue
                    val host = address.hostAddress?.substringBefore('%') ?: continue
                    val name = resolved.serviceName?.trim().orEmpty().ifBlank { "Android TV" }
                    val attributes = runCatching { resolved.attributes }.getOrNull().orEmpty()
                    val bt = attributes.entries
                        .firstOrNull { it.key.equals("bt", ignoreCase = true) }
                        ?.value
                        ?.let { runCatching { String(it, Charsets.UTF_8).trim() }.getOrDefault("") }
                        .orEmpty()
                    synchronized(found) {
                        val existing = found[host]
                        if (existing == null) {
                            found[host] = DiscoveredTv(name = name, host = host, btId = bt)
                        } else if (existing.btId.isBlank() && bt.isNotBlank()) {
                            found[host] = existing.copy(btId = bt)
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.d(TAG, "Could not resolve TV service", error)
                }
            }
        }

        try {
            val discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) = Unit
                override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                    val info = serviceInfo ?: return
                    if (seen.add(info.serviceName.orEmpty())) queue.trySend(info)
                }
                override fun onServiceLost(serviceInfo: NsdServiceInfo?) = Unit
                override fun onDiscoveryStopped(serviceType: String?) = Unit
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                    Log.w(TAG, "mDNS discovery failed to start ($errorCode)")
                    runCatching { nsd.stopServiceDiscovery(this) }
                }
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
            }
            listener = discoveryListener
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            delay(timeoutMs)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "mDNS discovery unavailable", error)
        } finally {
            listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
            queue.close()
            if (isActive) {
                withTimeoutOrNull(2_400) { worker.join() } ?: worker.cancel()
            }
            runCatching { multicastLock?.release() }
        }
        synchronized(found) { found.values.toList() }
    }

    private suspend fun resolve(nsd: NsdManager, info: NsdServiceInfo): NsdServiceInfo? =
        suspendCancellableCoroutine { continuation ->
            try {
                nsd.resolveService(
                    info,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
                            if (continuation.isActive) continuation.resume(null)
                        }

                        override fun onServiceResolved(serviceInfo: NsdServiceInfo?) {
                            if (continuation.isActive) continuation.resume(serviceInfo)
                        }
                    },
                )
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resume(null)
            }
        }

    private companion object {
        const val TAG = "TvDiscovery"

        // NsdManager expects the type without the .local suffix and with a trailing dot.
        const val SERVICE_TYPE = "_androidtvremote2._tcp."
    }
}
