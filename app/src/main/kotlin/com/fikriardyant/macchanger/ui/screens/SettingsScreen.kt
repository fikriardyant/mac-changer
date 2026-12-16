package com.fikriardyant.macchanger.ui.screens
import androidx.compose.ui.res.stringResource
import com.fikriardyant.macchanger.R

import android.app.Activity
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fikriardyant.macchanger.BuildConfig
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
    onSelectLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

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
                        text = stringResource(R.string.root_compatibility),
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
                    Text(stringResource(R.string.run_checks))
                }
            }
        }

        val checks = uiState.compatibilityReport?.checks.orEmpty()
        items(checks) { item ->
            CheckCard(item = item)
        }

        item {
            Text(
                text = stringResource(R.string.companion_tools),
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
                            contentDescription = stringResource(R.string.open_link_cd, tool.name)
                        )
                    }
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.preferences),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.wifi_only_title)) },
                        supportingContent = { Text(stringResource(R.string.wifi_only_desc)) },
                        trailingContent = {
                            Switch(
                                checked = uiState.wifiOnly,
                                onCheckedChange = onToggleWifiOnly
                            )
                        }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.restore_boot_title)) },
                        supportingContent = { Text(stringResource(R.string.restore_boot_desc)) },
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

        item {
            Text(
                text = stringResource(R.string.section_language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    val languageOptions = listOf(
                        "" to stringResource(R.string.language_system),
                        "en" to "English",
                        "id" to "Bahasa Indonesia",
                        "zh-CN" to "简体中文",
                        "es" to "Español",
                        "ja" to "日本語"
                    )
                    languageOptions.forEach { (code, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = {
                                if (uiState.appLanguageCode == code) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectLanguage(code)
                                    (context as? Activity)?.recreate()
                                }
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.section_about),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAbout = true }
            ) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.section_about)) },
                    supportingContent = { Text(stringResource(R.string.about_created_by)) },
                    trailingContent = {
                        Icon(Icons.Filled.Info, contentDescription = null)
                    }
                )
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

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Filled.Router,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        },
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.about_created_by),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.about_built_with),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.about_copyright),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/fikriardyant"))
                        )
                    }
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.about_github))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}
