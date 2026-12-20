package com.bartku.portsidemobile.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val groupName: String,
    val address: String,
    val fallbackAddress: String?,
    val fallbackPort: Int? = null,
    val port: Int,
    val username: String,
    val authType: String,
    val secretId: String?,
    val wolEnabled: Boolean,
    val macAddress: String?,
    val broadcastAddress: String,
    val wolPort: Int,
    val relayHostId: Long? = null,
    @ColumnInfo(defaultValue = "'wakeonlan {mac}'")
    val relayCommand: String = "wakeonlan {mac}",
    @ColumnInfo(defaultValue = "'sudo systemctl suspend'")
    val powerSleepCommand: String = "sudo systemctl suspend",
    @ColumnInfo(defaultValue = "'sudo systemctl reboot'")
    val powerRebootCommand: String = "sudo systemctl reboot",
    @ColumnInfo(defaultValue = "'sudo poweroff'")
    val powerPoweroffCommand: String = "sudo poweroff",
)

fun HostEntity.toDomain(): Host = Host(
    id = id,
    name = name,
    groupName = groupName,
    address = address,
    fallbackAddress = fallbackAddress,
    fallbackPort = fallbackPort,
    port = port,
    username = username,
    authType = if (authType == AuthType.PRIVATE_KEY.name) AuthType.PRIVATE_KEY else AuthType.PASSWORD,
    secretId = secretId,
    wolEnabled = wolEnabled,
    macAddress = macAddress,
    broadcastAddress = broadcastAddress,
    wolPort = wolPort,
    relayHostId = relayHostId,
    relayCommand = relayCommand,
    powerSleepCommand = powerSleepCommand,
    powerRebootCommand = powerRebootCommand,
    powerPoweroffCommand = powerPoweroffCommand,
)

fun Host.toEntity(): HostEntity = HostEntity(
    id = id,
    name = name,
    groupName = groupName,
    address = address,
    fallbackAddress = fallbackAddress,
    fallbackPort = fallbackPort,
    port = port,
    username = username,
    authType = authType.name,
    secretId = secretId,
    wolEnabled = wolEnabled,
    macAddress = macAddress,
    broadcastAddress = broadcastAddress,
    wolPort = wolPort,
    relayHostId = relayHostId,
    relayCommand = relayCommand,
    powerSleepCommand = powerSleepCommand,
    powerRebootCommand = powerRebootCommand,
    powerPoweroffCommand = powerPoweroffCommand,
)
