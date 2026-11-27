package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import com.example.ui.icons.rounded.DeleteSweep
import com.example.ui.icons.rounded.NotificationsActive
import com.example.ui.icons.rounded.Sync
import com.example.ui.icons.rounded.Timer
import com.example.ui.icons.rounded.Tune
import com.example.ui.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.NotificationEntity
import com.example.data.local.NotificationPrefs
import com.example.model.NotificationCategory
import com.example.model.NotificationSeverity
import com.example.ui.components.GlassBubbleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassChip
import com.example.ui.components.GlassConfirmDialog
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.components.LiquidGlassFrostedButton
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.theme.DeepSapphire
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.FrostedPearl
import com.example.ui.theme.IceCyan
import com.example.ui.theme.LiquidEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmGold
import com.example.util.FormatUtils
import com.example.util.KronoSoundCue
import com.example.util.LocalKronoSound

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
  notifications: List<NotificationEntity>,
  onBack: () -> Unit,
  onMarkAllRead: () -> Unit,
  onClearAll: () -> Unit,
  onDismissItem: (Long) -> Unit,
  onActionClick: (String) -> Unit,
  modifier: Modifier = Modifier,
  notifPrefs: NotificationPrefs = NotificationPrefs(),
  hasOsNotificationPermission: Boolean = true,
  onToggleLowStorage: (Boolean) -> Unit = {},
  onToggleDuplicates: (Boolean) -> Unit = {},
  onToggleInactivity: (Boolean) -> Unit = {},
  onToggleActivity: (Boolean) -> Unit = {},
  onToggleHeadsUpPush: (Boolean) -> Unit = {},
  onToggleBackgroundMonitor: (Boolean) -> Unit = {},
  onSendTestAlert: () -> Unit = {},
  onOpenOsNotificationSettings: () -> Unit = {},
  onOpenAppearanceSettings: (() -> Unit)? = null,
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0=All, 1=Storage & Duplicates, 2=Activity
  var showSettingsPanel by remember { mutableStateOf(false) }
  var showClearAllConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) { onMarkAllRead() }

  val filtered =
    remember(notifications, selectedTab) {
      when (selectedTab) {
        1 -> notifications.filter { it.category == NotificationCategory.STORAGE_DUPLICATES }
        2 -> notifications.filter { it.category == NotificationCategory.ACTIVITY }
        else -> notifications
      }
    }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .statusBarsPadding()
        .widthIn(max = 900.dp)
        .padding(top = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      GlassBubbleButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back to Home",
        onClick = onBack,
        soundCue = KronoSoundCue.BACK,
        modifier = Modifier.testTag("notifications_back"),
      )
      Text(
        text = "Notifications",
        style = MaterialTheme.typography.headlineSmall,
        color = TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      GlassBubbleButton(
        icon = Icons.Rounded.Tune,
        contentDescription = "Alert Preferences",
        onClick = { showSettingsPanel = !showSettingsPanel },
        isActive = showSettingsPanel,
        tint = if (showSettingsPanel) IceCyan else FrostedPearl,
        accentStart = IceCyan,
        accentEnd = NeonViolet,
        modifier = Modifier.testTag("notifications_settings_toggle"),
      )
      if (notifications.isNotEmpty()) {
        GlassChip(
          label = "Clear",
          selected = false,
          leadingIcon = Icons.Rounded.DeleteSweep,
          onClick = { showClearAllConfirm = true },
          accentColor = WarmAmber,
          modifier = Modifier.testTag("notifications_clear_all"),
        )
      }
    }

    AnimatedVisibility(visible = showSettingsPanel) {
      GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("notifications_settings_panel"),
        cornerRadius = 22.dp,
        borderAccentStart = IceCyan.copy(alpha = 0.72f),
        borderAccentEnd = WarmGold.copy(alpha = 0.52f),
        fillAlphaTop = 0.24f,
        fillAlphaBottom = 0.12f,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Alert & Background Preferences",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          NotifPrefSwitchRow(
            title = "Low Storage Alerts (<15% Free)",
            subtitle = "Notify when internal storage gets tight",
            checked = notifPrefs.lowStorageEnabled,
            onCheckedChange = onToggleLowStorage,
            testTag = "notif_pref_low_storage",
          )
          NotifPrefSwitchRow(
            title = "Duplicate File Scan Alerts",
            subtitle = "Alert when identical copies can be cleaned manually",
            checked = notifPrefs.duplicatesEnabled,
            onCheckedChange = onToggleDuplicates,
            testTag = "notif_pref_duplicates",
          )
          NotifPrefSwitchRow(
            title = "30-Min Playback Inactivity",
            subtitle = "Auto-pause reminder when idle during media playback",
            checked = notifPrefs.inactivityEnabled,
            onCheckedChange = onToggleInactivity,
            testTag = "notif_pref_inactivity",
          )
          NotifPrefSwitchRow(
            title = "Offline Import & Drive Sync Logs",
            subtitle = "Log imported files and Google Drive sync summaries",
            checked = notifPrefs.activityEnabled,
            onCheckedChange = onToggleActivity,
            testTag = "notif_pref_activity",
          )
          NotifPrefSwitchRow(
            title = "OS Heads-Up Banner Push",
            subtitle = "Show status-bar notifications (requires OS permission)",
            checked = notifPrefs.headsUpPushEnabled,
            onCheckedChange = onToggleHeadsUpPush,
            testTag = "notif_pref_heads_up",
          )
          NotifPrefSwitchRow(
            title = "Background Storage Monitor (6h Job)",
            subtitle = "Runs via JobScheduler; subject to OS Doze & battery limits",
            checked = notifPrefs.backgroundMonitorEnabled,
            onCheckedChange = onToggleBackgroundMonitor,
            testTag = "notif_pref_bg_monitor",
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            GlassChip(
              label = if (hasOsNotificationPermission) "OS Permission: Granted" else "Enable OS Alerts",
              selected = hasOsNotificationPermission,
              leadingIcon = Icons.Rounded.NotificationsActive,
              onClick = onOpenOsNotificationSettings,
              accentColor = if (hasOsNotificationPermission) NeonGreen else WarmAmber,
              modifier = Modifier.testTag("notifications_os_perm_chip"),
            )
            GlassChip(
              label = "Send Test Alert",
              selected = false,
              leadingIcon = Icons.Rounded.Notifications,
              onClick = onSendTestAlert,
              accentColor = IceCyan,
              soundCue = KronoSoundCue.PRIMARY,
              modifier = Modifier.testTag("notifications_test_alert"),
            )
            if (onOpenAppearanceSettings != null) {
              GlassChip(
                label = "Font & Sound Settings",
                selected = false,
                leadingIcon = Icons.Rounded.Tune,
                onClick = onOpenAppearanceSettings,
                accentColor = LiquidEmerald,
                soundCue = KronoSoundCue.TAP,
                modifier = Modifier.testTag("notifications_open_appearance_settings"),
              )
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        GlassChip(label = "All", selected = selectedTab == 0, onClick = { selectedTab = 0 }, accentColor = NeonCyan)
      }
      item {
        GlassChip(label = "Storage & Duplicates", selected = selectedTab == 1, onClick = { selectedTab = 1 }, accentColor = WarmAmber)
      }
      item {
        GlassChip(label = "Activity", selected = selectedTab == 2, onClick = { selectedTab = 2 }, accentColor = NeonViolet)
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    if (filtered.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        GlassCard(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 24.dp,
          borderAccentStart = NeonGreen.copy(alpha = 0.55f),
          borderAccentEnd = NeonCyan.copy(alpha = 0.45f),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = NeonGreen,
              modifier = Modifier.size(44.dp),
            )
            Text(
              text = "All clear — no active alerts",
              style = MaterialTheme.typography.titleMedium,
              color = TextPrimary,
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Storage notices, duplicate scans, and playback inactivity alerts appear here.",
              style = MaterialTheme.typography.bodySmall,
              color = TextSecondary,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else {
      val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = navBottom + 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(filtered, key = { it.id }) { item ->
          val accent =
            when (item.severity) {
              NotificationSeverity.WARNING -> WarmAmber
              NotificationSeverity.CYAN_INFO -> NeonCyan
              NotificationSeverity.VIOLET_SYSTEM -> NeonViolet
            }
          val icon =
            when (item.severity) {
              NotificationSeverity.WARNING -> Icons.Rounded.WarningAmber
              NotificationSeverity.CYAN_INFO -> Icons.Rounded.Sync
              NotificationSeverity.VIOLET_SYSTEM -> Icons.Rounded.Timer
            }
          GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            borderAccentStart = accent.copy(alpha = 0.72f),
            borderAccentEnd = accent.copy(alpha = 0.2f),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                LiquidGlassIconOrb(
                  icon = icon,
                  contentDescription = null,
                  accent = accent,
                  secondaryAccent = if (accent == WarmAmber) WarmGold else ElectricBlue,
                  boxSize = 44.dp,
                  iconSize = 22.dp,
                  cornerRadius = 14.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                  Text(
                    FormatUtils.formatRelativeTime(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                  )
                }
              }

              Text(item.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                LiquidGlassFrostedButton(onClick = { onDismissItem(item.id) }) {
                  Text("Dismiss", color = TextPrimary)
                }
                val route = item.actionRoute
                val label = item.actionLabel
                if (route != null && label != null && label != "Dismiss") {
                  LiquidGlassActionButton(
                    onClick = { onActionClick(route) },
                    accentStart = LiquidEmerald,
                    accentEnd = if (accent == WarmAmber) WarmGold else IceCyan,
                  ) {
                    Text(label, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showClearAllConfirm) {
    GlassConfirmDialog(
      title = "Clear All Alerts?",
      message = "Remove all ${notifications.size} notification(s) from your in-app alert history?",
      confirmLabel = "Clear All",
      isDestructive = true,
      onConfirm = {
        showClearAllConfirm = false
        onClearAll()
      },
      onDismiss = { showClearAllConfirm = false },
    )
  }
}

@Composable
private fun NotifPrefSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  val playSound = LocalKronoSound.current
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable {
          playSound(KronoSoundCue.TOGGLE)
          onCheckedChange(!checked)
        }
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = { newValue ->
        playSound(KronoSoundCue.TOGGLE)
        onCheckedChange(newValue)
      },
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = FrostedPearl,
          checkedTrackColor = LiquidEmerald.copy(alpha = 0.72f),
          uncheckedThumbColor = TextSecondary,
          uncheckedTrackColor = DeepSapphire.copy(alpha = 0.6f),
        ),
    )
  }
}
