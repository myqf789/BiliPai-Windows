package com.android.purebilibili.feature.cast

import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketException

/**
 * Manual SSDP discovery for DLNA MediaRenderer devices (Android Wi-Fi/Ethernet & Desktop NetworkInterface).
 */
object SsdpDiscovery {
    private const val TAG = "SsdpDiscovery"

    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val DEFAULT_TIMEOUT_MS = 8_000
    private const val RESEND_INTERVAL_MS = 1_500L
    private const val RECEIVE_SLICE_MS = 800

    internal fun buildSearchPayload(searchTarget: String): String = """
        M-SEARCH * HTTP/1.1
        HOST: 239.255.255.250:1900
        MAN: "ssdp:discover"
        MX: 2
        ST: $searchTarget

    """.trimIndent().replace("\n", "\r\n") + "\r\n\r\n"

    data class SsdpDevice(
        val location: String,
        val server: String,
        val usn: String,
        val st: String
    )

    suspend fun discover(
        context: PlatformContext = AppRuntimeContext.require(),
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        onDevice: (SsdpDevice) -> Unit = {},
    ): List<SsdpDevice> = withContext(Dispatchers.IO) {
        val devices = LinkedHashMap<String, SsdpDevice>()
        val emittedDevices = LinkedHashMap<String, SsdpDevice>()
        var socket: MulticastSocket? = null
        var multicastLock: AutoCloseable? = null

        try {
            Logger.i(TAG, "📺 [DLNA] Starting SSDP discovery (timeout: ${timeoutMs}ms)")
            multicastLock = SsdpPlatformNetwork.acquireMulticastLock(context)

            val binding = SsdpPlatformNetwork.resolveLocalNetworkBinding(context)
            Logger.i(
                TAG,
                "📺 [DLNA] Preferred local network transport=${binding.transportLabel}, " +
                    "ip=${binding.ipv4Address?.hostAddress ?: "n/a"}, " +
                    "iface=${binding.networkInterface?.displayName ?: "n/a"}"
            )

            if (binding.transportLabel == "none") {
                Logger.w(TAG, "📺 [DLNA] No LAN/Ethernet/Wi-Fi network available; SSDP cannot reach LAN devices")
            }

            socket = openDiscoverySocket(binding)
            val multicastAddress = InetAddress.getByName(SSDP_ADDRESS)
            val joinedInterface = binding.networkInterface
            joinSsdpGroup(socket, multicastAddress, joinedInterface)

            Logger.d(TAG, "📺 [DLNA] Socket bound to local port ${socket.localPort}")

            val payloads = resolveSsdpSearchPayloads()
            val startTime = System.currentTimeMillis()
            var nextSendAt = 0L
            var sendRounds = 0
            var responseCount = 0

            while (System.currentTimeMillis() - startTime < timeoutMs) {
                currentCoroutineContext().ensureActive()
                val now = System.currentTimeMillis()

                if (now >= nextSendAt) {
                    sendMSearch(socket, multicastAddress, payloads)
                    sendRounds++
                    nextSendAt = now + RESEND_INTERVAL_MS
                    Logger.i(
                        TAG,
                        "📺 [DLNA] M-SEARCH round $sendRounds (${payloads.size} targets)"
                    )
                }

                val remaining = (timeoutMs - (System.currentTimeMillis() - startTime))
                    .toInt()
                    .coerceAtLeast(1)
                socket.soTimeout = remaining.coerceAtMost(RECEIVE_SLICE_MS)

                try {
                    val buffer = ByteArray(4096)
                    val responsePacket = DatagramPacket(buffer, buffer.size)
                    socket.receive(responsePacket)
                    responseCount++

                    val response = String(responsePacket.data, 0, responsePacket.length)
                    val device = parseResponse(response)
                    if (device != null) {
                        val previous = emittedDevices[device.location]
                        val preferred = preferSsdpDeviceAdvertisement(previous, device)
                        if (previous != preferred) {
                            emittedDevices[device.location] = preferred
                            onDevice(preferred)
                        }
                        val key = device.usn.ifBlank { device.location }
                        if (key.isNotBlank() && key !in devices) {
                            devices[key] = device
                            Logger.i(
                                TAG,
                                "📺 [DLNA] Found device: server=${device.server.take(50)}, " +
                                    "type=${device.st.substringAfterLast(':')}"
                            )
                        }
                    }
                } catch (_: java.net.SocketTimeoutException) {
                    // slice timeout; continue until total timeout
                }
            }

            val elapsed = System.currentTimeMillis() - startTime
            Logger.i(
                TAG,
                "📺 [DLNA] Discovery completed in ${elapsed}ms: " +
                    "rounds=$sendRounds, responses=$responseCount, unique=${devices.size}"
            )
            leaveSsdpGroup(socket, multicastAddress, joinedInterface)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e(TAG, "📺 [DLNA] Discovery error: ${e.javaClass.simpleName} - ${e.message}")
        } finally {
            runCatching { socket?.close() }
            runCatching { multicastLock?.close() }
        }

        devices.values.toList()
    }

