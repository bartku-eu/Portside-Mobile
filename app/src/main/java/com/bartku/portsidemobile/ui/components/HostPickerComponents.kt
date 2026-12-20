package com.bartku.portsidemobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

fun filterHostsForPicker(hosts: List<Host>, query: String): List<Host> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return hosts
    return hosts.filter { host ->
        host.name.contains(trimmed, ignoreCase = true) ||
            host.address.contains(trimmed, ignoreCase = true) ||
            host.fallbackAddress?.contains(trimmed, ignoreCase = true) == true ||
            host.groupName.contains(trimmed, ignoreCase = true) ||
            "${host.address}:${host.port}".contains(trimmed, ignoreCase = true)
    }
}

@Composable
fun PickerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(stringResource(R.string.picker_search)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.dashboard_clear_search),
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

@Composable
fun rememberCollapsedGroups(): SnapshotStateList<String> = rememberSaveable(
    saver = listSaver(
        save = { it.toList() },
        restore = { it.toMutableStateList() },
    ),
) {
    mutableStateListOf()
}

@Composable
fun HostGroupHeader(
    name: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        animationSpec = tween(durationMillis = 180),
        label = "groupExpandArrow",
    )
    val toggleLabel = stringResource(
        if (expanded) R.string.group_collapse else R.string.group_expand,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = toggleLabel,
                onClick = onToggle,
            )
            .padding(top = 4.dp, bottom = 4.dp),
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
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer { rotationZ = arrowRotation },
        )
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

data class HostPickerStatusesState(
    val statuses: Map<Long, HostPickerStatus>,
    val isRefreshing: Boolean,
    val refresh: () -> Unit,
)

@Composable
fun rememberHostPickerStatuses(
    hosts: List<Host>,
    networkProbe: NetworkProbe,
    settingsRepository: SettingsRepository,
): HostPickerStatusesState {
    var statuses by remember { mutableStateOf<Map<Long, HostPickerStatus>>(emptyMap()) }
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshRequest by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(hosts, networkProbe, settingsRepository, refreshRequest) {
        if (hosts.isEmpty()) {
            statuses = emptyMap()
            isRefreshing = false
            return@LaunchedEffect
        }
        val settings = settingsRepository.settings.first()
        if (refreshRequest == 0) {
            statuses = hosts.associate { it.id to HostPickerStatus.CHECKING }
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val results = coroutineScope {
                    hosts.map { host ->
                        async {
                            host.id to networkProbe.probe(
                                target = ProbeTarget(
                                    address = host.address,
                                    fallbackAddress = host.fallbackAddress,
                                    port = host.port,
                                    fallbackPort = host.fallbackPort,
                                ),
                                timeoutMs = settings.probeTimeoutMs,
                            )
                        }
                    }.awaitAll()
                }
                statuses = results.associate { (hostId, result) ->
                    hostId to if (result.online) HostPickerStatus.ONLINE else HostPickerStatus.OFFLINE
                }
                isRefreshing = false
                delay(settings.refreshIntervalSeconds.coerceAtLeast(5) * 1_000L)
            }
        }
    }
    return remember(statuses, isRefreshing, hosts) {
        HostPickerStatusesState(
            statuses = statuses,
            isRefreshing = isRefreshing,
            refresh = {
                if (hosts.isNotEmpty()) {
                    isRefreshing = true
                    refreshRequest++
                }
            },
        )
    }
}
