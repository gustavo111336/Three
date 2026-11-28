package com.example.network

import android.util.Log
import com.example.model.CoopPlayerState
import com.example.model.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

/**
 * Real-time LAN (Wi-Fi / Hotspot) Multiplayer Sync Engine using Room Code discovery (UDP broadcast)
 * and TCP socket state replication. Designed cleanly behind an interface so cloud backends can also plug in.
 */
class LanMultiplayerManager {
    companion object {
        const val UDP_DISCOVERY_PORT = 39812
        const val TCP_GAME_PORT = 39813
    }

    private var hostJob: Job? = null
    private var broadcastJob: Job? = null
    private var clientJob: Job? = null
    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var writer: PrintWriter? = null

    fun getLocalIpAddress(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun startHost(
        scope: CoroutineScope,
        roomCode: String,
        onPeerConnected: (String) -> Unit,
        onRemotePacket: (CoopPlayerState, Boolean?, Boolean?, String?) -> Unit,
        onDisconnected: () -> Unit
    ) {
        stop()

        // 1. UDP Room Code Discovery Beacon
        broadcastJob = scope.launch(Dispatchers.IO) {
            var udpSocket: DatagramSocket? = null
            try {
                udpSocket = DatagramSocket().apply { broadcast = true }
                val payload = "TOAM_ROOM:$roomCode".toByteArray()
                val broadcastAddr = InetAddress.getByName("255.255.255.255")
                while (isActive) {
                    try {
                        val packet = DatagramPacket(payload, payload.size, broadcastAddr, UDP_DISCOVERY_PORT)
                        udpSocket.send(packet)
                    } catch (_: Exception) {}
                    delay(1200)
                }
            } catch (e: Exception) {
                Log.w("LanMultiplayer", "UDP beacon error: ${e.message}")
            } finally {
                try { udpSocket?.close() } catch (_: Exception) {}
            }
        }

        // 2. TCP Game Sync Server
        hostJob = scope.launch(Dispatchers.IO) {
            try {
                serverSocket = ServerSocket(TCP_GAME_PORT)
                while (isActive) {
                    val socket = serverSocket?.accept() ?: break
                    clientSocket = socket
                    writer = PrintWriter(socket.getOutputStream(), true)
                    onPeerConnected(socket.inetAddress.hostAddress ?: "Amigo LAN")

                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    while (isActive && !socket.isClosed) {
                        val line = reader.readLine() ?: break
                        parsePacket(line, onRemotePacket)
                    }
                    onDisconnected()
                }
            } catch (e: Exception) {
                Log.w("LanMultiplayer", "Host server closed: ${e.message}")
            }
        }
    }

    fun joinRoom(
        scope: CoroutineScope,
        roomCode: String,
        manualIp: String,
        onConnected: (String) -> Unit,
        onRemotePacket: (CoopPlayerState, Boolean?, Boolean?, String?) -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        clientJob = scope.launch(Dispatchers.IO) {
            try {
                var targetIp = manualIp.trim()
                if (targetIp.isEmpty()) {
                    // Try UDP discovery for 4.5 seconds
                    targetIp = discoverHostByCode(roomCode) ?: ""
                }
                if (targetIp.isEmpty()) {
                    onError("Sala $roomCode não encontrada na rede Wi-Fi. Digite o IP do Host ou conecte na mesma rede.")
                    return@launch
                }

                val socket = Socket(targetIp, TCP_GAME_PORT)
                clientSocket = socket
                writer = PrintWriter(socket.getOutputStream(), true)
                onConnected(targetIp)

                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    parsePacket(line, onRemotePacket)
                }
            } catch (e: Exception) {
                onError("Falha ao conectar: ${e.localizedMessage ?: "Erro de rede"}")
            }
        }
    }

    private fun discoverHostByCode(roomCode: String): String? {
        var udp: DatagramSocket? = null
        return try {
            udp = DatagramSocket(UDP_DISCOVERY_PORT).apply {
                soTimeout = 4500
                reuseAddress = true
            }
            val buf = ByteArray(256)
            val deadline = System.currentTimeMillis() + 4500
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                udp.receive(pkt)
                val msg = String(pkt.data, 0, pkt.length)
                if (msg == "TOAM_ROOM:$roomCode") {
                    return pkt.address.hostAddress
                }
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            try { udp?.close() } catch (_: Exception) {}
        }
    }

    fun sendStateUpdate(
        scope: CoroutineScope,
        x: Float,
        y: Float,
        yaw: Float,
        room: Room,
        isHiding: Boolean,
        isAlive: Boolean,
        doorClosed: Boolean,
        fridgeRaided: Boolean,
        chatLine: String? = null
    ) {
        val w = writer ?: return
        val safeChat = chatLine?.replace("|", " ")?.replace("\n", " ") ?: ""
        val packet = "SYNC|$x|$y|$yaw|${room.name}|$isHiding|$isAlive|$doorClosed|$fridgeRaided|$safeChat"
        scope.launch(Dispatchers.IO) {
            try {
                w.println(packet)
            } catch (_: Exception) {}
        }
    }

    private fun parsePacket(
        line: String,
        onRemotePacket: (CoopPlayerState, Boolean?, Boolean?, String?) -> Unit
    ) {
        if (!line.startsWith("SYNC|")) return
        val parts = line.split("|")
        if (parts.size < 9) return
        val x = parts[1].toFloatOrNull() ?: return
        val y = parts[2].toFloatOrNull() ?: return
        val yaw = parts[3].toFloatOrNull() ?: 0f
        val room = Room.entries.firstOrNull { it.name == parts[4] } ?: Room.BEDROOM
        val hiding = parts[5].toBooleanStrictOrNull() ?: false
        val alive = parts[6].toBooleanStrictOrNull() ?: true
        val door = parts[7].toBooleanStrictOrNull()
        val fridge = parts[8].toBooleanStrictOrNull()
        val chat = parts.getOrNull(9)?.takeIf { it.isNotBlank() }

        onRemotePacket(
            CoopPlayerState(
                id = "P2",
                name = "Gustavo (Coop)",
                x = x,
                y = y,
                yaw = yaw,
                room = room,
                isHiding = hiding,
                isAlive = alive,
                lastAction = if (hiding) "Escondido" else room.title
            ),
            door,
            fridge,
            chat
        )
    }

    fun stop() {
        broadcastJob?.cancel()
        hostJob?.cancel()
        clientJob?.cancel()
        try { writer?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        try { serverSocket?.close() } catch (_: Exception) {}
        writer = null
        clientSocket = null
        serverSocket = null
    }
}
