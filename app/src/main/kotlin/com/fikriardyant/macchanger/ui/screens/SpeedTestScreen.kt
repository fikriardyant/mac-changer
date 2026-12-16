package com.fikriardyant.macchanger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fikriardyant.macchanger.R
import com.fikriardyant.macchanger.core.SpeedMath
import com.fikriardyant.macchanger.ui.MainUiState

@Composable
fun SpeedTestScreen(
    uiState: MainUiState,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val testing = uiState.isSpeedTesting
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        Icons.Filled.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.speed_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    if (testing) {
                        FilledTonalButton(onClick = onCancelTest) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.cancel_test))
                        }
                    } else {
                        Button(onClick = onStartTest) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.start_test))
                        }
                    }
                }
            }
        }

        item {
            val ping = uiState.pingStats
            SpeedResultCard(
                title = stringResource(R.string.ping),
                value = SpeedMath.formatPing(ping?.avgMs),
                detail = ping?.let {
                    stringResource(
                        R.string.ping_details,
                        SpeedMath.formatPing(it.minMs),
                        SpeedMath.formatPing(it.maxMs),
                        SpeedMath.formatPing(it.jitterMs)
                    )
                },
                showProgress = testing && ping == null
            )
        }

        item {
            val download = uiState.downloadMbps
            SpeedResultCard(
                title = stringResource(R.string.download),
                value = when {
                    download != null -> SpeedMath.formatMbps(download)
                    uiState.downloadLiveMbps > 0.0 -> SpeedMath.formatMbps(uiState.downloadLiveMbps)
                    else -> "—"
                },
                showProgress = testing && download == null && uiState.uploadMbps == null
            )
        }

        item {
            val upload = uiState.uploadMbps
            SpeedResultCard(
                title = stringResource(R.string.upload),
                value = when {
                    upload != null -> SpeedMath.formatMbps(upload)
                    uiState.uploadLiveMbps > 0.0 -> SpeedMath.formatMbps(uiState.uploadLiveMbps)
                    else -> "—"
                },
                showProgress = testing && upload == null
            )
        }
    }
}

@Composable
private fun SpeedResultCard(
    title: String,
    value: String,
    detail: String? = null,
    showProgress: Boolean = false
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold
            )
            if (showProgress) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
