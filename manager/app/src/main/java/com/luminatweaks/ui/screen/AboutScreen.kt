@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.luminatweaks.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.luminaHazeHeader
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalCornerRadius
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private const val GITHUB_PROFILE_URL = "https://github.com/kimal404"
private const val GITHUB_REPO_URL = "https://github.com/kimal404/LuminaTweaks"
private const val GITHUB_AVATAR_URL = "https://github.com/kimal404.png?size=256"
private const val TELEGRAM_GROUP_URL = "https://t.me/LuminaChatID"
private const val TELEGRAM_CHANNEL_URL = "https://t.me/LuminaArchID"
private const val SOCIABUZZ_URL = "https://sociabuzz.com/kimal404"

@Composable
fun AboutScreen(
    onBackClick: () -> Unit = {}
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val outerRadius = LocalCornerRadius.current
    var showLicenseDialog by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val hazeState = remember { HazeState() }
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 112.dp + navInset else 28.dp + navInset

    val localAvatarRes = remember(context) {
        context.resources.getIdentifier("avatar_kimal", "drawable", context.packageName)
    }
    val avatarModel = remember(context, localAvatarRes) {
        ImageRequest.Builder(context)
            .data(if (localAvatarRes != 0) localAvatarRes else GITHUB_AVATAR_URL)
            .crossfade(true)
            .build()
    }
    val avatarFallback = rememberVectorPainter(Icons.Rounded.Person)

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
                    navigationIcon = { LuminaBackButton(onBack = onBackClick) },
                    title = {
                        Text(
                            text = stringResource(R.string.about_title),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Spacer(modifier = Modifier.size(48.dp))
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "about_hero") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(outerRadius),
                    color = scheme.surfaceContainerLow,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = R.mipmap.ic_launcher,
                            contentDescription = stringResource(R.string.about_logo_content_desc),
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            color = scheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.about_version_format,
                                    BuildConfig.VERSION_NAME.removeSuffix(".0")
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                color = scheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroPillButton(
                                label = stringResource(R.string.about_support_group),
                                icon = TelegramVectorIcon,
                                onClick = { openExternalUrl(context, TELEGRAM_GROUP_URL) }
                            )

                            HeroPillButton(
                                label = stringResource(R.string.about_channel),
                                icon = ChannelVectorIcon,
                                onClick = { openExternalUrl(context, TELEGRAM_CHANNEL_URL) }
                            )
                        }
                    }
                }
            }

            item(key = "about_maintainer_section") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AboutSectionLabel(text = stringResource(R.string.about_section_maintainer))

                    val maintainerSource = remember { MutableInteractionSource() }
                    val maintainerPress = pressScale(maintainerSource, 0.985f)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(maintainerPress),
                        shape = RoundedCornerShape(outerRadius),
                        color = scheme.surfaceContainerLow,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = maintainerSource,
                                    indication = null
                                ) { openExternalUrl(context, GITHUB_PROFILE_URL) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = stringResource(R.string.about_avatar_content_desc),
                                placeholder = avatarFallback,
                                error = avatarFallback,
                                fallback = avatarFallback,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest),
                                contentScale = ContentScale.Crop
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "kimal404",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.about_maintainer_role),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SocialCircleButton(
                                    icon = GitHubVectorIcon,
                                    contentDescription = stringResource(R.string.about_open_github_profile),
                                    onClick = { openExternalUrl(context, GITHUB_PROFILE_URL) }
                                )

                                SocialCircleButton(
                                    icon = TelegramVectorIcon,
                                    contentDescription = stringResource(R.string.about_open_telegram_channel),
                                    onClick = { openExternalUrl(context, TELEGRAM_CHANNEL_URL) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "about_opensource_section") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AboutSectionLabel(text = stringResource(R.string.about_section_opensource))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AboutActionRow(
                            title = stringResource(R.string.about_source_title),
                            subtitle = stringResource(R.string.about_source_desc),
                            leadingIcon = Icons.Rounded.Code,
                            shape = connectedContainerShape(index = 0, count = 2),
                            onClick = { openExternalUrl(context, GITHUB_REPO_URL) }
                        )

                        AboutActionRow(
                            title = stringResource(R.string.about_license_title),
                            subtitle = stringResource(R.string.about_license_desc),
                            leadingIcon = Icons.Rounded.Description,
                            shape = connectedContainerShape(index = 1, count = 2),
                            onClick = { showLicenseDialog = true }
                        )
                    }
                }
            }

            item(key = "about_support_section") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AboutSectionLabel(text = stringResource(R.string.about_section_support))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AboutActionRow(
                            title = stringResource(R.string.about_donate_title),
                            subtitle = stringResource(R.string.about_donate_desc),
                            leadingIcon = Icons.Rounded.Favorite,
                            shape = connectedContainerShape(index = 0, count = 2),
                            onClick = { openExternalUrl(context, SOCIABUZZ_URL) }
                        )

                        AboutActionRow(
                            title = stringResource(R.string.about_star_title),
                            subtitle = stringResource(R.string.about_star_desc),
                            leadingIcon = Icons.Rounded.Star,
                            shape = connectedContainerShape(index = 1, count = 2),
                            onClick = { openExternalUrl(context, GITHUB_REPO_URL) }
                        )
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            shape = RoundedCornerShape(outerRadius),
            containerColor = scheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.about_license_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = """
                            Apache License
                            Version 2.0, January 2004
                            http://www.apache.org/licenses/

                            TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

                            Copyright 2026 kimal

                            Licensed under the Apache License, Version 2.0 (the "License");
                            you may not use this file except in compliance with the License.
                            You may obtain a copy of the License at

                                http://www.apache.org/licenses/LICENSE-2.0

                            Unless required by applicable law or agreed to in writing, software
                            distributed under the License is distributed on an "AS IS" BASIS,
                            WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
                            See the License for the specific language governing permissions and
                            limitations under the License.
                        """.trimIndent(),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_close),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }
}

