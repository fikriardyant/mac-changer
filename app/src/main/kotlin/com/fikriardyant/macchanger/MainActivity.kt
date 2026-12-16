package com.fikriardyant.macchanger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fikriardyant.macchanger.ui.MainViewModel
import com.fikriardyant.macchanger.ui.screens.InterfacesScreen
import com.fikriardyant.macchanger.ui.screens.ProfilesScreen
import com.fikriardyant.macchanger.ui.screens.SettingsScreen
import com.fikriardyant.macchanger.ui.theme.MacChangerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MacChangerTheme {
                MacChangerApp()
            }
        }
    }
}

private enum class AppTab(val label: String, val icon: ImageVector) {
    INTERFACES("Interfaces", Icons.Filled.Router),
    PROFILES("Profiles", Icons.Filled.Bookmarks),
    SETTINGS("Settings", Icons.Filled.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacChangerApp(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val currentTab = AppTab.entries[selectedTab]

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MAC Changer") },
                actions = {
                    if (currentTab == AppTab.INTERFACES) {
                        IconButton(onClick = viewModel::refreshInterfaces) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh interfaces")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            AppTab.INTERFACES -> InterfacesScreen(
                uiState = uiState,
                onRefresh = viewModel::refreshInterfaces,
                onDraftMacChange = viewModel::updateDraftMac,
                onRandomizeMac = viewModel::randomizeDraftMac,
                onApplyMac = viewModel::applyMac,
                onSaveAsProfile = { name, iface, mac ->
                    viewModel.saveProfile(null, name, iface, mac)
                },
                modifier = Modifier.padding(innerPadding)
            )

            AppTab.PROFILES -> ProfilesScreen(
                uiState = uiState,
                onApplyProfile = { profile ->
                    viewModel.applyMac(profile.interfaceName, profile.macAddress)
                },
                onSaveProfile = viewModel::saveProfile,
                onDeleteProfile = viewModel::deleteProfile,
                modifier = Modifier.padding(innerPadding)
            )

            AppTab.SETTINGS -> SettingsScreen(
                uiState = uiState,
                onRunChecks = viewModel::runCompatibilityCheck,
                onToggleWifiOnly = viewModel::setWifiOnly,
                onToggleRestoreOnBoot = viewModel::setRestoreOnBoot,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
