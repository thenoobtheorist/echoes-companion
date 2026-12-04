package com.echoes.companion.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.echoes.companion.network.ConnectionState
import com.echoes.companion.network.EchoesFeedItem
import com.echoes.companion.network.FeedEventType
import com.echoes.companion.network.MdnsStatus
import com.echoes.companion.service.EchoesForegroundService
import com.echoes.companion.service.EchoesServiceBridge
import com.echoes.companion.ui.theme.Crimson
import com.echoes.companion.ui.theme.CrimsonContainer
import com.echoes.companion.ui.theme.ElevatedCardSurface
import com.echoes.companion.ui.theme.ElevatedCardVariant
import com.echoes.companion.ui.theme.Emerald
import com.echoes.companion.ui.theme.EmeraldContainer
import com.echoes.companion.ui.theme.Obsidian
import com.echoes.companion.ui.theme.SubtleOutline
import com.echoes.companion.ui.theme.TextPrimary
import com.echoes.companion.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PermissionStatusSnapshot(
    val notificationAccess: Boolean = false,
    val phoneAndCalls: Boolean = false,
    val contactsLookup: Boolean = false,
    val nearbyDevices: Boolean = false
)

@Composable
fun EchoesDashboardScreen() {
    val context = LocalContext.current
    val connectionState by EchoesServiceBridge.connectionState.collectAsStateWithLifecycle()
    val eventFeed by EchoesServiceBridge.eventFeed.collectAsStateWithLifecycle()

    var permissions by remember { mutableStateOf(readPermissionSnapshot(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissions = readPermissionSnapshot(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissions = readPermissionSnapshot(context)
    }

    Scaffold(
        containerColor = Obsidian
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DashboardHeader(
                isRunning = connectionState.isServiceRunning,
                onToggleService = {
                    if (connectionState.isServiceRunning) {
                        EchoesForegroundService.stop(context)
                    } else {
                        EchoesForegroundService.start(context)
                    }
                }
            )

            ConnectionHeroCard(state = connectionState)

            PermissionsReadinessCard(
                permissions = permissions,
                onNotificationAccessClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                onPhoneClick = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_PHONE_STATE,
                            Manifest.permission.READ_CALL_LOG,
                            Manifest.permission.CALL_PHONE
                        )
                    )
                },
                onContactsClick = {
                    permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                },
                onNearbyClick = {
                    val required = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (required.isNotEmpty()) {
                        permissionLauncher.launch(required.toTypedArray())
                    } else {
                        openAppSettings(context)
                    }
                }
            )

            LiveEventFeedCard(events = eventFeed)
        }
    }
}

