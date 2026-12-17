package com.powerremote.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.powerremote.app.ui.AppViewModel
import com.powerremote.app.ui.PowerRemoteApp

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    private val localNetworkPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setLocalNetworkPermission(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            PowerRemoteApp(
                viewModel = viewModel,
                onRequestLocalNetwork = ::requestLocalNetwork,
            )
        }
        if (needsLocalNetworkPermission()) {
            refreshLocalNetworkPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshLocalNetworkPermission()
        viewModel.refreshBluetooth()
        viewModel.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        // TV sessions idle-close on their own; dropping ours promptly saves battery.
        viewModel.onAppBackground()
    }

    private fun needsLocalNetworkPermission(): Boolean = Build.VERSION.SDK_INT >= 37

    private fun hasLocalNetworkPermission(): Boolean {
        if (!needsLocalNetworkPermission()) return true
        return checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
    }

    private fun refreshLocalNetworkPermission() {
        viewModel.setLocalNetworkPermission(hasLocalNetworkPermission())
    }

    private fun requestLocalNetwork() {
        if (!needsLocalNetworkPermission()) {
            viewModel.setLocalNetworkPermission(true)
            return
        }
        if (hasLocalNetworkPermission()) {
            viewModel.setLocalNetworkPermission(true)
            return
        }
        runCatching { localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) }
            .onFailure { viewModel.setLocalNetworkPermission(false) }
    }
}
