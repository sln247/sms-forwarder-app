package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.PayRelayTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: ForwarderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PayRelayTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshSystemStatus()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val smsPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.refreshSystemStatus()
                    scope.launch {
                        val message = if (granted) {
                            getString(R.string.permission_granted_desc)
                        } else {
                            getString(R.string.permission_denied_desc)
                        }
                        snackbarHostState.showSnackbar(message)
                    }
                }

                ForwarderDashboardScreen(
                    uiState = uiState,
                    snackbarHostState = snackbarHostState,
                    onCloudApiUrlChange = viewModel::onCloudApiUrlChange,
                    onApiSecretChange = viewModel::onApiSecretChange,
                    onToggleSecretVisibility = viewModel::toggleSecretVisibility,
                    onSaveConfig = {
                        if (viewModel.saveConfiguration()) {
                            scope.launch {
                                snackbarHostState.showSnackbar(getString(R.string.config_saved_message))
                            }
                        }
                    },
                    onRequestSmsPermission = {
                        smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                    },
                    onOpenAppSettings = {
                        openAppDetailsSettings()
                    },
                    onOpenBatterySettings = {
                        openBatteryOptimizationSettings()
                    },
                    onRetrySingle = { relayId ->
                        viewModel.retrySingle(relayId)
                        scope.launch {
                            snackbarHostState.showSnackbar(getString(R.string.retry_queued_single))
                        }
                    },
                    onRetryAllFailed = {
                        val count = viewModel.retryAllFailed()
                        if (count > 0) {
                            scope.launch {
                                snackbarHostState.showSnackbar(getString(R.string.retry_queued_bulk, count))
                            }
                        }
                    },
                    onClearSuccessfulLogs = viewModel::clearSuccessfulLogs
                )
            }
        }
    }

    private fun openBatteryOptimizationSettings() {
        val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (batteryIntent.resolveActivity(packageManager) != null) {
            startActivity(batteryIntent)
        } else {
            openAppDetailsSettings()
        }
    }

    private fun openAppDetailsSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }
}
