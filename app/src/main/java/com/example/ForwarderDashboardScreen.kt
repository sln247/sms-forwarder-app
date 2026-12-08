package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmsFailed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BkashAccent
import com.example.ui.theme.HeroMutedText
import com.example.ui.theme.HeroNavyEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.HeroOnSurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalRelayStatusColors
import com.example.ui.theme.NagadAccent
import com.example.ui.theme.RocketAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ForwarderDashboardScreen(
    uiState: ForwarderUiState,
    snackbarHostState: SnackbarHostState,
    onCloudApiUrlChange: (String) -> Unit,
    onApiSecretChange: (String) -> Unit,
    onToggleSecretVisibility: () -> Unit,
    onSaveConfig: () -> Unit,
    onRequestSmsPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onClearLogs: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    HeroHeaderCard(uiState = uiState)
                }

                item {
                    SectionLabel(text = stringResource(R.string.section_system_health))
                }

                item {
                    SystemReadinessCard(
                        uiState = uiState,
                        onRequestSmsPermission = onRequestSmsPermission,
                        onOpenAppSettings = onOpenAppSettings,
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }

                item {
                    SectionLabel(text = stringResource(R.string.section_cloud_config))
                }

                item {
                    CloudEndpointCard(
                        uiState = uiState,
                        onCloudApiUrlChange = onCloudApiUrlChange,
                        onApiSecretChange = onApiSecretChange,
                        onToggleSecretVisibility = onToggleSecretVisibility,
                        onSaveConfig = onSaveConfig
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionLabel(text = stringResource(R.string.section_activity_log))
                            Text(
                                text = stringResource(R.string.log_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = uiState.logs.isNotEmpty()) {
                            TextButton(
                                onClick = onClearLogs,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_logs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = stringResource(R.string.button_clear_log))
                            }
                        }
                    }
                }

                if (uiState.logs.isEmpty()) {
                    item {
                        EmptyLogsCard()
                    }
                } else {
                    items(items = uiState.logs, key = { it.id }) { entry ->
                        SmsLogItemCard(entry = entry)
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroHeaderCard(uiState: ForwarderUiState) {
    val statusColors = LocalRelayStatusColors.current
    val ready = uiState.isSystemReady

    Surface(
        shape = MaterialTheme.shapes.large,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(HeroNavyStart, HeroNavyEnd)
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = stringResource(R.string.app_name),
                                tint = HeroOnSurface,
                                modifier = Modifier
                                    .padding(10.dp)
                                    .size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = HeroOnSurface
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = HeroMutedText
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (ready) {
                            statusColors.success.copy(alpha = 0.2f)
                        } else {
                            statusColors.pending.copy(alpha = 0.2f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (ready) statusColors.success else statusColors.pending
                        ),
                        modifier = Modifier.testTag("overall_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (ready) statusColors.success else statusColors.pending)
                            )
                            Text(
                                text = if (ready) "ACTIVE" else "SETUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroOnSurface
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SenderFilterChip(label = "bKash", dotColor = BkashAccent)
                    SenderFilterChip(label = "Nagad", dotColor = NagadAccent)
                    SenderFilterChip(label = "Rocket", dotColor = RocketAccent)
                    SenderFilterChip(label = "16216", dotColor = RocketAccent)
                }
            }
        }
    }
}

@Composable
private fun SenderFilterChip(label: String, dotColor: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = HeroOnSurface
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SystemReadinessCard(
    uiState: ForwarderUiState,
    onRequestSmsPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val statusColors = LocalRelayStatusColors.current

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. RECEIVE_SMS Permission Block
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusIconBox(
                            icon = if (uiState.isSmsPermissionGranted) {
                                Icons.Filled.Sms
                            } else {
                                Icons.Outlined.SmsFailed
                            },
                            tint = if (uiState.isSmsPermissionGranted) {
                                statusColors.success
                            } else {
                                statusColors.failed
                            },
                            containerColor = if (uiState.isSmsPermissionGranted) {
                                statusColors.successContainer
                            } else {
                                statusColors.failedContainer
                            }
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (uiState.isSmsPermissionGranted) {
                                        R.string.permission_granted_desc
                                    } else {
                                        R.string.permission_denied_desc
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    StatusPill(
                        label = stringResource(
                            if (uiState.isSmsPermissionGranted) {
                                R.string.permission_status_granted
                            } else {
                                R.string.permission_status_missing
                            }
                        ),
                        textColor = if (uiState.isSmsPermissionGranted) {
                            statusColors.success
                        } else {
                            statusColors.failed
                        },
                        containerColor = if (uiState.isSmsPermissionGranted) {
                            statusColors.successContainer
                        } else {
                            statusColors.failedContainer
                        },
                        modifier = Modifier.testTag("sms_permission_status_badge")
                    )
                }

                if (!uiState.isSmsPermissionGranted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRequestSmsPermission,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("request_sms_permission_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sms,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.button_grant_permission))
                        }

                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_app_settings_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.button_open_app_settings),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Battery Optimization Block
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusIconBox(
                            icon = if (uiState.isIgnoringBatteryOptimizations) {
                                Icons.Filled.BatteryChargingFull
                            } else {
                                Icons.Outlined.BatteryAlert
                            },
                            tint = if (uiState.isIgnoringBatteryOptimizations) {
                                statusColors.success
                            } else {
                                statusColors.pending
                            },
                            containerColor = if (uiState.isIgnoringBatteryOptimizations) {
                                statusColors.successContainer
                            } else {
                                statusColors.pendingContainer
                            }
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.battery_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(
                                    if (uiState.isIgnoringBatteryOptimizations) {
                                        R.string.battery_unrestricted_desc
                                    } else {
                                        R.string.battery_restricted_desc
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    StatusPill(
                        label = stringResource(
                            if (uiState.isIgnoringBatteryOptimizations) {
                                R.string.battery_status_unrestricted
                            } else {
                                R.string.battery_status_optimized
                            }
                        ),
                        textColor = if (uiState.isIgnoringBatteryOptimizations) {
                            statusColors.success
                        } else {
                            statusColors.pending
                        },
                        containerColor = if (uiState.isIgnoringBatteryOptimizations) {
                            statusColors.successContainer
                        } else {
                            statusColors.pendingContainer
                        },
                        modifier = Modifier.testTag("battery_status_badge")
                    )
                }

                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("battery_optimization_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BatteryChargingFull,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.button_battery_settings))
                }
            }
        }
    }
}

@Composable
private fun CloudEndpointCard(
    uiState: ForwarderUiState,
    onCloudApiUrlChange: (String) -> Unit,
    onApiSecretChange: (String) -> Unit,
    onToggleSecretVisibility: () -> Unit,
    onSaveConfig: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = uiState.cloudApiUrlInput,
                onValueChange = onCloudApiUrlChange,
                label = { Text(stringResource(R.string.label_cloud_api_url)) },
                placeholder = { Text(stringResource(R.string.placeholder_cloud_api_url)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null
                    )
                },
                isError = uiState.urlError != null,
                supportingText = uiState.urlError?.let { error ->
                    { Text(text = error) }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cloud_api_url_input")
            )

            OutlinedTextField(
                value = uiState.apiSecretInput,
                onValueChange = onApiSecretChange,
                label = { Text(stringResource(R.string.label_api_secret_key)) },
                placeholder = { Text(stringResource(R.string.placeholder_api_secret_key)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = onToggleSecretVisibility,
                        modifier = Modifier.testTag("toggle_secret_visibility_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isSecretVisible) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = stringResource(R.string.toggle_secret_visibility)
                        )
                    }
                },
                visualTransformation = if (uiState.isSecretVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                isError = uiState.secretError != null,
                supportingText = uiState.secretError?.let { error ->
                    { Text(text = error) }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        onSaveConfig()
                    }
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_secret_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Sent via POST with Authorization: Bearer <API_SECRET>",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSaveConfig()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_config_button"),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.button_save_config))
            }
        }
    }
}