@Composable
private fun DashboardHeader(
    isRunning: Boolean,
    onToggleService: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Echoes Companion",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Local Continuity Bridge",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Button(
            onClick = onToggleService,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) CrimsonContainer else Emerald,
                contentColor = if (isRunning) Crimson else Obsidian
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isRunning) "Stop" else "Start",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ConnectionHeroCard(state: ConnectionState) {
    val isConnected = state.connectedMacHostname != null
    val isError = state.mdnsStatus == MdnsStatus.ERROR

    val (statusLabel, statusColor, containerColor) = when {
        isError -> Triple("mDNS Error", Crimson, CrimsonContainer)
        isConnected -> Triple("Mac Connected", Emerald, EmeraldContainer)
        state.mdnsStatus == MdnsStatus.BROADCASTING -> Triple("Broadcasting _echoes._tcp", Emerald, EmeraldContainer)
        state.mdnsStatus == MdnsStatus.REGISTERING -> Triple("Starting mDNS...", Emerald, EmeraldContainer)
        else -> Triple("Bridge Offline", Crimson, CrimsonContainer)
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = ElevatedCardSurface)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = containerColor,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.WifiTethering,
                    contentDescription = null,
                    tint = if (state.isServiceRunning) Emerald else TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroMetricPill(
                    label = "Local Endpoint",
                    value = "${state.localIp}:${state.port}",
                    monospace = true,
                    modifier = Modifier.weight(1f)
                )
                HeroMetricPill(
                    label = "Paired Mac",
                    value = state.connectedMacHostname ?: "Waiting...",
                    icon = Icons.Rounded.LaptopMac,
                    modifier = Modifier.weight(1f)
                )
            }

            state.errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = Crimson
                )
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
    icon: ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = ElevatedCardVariant,
        border = BorderStroke(1.dp, SubtleOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PermissionsReadinessCard(
    permissions: PermissionStatusSnapshot,
    onNotificationAccessClick: () -> Unit,
    onPhoneClick: () -> Unit,
    onContactsClick: () -> Unit,
    onNearbyClick: () -> Unit
) {
    val grantedCount = listOf(
        permissions.notificationAccess,
        permissions.phoneAndCalls,
        permissions.contactsLookup,
        permissions.nearbyDevices
    ).count { it }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = ElevatedCardSurface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Permissions Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Surface(
                    shape = CircleShape,
                    color = if (grantedCount == 4) EmeraldContainer else CrimsonContainer
                ) {
                    Text(
                        text = "$grantedCount / 4 Ready",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (grantedCount == 4) Emerald else Crimson,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PermissionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notification Access",
                subtitle = "Mirror & dismiss Android notifications",
                granted = permissions.notificationAccess,
                onClick = onNotificationAccessClick
            )
            HorizontalDivider(color = SubtleOutline)
            PermissionRow(
                icon = Icons.Rounded.PhoneInTalk,
                title = "Phone & Call State",
                subtitle = "Detect ringing/offhook & place outbound calls",
                granted = permissions.phoneAndCalls,
                onClick = onPhoneClick
            )
            HorizontalDivider(color = SubtleOutline)
            PermissionRow(
                icon = Icons.Rounded.Contacts,
                title = "Contacts Lookup",
                subtitle = "Resolve caller names for incoming calls",
                granted = permissions.contactsLookup,
                onClick = onContactsClick
            )
            HorizontalDivider(color = SubtleOutline)
            PermissionRow(
                icon = Icons.Rounded.BluetoothConnected,
                title = "Nearby Devices",
                subtitle = "Bluetooth HFP & connected-device bridge",
                granted = permissions.nearbyDevices,
                onClick = onNearbyClick
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (granted) EmeraldContainer else CrimsonContainer,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) Emerald else Crimson,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (granted) Emerald else Crimson,
            modifier = Modifier.size(20.dp)
        )
        if (!granted) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Grant",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LiveEventFeedCard(events: List<EchoesFeedItem>) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(containerColor = ElevatedCardSurface)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Event Feed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = "Last 10",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (events.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No notifications or call events synced yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(events, key = { "${it.id}_${it.timestamp}" }) { event ->
                        EventFeedRow(event = event)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventFeedRow(event: EchoesFeedItem) {
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val isCall = event.type == FeedEventType.CALL_STATE

    Surface(
        shape = MaterialTheme.shapes.small,
        color = ElevatedCardVariant,
        border = BorderStroke(1.dp, SubtleOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isCall) Icons.Rounded.Call else Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = Emerald,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = event.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldContainer
                ) {
                    Text(
                        text = event.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = timeFormat.format(Date(event.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun readPermissionSnapshot(context: Context): PermissionStatusSnapshot {
    val notificationAccess = NotificationManagerCompat
        .getEnabledListenerPackages(context)
        .contains(context.packageName)

    val phoneAndCalls = hasAllPermissions(
        context,
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.CALL_PHONE
    )

    val contacts = hasAllPermissions(context, Manifest.permission.READ_CONTACTS)

    val nearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        hasAllPermissions(context, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        true
    }

    return PermissionStatusSnapshot(
        notificationAccess = notificationAccess,
        phoneAndCalls = phoneAndCalls,
        contactsLookup = contacts,
        nearbyDevices = nearby
    )
}

private fun hasAllPermissions(context: Context, vararg permissions: String): Boolean =
    permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
