@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.R
import com.luminatweaks.data.AppProfileConfig
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DisplayRrMode
import com.luminatweaks.model.AppItem
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

enum class OptionItem(val value: String) {
    OFF("off"),
    DEFAULT("default"),
    ON("on");

    companion object {
        fun fromValue(v: String): OptionItem = entries.find { it.value == v } ?: DEFAULT
    }
}

@Composable
fun OptionItem.getLabel(): String = when (this) {
    OptionItem.OFF -> stringResource(R.string.opt_off)
    OptionItem.DEFAULT -> stringResource(R.string.opt_default)
    OptionItem.ON -> stringResource(R.string.opt_on)
}

private data class ProfileSheetOption<T>(
    val value: T,
    val label: String
)

@Composable
fun AppProfileScreen(
    app: AppItem,
    profile: AppProfileConfig,
    onProfileChanged: (AppProfileConfig) -> Unit,
    onBack: () -> Unit
) {
    var inTeksturRinganScreen by remember { mutableStateOf(false) }

    LuminaDrillTransition(
        targetState = inTeksturRinganScreen,
        isForward = { _, target -> target }
    ) { showTextureScreen ->
        if (showTextureScreen) {
            TeksturRinganScreen(
                appName = app.name,
                profile = profile,
                onProfileChanged = onProfileChanged,
                onBack = { inTeksturRinganScreen = false }
            )
        } else {
            BackHandler(onBack = onBack)

            val context = LocalContext.current
            val haptic = LocalHapticFeedback.current
            val packageManager = remember { context.packageManager }
            val isFloating = LocalFloatingNavBar.current

            var rrModes by remember { mutableStateOf<List<DisplayRrMode>>(emptyList()) }
            var isGlobalTweaksDisabled by remember {
                mutableStateOf(ConfigRepository.cachedTweaksState?.isTweaksDisabled ?: false)
            }

            var showLiteModeSheet by remember { mutableStateOf(false) }
            var showRefreshRateSheet by remember { mutableStateOf(false) }
            var showDndSheet by remember { mutableStateOf(false) }
            var showChargeHoldSheet by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                rrModes = ConfigRepository.getRefreshRateModes()
                isGlobalTweaksDisabled = ConfigRepository.getTweaksState().isTweaksDisabled
            }

            val triStateOptions = remember {
                listOf(OptionItem.OFF, OptionItem.DEFAULT, OptionItem.ON)
            }

            val isTextureLocked = profile.textureEnabled || profile.textureLod > 0

            val currentHzLabel = if (profile.refreshRate == "default" || profile.refreshRate.isBlank()) {
                stringResource(R.string.opt_default)
            } else {
                val matched = rrModes.find {
                    it.id.toString() == profile.refreshRate || it.hz.toString() == profile.refreshRate
                }
                if (matched != null) "${matched.hz} Hz" else stringResource(R.string.profile_mode_format, profile.refreshRate)
            }

            val currentTextureLabel = if (!isTextureLocked) {
                stringResource(R.string.opt_off)
            } else {
                when (profile.textureLod.coerceAtLeast(profile.textureDetail)) {
                    1 -> stringResource(R.string.texture_level_1)
                    2 -> stringResource(R.string.texture_level_2)
                    3 -> stringResource(R.string.texture_level_3)
                    4 -> stringResource(R.string.texture_level_4)
                    else -> stringResource(R.string.opt_active)
                }
            }

            val packageInfo = remember(app.packageName) {
                runCatching { packageManager.getPackageInfo(app.packageName, 0) }.getOrNull()
            }

            val versionName = packageInfo?.versionName ?: "1.0.0"
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo?.longVersionCode ?: 1L
            } else {
                @Suppress("DEPRECATION")
                packageInfo?.versionCode?.toLong() ?: 1L
            }

            val isMasterEnabled = !profile.disabled && profile.saklarUtama
            val scheme = MaterialTheme.colorScheme
            val outerRadius = LocalCornerRadius.current

            val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
            val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
            val fadeSurface = scheme.background
            val hazeState = remember { HazeState() }

            fun toggleMaster(nextEnabled: Boolean) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onProfileChanged(
                    if (nextEnabled) {
                        profile.copy(
                            saklarUtama = true,
                            disabled = false,
                            custom = profile.custom || !ConfigRepository.defaultGames.contains(profile.pkg)
                        )
                    } else {
                        profile.copy(
                            saklarUtama = false,
                            disabled = true,
                            custom = false
                        )
                    }
                )
            }

            Scaffold(
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                contentWindowInsets = WindowInsets(0.dp),
                containerColor = scheme.background,
                topBar = {
                    Box(
                        modifier = Modifier
                            .luminaHazeHeader(
                                hazeState = hazeState,
                                surfaceColor = fadeSurface,
                                overlappedFraction = scrollBehavior.state.overlappedFraction
                            )
                    ) {
                        LargeFlexibleTopAppBar(
                            navigationIcon = {
                                LuminaBackButton(
                                    onBack = onBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            },
                            title = {
                                Text(
                                    text = app.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", app.packageName, null)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = stringResource(R.string.profile_app_info),
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent
                            ),
                            scrollBehavior = scrollBehavior,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        )
                    }
                }
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = hazeState),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 4.dp,
                        bottom = bottomPadding,
                        start = 16.dp,
                        end = 16.dp
                    )
                ) {
                    item(key = "app_header") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(outerRadius),
                            color = scheme.surfaceContainerLow,
                            shadowElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(remember(app.packageName) {
                                            try {
                                                packageManager.getApplicationIcon(app.packageName)
                                            } catch (_: Exception) {
                                                null
                                            }
                                        })
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = app.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$versionName ($versionCode)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = scheme.primary
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item(key = "master_switch") {
                        ProfileSectionHeader(title = stringResource(R.string.aosp_section_override))
                        ProfileSwitchRow(
                            index = 0,
                            count = 1,
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = stringResource(R.string.profile_master_switch),
                            subtitle = stringResource(
                                if (isMasterEnabled) {
                                    R.string.profile_master_enabled_desc
                                } else {
                                    R.string.profile_master_disabled_desc
                                }
                            ),
                            checked = isMasterEnabled,
                            onCheckedChange = { toggleMaster(it) }
                        )
                    }

                    item(key = "override_notice") {
                        if (!isMasterEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(outerRadius))
                                    .background(scheme.surfaceContainerLow)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProfileSquircleIcon(icon = Icons.Rounded.Info)
                                Text(
                                    text = stringResource(R.string.profile_override_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "profile_options") {
                        AnimatedVisibility(
                            visible = isMasterEnabled,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (!isGlobalTweaksDisabled) {
                                    ProfileSectionHeader(title = stringResource(R.string.profile_section_performance))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        ProfileActionRow(
                                            index = 0,
                                            count = 1,
                                            icon = Icons.Rounded.BatterySaver,
                                            title = stringResource(R.string.profile_lite_mode),
                                            subtitle = OptionItem.fromValue(profile.liteMode).getLabel(),
                                            onClick = { showLiteModeSheet = true }
                                        )
                                    }
                                }

                                ProfileSectionHeader(title = stringResource(R.string.profile_section_display_render))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    ProfileActionRow(
                                        index = 0,
                                        count = 2,
                                        icon = Icons.Rounded.Tune,
                                        title = stringResource(R.string.profile_texture),
                                        subtitle = currentTextureLabel,
                                        highlightSubtitle = isTextureLocked,
                                        onClick = { inTeksturRinganScreen = true }
                                    )
                                    ProfileActionRow(
                                        index = 1,
                                        count = 2,
                                        icon = Icons.Rounded.Speed,
                                        title = stringResource(R.string.profile_refresh_rate),
                                        subtitle = currentHzLabel,
                                        highlightSubtitle = profile.refreshRate != "default" && profile.refreshRate.isNotBlank(),
                                        onClick = { showRefreshRateSheet = true }
                                    )
                                }

                                ProfileSectionHeader(title = stringResource(R.string.profile_section_additional))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    ProfileActionRow(
                                        index = 0,
                                        count = 3,
                                        icon = Icons.Rounded.NotificationsOff,
                                        title = stringResource(R.string.profile_dnd),
                                        subtitle = OptionItem.fromValue(profile.dnd).getLabel(),
                                        onClick = { showDndSheet = true }
                                    )
                                    ProfileActionRow(
                                        index = 1,
                                        count = 3,
                                        icon = Icons.Rounded.Bolt,
                                        title = stringResource(R.string.profile_charge_hold),
                                        subtitle = OptionItem.fromValue(profile.chargeHold).getLabel(),
                                        highlightSubtitle = profile.chargeHold != "default",
                                        onClick = { showChargeHoldSheet = true }
                                    )
                                    ProfileSwitchRow(
                                        index = 2,
                                        count = 3,
                                        icon = LuminaBenchmarkIcon,
                                        title = stringResource(R.string.profile_record_benchmark),
                                        subtitle = stringResource(R.string.profile_record_benchmark_desc),
                                        checked = profile.benchmark,
                                        onCheckedChange = { enabled ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onProfileChanged(profile.copy(benchmark = enabled))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ProfileOptionSheet(
                show = showLiteModeSheet && !isGlobalTweaksDisabled,
                title = stringResource(R.string.dialog_select_lite_mode),
                options = triStateOptions.map { ProfileSheetOption(it.value, it.getLabel()) },
                isSelected = { it == profile.liteMode },
                onSelect = { value ->
                    onProfileChanged(profile.copy(liteMode = value))
                },
                onDismiss = { showLiteModeSheet = false }
            )

            val defaultOpt = listOf(ProfileSheetOption("default", stringResource(R.string.opt_default)))
            val modeOpts = rrModes.map { ProfileSheetOption(it.id.toString(), "${it.hz} Hz") }
            ProfileOptionSheet(
                show = showRefreshRateSheet,
                title = stringResource(R.string.dialog_select_refresh_rate),
                options = defaultOpt + modeOpts,
                isSelected = { value ->
                    if (value == "default") {
                        profile.refreshRate == "default" || profile.refreshRate.isBlank()
                    } else {
                        profile.refreshRate == value ||
                            rrModes.find { it.id.toString() == value }?.hz?.toString() == profile.refreshRate
                    }
                },
                onSelect = { value ->
                    onProfileChanged(profile.copy(refreshRate = value))
                },
                onDismiss = { showRefreshRateSheet = false }
            )

            ProfileOptionSheet(
                show = showDndSheet,
                title = stringResource(R.string.dialog_select_dnd),
                options = triStateOptions.map { ProfileSheetOption(it.value, it.getLabel()) },
                isSelected = { it == profile.dnd },
                onSelect = { value ->
                    onProfileChanged(profile.copy(dnd = value))
                },
                onDismiss = { showDndSheet = false }
            )

            ProfileOptionSheet(
                show = showChargeHoldSheet,
                title = stringResource(R.string.dialog_select_charge_hold),
                options = triStateOptions.map { ProfileSheetOption(it.value, it.getLabel()) },
                isSelected = { it == profile.chargeHold },
                onSelect = { value ->
                    onProfileChanged(profile.copy(chargeHold = value))
                },
                onDismiss = { showChargeHoldSheet = false }
            )
        }
    }
}

@Composable
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(
            start = 12.dp,
            end = 12.dp,
            top = 14.dp,
            bottom = 6.dp
        )
    )
}