    private fun openDiscoverySocket(binding: SsdpLocalNetworkBinding): MulticastSocket {
        val socket = MulticastSocket(null)
        socket.reuseAddress = true
        socket.broadcast = true
        socket.timeToLive = 4

        binding.bindSocket(socket)

        try {
            socket.bind(InetSocketAddress(SSDP_PORT))
        } catch (_: java.net.BindException) {
            Logger.w(TAG, "📺 [DLNA] SSDP port unavailable; using an ephemeral port")
            socket.bind(InetSocketAddress(0))
        }
        Logger.i(TAG, "📺 [DLNA] Socket bound to wildcard local port ${socket.localPort}")

        binding.networkInterface?.let { nif ->
            runCatching {
                socket.networkInterface = nif
                Logger.i(TAG, "📺 [DLNA] Multicast out-interface=${nif.displayName}")
            }.onFailure { error ->
                Logger.w(TAG, "📺 [DLNA] setNetworkInterface failed: ${error.message}")
            }
        }

        return socket
    }

    private fun joinSsdpGroup(
        socket: MulticastSocket,
        group: InetAddress,
        networkInterface: NetworkInterface?,
    ) {
        try {
            if (networkInterface != null) {
                socket.joinGroup(InetSocketAddress(group, SSDP_PORT), networkInterface)
            } else {
                @Suppress("DEPRECATION")
                socket.joinGroup(group)
            }
            Logger.i(TAG, "📺 [DLNA] Joined SSDP multicast group")
        } catch (e: SocketException) {
            Logger.w(TAG, "📺 [DLNA] joinGroup failed (unicast replies may still work): ${e.message}")
        } catch (e: Exception) {
            Logger.w(TAG, "📺 [DLNA] joinGroup failed: ${e.message}")
        }
    }

    private fun leaveSsdpGroup(
        socket: MulticastSocket?,
        group: InetAddress,
        networkInterface: NetworkInterface?,
    ) {
        if (socket == null) return
        runCatching {
            if (networkInterface != null) {
                socket.leaveGroup(InetSocketAddress(group, SSDP_PORT), networkInterface)
            } else {
                @Suppress("DEPRECATION")
                socket.leaveGroup(group)
            }
        }
    }

    private fun sendMSearch(
        socket: MulticastSocket,
        multicastAddress: InetAddress,
        payloads: List<String>,
    ) {
        payloads.forEach { payload ->
            val data = payload.toByteArray(Charsets.UTF_8)
            val packet = DatagramPacket(data, data.size, multicastAddress, SSDP_PORT)
            runCatching { socket.send(packet) }
                .onFailure { error ->
                    Logger.w(TAG, "📺 [DLNA] M-SEARCH send failed: ${error.message}")
                }
        }
    }

    internal fun resolveSsdpSearchPayloads(): List<String> = listOf(
        "urn:schemas-upnp-org:device:MediaRenderer:1",
        "urn:schemas-upnp-org:service:AVTransport:1",
        "upnp:rootdevice",
        "ssdp:all"
    ).map(::buildSearchPayload).distinct()

    internal fun parseResponse(response: String): SsdpDevice? {
        val lines = response.split("\r\n", "\n")
        if (lines.isEmpty()) return null

        var location = ""
        var server = ""
        var usn = ""
        var st = ""
        var nt = ""
        var nts = ""

        for (line in lines.drop(1)) {
            val separator = line.indexOf(':')
            if (separator <= 0) continue
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            when {
                key.equals("LOCATION", ignoreCase = true) -> location = value
                key.equals("SERVER", ignoreCase = true) -> server = value
                key.equals("USN", ignoreCase = true) -> usn = value
                key.equals("ST", ignoreCase = true) -> st = value
                key.equals("NT", ignoreCase = true) -> nt = value
                key.equals("NTS", ignoreCase = true) -> nts = value
            }
        }

        if (!isUsableSsdpDiscoveryMessage(lines.first(), nts)) return null
        if (location.isEmpty()) return null
        if (usn.isEmpty()) {
            usn = location
        }
        val type = st.ifBlank { nt }
        return SsdpDevice(location, server, usn, type)
    }
}
