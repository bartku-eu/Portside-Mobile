package com.bartku.portsidemobile.ssh

import org.junit.Assert.assertEquals
import org.junit.Test

class UnixPermissionsTest {
    @Test
    fun formatsCommonUnixModes() {
        assertEquals("rw-r--r--", UnixPermissions.format(0b110100100))
        assertEquals("rwxr-xr-x", UnixPermissions.format(0b111101101))
        assertEquals("rw-------", UnixPermissions.format(0b110000000))
        assertEquals("---------", UnixPermissions.format(0))
    }

    @Test
    fun ignoresFileTypeBits() {
        assertEquals("rwxr-xr-x", UnixPermissions.format(0x81ED))
    }
}
