package com.fikriardyant.macchanger

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.annotation.StringRes
import com.fikriardyant.macchanger.data.AppLocaleStore
import com.fikriardyant.macchanger.data.AppLocales
import com.fikriardyant.macchanger.ui.MainViewModel
import com.fikriardyant.macchanger.ui.screens.InterfacesScreen
import com.fikriardyant.macchanger.ui.screens.ProfilesScreen
import com.fikriardyant.macchanger.ui.screens.SettingsScreen
import com.fikriardyant.macchanger.ui.theme.MacChangerTheme

class MainActivity : ComponentActivity() {

    /**
     * Applies the in-app language chosen in Settings. An empty stored code
     * keeps the system locale (with English resource fallback); a specific
     * code wraps the base context so resources resolve to that translation.
     */
    override fun attachBaseContext(newBase: Context) {
        val locale = AppLocales.localeFor(AppLocaleStore.get(newBase))
        if (locale == null) {
            super.attachBaseContext(newBase)
            return
        }
        java.util.Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // AnimatedVectorDrawable splash (see Theme.MacChanger.Splash);
        // must be called before super.onCreate().
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MacChangerTheme {
                MacChangerApp()
            }
        }
    }
}

private enum class AppTab(@StringRes val labelRes: Int, val icon: ImageVector) {
    INTERFACES(R.string.tab_interfaces, Icons.Filled.Router),
    PROFILES(R.string.tab_profiles, Icons.Filled.Bookmarks),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MacChangerApp(viewModel: MainViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val pagerState = rememberPagerState(initialPage = selectedTab) { AppTab.entries.size }

    // Bottom-bar taps: animate the pager with a bouncy spring.
    LaunchedEffect(selectedTab) {
        if (pagerState.currentPage != selectedTab) {
            pagerState.animateScrollToPage(
                page = selectedTab,
                animationSpec = spring<Float>(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // Swiping the pages: sync the selected tab once a page settles.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != selectedTab) {
                selectedTab = page
            }
        }
    }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val text = if (event.args.isEmpty()) {
                context.getString(event.messageRes)
            } else {
                context.getString(event.messageRes, *event.args.toTypedArray())
            }
            snackbarHostState.showSnackbar(text)
        }
    }

    val currentTab = AppTab.entries[selectedTab]

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    if (currentTab == AppTab.INTERFACES) {
                        IconButton(onClick = viewModel::refreshInterfaces) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.refresh_interfaces_cd)
                            )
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
                        icon = {
                            val iconScale by animateFloatAsState(
                                targetValue = if (selectedTab == index) 1.18f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "tabIconScale"
                            )
                            Icon(
                                tab.icon,
                                contentDescription = stringResource(tab.labelRes),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            )
                        },
                        label = { Text(stringResource(tab.labelRes)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            beyondViewportPageCount = 2
        ) { page ->
            val tab = AppTab.entries[page]
            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val pageModifier = Modifier.graphicsLayer {
                val scale = 1f - 0.04f * kotlin.math.abs(pageOffset)
                scaleX = scale
                scaleY = scale
            }
            when (tab) {
            AppTab.INTERFACES -> InterfacesScreen(
                uiState = uiState,
                onRefresh = viewModel::refreshInterfaces,
                onDraftMacChange = viewModel::updateDraftMac,
                onRandomizeMac = viewModel::randomizeDraftMac,
                onApplyMac = viewModel::applyMac,
                onSaveAsProfile = { name, iface, mac ->
                    viewModel.saveProfile(null, name, iface, mac)
                },
                modifier = pageModifier.fillMaxSize()
            )

            AppTab.PROFILES -> ProfilesScreen(
                uiState = uiState,
                onApplyProfile = { profile ->
                    viewModel.applyMac(profile.interfaceName, profile.macAddress)
                },
                onSaveProfile = viewModel::saveProfile,
                onDeleteProfile = viewModel::deleteProfile,
                onImportUri = viewModel::importFromUri,
                onExportUri = viewModel::exportToUri,
                modifier = pageModifier.fillMaxSize()
            )

            AppTab.SETTINGS -> SettingsScreen(
                uiState = uiState,
                onRunChecks = viewModel::runCompatibilityCheck,
                onToggleWifiOnly = viewModel::setWifiOnly,
                onToggleRestoreOnBoot = viewModel::setRestoreOnBoot,
                onSelectLanguage = viewModel::setAppLanguage,
                modifier = pageModifier.fillMaxSize()
            )
            }
        }
    }
}
