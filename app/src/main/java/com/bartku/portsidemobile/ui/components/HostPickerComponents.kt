package com.bartku.portsidemobile.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostValidator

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
