package com.fikriardyant.macchanger.ui.screens
import androidx.compose.ui.res.stringResource
import com.fikriardyant.macchanger.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fikriardyant.macchanger.ui.MainUiState
import com.fikriardyant.macchanger.ui.components.ProfileEditorDialog
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacValidationResult
import com.fikriardyant.macchanger.core.NetworkInterfaceInfo

@Composable
fun InterfacesScreen(
    uiState: MainUiState,
    onRefresh: () -> Unit,
    onDraftMacChange: (interfaceName: String, value: String) -> Unit,
    onRandomizeMac: (interfaceName: String) -> Unit,
    onApplyMac: (interfaceName: String, macAddress: String) -> Unit,
    onSaveAsProfile: (name: String, interfaceName: String, macAddress: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var saveDialogTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    saveDialogTarget?.let { (iface, mac) ->
        ProfileEditorDialog(
            initialProfile = null,
            defaultInterface = iface,
            defaultMac = mac,
            onDismiss = { saveDialogTarget = null },
            onSave = { _, name, interfaceName, macAddress ->
                onSaveAsProfile(name, interfaceName, macAddress)
                saveDialogTarget = null
            }
        )
    }

    if (uiState.isLoadingInterfaces && uiState.interfaces.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (uiState.interfaces.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = uiState.interfaceError ?: stringResource(R.string.no_interfaces),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.retry))
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(uiState.interfaces, key = { it.name }) { iface ->
            val draftMac = uiState.draftMacs[iface.name].orEmpty()
            InterfaceCard(
                iface = iface,
                draftMac = draftMac,
                isBusy = uiState.isApplyingMac,
                onDraftMacChange = { onDraftMacChange(iface.name, it) },
                onRandomize = { onRandomizeMac(iface.name) },
                onSaveProfile = { saveDialogTarget = iface.name to draftMac },
                onSetMac = { onApplyMac(iface.name, draftMac) }
            )
        }
    }
}

@Composable
private fun InterfaceCard(
    iface: NetworkInterfaceInfo,
    draftMac: String,
    isBusy: Boolean,
    onDraftMacChange: (String) -> Unit,
    onRandomize: () -> Unit,
    onSaveProfile: () -> Unit,
    onSetMac: () -> Unit
) {
    val validation = remember(draftMac) { MacAddress.validate(draftMac) }
    val isValid = validation is MacValidationResult.Valid

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = iface.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                AssistChip(
                    onClick = {},
                    label = { Text(if (iface.isUp) "UP" else "DOWN") },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (iface.isUp) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.current_mac),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = iface.currentMac,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                )
                iface.ipv4Address?.let { ip ->
                    Text(
                        text = "IP: $ip" + (iface.ssid?.let { " ($it)" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draftMac,
                    onValueChange = onDraftMacChange,
                    label = { Text(stringResource(R.string.new_mac)) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    isError = draftMac.isNotBlank() && !isValid,
                    supportingText = if (draftMac.isNotBlank() && validation is MacValidationResult.Invalid) {
                        { Text(validation.reason) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRandomize) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.randomize_mac)
                    )
                }
                IconButton(onClick = onSaveProfile, enabled = isValid) {
                    Icon(
                        imageVector = Icons.Filled.BookmarkAdd,
                        contentDescription = stringResource(R.string.save_as_profile)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onSetMac,
                    enabled = isValid && !isBusy
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.set_mac))
                }
            }
        }
    }
}
