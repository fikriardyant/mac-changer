package com.fikriardyant.macchanger.ui.components
import androidx.compose.ui.res.stringResource
import com.fikriardyant.macchanger.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacProfile
import com.fikriardyant.macchanger.core.MacValidationResult
import com.fikriardyant.macchanger.core.ShellCommandBuilder

@Composable
fun ProfileEditorDialog(
    initialProfile: MacProfile? = null,
    defaultInterface: String = "wlan0",
    defaultMac: String = "",
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, interfaceName: String, macAddress: String) -> Unit
) {
    var name by remember { mutableStateOf(initialProfile?.name ?: "") }
    var iface by remember { mutableStateOf(initialProfile?.interfaceName ?: defaultInterface) }
    var mac by remember {
        mutableStateOf(
            initialProfile?.macAddress ?: defaultMac.ifBlank { MacAddress.generateRandom() }
        )
    }

    val macValidation = remember(mac) { MacAddress.validate(mac) }
    val ifaceValid = remember(iface) { ShellCommandBuilder.isValidInterfaceName(iface.trim()) }
    val canSave = name.isNotBlank() && ifaceValid && macValidation is MacValidationResult.Valid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (initialProfile == null) stringResource(R.string.editor_new_title) else stringResource(R.string.editor_edit_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.editor_name_label)) },
                    placeholder = { Text(stringResource(R.string.editor_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = iface,
                    onValueChange = { iface = it },
                    label = { Text(stringResource(R.string.editor_interface_label)) },
                    placeholder = { Text("wlan0") },
                    isError = iface.isNotBlank() && !ifaceValid,
                    supportingText = if (iface.isNotBlank() && !ifaceValid) {
                        { Text(stringResource(R.string.editor_invalid_interface)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = mac,
                        onValueChange = { mac = it.uppercase() },
                        label = { Text(stringResource(R.string.editor_mac_label)) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        isError = mac.isNotBlank() && macValidation is MacValidationResult.Invalid,
                        supportingText = if (mac.isNotBlank() && macValidation is MacValidationResult.Invalid) {
                            { Text(macValidation.reason) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { mac = MacAddress.generateRandom() }) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.randomize_mac)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(initialProfile?.id, name.trim(), iface.trim(), mac.trim())
                },
                enabled = canSave
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
