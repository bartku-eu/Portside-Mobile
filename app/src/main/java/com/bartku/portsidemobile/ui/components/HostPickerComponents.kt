package com.bartku.portsidemobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.settings.SettingsRepository
import com.bartku.portsidemobile.ssh.NetworkProbe
import com.bartku.portsidemobile.ssh.ProbeTarget
import com.bartku.portsidemobile.ui.theme.LocalPortsideStatusColors
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

enum class HostPickerStatus {
    CHECKING,
    ONLINE,
    OFFLINE,
}

fun groupHostsForPicker(hosts: List<Host>): List<Pair<String, List<Host>>> =
    hosts
        .groupBy { it.groupName.trim().ifEmpty { HostValidator.DEFAULT_GROUP } }
        .toList()
        .sortedWith(
            compareBy<Pair<String, List<Host>>> { pickerGroupOrder(it.first) }
                .thenBy { it.first.lowercase() },
        )

private fun pickerGroupOrder(name: String): Int = when {
    name.equals(HostValidator.DEFAULT_GROUP, ignoreCase = true) -> 0
    name.equals(HostValidator.TAILSCALE_GROUP, ignoreCase = true) -> 1
    else -> 2
}

@Composable
fun HostGroupHeader(
    name: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
fun HostStatusDot(
    status: HostPickerStatus,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortsideStatusColors.current
    val color = when (status) {
        HostPickerStatus.ONLINE -> colors.online
        HostPickerStatus.OFFLINE -> colors.offline
        HostPickerStatus.CHECKING -> colors.waking
    }
    val description = stringResource(
        when (status) {
            HostPickerStatus.ONLINE -> R.string.dashboard_status_online_description
            HostPickerStatus.OFFLINE -> R.string.dashboard_status_offline_description
            HostPickerStatus.CHECKING -> R.string.dashboard_status_checking_description
        },
    )
    Box(
        modifier = modifier
            .size(11.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = description },
    )
}

@Composable
fun rememberHostPickerStatuses(
    hosts: List<Host>,
    networkProbe: NetworkProbe,
    settingsRepository: SettingsRepository,
): Map<Long, HostPickerStatus> {
    var statuses by remember { mutableStateOf<Map<Long, HostPickerStatus>>(emptyMap()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(hosts, networkProbe, settingsRepository) {
        if (hosts.isEmpty()) {
            statuses = emptyMap()
            return@LaunchedEffect
        }
        val settings = settingsRepository.settings.first()
        statuses = hosts.associate { it.id to HostPickerStatus.CHECKING }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val results = coroutineScope {
                    hosts.map { host ->
                        async {
                            host.id to networkProbe.probe(
                                target = ProbeTarget(host.address, host.fallbackAddress, host.port),
                                timeoutMs = settings.probeTimeoutMs,
                            )
                        }
                    }.awaitAll()
                }
                statuses = results.associate { (hostId, result) ->
                    hostId to if (result.online) HostPickerStatus.ONLINE else HostPickerStatus.OFFLINE
                }
                delay(settings.refreshIntervalSeconds.coerceAtLeast(5) * 1_000L)
            }
        }
    }
    return statuses
}
