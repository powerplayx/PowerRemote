package com.powerremote.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.powerremote.app.data.IrRemote

private data class BottomTab(
    val tab: Tab,
    val screen: Screen,
    val label: String,
    val icon: ImageVector,
)

private val bottomTabs = listOf(
    BottomTab(Tab.HOME, Screen.Home, "Home", Icons.Rounded.Home),
    BottomTab(Tab.WIFI, Screen.Tvs, "Wi-Fi", Icons.Rounded.Wifi),
    BottomTab(Tab.IR, Screen.IrRemotes, "IR", Icons.Rounded.SettingsRemote),
    BottomTab(Tab.BLUETOOTH, Screen.Bluetooth, "Bluetooth", Icons.Rounded.Bluetooth),
    BottomTab(Tab.NFC, Screen.Nfc, "NFC", Icons.Rounded.Nfc),
)

private fun Screen.showsBottomBar(): Boolean = when (this) {
    Screen.Home, Screen.Tvs, Screen.IrRemotes, Screen.Bluetooth, Screen.Nfc -> true
    Screen.GuidedIrSetup, Screen.Learn, Screen.Settings, Screen.BluetoothAnalyzer,
    is Screen.TvRemote, is Screen.IrRemoteDetail -> false
}

@Composable
fun PowerRemoteApp(
    viewModel: AppViewModel,
    onRequestLocalNetwork: () -> Unit,
) {
    val ui by viewModel.ui.collectAsState()
    PowerRemoteTheme(theme = ui.app.theme) {
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(ui.message?.id) {
            val message = ui.message ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(message.text)
            viewModel.consumeMessage(message.id)
        }

        BackHandler(enabled = ui.nav.stack.size > 1) {
            viewModel.back()
        }

        LaunchedEffect(ui.irAvailable, ui.nfcHardwareAvailable, ui.nav.current) {
            if (!ui.irAvailable) {
                when (ui.nav.current) {
                    Screen.IrRemotes, Screen.GuidedIrSetup, is Screen.IrRemoteDetail, Screen.Learn -> viewModel.selectTab(Screen.Home)
                    else -> Unit
                }
            }
            if (!ui.nfcHardwareAvailable && ui.nav.current == Screen.Nfc) {
                viewModel.selectTab(Screen.Home)
            }
        }

        PrBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) { data ->
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(16.dp),
                                containerColor = PrColors.SurfaceRaised,
                                contentColor = PrColors.TextPrimary,
                                actionColor = PrColors.Cyan,
                                dismissActionContentColor = PrColors.TextSecondary,
                            )
                        }
                    },
                    bottomBar = {
                        Column {
                            if (ui.nav.current.showsBottomBar()) {
                                HorizontalDivider(color = PrColors.Border.copy(alpha = 0.7f))
                                NavigationBar(
                                    containerColor = PrColors.NavBar,
                                    tonalElevation = 0.dp,
                                ) {
                                    bottomTabs.forEach { item ->
                                        val enabled = item.tab.isAvailable(ui)
                                        NavigationBarItem(
                                            enabled = enabled,
                                            selected = enabled && ui.nav.selectedTab == item.tab,
                                            onClick = {
                                                if (enabled && ui.nav.current != item.screen) {
                                                    viewModel.selectTab(item.screen)
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = PrColors.OnAccent,
                                                selectedTextColor = PrColors.Cyan,
                                                indicatorColor = PrColors.Cyan,
                                                unselectedIconColor = PrColors.TextMuted,
                                                unselectedTextColor = PrColors.TextMuted,
                                                disabledIconColor = PrColors.TextMuted.copy(alpha = 0.4f),
                                                disabledTextColor = PrColors.TextMuted.copy(alpha = 0.4f),
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    ) {
                        when (val screen = ui.nav.current) {
                            Screen.Home -> HomeScreen(
                                ui = ui,
                                viewModel = viewModel,
                                onRequestLocalNetwork = onRequestLocalNetwork,
                            )
                            Screen.Tvs -> TvListScreen(
                                ui = ui,
                                viewModel = viewModel,
                                onRequestLocalNetwork = onRequestLocalNetwork,
                            )
                            Screen.IrRemotes -> IrRemotesScreen(ui = ui, viewModel = viewModel)
                            Screen.Learn -> LearnScreen(
                                ui = ui,
                                viewModel = viewModel,
                                onOpenSettings = { viewModel.navigate(Screen.Settings) },
                                onBack = viewModel::back,
                            )
                            Screen.GuidedIrSetup -> GuidedIrSetupScreen(
                                ui = ui,
                                viewModel = viewModel,
                            )
                            Screen.Nfc -> NfcScreen(ui = ui)
                            Screen.Bluetooth -> BluetoothRemoteScreen(
                                ui = ui,
                                viewModel = viewModel,
                            )
                            Screen.BluetoothAnalyzer -> BleAnalyzerScreen(
                                onBack = viewModel::back,
                            )
                            Screen.Settings -> SettingsScreen(
                                ui = ui,
                                viewModel = viewModel,
                                onRequestLocalNetwork = onRequestLocalNetwork,
                            )
                            is Screen.TvRemote -> TvRemoteScreen(
                                ui = ui,
                                tvId = screen.tvId,
                                viewModel = viewModel,
                            )
                            is Screen.IrRemoteDetail -> IrRemoteScreen(
                                ui = ui,
                                remoteId = screen.remoteId,
                                viewModel = viewModel,
                            )
                        }
                    }
                }

                ui.pairing?.let { pairing ->
                    PairingDialog(
                        pairing = pairing,
                        onSubmit = viewModel::submitPairingCode,
                        onCancel = viewModel::cancelPairing,
                        onRetry = viewModel::retryPairing,
                    )
                }
            }
        }
    }
}

/** Bottom-bar screens that navigate to settings use this helper. */
fun AppViewModel.openSettings() = navigate(Screen.Settings)

fun IrRemote.displaySubtitle(): String = buildString {
    append(brand.ifBlank { category.label })
    append(" · ")
    append(buttons.size)
    append(if (buttons.size == 1) " button" else " buttons")
}
