/*
 * Copyright (C) 2026 kimal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.luminatweaks.ui.screen

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luminatweaks.BuildConfig
import com.luminatweaks.R
import com.luminatweaks.ui.component.AospTopBar
import com.luminatweaks.ui.component.LuminaBackButton
import com.luminatweaks.ui.component.pressScale
import com.luminatweaks.ui.theme.LocalFloatingNavBar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private const val GITHUB_PROFILE_URL = "https://github.com/kimal404"
private const val GITHUB_REPO_URL = "https://github.com/kimal404/LuminaTweaks"
private const val GITHUB_AVATAR_URL = "https://github.com/kimal404.png?size=256"
private const val TELEGRAM_CHANNEL_URL = "https://t.me/LuminaArchID"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBackClick: () -> Unit = {}
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var showLicenseDialog by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val hazeState = remember { HazeState() }
    val isFloating = LocalFloatingNavBar.current
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isFloating) 100.dp + navInset else 28.dp + navInset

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
            AospTopBar(
                title = stringResource(R.string.about_title),
                hazeState = hazeState,
                scrollBehavior = scrollBehavior,
                navigationIcon = { LuminaBackButton(onBack = onBackClick) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = bottomPadding,
                start = 16.dp,
                end = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "about_hero") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = scheme.surfaceContainerHigh
                    ),
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.32f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        scheme.primary.copy(alpha = 0.12f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary.copy(alpha = 0.14f))
                                    .border(
                                        width = 1.5.dp,
                                        color = scheme.primary.copy(alpha = 0.35f),
                                        shape = CircleShape
                                    )
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = R.mipmap.ic_launcher,
                                    contentDescription = stringResource(R.string.about_logo_content_desc),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = scheme.primaryContainer
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.about_version_format,
                                            BuildConfig.VERSION_NAME.removeSuffix(".0")
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = scheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showLicenseDialog = true }
                                ) {
                                    Text(
                                        text = "Apache 2.0",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "about_maintainer_section") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AboutSectionLabel(text = stringResource(R.string.about_section_maintainer))

                    val maintainerSource = remember { MutableInteractionSource() }
                    val maintainerPress = pressScale(maintainerSource, 0.985f)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(maintainerPress)
                            .clickable(
                                interactionSource = maintainerSource,
                                indication = null
                            ) { openExternalUrl(context, GITHUB_PROFILE_URL) },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = scheme.surfaceContainerHigh
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest)
                                    .border(
                                        width = 1.5.dp,
                                        color = scheme.primary.copy(alpha = 0.45f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = avatarModel,
                                    contentDescription = stringResource(R.string.about_avatar_content_desc),
                                    placeholder = avatarFallback,
                                    error = avatarFallback,
                                    fallback = avatarFallback,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "kimal404",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.about_maintainer_role),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SocialIconBadgeButton(
                                    icon = GitHubVectorIcon,
                                    contentDescription = stringResource(R.string.about_open_github_profile),
                                    containerColor = scheme.surfaceContainerHighest,
                                    contentColor = scheme.onSurface,
                                    onClick = { openExternalUrl(context, GITHUB_PROFILE_URL) }
                                )

                                SocialIconBadgeButton(
                                    icon = TelegramVectorIcon,
                                    contentDescription = "Telegram Channel",
                                    containerColor = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer,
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
                            trailingIcon = Icons.Rounded.OpenInNew,
                            shape = connectedContainerShape(index = 0, count = 3),
                            onClick = { openExternalUrl(context, GITHUB_REPO_URL) }
                        )

                        AboutActionRow(
                            title = localizedLabel("Channel Telegram", "Telegram Channel"),
                            subtitle = "@LuminaArchID",
                            leadingIcon = TelegramVectorIcon,
                            trailingIcon = Icons.Rounded.OpenInNew,
                            shape = connectedContainerShape(index = 1, count = 3),
                            onClick = { openExternalUrl(context, TELEGRAM_CHANNEL_URL) }
                        )

                        AboutActionRow(
                            title = stringResource(R.string.about_license_title),
                            subtitle = stringResource(R.string.about_license_desc),
                            leadingIcon = Icons.Rounded.Description,
                            trailingIcon = Icons.Rounded.ChevronRight,
                            shape = connectedContainerShape(index = 2, count = 3),
                            onClick = { showLicenseDialog = true }
                        )
                    }
                }
            }
        }
    }

    if (showLicenseDialog) {
        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.about_license_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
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
private fun AboutSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SocialIconBadgeButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.9f)

    Box(
        modifier = Modifier
            .size(40.dp)
            .then(scaleModifier)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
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
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AboutActionRow(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector,
    trailingIcon: ImageVector,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val scaleModifier = pressScale(interactionSource, 0.98f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(scaleModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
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

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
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
