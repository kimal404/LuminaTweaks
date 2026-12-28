@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luminatweaks.R
import com.luminatweaks.data.LocalModuleInfo
import com.luminatweaks.data.ModuleUpdateRepository
import com.luminatweaks.data.RemoteReleaseInfo
import com.luminatweaks.data.UpdateCheckResult
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.TouchOriginDialog
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.component.rememberDialogOrigin
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

private enum class UpdatePhase {
    IDLE,
    UP_TO_DATE,
    CHECKING,
    DOWNLOADING,
    FLASHING,
    READY_TO_REBOOT
}

@Composable
fun ModuleUpdateScreen(
    onBackClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val isFloating = LocalFloatingNavBar.current

    var localInfo by remember { mutableStateOf<LocalModuleInfo?>(null) }
    var phase by remember { mutableStateOf(UpdatePhase.IDLE) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var pendingRelease by remember { mutableStateOf<RemoteReleaseInfo?>(null) }

    val checkOrigin = rememberDialogOrigin()
    var dialogOriginPoint by remember { mutableStateOf(Offset(0.5f, 0.5f)) }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset
    val hazeState = remember { HazeState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    LaunchedEffect(Unit) {
        localInfo = ModuleUpdateRepository.readLocalModuleInfo()
    }

    fun startInstall(release: RemoteReleaseInfo) {
        pendingRelease = null
        isErrorStatus = false
        downloadProgress = 0f
        phase = UpdatePhase.DOWNLOADING
        statusText = context.getString(R.string.module_update_status_downloading, release.tagName)

        scope.launch {
            val result = ModuleUpdateRepository.downloadAndFlash(
                context = context,
                release = release,
                onProgress = { progress ->
                    downloadProgress = progress
                },
                onFlashing = {
                    phase = UpdatePhase.FLASHING
                    statusText = context.getString(R.string.module_update_status_flashing)
                }
            )
            if (result.success) {
                phase = UpdatePhase.READY_TO_REBOOT
                isErrorStatus = false
                statusText = context.getString(R.string.module_update_status_reboot)
            } else {
                phase = UpdatePhase.IDLE
                isErrorStatus = true
                statusText = result.output.ifBlank {
                    context.getString(R.string.module_update_err_install_failed)
                }
            }
        }
    }

    fun runCheck() {
        if (phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.FLASHING) {
            return
        }
        dialogOriginPoint = checkOrigin.origin
        isErrorStatus = false
        phase = UpdatePhase.CHECKING
        statusText = context.getString(R.string.module_update_status_checking)

        scope.launch {
            when (val res = ModuleUpdateRepository.checkLatestRelease(context)) {
                is UpdateCheckResult.UpToDate -> {
                    localInfo = res.local
                    phase = UpdatePhase.UP_TO_DATE
                    isErrorStatus = false
                    statusText = context.getString(R.string.module_update_status_up_to_date, res.latestTag)
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    localInfo = res.local
                    phase = UpdatePhase.IDLE
                    isErrorStatus = false
                    statusText = context.getString(R.string.module_update_status_available, res.remote.tagName)
                    pendingRelease = res.remote
                }
                is UpdateCheckResult.Error -> {
                    phase = UpdatePhase.IDLE
                    isErrorStatus = true
                    statusText = res.message
                }
            }
        }
    }

    val isBusy = phase == UpdatePhase.CHECKING ||
        phase == UpdatePhase.DOWNLOADING ||
        phase == UpdatePhase.FLASHING

    val heroContainerColor by animateColorAsState(
        targetValue = when {
            isErrorStatus -> scheme.errorContainer
            phase == UpdatePhase.READY_TO_REBOOT -> scheme.tertiaryContainer
            isBusy -> scheme.secondaryContainer
            else -> scheme.primaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "updateHeroContainer"
    )
    val heroContentColor by animateColorAsState(
        targetValue = when {
            isErrorStatus -> scheme.onErrorContainer
            phase == UpdatePhase.READY_TO_REBOOT -> scheme.onTertiaryContainer
            isBusy -> scheme.onSecondaryContainer
            else -> scheme.onPrimaryContainer
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "updateHeroContent"
    )
    val heroButtonContainer by animateColorAsState(
        targetValue = when {
            isErrorStatus -> scheme.error
            phase == UpdatePhase.READY_TO_REBOOT -> scheme.tertiary
            else -> scheme.primary
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "updateHeroBtnContainer"
    )
    val heroButtonContent by animateColorAsState(
        targetValue = when {
            isErrorStatus -> scheme.onError
            phase == UpdatePhase.READY_TO_REBOOT -> scheme.onTertiary
            else -> scheme.onPrimary
        },
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "updateHeroBtnContent"
    )

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = scheme.background,
        topBar = {
            Box(
                modifier = Modifier.luminaHazeHeader(
                    hazeState = hazeState,
                    surfaceColor = scheme.background,
                    overlappedFraction = scrollBehavior.state.overlappedFraction
                )
            ) {
                LargeFlexibleTopAppBar(
                    navigationIcon = {
                        LuminaBackButton(
                            onBack = onBackClick,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.module_update_title),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    scrollBehavior = scrollBehavior,
                    windowInsets = TopAppBarDefaults.windowInsets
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
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "update_status_hero") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = spring()),
                    shape = RoundedCornerShape(LocalCornerRadius.current),
                    color = heroContainerColor,
                    contentColor = heroContentColor,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(heroContentColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    phase == UpdatePhase.CHECKING || phase == UpdatePhase.FLASHING -> {
                                        CircularWavyProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = heroContentColor,
                                            trackColor = heroContentColor.copy(alpha = 0.24f)
                                        )
                                    }
                                    isErrorStatus -> {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = heroContentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    phase == UpdatePhase.READY_TO_REBOOT -> {
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = null,
                                            tint = heroContentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    phase == UpdatePhase.UP_TO_DATE -> {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = heroContentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    else -> {
                                        Icon(
                                            imageVector = Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = heroContentColor,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "LuminaTweaks",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = heroContentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = heroContentColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = localInfo?.version ?: "...",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        color = heroContentColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = statusText ?: stringResource(R.string.module_update_status_ready),
                            transitionSpec = {
                                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                            },
                            label = "updateStatusText"
                        ) { targetStatus ->
                            Text(
                                text = targetStatus,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = heroContentColor.copy(alpha = 0.88f)
                            )
                        }

                        when (phase) {
                            UpdatePhase.CHECKING, UpdatePhase.FLASHING -> {
                                LinearWavyProgressIndicator(
                                    color = heroContentColor,
                                    trackColor = heroContentColor.copy(alpha = 0.24f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                )
                            }
                            UpdatePhase.DOWNLOADING -> {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LinearWavyProgressIndicator(
                                        progress = { downloadProgress },
                                        color = heroContentColor,
                                        trackColor = heroContentColor.copy(alpha = 0.24f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                    )
                                    Text(
                                        text = "${(downloadProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = heroContentColor.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                            UpdatePhase.READY_TO_REBOOT -> {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch { ModuleUpdateRepository.rebootDevice() }
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = heroButtonContainer,
                                        contentColor = heroButtonContent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.module_update_reboot_now),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            UpdatePhase.IDLE, UpdatePhase.UP_TO_DATE -> {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        runCheck()
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = heroButtonContainer,
                                        contentColor = heroButtonContent
                                    ),
                                    modifier = checkOrigin
                                        .trackedModifier()
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.module_update_check_title),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "update_info_section") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ModuleUpdateSectionLabel(text = stringResource(R.string.module_update_section_info))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ModuleUpdateInfoRow(
                            index = 0,
                            count = 2,
                            icon = Icons.Rounded.Tag,
                            title = stringResource(R.string.module_update_version_label),
                            subtitle = localInfo?.let {
                                stringResource(R.string.module_update_version_code_format, it.versionCode)
                            } ?: "...",
                            trailingBadge = localInfo?.version ?: "..."
                        )

                        ModuleUpdateActionRow(
                            index = 1,
                            count = 2,
                            icon = Icons.Rounded.Article,
                            title = stringResource(R.string.module_update_github_title),
                            subtitle = stringResource(R.string.module_update_github_subtitle),
                            onClick = {
                                uriHandler.openUri("https://github.com/kimal404/LuminaTweaks/releases")
                            }
                        )
                    }
                }
            }
        }
    }

    val releaseDialog = pendingRelease
    TouchOriginDialog(
        visible = releaseDialog != null,
        onDismiss = { pendingRelease = null },
        origin = dialogOriginPoint
    ) {
        if (releaseDialog != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.module_update_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = CircleShape,
                    color = scheme.secondaryContainer
                ) {
                    Text(
                        text = "${localInfo?.version ?: "-"} → ${releaseDialog.tagName}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        color = scheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = scheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.module_update_changelog_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.primary
                        )
                        Text(
                            text = releaseDialog.changelog.ifBlank {
                                stringResource(R.string.module_update_no_changelog)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { pendingRelease = null },
                        shape = CircleShape
                    ) {
                        Text(
                            text = stringResource(R.string.module_update_action_later),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            startInstall(releaseDialog)
                        },
                        shape = CircleShape
                    ) {
                        Text(
                            text = stringResource(R.string.module_update_action_update),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleUpdateSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        ),
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
    )
}

@Composable
private fun ModuleUpdateInfoRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: String
) {
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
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
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = scheme.secondaryContainer
        ) {
            Text(
                text = trailingBadge,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun ModuleUpdateActionRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val shape = connectedContainerShape(index = index, count = count)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.985f, enabled)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScaleModifier)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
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
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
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
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