@Composable
private fun HeroPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.96f)

    Surface(
        modifier = Modifier
            .height(40.dp)
            .then(scaleModifier),
        shape = CircleShape,
        color = scheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = scheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AboutSectionLabel(text: String) {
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
private fun SocialCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.94f)

    Box(
        modifier = Modifier
            .size(38.dp)
            .then(scaleModifier)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHigh)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AboutActionRow(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.985f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .clip(shape)
            .background(scheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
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
                imageVector = leadingIcon,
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

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private val GitHubVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHub",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M12,2C6.475,2 2,6.475 2,12C2,16.425 4.862,20.162 8.837,21.487C9.337,21.575 9.525,21.275 9.525,21.012C9.525,20.775 9.512,19.987 9.512,19.15C7,19.612 6.35,18.537 6.15,17.975C6.037,17.687 5.55,16.8 5.125,16.562C4.775,16.375 4.275,15.912 5.112,15.9C5.9,15.887 6.462,16.625 6.65,16.925C7.55,18.437 8.987,18.012 9.562,17.75C9.65,17.1 9.912,16.662 10.2,16.412C7.975,16.162 5.65,15.3 5.65,11.475C5.65,10.387 6.037,9.487 6.675,8.787C6.575,8.537 6.225,7.512 6.775,6.137C6.775,6.137 7.612,5.875 9.525,7.162C10.325,6.937 11.175,6.825 12.025,6.825C12.875,6.825 13.725,6.937 14.525,7.162C16.437,5.862 17.275,6.137 17.275,6.137C17.825,7.512 17.475,8.537 17.375,8.787C18.012,9.487 18.4,10.375 18.4,11.475C18.4,15.312 16.062,16.162 13.837,16.412C14.2,16.725 14.512,17.325 14.512,18.262C14.512,19.6 14.5,20.675 14.5,21.012C14.5,21.275 14.687,21.587 15.187,21.487C19.137,20.162 22,16.412 22,12C22,6.475 17.525,2 12,2Z"
            ).toNodes(),
            fill = SolidColor(Color.White)
        )
    }.build()
}

private val TelegramVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Telegram",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M20.665,3.717L2.935,10.554C1.725,11.04 1.732,11.715 2.713,12.016L7.265,13.436L17.797,6.791C18.295,6.488 18.75,6.651 18.376,6.983L9.843,14.684H9.841L9.843,14.685L9.529,19.377C9.989,19.377 10.192,19.166 10.45,18.917L12.661,16.767L17.26,20.164C18.108,20.631 18.717,20.391 18.928,19.379L21.947,5.151C22.256,3.912 21.474,3.351 20.665,3.717Z"
            ).toNodes(),
            fill = SolidColor(Color.White)
        )
    }.build()
}

private val ChannelVectorIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Channel",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M18,11v2h4v-2h-4zM16,17.61c0.96,0.71 2.21,1.65 3.2,2.39 0.4,-0.53 0.8,-1.07 1.2,-1.6 -0.99,-0.74 -2.24,-1.68 -3.2,-2.4 -0.4,0.54 -0.8,1.08 -1.2,1.61zM20.4,5.6c-0.4,-0.53 -0.8,-1.07 -1.2,-1.6 -0.99,0.74 -2.24,1.68 -3.2,2.4 0.4,0.53 0.8,1.07 1.2,1.6 0.96,-0.72 2.21,-1.65 3.2,-2.4zM4,9c-1.1,0 -2,0.9 -2,2v2c0,1.1 0.9,2 2,2h1v4h2v-4h1l5,3V6L8,9H4zM15.5,12c0,-1.33 -0.58,-2.53 -1.5,-3.35v6.69c0.92,-0.81 1.5,-2.01 1.5,-3.34z"
            ).toNodes(),
            fill = SolidColor(Color.White)
        )
    }.build()
}
