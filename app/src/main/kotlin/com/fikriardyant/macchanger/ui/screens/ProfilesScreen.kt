package com.fikriardyant.macchanger.ui.screens
import androidx.compose.ui.res.stringResource
import com.fikriardyant.macchanger.R

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.fikriardyant.macchanger.core.MacProfile

@Composable
fun ProfilesScreen(
    uiState: MainUiState,
    onApplyProfile: (MacProfile) -> Unit,
    onSaveProfile: (id: String?, name: String, interfaceName: String, macAddress: String) -> Unit,
    onDeleteProfile: (MacProfile) -> Unit,
    onImportUri: (Uri) -> Unit,
    onExportUri: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    // System file pickers (SAF): Android grants temporary per-file access,
    // so no storage permission needs to be requested by the app.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportUri) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> uri?.let(onExportUri) }

    var editingProfile by remember { mutableStateOf<MacProfile?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        ProfileEditorDialog(
            initialProfile = null,
            defaultInterface = uiState.interfaces.firstOrNull()?.name ?: "wlan0",
            onDismiss = { showCreateDialog = false },
            onSave = { id, name, iface, mac ->
                onSaveProfile(id, name, iface, mac)
                showCreateDialog = false
            }
        )
    }

    editingProfile?.let { profile ->
        ProfileEditorDialog(
            initialProfile = profile,
            onDismiss = { editingProfile = null },
            onSave = { id, name, iface, mac ->
                onSaveProfile(id, name, iface, mac)
                editingProfile = null
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        ImportExportRow(
            isBusy = uiState.isImportExportBusy,
            hasProfiles = uiState.profiles.isNotEmpty(),
            onImportClick = { importLauncher.launch(arrayOf("*/*")) },
            onExportClick = { exportLauncher.launch("mac_changer_profiles.db") }
        )

    Box(modifier = Modifier.weight(1f)) {
        if (uiState.profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.profiles_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.profiles, key = { it.id }) { profile ->
                    ProfileCard(
                        profile = profile,
                        isBusy = uiState.isApplyingMac,
                        onSetMac = { onApplyProfile(profile) },
                        onEdit = { editingProfile = profile },
                        onDelete = { onDeleteProfile(profile) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showCreateDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.new_profile)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }
    }
}

@Composable
private fun ImportExportRow(
    isBusy: Boolean,
    hasProfiles: Boolean,
    onImportClick: () -> Unit,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FilledTonalButton(
            onClick = onImportClick,
            enabled = !isBusy,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.FileUpload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.import_db))
        }
        FilledTonalButton(
            onClick = onExportClick,
            enabled = !isBusy && hasProfiles,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.FileDownload, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.export_db))
        }
    }
}

@Composable
private fun ProfileCard(
    profile: MacProfile,
    isBusy: Boolean,
    onSetMac: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                AssistChip(
                    onClick = {},
                    label = { Text(profile.interfaceName) }
                )
            }

            Text(
                text = profile.macAddress,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit_profile_cd))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete_profile_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onSetMac,
                    enabled = !isBusy
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.set_mac))
                }
            }
        }
    }
}
