package com.bartku.portsidemobile.ssh

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WakeOnLanTest {
    @Test
    fun buildsMagicPacketWithSixPrefixBytesAndSixteenMacRepetitions() {
        val packet = MagicPacket.build("01:02:03:04:05:06")

        assertEquals(102, packet.size)
        for (index in 0 until 6) assertEquals(0xFF.toByte(), packet[index])
        for (repetition in 0 until 16) {
            val offset = 6 + repetition * 6
            assertArrayEquals(
                byteArrayOf(1, 2, 3, 4, 5, 6),
                packet.copyOfRange(offset, offset + 6),
            )
        }
    }

    @Test
    fun rejectsMalformedMacAddress() {
        assertThrows(IllegalArgumentException::class.java) {
            MagicPacket.build("01:02:03:04:05")
        }
    }

    @Test
    fun sendsPacketOverUdpToConfiguredAddressAndPort() = runBlocking {
        val receiver = DatagramSocket(0, InetAddress.getByName("127.0.0.1"))
        receiver.soTimeout = 3_000
        try {
            WakeOnLanSender().send("01:02:03:04:05:06", "127.0.0.1", receiver.localPort)

            val buffer = ByteArray(102)
            val received = DatagramPacket(buffer, buffer.size)
            receiver.receive(received)

            assertArrayEquals(MagicPacket.build("01:02:03:04:05:06"), received.data.copyOf(received.length))
        } finally {
            receiver.close()
        }
    }
}
