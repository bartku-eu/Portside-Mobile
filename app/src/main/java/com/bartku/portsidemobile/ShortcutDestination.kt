package com.bartku.portsidemobile

import android.net.Uri

enum class ShortcutDestination {
    SSH,
    SFTP,
    ACTIVE_SSH,
    ACTIVE_SFTP;

    companion object {
        const val URI_SSH = "portside://sessions"
        const val URI_SFTP = "portside://files"
        const val URI_ACTIVE_SSH = "portside://terminal/active"
        const val URI_ACTIVE_SFTP = "portside://files/active"

        fun parse(uri: Uri?): ShortcutDestination? = when (uri?.toString()) {
            URI_SSH -> SSH
            URI_SFTP -> SFTP
            URI_ACTIVE_SSH -> ACTIVE_SSH
            URI_ACTIVE_SFTP -> ACTIVE_SFTP
            else -> null
        }
    }
}