@Composable
private fun ProfileSquircleIcon(
    icon: ImageVector,
    enabled: Boolean = true
) {
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProfileSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val outerRadius = LocalCornerRadius.current
    val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp
    val shape = connectedContainerShape(
        index = index,
        count = count,
        outerRadius = outerRadius,
        innerRadius = innerRadius
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.985f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileSquircleIcon(icon = icon)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            interactionSource = interactionSource,
            thumbContent = {
                if (checked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

@Composable
private fun ProfileActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    highlightSubtitle: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val outerRadius = LocalCornerRadius.current
    val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp
    val shape = connectedContainerShape(
        index = index,
        count = count,
        outerRadius = outerRadius,
        innerRadius = innerRadius
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.985f, enabled)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .alpha(if (enabled) 1f else 0.55f)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileSquircleIcon(icon = icon, enabled = enabled)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (highlightSubtitle) FontWeight.SemiBold else FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (highlightSubtitle) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = if (enabled) Icons.Rounded.ChevronRight else Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun <T> ProfileOptionSheet(
    show: Boolean,
    title: String,
    options: List<ProfileSheetOption<T>>,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    if (!show) return

    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val scheme = MaterialTheme.colorScheme
    val outerRadius = LocalCornerRadius.current
    val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp

    val hideSheet: (() -> Unit) -> Unit = { afterHide ->
        scope.launch {
            try {
                sheetState.hide()
            } catch (_: CancellationException) {
                return@launch
            }
            if (!sheetState.isVisible) {
                currentOnDismiss()
                afterHide()
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    ModalBottomSheet(
        onDismissRequest = currentOnDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = if (scheme.surfaceContainerLowest == Color.Black) {
            Color.Black.copy(alpha = 0.5f)
        } else {
            scheme.scrim.copy(alpha = 0.32f)
        },
        shape = sheetShape,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0.dp) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(scheme.surfaceContainerLow)
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape)
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = scheme.onSurface,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(options) { index, option ->
                    val selected = isSelected(option.value)
                    val rowShape = connectedContainerShape(
                        index = index,
                        count = options.size,
                        outerRadius = outerRadius,
                        innerRadius = innerRadius
                    )
                    val haptic = LocalHapticFeedback.current
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressScaleModifier = pressScale(interactionSource, 0.985f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(pressScaleModifier)
                            .clip(rowShape)
                            .background(
                                if (selected) scheme.secondaryContainer else scheme.surfaceContainer
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                hideSheet {}
                                onSelect(option.value)
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        ProfileRadioRing(selected = selected)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRadioRing(selected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val ringColor = if (selected) scheme.primary else scheme.onSurfaceVariant

    Box(
        modifier = Modifier.size(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val stroke = 2.dp.toPx()
            val radius = (size.width / 2f) - (stroke / 2f)
            drawCircle(
                color = ringColor,
                radius = radius,
                style = Stroke(width = stroke)
            )
            if (selected) {
                drawCircle(
                    color = scheme.primary,
                    radius = (size.width / 2f) * 0.3f
                )
            }
        }
    }
}

@Composable
fun ProfileSectionTitle(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)
    )
}
