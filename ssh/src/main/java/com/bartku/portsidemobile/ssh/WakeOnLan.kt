package com.bartku.portsidemobile.ssh

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MagicPacket {
    fun build(macAddress: String): ByteArray {
        val mac = parseMac(macAddress) ?: throw IllegalArgumentException("Invalid MAC address: $macAddress")
        val packet = ByteArray(6 + 16 * 6)
        for (index in 0 until 6) packet[index] = 0xFF.toByte()
        for (repetition in 0 until 16) {
            val offset = 6 + repetition * 6
            for (byteIndex in 0 until 6) {
                packet[offset + byteIndex] = mac[byteIndex]
            }
        }
        return packet
    }

    fun parseMac(macAddress: String): ByteArray? {
        val parts = macAddress.trim().split(':', '-')
        if (parts.size != 6) return null
        val result = ByteArray(6)
        for ((index, part) in parts.withIndex()) {
            if (part.length != 2 || part.any { it.digitToIntOrNull(16) == null }) return null
            result[index] = part.toInt(16).toByte()
        }
        return result
    }
}

interface WakeOnLanGateway {
    suspend fun send(macAddress: String, broadcastAddress: String, port: Int)
}

class WakeOnLanSender(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : WakeOnLanGateway {
    override suspend fun send(macAddress: String, broadcastAddress: String, port: Int) {
        withContext(ioDispatcher) {
            val packetBytes = MagicPacket.build(macAddress)
            val target = InetAddress.getByName(broadcastAddress)
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(packetBytes, packetBytes.size, target, port)
                socket.send(packet)
            }
        }
    }
}