@Composable
private fun EmptyLogsCard() {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_logs_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.MarkEmailRead,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.log_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.log_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SmsLogItemCard(entry: SmsLogEntry) {
    val statusColors = LocalRelayStatusColors.current
    val formattedTime = remember(entry.timestampMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMillis))
    }

    val (statusLabel, statusColor, statusContainer, statusIcon) = when (entry.status) {
        SmsLogStatus.SUCCESS -> Quad(
            stringResource(R.string.status_success),
            statusColors.success,
            statusColors.successContainer,
            Icons.Filled.CheckCircle
        )
        SmsLogStatus.PENDING -> Quad(
            stringResource(R.string.status_pending),
            statusColors.pending,
            statusColors.pendingContainer,
            Icons.Filled.Schedule
        )
        SmsLogStatus.FAILED -> Quad(
            stringResource(R.string.status_failed),
            statusColors.failed,
            statusColors.failedContainer,
            Icons.Filled.ErrorOutline
        )
    }

    val senderAccent = when {
        entry.sender.contains("bkash", ignoreCase = true) -> BkashAccent
        entry.sender.contains("nagad", ignoreCase = true) -> NagadAccent
        entry.sender.contains("rocket", ignoreCase = true) ||
            entry.sender.contains("16216", ignoreCase = true) -> RocketAccent
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sms_log_item_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(senderAccent)
                    )
                    Text(
                        text = entry.sender.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusLabel,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }
            }

            if (entry.messagePreview.isNotBlank()) {
                Text(
                    text = entry.messagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (entry.detail.isNotBlank()) {
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StatusIconBox(
    icon: ImageVector,
    tint: Color,
    containerColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    textColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
