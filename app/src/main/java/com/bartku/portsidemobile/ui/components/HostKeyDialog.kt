package com.bartku.portsidemobile.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bartku.portsidemobile.R
import com.bartku.portsidemobile.ssh.HostKeyChallenge

@Composable
fun HostKeyDialog(
    challenge: HostKeyChallenge,
    onDecision: (Boolean) -> Unit,
) {
    val changed = challenge.isChanged
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        title = {
            Text(
                text = stringResource(
                    if (changed) R.string.host_key_changed_title else R.string.host_key_unknown_title,
                ),
                color = if (changed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(
                        if (changed) R.string.host_key_changed_body else R.string.host_key_unknown_body,
                        challenge.host,
                        challenge.port,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                FingerprintBlock(
                    label = stringResource(R.string.host_key_algorithm),
                    value = challenge.key.algorithm,
                )
                Spacer(Modifier.height(8.dp))
                FingerprintBlock(
                    label = stringResource(R.string.host_key_fingerprint),
                    value = challenge.key.fingerprint,
                    highlighted = true,
                )
                challenge.existing?.let { existing ->
                    Spacer(Modifier.height(8.dp))
                    FingerprintBlock(
                        label = stringResource(R.string.host_key_previous_fingerprint),
                        value = existing.fingerprint,
                        highlighted = true,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDecision(true) }) {
                Text(
                    text = stringResource(if (changed) R.string.host_key_trust_new else R.string.host_key_trust),
                    color = if (changed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { onDecision(false) }) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FingerprintBlock(
    label: String,
    value: String,
    highlighted: Boolean = false,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
    ) {
        Text(
            text = value,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
