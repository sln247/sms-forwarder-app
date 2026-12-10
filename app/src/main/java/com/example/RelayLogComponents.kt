package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BkashAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalRelayStatusColors
import com.example.ui.theme.NagadAccent
import com.example.ui.theme.RocketAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EmptyLogsCard() {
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
fun SmsLogItemCard(
    entry: SmsRelayEntity,
    onRetrySingle: (String) -> Unit
) {
    val statusColors = LocalRelayStatusColors.current
    val notAvailable = stringResource(R.string.value_not_available)
    val noResponse = stringResource(R.string.value_no_response)

    val receivedTimeText = remember(entry.receivedTimeMillis) {
        SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()).format(Date(entry.receivedTimeMillis))
    }

    val lastRetryText = remember(entry.lastRetryTimeMillis) {
        entry.lastRetryTimeMillis?.let { ts ->
            SimpleDateFormat("dd MMM, HH:mm:ss", Locale.getDefault()).format(Date(ts))
        }
    } ?: notAvailable

    val statusVisual = when (entry.statusEnum) {
        SmsLogStatus.SUCCESS -> StatusVisual(
            label = stringResource(R.string.status_success),
            color = statusColors.success,
            containerColor = statusColors.successContainer,
            icon = Icons.Filled.CheckCircle
        )
        SmsLogStatus.PENDING -> StatusVisual(
            label = stringResource(R.string.status_pending),
            color = statusColors.pending,
            containerColor = statusColors.pendingContainer,
            icon = Icons.Filled.Schedule
        )
        SmsLogStatus.FAILED -> StatusVisual(
            label = stringResource(R.string.status_failed),
            color = statusColors.failed,
            containerColor = statusColors.failedContainer,
            icon = Icons.Filled.ErrorOutline
        )
    }

    val providerAccent = when (entry.providerEnum) {
        PaymentProvider.BKASH -> BkashAccent
        PaymentProvider.NAGAD -> NagadAccent
        PaymentProvider.ROCKET -> RocketAccent
        PaymentProvider.UNKNOWN -> MaterialTheme.colorScheme.primary
    }

    val httpCodeDisplay = when {
        entry.httpCode != null -> "HTTP ${entry.httpCode}"
        entry.statusEnum == SmsLogStatus.FAILED -> noResponse
        else -> notAvailable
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top row: Sender + Provider chip + Status badge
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
                            .background(providerAccent)
                    )
                    Text(
                        text = entry.sender.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = providerAccent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = entry.providerEnum.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = providerAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusVisual.containerColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusVisual.icon,
                            contentDescription = statusVisual.label,
                            tint = statusVisual.color,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusVisual.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusVisual.color
                        )
                    }
                }
            }

            // Raw SMS Message preview
            Text(
                text = entry.rawMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Structured Metadata Grid (Amount, TrxID, Received Time, HTTP Code, Retry Count, Last Retry)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetadataField(
                        label = stringResource(R.string.label_amount),
                        value = entry.amount ?: notAvailable,
                        highlightColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetadataField(
                        label = stringResource(R.string.label_trx_id),
                        value = entry.transactionId ?: notAvailable,
                        highlightColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetadataField(
                        label = stringResource(R.string.label_received_time),
                        value = receivedTimeText,
                        modifier = Modifier.weight(1f)
                    )
                    MetadataField(
                        label = stringResource(R.string.label_http_code),
                        value = httpCodeDisplay,
                        highlightColor = statusVisual.color,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetadataField(
                        label = stringResource(R.string.label_retry_count),
                        value = "${entry.retryCount}/${SmsUploadWorker.MAX_AUTO_RETRY_LIMIT}",
                        modifier = Modifier.weight(1f)
                    )
                    MetadataField(
                        label = stringResource(R.string.label_last_retry),
                        value = lastRetryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Error details & per-item Retry button for Failed SMS
            if (!entry.errorDetails.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusVisual.containerColor.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.errorDetails,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusVisual.color,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (entry.statusEnum == SmsLogStatus.FAILED) {
                OutlinedButton(
                    onClick = { onRetrySingle(entry.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("retry_sms_button_${entry.id}"),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    border = BorderStroke(1.dp, statusVisual.color.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = statusVisual.color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.button_retry_single),
                        color = statusVisual.color
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium
            ),
            color = highlightColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class StatusVisual(
    val label: String,
    val color: Color,
    val containerColor: Color,
    val icon: ImageVector
)
