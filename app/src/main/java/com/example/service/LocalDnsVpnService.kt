package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.FocusFlowApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.WebsiteListType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

object VpnBlockerStatus {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _blockedQueryCount = MutableStateFlow(0)
    val blockedQueryCount: StateFlow<Int> = _blockedQueryCount.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    fun incrementBlocked() {
        _blockedQueryCount.value += 1
    }
}

class LocalDnsVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var vpnInterface: ParcelFileDescriptor? = null

    @Volatile
    private var blockedDomains: Set<String> = emptySet()

    @Volatile
    private var allowedDomains: Set<String> = emptySet()

    @Volatile
    private var running = false

    override fun onCreate() {
        super.onCreate()
        val app = application as FocusFlowApplication
        scope.launch {
            app.repository.websiteRules.collectLatest { rules ->
                val enabled = rules.filter { it.isEnabled }
                blockedDomains = enabled
                    .filter { it.listType == WebsiteListType.BLOCK.name }
                    .map { it.domain.lowercase() }
                    .toSet()
                allowedDomains = enabled
                    .filter { it.listType == WebsiteListType.ALLOW.name }
                    .map { it.domain.lowercase() }
                    .toSet()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }
        startVpn()
        return START_STICKY
    }

    private fun startVpn() {
        if (running) return
        val builder = Builder()
            .setSession("FocusFlow Local DNS Blocker")
            .addAddress("10.89.0.1", 32)
            .addDnsServer("10.89.0.2")
            .addRoute("10.89.0.2", 32)

        runCatching { builder.addDisallowedApplication(packageName) }

        vpnInterface = builder.establish() ?: run {
            stopSelf()
            return
        }

        running = true
        VpnBlockerStatus.setRunning(true)
        promoteForeground()

        val fd = vpnInterface!!.fileDescriptor
        scope.launch {
            val input = FileInputStream(fd)
            val output = FileOutputStream(fd)
            val packet = ByteBuffer.allocate(32767)

            while (running) {
                val length = runCatching { input.read(packet.array()) }.getOrDefault(-1)
                if (length <= 0) {
                    if (!running) break
                    continue
                }
                val data = packet.array().copyOf(length)
                handleIpPacket(data, output)
                packet.clear()
            }
        }
    }

    private fun handleIpPacket(ipPacket: ByteArray, output: FileOutputStream) {
        if (ipPacket.size < 28) return
        val version = (ipPacket[0].toInt() ushr 4) and 0xF
        if (version != 4) return
        val ihl = (ipPacket[0].toInt() and 0xF) * 4
        val protocol = ipPacket[9].toInt() and 0xFF
        if (protocol != 17 || ipPacket.size < ihl + 8) return // UDP only

        val dstPort = ((ipPacket[ihl + 2].toInt() and 0xFF) shl 8) or (ipPacket[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return

        val udpPayloadOffset = ihl + 8
        val dnsPayload = ipPacket.copyOfRange(udpPayloadOffset, ipPacket.size)
        val domain = extractDnsQueryDomain(dnsPayload)?.lowercase()

        val responseDns = if (domain != null && isDomainBlocked(domain)) {
            VpnBlockerStatus.incrementBlocked()
            buildNxDomainResponse(dnsPayload)
        } else {
            forwardDnsQuery(dnsPayload)
        }

        if (responseDns != null) {
            val replyIp = buildUdpIpReply(ipPacket, ihl, responseDns)
            synchronized(output) {
                runCatching { output.write(replyIp) }
            }
        }
    }

    internal fun isDomainBlocked(domain: String): Boolean {
        if (allowedDomains.any { domain == it || domain.endsWith(".$it") }) return false
        return blockedDomains.any { domain == it || domain.endsWith(".$it") }
    }

    private fun forwardDnsQuery(dnsQuery: ByteArray): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 2500
                val upstream = InetAddress.getByName("1.1.1.1")
                socket.send(DatagramPacket(dnsQuery, dnsQuery.size, upstream, 53))
                val buf = ByteArray(4096)
                val reply = DatagramPacket(buf, buf.size)
                socket.receive(reply)
                buf.copyOf(reply.length)
            }
        }.getOrNull()
    }

    private fun extractDnsQueryDomain(dns: ByteArray): String? {
        if (dns.size < 13) return null
        val labels = mutableListOf<String>()
        var idx = 12
        while (idx < dns.size) {
            val len = dns[idx].toInt() and 0xFF
            if (len == 0) break
            if (idx + 1 + len > dns.size) return null
            labels.add(String(dns, idx + 1, len, Charsets.UTF_8))
            idx += 1 + len
        }
        return if (labels.isEmpty()) null else labels.joinToString(".")
    }

    private fun buildNxDomainResponse(query: ByteArray): ByteArray {
        val resp = query.copyOf()
        if (resp.size >= 4) {
            resp[2] = (0x81).toByte() // Response, recursion desired
            resp[3] = (0x83).toByte() // Recursion available + NXDOMAIN (RCODE=3)
            resp[6] = 0
            resp[7] = 0
        }
        return resp
    }

    private fun buildUdpIpReply(reqIp: ByteArray, ihl: Int, dnsResp: ByteArray): ByteArray {
        val totalLen = 20 + 8 + dnsResp.size
        val out = ByteArray(totalLen)
        out[0] = 0x45
        out[1] = 0
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        out[4] = 0
        out[5] = 1
        out[6] = 0x40
        out[7] = 0
        out[8] = 64
        out[9] = 17
        // Swap src and dst IP
        System.arraycopy(reqIp, 16, out, 12, 4)
        System.arraycopy(reqIp, 12, out, 16, 4)
        val ipSum = ipv4Checksum(out, 0, 20)
        out[10] = ((ipSum ushr 8) and 0xFF).toByte()
        out[11] = (ipSum and 0xFF).toByte()

        // Swap UDP ports
        out[20] = reqIp[ihl + 2]
        out[21] = reqIp[ihl + 3]
        out[22] = reqIp[ihl]
        out[23] = reqIp[ihl + 1]
        val udpLen = 8 + dnsResp.size
        out[24] = ((udpLen ushr 8) and 0xFF).toByte()
        out[25] = (udpLen and 0xFF).toByte()
        out[26] = 0
        out[27] = 0
        System.arraycopy(dnsResp, 0, out, 28, dnsResp.size)
        return out
    }

    private fun ipv4Checksum(buf: ByteArray, offset: Int, len: Int): Int {
        var sum = 0L
        var i = offset
        while (i < offset + len) {
            val high = buf[i].toInt() and 0xFF
            val low = if (i + 1 < offset + len) buf[i + 1].toInt() and 0xFF else 0
            sum += (high shl 8) or low
            i += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv().toInt() and 0xFFFF
    }

    private fun promoteForeground() {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, FocusFlowApplication.CHANNEL_VPN_GUARD)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("FocusFlow Website Filter Active")
            .setContentText("Filtering blocked domains locally on-device.")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(3001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(3001, notification)
        }
    }

    private fun stopVpn() {
        running = false
        VpnBlockerStatus.setRunning(false)
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopVpn()
        scope.cancel()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_LOCAL_VPN"
        const val ACTION_STOP = "com.example.action.STOP_LOCAL_VPN"

        fun start(context: Context) {
            val intent = Intent(context, LocalDnsVpnService::class.java).apply { action = ACTION_START }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocalDnsVpnService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
