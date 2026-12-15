@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminatweaks.R
import com.luminatweaks.data.AppProfileConfig
import com.luminatweaks.data.ConfigRepository
import com.luminatweaks.data.DisplayRrMode
import com.luminatweaks.model.AppItem
import com.luminatweaks.ui.component.AospStatusPill
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppFilterTab {
    ALL,
    GAMES,
    SYSTEM
}

private enum class AppSortMode {
    ACTIVE_FIRST,
    NAME_ASC
}

private object LuminaAppIconCache {
    private val cache = LruCache<String, ImageBitmap>(150)

    fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }

    fun clear() = synchronized(cache) { cache.evictAll() }

    suspend fun loadIcon(pm: PackageManager, packageName: String, targetSizePx: Int): ImageBitmap =
        withContext(Dispatchers.IO) {
            get(packageName)?.let { return@withContext it }

            val drawable = runCatching {
                pm.getApplicationIcon(packageName)
            }.getOrElse {
                pm.defaultActivityIcon
            }

            val bitmap = Bitmap.createBitmap(targetSizePx, targetSizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, targetSizePx, targetSizePx)
            drawable.draw(canvas)

            val imageBitmap = bitmap.asImageBitmap()
            synchronized(cache) {
                cache.put(packageName, imageBitmap)
            }
            imageBitmap
        }
}

@Composable
private fun appsLocalizedLabel(id: String, en: String): String {
    val isIndonesian = remember {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        lang == "in" || lang == "id"
    }
    return if (isIndonesian) id else en
}

private fun buildAppMicroChips(
    cfg: AppProfileConfig,
    isGlobalLiteMode: Boolean,
    rrModes: List<DisplayRrMode>
): List<String> {
    val chips = ArrayList<String>(5)
    val isLite = when (cfg.liteMode.trim().lowercase(Locale.ROOT)) {
        "on", "true", "1" -> true
        "off", "false", "0" -> false
        else -> isGlobalLiteMode
    }
    chips.add(if (isLite) "Perf Lite" else "Perf")

    val rawRr = cfg.refreshRate.trim()
    if (rawRr.isNotEmpty() && !rawRr.equals("default", ignoreCase = true)) {
        val num = rawRr.toIntOrNull()
        val resolvedHz = if (num != null) {
            rrModes.firstOrNull { it.id == num }?.hz
                ?: rrModes.firstOrNull { it.hz == num }?.hz
                ?: num.takeIf { it in 30..240 }
        } else {
            null
        }
        if (resolvedHz != null) {
            chips.add("${resolvedHz}Hz")
        }
    }

    if (cfg.dnd.trim().equals("on", ignoreCase = true)) {
        chips.add("DND")
    }

    val isAngle = cfg.textureDriver.equals("angle", ignoreCase = true) || cfg.textureEnabled
    if (isAngle) {
        val lod = if (cfg.textureLod > 0) cfg.textureLod else cfg.textureDetail
        chips.add(if (lod > 0) "ANGLE L$lod" else "ANGLE")
    }

    if (cfg.benchmark) {
        chips.add("Bench")
    }

    return chips
}

private suspend fun awaitPagerSettled(pagerState: PagerState?) {
    pagerState ?: return
    snapshotFlow { pagerState.isScrollInProgress }.first { !it }
}

