package com.regainstudy.focus.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayDisabled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.regainstudy.focus.data.AppRule
import com.regainstudy.focus.data.InstalledAppInfo
import com.regainstudy.focus.theme.LocalReGainPalette
import com.regainstudy.focus.ui.MainViewModel
import com.regainstudy.focus.util.PermissionUtils
import com.regainstudy.focus.util.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class AppFilter { ALL, SUGGESTED, LOCKED }

@Composable
fun BlockerScreen(
    viewModel: MainViewModel,
    onRequestNotificationPermission: () -> Unit
) {
    val palette = LocalReGainPalette.current
    val context = LocalContext.current
    val repo = viewModel.repository

    val permHealth by viewModel.permissionHealth.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val appsLoading by viewModel.appsLoading.collectAsState()
    val appRules by repo.appRules.collectAsState()
    val shortCfg by repo.shortFormConfig.collectAsState()
    val webBlockEnabled by repo.websiteBlockEnabled.collectAsState()
    val blockedDomains by repo.blockedDomains.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }
    var showAddDomainDialog by remember { mutableStateOf(false) }
    var domainInput by remember { mutableStateOf("") }
    var limitPickerApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filteredApps = remember(installedApps, appRules, searchQuery, filter) {
        installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val rule = appRules[app.packageName]
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.SUGGESTED -> app.isSuggestedDistraction
                AppFilter.LOCKED -> rule != null && (rule.blockDuringFocus || rule.alwaysBlock || rule.dailyLimitMinutes > 0)
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Distraction Blocker",
                        color = palette.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Stop Instagram Reels, YouTube Shorts & distracting apps",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = { viewModel.refreshPermissionsAndUsage() }) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh apps",
                        tint = palette.primary
                    )
                }
            }
        }

        // Permissions Health Checklist Card
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.primary)
                        Text(
                            text = "Shield Permissions",
                            color = palette.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    PermissionRow(
                        title = "Accessibility Focus Guard",
                        subtitle = "Blocks Instagram, YouTube Shorts & distracting sites",
                        granted = permHealth.accessibilityEnabled,
                        onAction = { showAccessibilityDisclosure = true }
                    )
                    PermissionRow(
                        title = "Screen Time Usage Access",
                        subtitle = "Tracks real daily usage & enforces per-app daily limits",
                        granted = permHealth.usageAccessGranted,
                        onAction = { PermissionUtils.openUsageAccessSettings(context) }
                    )
                    PermissionRow(
                        title = "Display Over Other Apps",
                        subtitle = "Ensures instant lock shield on Xiaomi, Samsung & Vivo",
                        granted = permHealth.overlayGranted,
                        onAction = { PermissionUtils.openOverlaySettings(context) }
                    )
                    if (!permHealth.notificationsGranted) {
                        PermissionRow(
                            title = "Study Timer Notifications",
                            subtitle = "Keeps timer & round completion chimes reliable",
                            granted = false,
                            onAction = onRequestNotificationPermission
                        )
                    }
                }
            }
        }

        // Signature Short-Form Doomscroll Blocker Card
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PlayDisabled,
                            contentDescription = null,
                            tint = palette.accentWarm
                        )
                        Column {
                            Text(
                                text = "Reels & Shorts Blocker",
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Keep DMs & lecture search open while stopping infinite feeds",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    ShortToggleRow(
                        title = "Block YouTube Shorts",
                        subtitle = "Blocks Shorts player & Shorts feed inside YouTube",
                        checked = shortCfg.blockYoutubeShorts,
                        onCheckedChange = { checked ->
                            repo.updateShortFormConfig { it.copy(blockYoutubeShorts = checked) }
                        }
                    )
                    ShortToggleRow(
                        title = "Block Instagram Reels",
                        subtitle = "Keeps Instagram DMs open while blocking Reels scrolling",
                        checked = shortCfg.blockInstagramReels,
                        onCheckedChange = { checked ->
                            repo.updateShortFormConfig { it.copy(blockInstagramReels = checked) }
                        }
                    )
                    ShortToggleRow(
                        title = "Block Snapchat Spotlight",
                        subtitle = "Blocks short-form Spotlight feed inside Snapchat",
                        checked = shortCfg.blockSnapchatSpotlight,
                        onCheckedChange = { checked ->
                            repo.updateShortFormConfig { it.copy(blockSnapchatSpotlight = checked) }
                        }
                    )
                    ShortToggleRow(
                        title = "Block Facebook Reels",
                        subtitle = "Prevents endless Reels feed inside Facebook",
                        checked = shortCfg.blockFacebookReels,
                        onCheckedChange = { checked ->
                            repo.updateShortFormConfig { it.copy(blockFacebookReels = checked) }
                        }
                    )
                    ShortToggleRow(
                        title = "YouTube Study Mode (Lectures Only)",
                        subtitle = "During study sessions, allows videos matching study topics (Physics, NCERT, Coding...)",
                        checked = shortCfg.youtubeStudyMode,
                        onCheckedChange = { checked ->
                            repo.updateShortFormConfig { it.copy(youtubeStudyMode = checked) }
                        }
                    )
                }
            }
        }

        // Website Blocker Card
        item {
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = palette.secondary)
                            Column {
                                Text(
                                    text = "Website Blocker",
                                    color = palette.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Blocks distracting web versions in Chrome, Brave, Firefox & Edge",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Switch(
                            checked = webBlockEnabled,
                            onCheckedChange = { repo.setWebsiteBlockEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimary,
                                checkedTrackColor = palette.primary
                            )
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        blockedDomains.forEach { domain ->
                            FilterChip(
                                selected = true,
                                onClick = { repo.removeBlockedDomain(domain) },
                                label = { Text(domain, fontSize = 12.sp) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.surfaceElevated,
                                    selectedLabelColor = palette.textPrimary
                                )
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showAddDomainDialog = true },
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Add Site", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        // Installed Apps Header + Search + Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Apps & Daily Limits",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search installed apps (Instagram, YouTube...)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == AppFilter.ALL,
                        onClick = { filter = AppFilter.ALL },
                        label = { Text("All (${installedApps.size})") }
                    )
                    FilterChip(
                        selected = filter == AppFilter.SUGGESTED,
                        onClick = { filter = AppFilter.SUGGESTED },
                        label = { Text("Top Distractions") }
                    )
                    FilterChip(
                        selected = filter == AppFilter.LOCKED,
                        onClick = { filter = AppFilter.LOCKED },
                        label = { Text("Protected") }
                    )
                }
            }
        }

        if (appsLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.primary)
                }
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                val rule = appRules[app.packageName]
                AppRuleRow(
                    app = app,
                    rule = rule,
                    onToggleFocusBlock = { viewModel.toggleFocusBlockForApp(app, it) },
                    onToggleAlwaysBlock = { viewModel.toggleAlwaysBlockForApp(app, it) },
                    onOpenLimitPicker = { limitPickerApp = app }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Prominent Privacy Disclosure before opening Android Accessibility Settings
    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = { Text("Enable ReGain Focus Guard") },
            text = {
                Text(
                    "ReGain Study uses Android's Accessibility Service strictly on your device to:\n\n" +
                        "• Detect when you open selected distracting apps (like Instagram)\n" +
                        "• Block YouTube Shorts and Instagram Reels feeds\n" +
                        "• Check browser URLs against your blocked website list\n\n" +
                        "100% Private: No accessibility data, screen content, or personal information ever leaves your phone.\n\n" +
                        "Next, tap \"Downloaded Apps\" -> \"ReGain Focus Guard\" and turn it ON."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosure = false
                        PermissionUtils.openAccessibilitySettings(context)
                    }
                ) {
                    Text("Open Accessibility Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    if (showAddDomainDialog) {
        AlertDialog(
            onDismissRequest = { showAddDomainDialog = false },
            title = { Text("Block Website") },
            text = {
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    label = { Text("e.g. instagram.com, twitch.tv") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repo.addBlockedDomain(domainInput)
                        domainInput = ""
                        showAddDomainDialog = false
                    }
                ) {
                    Text("Block Site")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDomainDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    limitPickerApp?.let { targetApp ->
        val currentRule = appRules[targetApp.packageName]
        val options = listOf(0, 10, 15, 20, 30, 45, 60, 90, 120)
        AlertDialog(
            onDismissRequest = { limitPickerApp = null },
            title = { Text("${targetApp.label} Daily Limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose max daily screen time before ReGain locks ${targetApp.label}:",
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        options.forEach { mins ->
                            FilterChip(
                                selected = (currentRule?.dailyLimitMinutes ?: 0) == mins,
                                onClick = {
                                    viewModel.setDailyLimitForApp(targetApp, mins)
                                    limitPickerApp = null
                                },
                                label = { Text(if (mins == 0) "No Limit" else "${mins}m/day") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow 10s Mindful Pause", fontSize = 13.sp)
                        Switch(
                            checked = currentRule?.mindfulPauseEnabled ?: true,
                            onCheckedChange = { viewModel.toggleMindfulPauseForApp(targetApp, it) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { limitPickerApp = null }) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    val palette = LocalReGainPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Enabled",
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Active",
                    color = palette.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ShortToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalReGainPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimary,
                checkedTrackColor = palette.primary
            )
        )
    }
}

@Composable
private fun AppRuleRow(
    app: InstalledAppInfo,
    rule: AppRule?,
    onToggleFocusBlock: (Boolean) -> Unit,
    onToggleAlwaysBlock: (Boolean) -> Unit,
    onOpenLimitPicker: () -> Unit
) {
    val palette = LocalReGainPalette.current
    val context = LocalContext.current

    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = withContext(Dispatchers.IO) {
            UsageStatsHelper.getAppIconBitmap(context, app.packageName)
        }
    }

    val focusBlocked = rule?.blockDuringFocus == true
    val alwaysBlocked = rule?.alwaysBlock == true
    val dailyLimit = rule?.dailyLimitMinutes ?: 0

    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (focusBlocked || alwaysBlocked || dailyLimit > 0) {
                    palette.primary.copy(alpha = 0.45f)
                } else {
                    palette.surfaceBorder
                },
                RoundedCornerShape(18.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = app.label,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(palette.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Apps, contentDescription = null, tint = palette.textSecondary)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.label,
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (app.isSuggestedDistraction) {
                            Surface(
                                color = palette.accentWarm.copy(alpha = 0.16f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Focus Risk",
                                    color = palette.accentWarm,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (app.todayMinutes > 0) "${app.todayMinutes}m used today" else "0m used today",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = focusBlocked,
                    onClick = { onToggleFocusBlock(!focusBlocked) },
                    label = { Text("Focus Lock", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primaryContainer,
                        selectedLabelColor = palette.onPrimaryContainer
                    )
                )
                FilterChip(
                    selected = alwaysBlocked,
                    onClick = { onToggleAlwaysBlock(!alwaysBlocked) },
                    label = { Text("Always Lock", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.danger.copy(alpha = 0.22f),
                        selectedLabelColor = palette.danger
                    )
                )
                FilterChip(
                    selected = dailyLimit > 0,
                    onClick = onOpenLimitPicker,
                    label = {
                        Text(
                            if (dailyLimit > 0) "Limit ${dailyLimit}m" else "Daily Limit",
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.surfaceElevated,
                        selectedLabelColor = palette.accentWarm
                    )
                )
            }
        }
    }
}
