package com.fikriardyant.macchanger.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fikriardyant.macchanger.ui.MainUiState
import com.fikriardyant.macchanger.core.CheckItem
import com.fikriardyant.macchanger.core.CheckStatus
import com.fikriardyant.macchanger.core.CompatibilityEvaluator

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onRunChecks: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleRestoreOnBoot: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Root & Compatibility",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onRunChecks,
                    enabled = !uiState.isCheckingCompatibility
                ) {
                    if (uiState.isCheckingCompatibility) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run Checks")
                }
            }
        }

        val checks = uiState.compatibilityReport?.checks.orEmpty()
        items(checks) { item ->
            CheckCard(item = item)
        }

        item {
            Text(
                text = "Companion Tools (Android 12+ LSPosed)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(CompatibilityEvaluator.RECOMMENDED_TOOLS) { tool ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(tool.url))
                        context.startActivity(intent)
                    }
            ) {
                ListItem(
                    headlineContent = {
                        Text(tool.name, fontWeight = FontWeight.Medium)
                    },
                    supportingContent = {
                        Text(tool.description)
                    },
                    trailingContent = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open ${tool.name} link"
                        )
                    }
                )
            }
        }

        item {
            Text(
                text = "Preferences",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ListItem(
                        headlineContent = { Text("Wi-Fi interfaces only") },
                        supportingContent = { Text("Show only wlan* / wifi* interfaces on Home") },
                        trailingContent = {
                            Switch(
                                checked = uiState.wifiOnly,
                                onCheckedChange = onToggleWifiOnly
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text("Restore last MAC on boot") },
                        supportingContent = { Text("Re-apply the last spoofed MAC after reboot") },
                        trailingContent = {
                            Switch(
                                checked = uiState.restoreOnBoot,
                                onCheckedChange = onToggleRestoreOnBoot
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CheckCard(item: CheckItem) {
    val (icon, tint) = when (item.status) {
        CheckStatus.PASS -> Icons.Filled.CheckCircle to MaterialTheme.colorScheme.primary
        CheckStatus.WARN -> Icons.Filled.Warning to MaterialTheme.colorScheme.tertiary
        CheckStatus.FAIL -> Icons.Filled.Error to MaterialTheme.colorScheme.error
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            leadingContent = {
                Icon(
                    imageVector = icon,
                    contentDescription = item.status.name,
                    tint = tint
                )
            },
            headlineContent = {
                Text(item.title, fontWeight = FontWeight.Medium)
            },
            supportingContent = {
                Text(item.detail)
            }
        )
    }
}