@Composable
fun AppsScreen(
    modifier: Modifier = Modifier,
    pagerState: PagerState? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val packageManager = remember { context.packageManager }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val topAppBarState = rememberTopAppBarState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topAppBarState)
    val hazeState = remember { HazeState() }

    var rawApps by remember { mutableStateOf(emptyList<AppItem>()) }
    var detectedGamePkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(AppFilterTab.ALL) }
    var sortMode by remember { mutableStateOf(AppSortMode.ACTIVE_FIRST) }
    var isGlobalLiteMode by remember {
        mutableStateOf(ConfigRepository.cachedTweaksState?.isGlobalLiteMode ?: false)
    }
    var rrModes by remember {
        mutableStateOf(ConfigRepository.cachedTweaksState?.rrModes ?: emptyList())
    }

    val appConfigs = remember { mutableStateMapOf<String, AppProfileConfig>() }
    var selectedPackageName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        awaitPagerSettled(pagerState)
        val tweaksState = runCatching { ConfigRepository.getTweaksState() }.getOrNull()
        if (tweaksState != null) {
            isGlobalLiteMode = tweaksState.isGlobalLiteMode
            rrModes = tweaksState.rrModes
        }

        val loadedConfigs = ConfigRepository.getAppConfigs()
        appConfigs.clear()
        appConfigs.putAll(loadedConfigs)

        val apps = ConfigRepository.cachedApps ?: ConfigRepository.loadInstalledApps(packageManager)
        rawApps = apps
        detectedGamePkgs = withContext(Dispatchers.IO) {
            runCatching {
                ConfigRepository.detectInstalledGames(packageManager)
                    .map { it.packageName }
                    .toSet()
            }.getOrDefault(emptySet())
        }
        isLoading = false

        val syncedConfigs = ConfigRepository.syncInstalledGameWhitelist(apps.map { it.packageName })
        appConfigs.clear()
        appConfigs.putAll(syncedConfigs)
    }

    val refreshApps: () -> Unit = {
        if (!isRefreshing) {
            coroutineScope.launch {
                isRefreshing = true
                try {
                    LuminaAppIconCache.clear()
                    val tweaksState = runCatching {
                        ConfigRepository.getTweaksState(forceRefresh = true)
                    }.getOrNull()
                    if (tweaksState != null) {
                        isGlobalLiteMode = tweaksState.isGlobalLiteMode
                        rrModes = tweaksState.rrModes
                    }
                    val refreshedApps = ConfigRepository.loadInstalledApps(
                        packageManager,
                        forceRefresh = true
                    )
                    rawApps = refreshedApps
                    detectedGamePkgs = withContext(Dispatchers.IO) {
                        runCatching {
                            ConfigRepository.detectInstalledGames(packageManager)
                                .map { it.packageName }
                                .toSet()
                        }.getOrDefault(emptySet())
                    }
                    val syncedConfigs = ConfigRepository.syncInstalledGameWhitelist(
                        refreshedApps.map { it.packageName }
                    )
                    appConfigs.clear()
                    appConfigs.putAll(syncedConfigs)
                    delay(350L)
                } finally {
                    isRefreshing = false
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { focusManager.clearFocus() }
    }

    val activeApp = rawApps.find { it.packageName == selectedPackageName }
    val configSnapshot = appConfigs.toMap()

    fun isAppEnabled(pkg: String): Boolean {
        return configSnapshot[pkg]?.let { !it.disabled && it.saklarUtama }
            ?: ConfigRepository.isAppActive(pkg)
    }

    val filteredApps = remember(rawApps, activeFilter, searchQuery, sortMode, configSnapshot, detectedGamePkgs) {
        val base = when (activeFilter) {
            AppFilterTab.ALL -> rawApps.filter { !it.isSystemApp }
            AppFilterTab.GAMES -> rawApps.filter {
                it.isGame ||
                    detectedGamePkgs.contains(it.packageName) ||
                    ConfigRepository.defaultGames.contains(it.packageName)
            }
            AppFilterTab.SYSTEM -> rawApps.filter { it.isSystemApp }
        }

        val queried = if (searchQuery.isBlank()) {
            base
        } else {
            base.filter { app ->
                app.name.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true)
            }
        }

        when (sortMode) {
            AppSortMode.ACTIVE_FIRST -> queried.sortedWith(
                compareByDescending<AppItem> { isAppEnabled(it.packageName) }
                    .thenBy { it.name.lowercase() }
            )
            AppSortMode.NAME_ASC -> queried.sortedBy { it.name.lowercase() }
        }
    }

    val isFloating = LocalFloatingNavBar.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LuminaDrillTransition(
        targetState = activeApp,
        isForward = { _, target -> target != null },
        contentKey = { it?.packageName ?: "apps_list" }
    ) { targetApp ->
        if (targetApp != null) {
            val currentProfile = appConfigs[targetApp.packageName]
                ?: AppProfileConfig(pkg = targetApp.packageName)
            AppProfileScreen(
                app = targetApp,
                profile = currentProfile,
                onProfileChanged = { updated ->
                    appConfigs[updated.pkg] = updated
                    coroutineScope.launch {
                        ConfigRepository.saveAppConfig(updated)
                    }
                },
                onBack = { selectedPackageName = null }
            )
        } else {
            BackHandler(enabled = isSearchFocused || searchQuery.isNotEmpty()) {
                if (searchQuery.isNotEmpty()) {
                    searchQuery = ""
                }
                isSearchFocused = false
                focusManager.clearFocus()
                keyboardController?.hide()
            }

            val scheme = MaterialTheme.colorScheme
            val outerRadius = LocalCornerRadius.current
            val innerRadius = if (outerRadius <= 4.dp) outerRadius else 4.dp

            val pullToRefreshState = rememberPullToRefreshState()

            Scaffold(
                modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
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
                            title = {
                                Text(
                                    text = stringResource(R.string.apps_title),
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pullToRefresh(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing,
                            onRefresh = refreshApps
                        )
                ) {
                    if (isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding()),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularWavyProgressIndicator(color = scheme.primary)
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .hazeSource(state = hazeState),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = innerPadding.calculateTopPadding() + 4.dp,
                                bottom = if (isFloating) 112.dp + navBottomInset else 28.dp + navBottomInset
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            item(key = "search_bar") {
                                val searchBg by animateColorAsState(
                                    targetValue = if (isSearchFocused) {
                                        scheme.surfaceContainerHighest
                                    } else {
                                        scheme.surfaceContainerHigh
                                    },
                                    animationSpec = tween(durationMillis = 180),
                                    label = "searchBarBg"
                                )

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .height(50.dp),
                                    shape = CircleShape,
                                    color = searchBg,
                                    shadowElevation = 0.dp,
                                    onClick = { focusRequester.requestFocus() }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = if (isSearchFocused) scheme.primary else scheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )

                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    text = stringResource(R.string.apps_search_placeholder),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = scheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            BasicTextField(
                                                value = searchQuery,
                                                onValueChange = { searchQuery = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = scheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(scheme.primary),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(
                                                    onSearch = {
                                                        focusManager.clearFocus()
                                                        keyboardController?.hide()
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(focusRequester)
                                                    .onFocusChanged { state ->
                                                        isSearchFocused = state.isFocused
                                                    }
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = searchQuery.isNotEmpty(),
                                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.8f),
                                            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.8f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(scheme.surfaceContainerLow)
                                                    .clickable { searchQuery = "" },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Clear,
                                                    contentDescription = stringResource(R.string.action_clear),
                                                    tint = scheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "filter_and_actions") {
                                val tabs = listOf(
                                    AppFilterTab.ALL to appsLocalizedLabel("Semua", "All"),
                                    AppFilterTab.GAMES to "Game",
                                    AppFilterTab.SYSTEM to appsLocalizedLabel("Sistem", "System")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        tabs.forEach { (tab, label) ->
                                            val selected = activeFilter == tab
                                            val bg by animateColorAsState(
                                                targetValue = if (selected) scheme.primary else scheme.surfaceContainerHigh,
                                                animationSpec = tween(180),
                                                label = "filterPillBg"
                                            )
                                            val fg by animateColorAsState(
                                                targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                                                animationSpec = tween(180),
                                                label = "filterPillFg"
                                            )

                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    activeFilter = tab
                                                },
                                                shape = CircleShape,
                                                color = bg
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                                    ),
                                                    color = fg,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                sortMode = if (sortMode == AppSortMode.ACTIVE_FIRST) {
                                                    AppSortMode.NAME_ASC
                                                } else {
                                                    AppSortMode.ACTIVE_FIRST
                                                }
                                            },
                                            shape = RoundedCornerShape(
                                                topStart = 18.dp,
                                                bottomStart = 18.dp,
                                                topEnd = 6.dp,
                                                bottomEnd = 6.dp
                                            ),
                                            color = if (sortMode == AppSortMode.NAME_ASC) {
                                                scheme.secondaryContainer
                                            } else {
                                                scheme.surfaceContainerHigh
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier.size(width = 42.dp, height = 36.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (sortMode == AppSortMode.NAME_ASC) {
                                                        Icons.Rounded.SortByAlpha
                                                    } else {
                                                        Icons.Rounded.SwapVert
                                                    },
                                                    contentDescription = appsLocalizedLabel("Urutkan", "Sort"),
                                                    tint = if (sortMode == AppSortMode.NAME_ASC) {
                                                        scheme.onSecondaryContainer
                                                    } else {
                                                        scheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                refreshApps()
                                            },
                                            shape = RoundedCornerShape(
                                                topStart = 6.dp,
                                                bottomStart = 6.dp,
                                                topEnd = 18.dp,
                                                bottomEnd = 18.dp
                                            ),
                                            color = scheme.surfaceContainerHigh
                                        ) {
                                            Box(
                                                modifier = Modifier.size(width = 42.dp, height = 36.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = appsLocalizedLabel("Muat ulang", "Refresh"),
                                                    tint = scheme.onSurfaceVariant,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (filteredApps.isEmpty() && !isRefreshing) {
                                item(key = "empty_state") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(outerRadius),
                                        color = scheme.surfaceContainerLow,
                                        shadowElevation = 0.dp
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 36.dp, horizontal = 20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = appsLocalizedLabel(
                                                    "Tidak ada aplikasi yang cocok",
                                                    "No matching applications found"
                                                ),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    filteredApps,
                                    key = { _, appItem -> appItem.packageName }
                                ) { index, appItem ->
                                    val currentCfg = appConfigs[appItem.packageName]
                                        ?: AppProfileConfig(pkg = appItem.packageName)
                                    val isEnabled = isAppEnabled(appItem.packageName)
                                    val configChips = remember(currentCfg, isEnabled, isGlobalLiteMode, rrModes) {
                                        if (isEnabled) {
                                            buildAppMicroChips(currentCfg, isGlobalLiteMode, rrModes)
                                        } else {
                                            emptyList()
                                        }
                                    }

                                    val rowShape = connectedContainerShape(
                                        index = index,
                                        count = filteredApps.size,
                                        outerRadius = outerRadius,
                                        innerRadius = innerRadius
                                    )

                                    AppRowCard(
                                        app = appItem,
                                        isEnabled = isEnabled,
                                        configChips = configChips,
                                        onClick = {
                                            focusManager.clearFocus()
                                            selectedPackageName = appItem.packageName
                                        },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = null,
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            ),
                                            fadeOutSpec = null
                                        ),
                                        onToggleActive = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val updated = if (!isEnabled) {
                                                currentCfg.copy(
                                                    saklarUtama = true,
                                                    disabled = false,
                                                    custom = currentCfg.custom || !ConfigRepository.defaultGames.contains(appItem.packageName)
                                                )
                                            } else {
                                                currentCfg.copy(
                                                    saklarUtama = false,
                                                    disabled = true,
                                                    custom = false
                                                )
                                            }
                                            appConfigs[appItem.packageName] = updated
                                            coroutineScope.launch {
                                                ConfigRepository.saveAppConfig(updated)
                                            }
                                        },
                                        onOpenAppInfo = {
                                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = Uri.fromParts("package", appItem.packageName, null)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        },
                                        shape = rowShape
                                    )
                                }
                            }
                        }

                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullToRefreshState,
                            isRefreshing = isRefreshing,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = innerPadding.calculateTopPadding())
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppMicroChip(
    label: String,
    highlighted: Boolean = false,
    onActiveRow: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = when {
        onActiveRow && highlighted -> scheme.primary
        onActiveRow -> scheme.onPrimaryContainer.copy(alpha = 0.12f)
        highlighted -> scheme.primaryContainer
        else -> scheme.surfaceContainerHighest
    }
    val contentColor = when {
        onActiveRow && highlighted -> scheme.onPrimary
        onActiveRow -> scheme.onPrimaryContainer
        highlighted -> scheme.onPrimaryContainer
        else -> scheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun AppIconImage(
    packageName: String,
    contentDescription: String,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp
) {
    val context = LocalContext.current
    val pm = remember(context) { context.packageManager }
    val density = LocalDensity.current
    val targetSizePx = remember(size, density) {
        with(density) { size.roundToPx() }
    }

    var appBitmap by remember(packageName) {
        mutableStateOf(LuminaAppIconCache.get(packageName))
    }

    LaunchedEffect(packageName, targetSizePx) {
        if (appBitmap == null) {
            appBitmap = runCatching {
                LuminaAppIconCache.loadIcon(pm, packageName, targetSizePx)
            }.getOrNull()
        }
    }

    Box(modifier = Modifier.size(size)) {
        Crossfade(
            targetState = appBitmap,
            animationSpec = tween(durationMillis = 200),
            label = "appIconFade"
        ) { icon ->
            if (icon == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                )
            } else {
                Image(
                    bitmap = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(cornerRadius))
                )
            }
        }
    }
}

@Composable
fun AppRowCard(
    app: AppItem,
    isEnabled: Boolean,
    configChips: List<String> = emptyList(),
    onClick: () -> Unit,
    onToggleActive: () -> Unit = {},
    onOpenAppInfo: () -> Unit = {},
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp)
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showRowMenu by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressScaleModifier = pressScale(interactionSource, 0.985f)
    val rowBg by animateColorAsState(
        targetValue = if (isEnabled) scheme.primaryContainer else scheme.surfaceContainerLow,
        animationSpec = tween(durationMillis = 200),
        label = "appRowBg"
    )
    val titleColor = if (isEnabled) scheme.onPrimaryContainer else scheme.onSurface
    val subtitleColor = if (isEnabled) {
        scheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        scheme.onSurfaceVariant
    }
    val menuButtonBg = if (isEnabled) {
        scheme.onPrimaryContainer.copy(alpha = 0.14f)
    } else {
        scheme.surfaceContainerHigh
    }
    val menuIconTint = if (isEnabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(pressScaleModifier),
        shape = shape,
        color = rowBg,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .padding(start = 14.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.padding(end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    contentDescription = app.name,
                    size = 44.dp
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp)
            ) {
                Text(
                    text = app.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedVisibility(visible = isEnabled && configChips.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val visibleChips = configChips.take(3)
                        visibleChips.forEachIndexed { idx, chip ->
                            AppMicroChip(
                                label = chip,
                                highlighted = idx == 0,
                                onActiveRow = true
                            )
                        }
                        if (configChips.size > 3) {
                            AppMicroChip(
                                label = "+${configChips.size - 3}",
                                onActiveRow = true
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isEnabled) {
                AospStatusPill(
                    text = appsLocalizedLabel("Aktif", "Active"),
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(menuButtonBg)
                        .clickable { showRowMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more),
                        tint = menuIconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }

                DropdownMenu(
                    expanded = showRowMenu,
                    onDismissRequest = { showRowMenu = false },
                    offset = DpOffset(x = 0.dp, y = 4.dp),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = scheme.surfaceContainerHigh,
                    shadowElevation = 2.dp
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isEnabled) {
                                    appsLocalizedLabel("Nonaktifkan Profil", "Disable Profile")
                                } else {
                                    appsLocalizedLabel("Aktifkan Profil", "Enable Profile")
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        onClick = {
                            showRowMenu = false
                            onToggleActive()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.profile_title),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        onClick = {
                            showRowMenu = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.profile_app_info),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        onClick = {
                            showRowMenu = false
                            onOpenAppInfo()
                        }
                    )
                }
            }
        }
    }
}
